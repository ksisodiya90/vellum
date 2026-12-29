package dev.localvault.secure.autofill

import android.app.PendingIntent
import android.content.Intent
import android.graphics.drawable.Icon
import android.os.Build
import android.os.CancellationSignal
import android.service.autofill.AutofillService
import android.service.autofill.FillCallback
import android.service.autofill.FillRequest
import android.service.autofill.FillResponse
import android.service.autofill.InlinePresentation
import android.service.autofill.SaveCallback
import android.service.autofill.SaveInfo
import android.service.autofill.SaveRequest
import androidx.autofill.inline.v1.InlineSuggestionUi
import dev.localvault.secure.R
import dev.localvault.secure.data.VaultStorage
import java.util.concurrent.atomic.AtomicInteger

/**
 * Strictly offline, zero-leak Android AutofillService:
 * - Never decrypts vault or leaks item titles/counts inside `onFillRequest()`.
 * - Always returns a locked "Unlock Vellum" prompt (both dropdown and API 30+ inline keyboard chip).
 * - Never passes plaintext credentials/cards through Binder Intent extras on `onSaveRequest()`;
 *   stores candidates strictly in the short-lived in-memory `AutofillSaveBuffer`.
 */
class VellumAutofillService : AutofillService() {

    private companion object {
        val saveReqCounter = AtomicInteger(1)
    }

    override fun onFillRequest(
        request: FillRequest,
        cancellationSignal: CancellationSignal,
        callback: FillCallback,
    ) {
        if (cancellationSignal.isCanceled) {
            callback.onSuccess(null)
            return
        }

        val storage = VaultStorage(this)
        if (!storage.hasVaultFile()) {
            callback.onSuccess(null)
            return
        }

        val structure = request.fillContexts.lastOrNull()?.structure
        val form = AutofillParser.parse(structure)
        if (form == null || form.allAuthIds.isEmpty() || form.origin.packageName == packageName) {
            callback.onSuccess(null)
            return
        }

        val title = when (form.kind) {
            AutofillFormKind.CARD -> "Unlock Vellum · Card"
            AutofillFormKind.LOGIN -> "Unlock Vellum"
            AutofillFormKind.MIXED -> "Unlock Vellum · Login / Card"
            AutofillFormKind.NONE -> {
                callback.onSuccess(null)
                return
            }
        }
        val subtitle = when {
            form.origin.unverifiedWebClaim -> "Unverified app: ${form.origin.packageName}"
            form.origin.isHttpInsecure -> "Warning: insecure http:// site"
            form.origin.isSchemeUnknown -> "Unverified connection · ${form.origin.displayLabel}"
            form.kind == AutofillFormKind.CARD -> "Fill card offline"
            else -> "Fill for ${form.origin.displayLabel}"
        }

        // Explicit mutable PendingIntent required on Android 12–15 so the OS attaches EXTRA_ASSIST_STRUCTURE.
        val authIntent = Intent(this, AutofillAuthActivity::class.java).apply {
            action = AutofillAuthActivity.ACTION_FILL
            putExtra(AutofillAuthActivity.EXTRA_MODE, AutofillAuthActivity.MODE_FILL)
        }
        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            PendingIntent.FLAG_CANCEL_CURRENT or PendingIntent.FLAG_MUTABLE
        } else {
            PendingIntent.FLAG_CANCEL_CURRENT
        }
        val authSender = PendingIntent.getActivity(this, request.id, authIntent, flags).intentSender
        val menuPresentation = AutofillParser.buildUnlockPresentation(this, title, subtitle)

        val responseBuilder = FillResponse.Builder()
        val inlinePresentation = buildInlinePresentation(request, title, subtitle)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val presBuilder = android.service.autofill.Presentations.Builder()
                .setMenuPresentation(menuPresentation)
            if (inlinePresentation != null) presBuilder.setInlinePresentation(inlinePresentation)
            responseBuilder.setAuthentication(
                form.allAuthIds.toTypedArray(),
                authSender,
                presBuilder.build(),
            )
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && inlinePresentation != null) {
            @Suppress("DEPRECATION")
            responseBuilder.setAuthentication(
                form.allAuthIds.toTypedArray(),
                authSender,
                menuPresentation,
                inlinePresentation,
            )
        } else {
            @Suppress("DEPRECATION")
            responseBuilder.setAuthentication(
                form.allAuthIds.toTypedArray(),
                authSender,
                menuPresentation,
            )
        }

        val prefs = storage.loadPrefs()
        if (prefs.autofillSavePrompt) {
            attachSaveInfo(responseBuilder, form)
        }

        callback.onSuccess(responseBuilder.build())
    }

    override fun onSaveRequest(request: SaveRequest, callback: SaveCallback) {
        val storage = VaultStorage(this)
        if (!storage.loadPrefs().autofillSavePrompt || !storage.hasVaultFile()) {
            callback.onSuccess()
            return
        }
        val structure = request.fillContexts.lastOrNull()?.structure
        val form = AutofillParser.parse(structure)
        if (form == null || form.origin.packageName == packageName) {
            callback.onSuccess()
            return
        }
        val candidate = AutofillParser.extractSaveCandidate(form)
        if (candidate == null) {
            callback.onSuccess()
            return
        }

        val token = AutofillSaveBuffer.put(candidate, form.origin)
        val saveIntent = Intent(this, AutofillAuthActivity::class.java).apply {
            action = AutofillAuthActivity.ACTION_SAVE
            putExtra(AutofillAuthActivity.EXTRA_MODE, AutofillAuthActivity.MODE_SAVE)
            putExtra(AutofillAuthActivity.EXTRA_SAVE_TOKEN, token)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val piFlags = PendingIntent.FLAG_ONE_SHOT or PendingIntent.FLAG_IMMUTABLE
        val reqCode = 0x100000 + (saveReqCounter.getAndIncrement() and 0x0FFFFFFF)
        val sender = PendingIntent.getActivity(this, reqCode, saveIntent, piFlags).intentSender
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            callback.onSuccess(sender)
        } else {
            runCatching { startActivity(saveIntent) }
            callback.onSuccess()
        }
    }

    private fun attachSaveInfo(builder: FillResponse.Builder, form: ParsedAutofillForm) {
        val required = mutableListOf<android.view.autofill.AutofillId>()
        val optional = mutableListOf<android.view.autofill.AutofillId>()
        val saveType = when {
            form.kind == AutofillFormKind.CARD && form.cardNumberField != null -> {
                required.add(form.cardNumberField.id)
                listOfNotNull(
                    form.cardHolderField?.id,
                    form.cardExpDateField?.id,
                    form.cardExpMonthField?.id,
                    form.cardExpYearField?.id,
                    form.cardCvvField?.id,
                ).forEach(optional::add)
                SaveInfo.SAVE_DATA_TYPE_CREDIT_CARD
            }
            form.passwordField != null -> {
                required.add(form.passwordField.id)
                form.usernameField?.id?.let(optional::add)
                SaveInfo.SAVE_DATA_TYPE_PASSWORD
            }
            else -> return
        }
        val saveBuilder = SaveInfo.Builder(saveType, required.toTypedArray())
            .setFlags(SaveInfo.FLAG_SAVE_ON_ALL_VIEWS_INVISIBLE)
        if (optional.isNotEmpty()) {
            saveBuilder.setOptionalIds(optional.toTypedArray())
        }
        builder.setSaveInfo(saveBuilder.build())
    }

    private fun buildInlinePresentation(
        request: FillRequest,
        title: String,
        subtitle: String,
    ): InlinePresentation? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return null
        val spec = request.inlineSuggestionsRequest?.inlinePresentationSpecs?.firstOrNull() ?: return null
        return runCatching {
            val attributionIntent = PendingIntent.getActivity(
                this,
                request.id xor 0x5A5A,
                Intent(this, AutofillAuthActivity::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            val icon = Icon.createWithResource(this, R.mipmap.ic_launcher)
            val slice = InlineSuggestionUi.newContentBuilder(attributionIntent)
                .setTitle(title)
                .setSubtitle(subtitle)
                .setStartIcon(icon)
                .setContentDescription("$title — $subtitle")
                .build()
                .slice
            InlinePresentation(slice, spec, false)
        }.getOrNull()
    }
}
