package dev.localvault.secure.autofill

import android.app.PendingIntent
import android.content.Intent
import android.graphics.drawable.Icon
import android.os.Build
import android.os.CancellationSignal
import android.service.autofill.AutofillService
import android.service.autofill.Dataset
import android.service.autofill.Field
import android.service.autofill.FillCallback
import android.service.autofill.FillRequest
import android.service.autofill.FillResponse
import android.service.autofill.InlinePresentation
import android.service.autofill.Presentations
import android.service.autofill.SaveCallback
import android.service.autofill.SaveInfo
import android.service.autofill.SaveRequest
import android.view.autofill.AutofillId
import androidx.autofill.inline.v1.InlineSuggestionUi
import dev.localvault.secure.R
import dev.localvault.secure.data.VaultStorage
import java.util.concurrent.atomic.AtomicInteger

/**
 * Strictly offline, zero-leak Android AutofillService:
 * - Never decrypts vault or leaks item titles/counts inside `onFillRequest()`.
 * - Uses Dataset-level authentication ("Unlock Vellum") so returning a populated `Dataset`
 *   from `AutofillAuthActivity` immediately fills every matched field across Android 8–16 & Chrome.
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
        val inlinePresentation = buildInlinePresentation(request, title, subtitle)

        val responseBuilder = FillResponse.Builder()
        val lockedDataset = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val presBuilder = Presentations.Builder()
                .setMenuPresentation(menuPresentation)
            if (inlinePresentation != null) presBuilder.setInlinePresentation(inlinePresentation)
            val dsBuilder = Dataset.Builder(presBuilder.build())
                .setAuthentication(authSender)
            val emptyField = Field.Builder().build()
            form.allAuthIds.forEach { id -> dsBuilder.setField(id, emptyField) }
            dsBuilder.build()
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && inlinePresentation != null) {
            val dsBuilder = Dataset.Builder().setAuthentication(authSender)
            form.allAuthIds.forEach { id ->
                @Suppress("DEPRECATION")
                dsBuilder.setValue(id, null, menuPresentation, inlinePresentation)
            }
            dsBuilder.build()
        } else {
            val dsBuilder = Dataset.Builder().setAuthentication(authSender)
            form.allAuthIds.forEach { id ->
                @Suppress("DEPRECATION")
                dsBuilder.setValue(id, null, menuPresentation)
            }
            dsBuilder.build()
        }
        responseBuilder.addDataset(lockedDataset)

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
        val structures = request.fillContexts.mapNotNull { it.structure }
        val extracted = AutofillParser.extractSaveCandidateFromStructures(structures)
        if (extracted == null) {
            callback.onSuccess()
            return
        }
        val (form, candidate) = extracted
        if (form.origin.packageName == packageName) {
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
        val required = mutableListOf<AutofillId>()
        val optional = mutableListOf<AutofillId>()
        var saveFlags = SaveInfo.FLAG_SAVE_ON_ALL_VIEWS_INVISIBLE
        val preferCard = form.kind == AutofillFormKind.CARD ||
            (form.kind == AutofillFormKind.MIXED && form.isFocusedFieldCard && form.cardNumberField != null)
        val saveType = when {
            preferCard && form.cardNumberField != null -> {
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
            form.newPasswordField != null -> {
                required.add(form.newPasswordField.id)
                form.usernameField?.id?.let(optional::add)
                form.passwordField?.id?.let(optional::add)
                form.allPasswordFields.forEach { optional.add(it.id) }
                SaveInfo.SAVE_DATA_TYPE_PASSWORD
            }
            form.passwordField != null -> {
                required.add(form.passwordField.id)
                form.usernameField?.id?.let(optional::add)
                form.allPasswordFields.forEach { optional.add(it.id) }
                SaveInfo.SAVE_DATA_TYPE_PASSWORD
            }
            form.usernameField != null &&
                form.kind == AutofillFormKind.LOGIN &&
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q -> {
                // Multi-step login screen 1 (email/username only): delay save until screen 2 password submits.
                required.add(form.usernameField.id)
                saveFlags = saveFlags or SaveInfo.FLAG_DELAY_SAVE
                SaveInfo.SAVE_DATA_TYPE_USERNAME
            }
            else -> return
        }
        val cleanRequired = required.distinct()
        if (cleanRequired.isEmpty()) return
        val requiredSet = cleanRequired.toHashSet()
        val cleanOptional = optional.distinct().filter { it !in requiredSet }
        val saveBuilder = SaveInfo.Builder(saveType, cleanRequired.toTypedArray())
            .setFlags(saveFlags)
        if (cleanOptional.isNotEmpty()) {
            saveBuilder.setOptionalIds(cleanOptional.toTypedArray())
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
