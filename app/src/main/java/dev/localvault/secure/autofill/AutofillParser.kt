package dev.localvault.secure.autofill

import android.app.assist.AssistStructure
import android.content.Context
import android.os.Build
import android.service.autofill.Dataset
import android.service.autofill.Field
import android.service.autofill.Presentations
import android.text.InputType
import android.view.View
import android.view.autofill.AutofillId
import android.view.autofill.AutofillValue
import android.widget.RemoteViews
import dev.localvault.secure.R
import dev.localvault.secure.model.CardHelpers
import dev.localvault.secure.model.ItemType
import dev.localvault.secure.model.VaultItem
import java.util.Locale

data class ParsedAutofillField(
    val id: AutofillId,
    val role: AutofillFieldRole,
    val autofillType: Int,
    val textValue: String,
    val options: List<String>,
    val hintText: String,
    val maxLength: Int,
    val isFocused: Boolean,
)

data class ParsedAutofillForm(
    val origin: AutofillOrigin,
    val kind: AutofillFormKind,
    val usernameField: ParsedAutofillField? = null,
    val passwordField: ParsedAutofillField? = null,
    val cardNumberField: ParsedAutofillField? = null,
    val cardHolderField: ParsedAutofillField? = null,
    val cardExpDateField: ParsedAutofillField? = null,
    val cardExpMonthField: ParsedAutofillField? = null,
    val cardExpYearField: ParsedAutofillField? = null,
    val cardCvvField: ParsedAutofillField? = null,
) {
    val allAuthIds: List<AutofillId>
        get() = listOfNotNull(
            usernameField?.id,
            passwordField?.id,
            cardNumberField?.id,
            cardHolderField?.id,
            cardExpDateField?.id,
            cardExpMonthField?.id,
            cardExpYearField?.id,
            cardCvvField?.id,
        ).distinct()

    val hasCardCvvField: Boolean get() = cardCvvField != null

    val hasLoginFields: Boolean get() = usernameField != null || passwordField != null
    val hasCardFields: Boolean
        get() = cardNumberField != null || cardExpDateField != null || cardExpMonthField != null ||
            cardExpYearField != null || cardCvvField != null || cardHolderField != null
}

/**
 * Bounded parser for Android `AssistStructure` trees and safe `Dataset` builder.
 * Caps node count and nesting depth to avoid slowdowns or stack overflows on adversarial UIs.
 */
object AutofillParser {
    private const val MAX_NODES = 1_500
    private const val MAX_DEPTH = 48
    private const val MAX_OPTIONS = 100
    private const val MAX_OPTION_LEN = 120

    private val TRUSTED_BROWSER_PACKAGES = setOf(
        "com.android.chrome",
        "com.chrome.beta",
        "com.chrome.dev",
        "com.chrome.canary",
        "com.brave.browser",
        "org.mozilla.firefox",
        "org.mozilla.fenix",
        "com.microsoft.emmx",
        "com.sec.android.app.sbrowser",
        "com.opera.browser",
        "com.opera.mini.native",
        "com.duckduckgo.mobile.android",
        "com.vivaldi.browser",
        "com.kiwibrowser.browser",
    )

    private class WindowParseResult(
        var webDomain: String = "",
        var webScheme: String = "",
        var focusedWebDomain: String = "",
        var focusedWebScheme: String = "",
        var hasFocusedField: Boolean = false,
        val fields: MutableList<ParsedAutofillField> = mutableListOf(),
    )

    fun parse(structure: AssistStructure?): ParsedAutofillForm? {
        if (structure == null) return null
        val pkg = structure.activityComponent?.packageName.orEmpty().lowercase(Locale.ROOT)
        var nodeCount = 0
        val windows = mutableListOf<WindowParseResult>()

        fun walk(win: WindowParseResult, node: AssistStructure.ViewNode, depth: Int) {
            if (depth > MAX_DEPTH || nodeCount >= MAX_NODES) return
            nodeCount += 1

            val nodeDomain = node.webDomain.orEmpty()
            val nodeScheme = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) node.webScheme.orEmpty() else ""
            if (nodeDomain.isNotBlank()) {
                if (win.webDomain.isEmpty()) {
                    win.webDomain = nodeDomain
                    win.webScheme = nodeScheme
                }
                if (node.isFocused && win.focusedWebDomain.isEmpty()) {
                    win.focusedWebDomain = nodeDomain
                    win.focusedWebScheme = nodeScheme
                }
            }

            val id = node.autofillId
            val afType = node.autofillType
            if (id != null && (afType == View.AUTOFILL_TYPE_TEXT || afType == View.AUTOFILL_TYPE_LIST)) {
                val htmlAttrs = LinkedHashMap<String, String>()
                node.htmlInfo?.attributes?.forEach { pair ->
                    val k = pair.first?.lowercase(Locale.ROOT) ?: return@forEach
                    val v = pair.second ?: return@forEach
                    htmlAttrs[k] = v
                }

                val hints = mutableListOf<String>()
                node.autofillHints?.forEach { if (!it.isNullOrBlank()) hints.add(it) }
                htmlAttrs["autocomplete"]?.split(' ')?.forEach { if (it.isNotBlank()) hints.add(it) }

                val inputType = node.inputType
                val variation = inputType and InputType.TYPE_MASK_VARIATION
                val isPassword = variation == InputType.TYPE_TEXT_VARIATION_PASSWORD ||
                    variation == InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD ||
                    variation == InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD ||
                    variation == InputType.TYPE_NUMBER_VARIATION_PASSWORD ||
                    htmlAttrs["type"].equals("password", ignoreCase = true)
                val isEmail = variation == InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS ||
                    variation == InputType.TYPE_TEXT_VARIATION_WEB_EMAIL_ADDRESS ||
                    htmlAttrs["type"].equals("email", ignoreCase = true)
                val isNumber = (inputType and InputType.TYPE_MASK_CLASS) == InputType.TYPE_CLASS_NUMBER ||
                    htmlAttrs["type"].equals("number", ignoreCase = true)

                val maxLen = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) node.maxTextLength.coerceAtLeast(0) else 0
                val hintText = node.hint.orEmpty().ifBlank { htmlAttrs["placeholder"].orEmpty() }
                val role = AutofillMatcher.classifyField(
                    autofillHints = hints,
                    idEntry = node.idEntry.orEmpty(),
                    htmlName = htmlAttrs["name"].orEmpty(),
                    htmlId = htmlAttrs["id"].orEmpty(),
                    hintText = hintText,
                    isPasswordInputType = isPassword,
                    isEmailInputType = isEmail,
                    isNumberInputType = isNumber,
                    maxLength = maxLen,
                )

                if (role != null) {
                    val options = node.autofillOptions?.take(MAX_OPTIONS)?.map { it.toString().take(MAX_OPTION_LEN) }.orEmpty()
                    val afValue = node.autofillValue
                    val textVal = when {
                        afValue == null -> ""
                        afValue.isText -> afValue.textValue?.toString().orEmpty().take(4_096)
                        afValue.isList && afValue.listValue in options.indices -> options[afValue.listValue]
                        else -> ""
                    }
                    if (node.isFocused) win.hasFocusedField = true
                    win.fields.add(
                        ParsedAutofillField(
                            id = id,
                            role = role,
                            autofillType = afType,
                            textValue = textVal,
                            options = options,
                            hintText = hintText,
                            maxLength = maxLen,
                            isFocused = node.isFocused,
                        )
                    )
                }
            }

            for (i in 0 until node.childCount) {
                walk(win, node.getChildAt(i), depth + 1)
            }
        }

        for (w in 0 until structure.windowNodeCount) {
            val win = WindowParseResult()
            walk(win, structure.getWindowNodeAt(w).rootViewNode, 0)
            if (win.fields.isNotEmpty()) windows.add(win)
        }

        // Scope origin and fields strictly to ONE window (focused field's window, else last with fields).
        val targetWin = windows.lastOrNull { it.hasFocusedField } ?: windows.lastOrNull() ?: return null
        val fields = targetWin.fields
        val resolvedDomain = targetWin.focusedWebDomain.ifBlank { targetWin.webDomain }
        val resolvedScheme = targetWin.focusedWebScheme.ifBlank { targetWin.webScheme }
        val unverifiedClaim = resolvedDomain.isNotBlank() && pkg !in TRUSTED_BROWSER_PACKAGES

        val origin = AutofillOrigin(
            packageName = pkg,
            webDomain = resolvedDomain,
            webScheme = resolvedScheme,
            unverifiedWebClaim = unverifiedClaim,
        )

        fun pick(vararg roles: AutofillFieldRole): ParsedAutofillField? {
            val matching = fields.filter { it.role in roles }
            return matching.firstOrNull { it.isFocused } ?: matching.firstOrNull()
        }

        val kind = AutofillMatcher.detectFormKind(fields.map { it.role }.toSet())
        if (kind == AutofillFormKind.NONE) return null

        return ParsedAutofillForm(
            origin = origin,
            kind = kind,
            usernameField = pick(AutofillFieldRole.USERNAME, AutofillFieldRole.EMAIL),
            passwordField = pick(AutofillFieldRole.PASSWORD),
            cardNumberField = pick(AutofillFieldRole.CARD_NUMBER),
            cardHolderField = pick(AutofillFieldRole.CARD_HOLDER),
            cardExpDateField = pick(AutofillFieldRole.CARD_EXP_DATE),
            cardExpMonthField = pick(AutofillFieldRole.CARD_EXP_MONTH),
            cardExpYearField = pick(AutofillFieldRole.CARD_EXP_YEAR),
            cardCvvField = pick(AutofillFieldRole.CARD_CVV),
        )
    }

    /** Builds a candidate VaultItem from `onSaveRequest` fields, or null if insufficient data. */
    fun extractSaveCandidate(form: ParsedAutofillForm): VaultItem? {
        val originHost = if (form.origin.unverifiedWebClaim) "" else form.origin.normalizedWebHost
        val label = originHost.ifBlank { form.origin.packageName.substringAfterLast('.') }.take(120)
        if (form.kind == AutofillFormKind.CARD || (form.kind == AutofillFormKind.MIXED && form.cardNumberField?.textValue?.isNotBlank() == true)) {
            val digits = CardHelpers.digitsOnly(form.cardNumberField?.textValue.orEmpty()).take(19)
            if (digits.length < 12) return null
            val expRaw = when {
                !form.cardExpDateField?.textValue.isNullOrBlank() -> form.cardExpDateField!!.textValue
                !form.cardExpMonthField?.textValue.isNullOrBlank() && !form.cardExpYearField?.textValue.isNullOrBlank() ->
                    "${form.cardExpMonthField!!.textValue}/${form.cardExpYearField!!.textValue}"
                else -> ""
            }
            val title = listOf(label.replaceFirstChar { it.uppercase(Locale.ROOT) }, "Card")
                .filter { it.isNotBlank() }.joinToString(" ").take(120)
            return VaultItem(
                type = ItemType.CARD,
                nickname = title.ifBlank { "Card ${digits.takeLast(4)}".trim() },
                network = "Credit",
                number = CardHelpers.formatCardFours(digits),
                last4 = digits.takeLast(4),
                expiry = CardHelpers.normalizeExpiry(expRaw).ifEmpty { expRaw.trim().take(7) },
                cvv = CardHelpers.digitsOnly(form.cardCvvField?.textValue.orEmpty()).take(4),
                name = form.cardHolderField?.textValue.orEmpty().trim().take(120),
                notes = if (originHost.isNotBlank()) "Saved from $originHost" else "",
            )
        }

        val pw = form.passwordField?.textValue.orEmpty().take(4_096)
        val user = form.usernameField?.textValue.orEmpty().trim().take(512)
        if (pw.isEmpty() || (user.isEmpty() && originHost.isEmpty() && form.origin.packageName.isEmpty())) {
            return null
        }
        val url = when {
            originHost.isNotBlank() -> {
                val explicitScheme = form.origin.webScheme.lowercase(Locale.ROOT)
                if (explicitScheme == "http" || explicitScheme == "https") "$explicitScheme://$originHost"
                else ""
            }
            form.origin.packageName.isNotBlank() -> "androidapp://${form.origin.packageName}"
            else -> ""
        }.take(2_048)
        return VaultItem(
            type = ItemType.LOGIN,
            site = label.replaceFirstChar { it.uppercase(Locale.ROOT) }.ifBlank { "Saved login" }.take(120),
            url = url,
            username = user,
            password = pw,
        )
    }

    fun buildUnlockPresentation(context: Context, title: String, subtitle: String): RemoteViews =
        RemoteViews(context.packageName, R.layout.autofill_chip).apply {
            setTextViewText(R.id.autofill_title, title)
            setTextViewText(R.id.autofill_subtitle, subtitle)
        }

    fun buildLoginDataset(
        context: Context,
        form: ParsedAutofillForm,
        item: VaultItem,
    ): Dataset? {
        val presentation = buildUnlockPresentation(
            context,
            item.site.ifBlank { "Vellum login" },
            item.username.ifBlank { "Fill login" },
        )
        val builder = createDatasetBuilder(presentation)
        var setAny = false

        form.usernameField?.let { field ->
            if (item.username.isNotBlank() && field.autofillType == View.AUTOFILL_TYPE_TEXT) {
                putValue(builder, field.id, AutofillValue.forText(item.username), presentation)
                setAny = true
            }
        }
        form.passwordField?.let { field ->
            if (item.password.isNotEmpty() && field.autofillType == View.AUTOFILL_TYPE_TEXT) {
                putValue(builder, field.id, AutofillValue.forText(item.password), presentation)
                setAny = true
            }
        }
        return if (setAny) builder.build() else null
    }

    fun buildCardDataset(
        context: Context,
        form: ParsedAutofillForm,
        item: VaultItem,
        includeCvv: Boolean,
    ): Dataset? {
        val last4 = item.last4.ifBlank { CardHelpers.digitsOnly(item.number).takeLast(4) }
        val presentation = buildUnlockPresentation(
            context,
            item.nickname.ifBlank { "${item.network} card".trim() },
            if (last4.isNotBlank()) "•••• $last4" else "Fill card",
        )
        val builder = createDatasetBuilder(presentation)
        var setAny = false

        val digits = CardHelpers.digitsOnly(item.number)
        form.cardNumberField?.let { field ->
            if (digits.isNotEmpty() && field.autofillType == View.AUTOFILL_TYPE_TEXT) {
                putValue(builder, field.id, AutofillValue.forText(digits), presentation)
                setAny = true
            }
        }
        form.cardHolderField?.let { field ->
            if (item.name.isNotBlank() && field.autofillType == View.AUTOFILL_TYPE_TEXT) {
                putValue(builder, field.id, AutofillValue.forText(item.name), presentation)
                setAny = true
            }
        }
        form.cardExpDateField?.let { field ->
            val txt = AutofillMatcher.formatCardExpiryText(item.expiry, AutofillFieldRole.CARD_EXP_DATE, field.hintText, field.maxLength)
            if (!txt.isNullOrEmpty() && field.autofillType == View.AUTOFILL_TYPE_TEXT) {
                putValue(builder, field.id, AutofillValue.forText(txt), presentation)
                setAny = true
            }
        }
        form.cardExpMonthField?.let { field ->
            if (field.autofillType == View.AUTOFILL_TYPE_LIST) {
                val idx = AutofillMatcher.findExpiryListIndex(item.expiry, AutofillFieldRole.CARD_EXP_MONTH, field.options)
                if (idx != null) {
                    putValue(builder, field.id, AutofillValue.forList(idx), presentation)
                    setAny = true
                }
            } else {
                val txt = AutofillMatcher.formatCardExpiryText(item.expiry, AutofillFieldRole.CARD_EXP_MONTH, field.hintText, field.maxLength)
                if (!txt.isNullOrEmpty()) {
                    putValue(builder, field.id, AutofillValue.forText(txt), presentation)
                    setAny = true
                }
            }
        }
        form.cardExpYearField?.let { field ->
            if (field.autofillType == View.AUTOFILL_TYPE_LIST) {
                val idx = AutofillMatcher.findExpiryListIndex(item.expiry, AutofillFieldRole.CARD_EXP_YEAR, field.options)
                if (idx != null) {
                    putValue(builder, field.id, AutofillValue.forList(idx), presentation)
                    setAny = true
                }
            } else {
                val txt = AutofillMatcher.formatCardExpiryText(item.expiry, AutofillFieldRole.CARD_EXP_YEAR, field.hintText, field.maxLength)
                if (!txt.isNullOrEmpty()) {
                    putValue(builder, field.id, AutofillValue.forText(txt), presentation)
                    setAny = true
                }
            }
        }
        if (includeCvv) {
            form.cardCvvField?.let { field ->
                if (item.cvv.isNotBlank() && field.autofillType == View.AUTOFILL_TYPE_TEXT) {
                    putValue(builder, field.id, AutofillValue.forText(item.cvv), presentation)
                    setAny = true
                }
            }
        }
        return if (setAny) builder.build() else null
    }

    private fun createDatasetBuilder(presentation: RemoteViews): Dataset.Builder =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val pres = Presentations.Builder().setMenuPresentation(presentation).build()
            Dataset.Builder(pres)
        } else {
            Dataset.Builder()
        }

    private fun putValue(
        builder: Dataset.Builder,
        id: AutofillId,
        value: AutofillValue,
        presentation: RemoteViews,
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            builder.setField(id, Field.Builder().setValue(value).build())
        } else {
            @Suppress("DEPRECATION")
            builder.setValue(id, value, presentation)
        }
    }
}
