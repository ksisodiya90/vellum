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
    val isVisible: Boolean = true,
    val hasBounds: Boolean = true,
    val isConfirmPassword: Boolean = false,
)

data class CardFillResult(
    val dataset: Dataset?,
    val filledIds: Set<AutofillId>,
    val skippedFocusedCvv: Boolean,
    val missingCardNumber: Boolean,
)

data class ParsedAutofillForm(
    val origin: AutofillOrigin,
    val kind: AutofillFormKind,
    val usernameField: ParsedAutofillField? = null,
    val passwordField: ParsedAutofillField? = null,
    val newPasswordField: ParsedAutofillField? = null,
    val allPasswordFields: List<ParsedAutofillField> = emptyList(),
    val cardNumberField: ParsedAutofillField? = null,
    val cardHolderField: ParsedAutofillField? = null,
    val cardExpDateField: ParsedAutofillField? = null,
    val cardExpMonthField: ParsedAutofillField? = null,
    val cardExpYearField: ParsedAutofillField? = null,
    val cardCvvField: ParsedAutofillField? = null,
    val focusedFieldId: AutofillId? = null,
    val focusedFieldRole: AutofillFieldRole? = null,
) {
    val allAuthIds: List<AutofillId>
        get() = (
            listOfNotNull(
                usernameField?.id,
                passwordField?.id,
                newPasswordField?.id,
                cardNumberField?.id,
                cardHolderField?.id,
                cardExpDateField?.id,
                cardExpMonthField?.id,
                cardExpYearField?.id,
                cardCvvField?.id,
            ) + allPasswordFields.map { it.id }
            ).distinct()

    val hasCardCvvField: Boolean get() = cardCvvField != null
    val hasAnyPasswordField: Boolean
        get() = passwordField != null || newPasswordField != null || allPasswordFields.isNotEmpty()
    val isFocusedFieldCard: Boolean
        get() = focusedFieldRole in setOf(
            AutofillFieldRole.CARD_NUMBER,
            AutofillFieldRole.CARD_HOLDER,
            AutofillFieldRole.CARD_EXP_DATE,
            AutofillFieldRole.CARD_EXP_MONTH,
            AutofillFieldRole.CARD_EXP_YEAR,
            AutofillFieldRole.CARD_CVV,
        )

    val hasLoginFields: Boolean get() = usernameField != null || hasAnyPasswordField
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

    private val CARD_ROLE_SET = setOf(
        AutofillFieldRole.CARD_NUMBER,
        AutofillFieldRole.CARD_HOLDER,
        AutofillFieldRole.CARD_EXP_DATE,
        AutofillFieldRole.CARD_EXP_MONTH,
        AutofillFieldRole.CARD_EXP_YEAR,
        AutofillFieldRole.CARD_CVV,
    )

    private val CARD_RESCUE_EXCLUDE_TOKENS = setOf(
        "phone", "mobile", "tel", "zip", "postal", "pin", "otp", "cvv", "cvc", "csc",
        "email", "e-mail", "amount", "price", "qty", "quantity", "code", "coupon", "promo",
        "search", "routing", "account_holder", "ssn", "aadhaar", "pan",
    )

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

    private class UnclassifiedTextNode(
        val id: AutofillId,
        val autofillType: Int,
        val textValue: String,
        val hintText: String,
        val labelCombined: String,
        val maxLength: Int,
        val isFocused: Boolean,
        val isVisible: Boolean,
        val hasBounds: Boolean,
    )

    private class WindowParseResult(
        var webDomain: String = "",
        var webScheme: String = "",
        var focusedWebDomain: String = "",
        var focusedWebScheme: String = "",
        var hasFocusedField: Boolean = false,
        var focusedFieldId: AutofillId? = null,
        var focusedFieldRole: AutofillFieldRole? = null,
        val fields: MutableList<ParsedAutofillField> = mutableListOf(),
        val unclassifiedCandidates: MutableList<UnclassifiedTextNode> = mutableListOf(),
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
                    htmlAttrs["type"].equals("number", ignoreCase = true) ||
                    htmlAttrs["type"].equals("tel", ignoreCase = true) ||
                    htmlAttrs["inputmode"].equals("numeric", ignoreCase = true)

                val nodeMaxLen = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) node.maxTextLength.coerceAtLeast(0) else 0
                val htmlMaxLen = htmlAttrs["maxlength"]?.trim()?.toIntOrNull()?.coerceAtLeast(0) ?: 0
                val maxLen = if (nodeMaxLen > 0) nodeMaxLen else htmlMaxLen

                val hintText = node.hint.orEmpty().ifBlank { htmlAttrs["placeholder"].orEmpty() }
                val extraLabel = listOf(
                    node.contentDescription?.toString().orEmpty(),
                    htmlAttrs["aria-label"].orEmpty(),
                    htmlAttrs["title"].orEmpty(),
                ).filter { it.isNotBlank() }.joinToString(" ")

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
                    extraLabel = extraLabel,
                )

                val isVisible = node.visibility == View.VISIBLE
                val hasBounds = node.width > 0 && node.height > 0
                val options = node.autofillOptions?.take(MAX_OPTIONS)?.map { it.toString().take(MAX_OPTION_LEN) }.orEmpty()
                val afValue = node.autofillValue
                val textVal = when {
                    afValue == null -> ""
                    afValue.isText -> afValue.textValue?.toString().orEmpty().take(4_096)
                    afValue.isList && afValue.listValue in options.indices -> options[afValue.listValue]
                    else -> ""
                }

                if (role != null) {
                    val labelCombined = listOf(
                        node.idEntry.orEmpty(),
                        htmlAttrs["name"].orEmpty(),
                        htmlAttrs["id"].orEmpty(),
                        hintText,
                        extraLabel,
                    ).joinToString(" ").lowercase(Locale.ROOT)
                    if (node.isFocused) {
                        win.hasFocusedField = true
                        win.focusedFieldId = id
                        win.focusedFieldRole = role
                    }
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
                            isVisible = isVisible,
                            hasBounds = hasBounds,
                            isConfirmPassword = role == AutofillFieldRole.NEW_PASSWORD &&
                                AutofillMatcher.isConfirmPasswordHint(labelCombined),
                        )
                    )
                } else if (afType == View.AUTOFILL_TYPE_TEXT && !isPassword && !isEmail) {
                    val labelCombined = listOf(
                        node.idEntry.orEmpty(),
                        htmlAttrs["name"].orEmpty(),
                        htmlAttrs["id"].orEmpty(),
                        hintText,
                        extraLabel,
                    ).joinToString(" ").lowercase(Locale.ROOT)
                    win.unclassifiedCandidates.add(
                        UnclassifiedTextNode(
                            id = id,
                            autofillType = afType,
                            textValue = textVal,
                            hintText = hintText,
                            labelCombined = labelCombined,
                            maxLength = maxLen,
                            isFocused = node.isFocused,
                            isVisible = isVisible,
                            hasBounds = hasBounds,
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

        // Scope origin and login fields strictly to ONE window (focused field's window, else last with fields).
        val targetWin = windows.lastOrNull { it.hasFocusedField } ?: windows.lastOrNull() ?: return null
        val resolvedDomain = targetWin.focusedWebDomain.ifBlank { targetWin.webDomain }
        val resolvedScheme = targetWin.focusedWebScheme.ifBlank { targetWin.webScheme }
        val unverifiedClaim = resolvedDomain.isNotBlank() && pkg !in TRUSTED_BROWSER_PACKAGES

        val origin = AutofillOrigin(
            packageName = pkg,
            webDomain = resolvedDomain,
            webScheme = resolvedScheme,
            unverifiedWebClaim = unverifiedClaim,
        )

        val targetHost = if (unverifiedClaim) "" else origin.normalizedWebHost
        val fields = targetWin.fields.toMutableList()

        // Rescue a bare `name="number"` / `card` input strictly when this window already contains card fields.
        val hasCardAnchor = fields.any { it.role in setOf(AutofillFieldRole.CARD_CVV, AutofillFieldRole.CARD_EXP_DATE, AutofillFieldRole.CARD_EXP_MONTH, AutofillFieldRole.CARD_EXP_YEAR) }
        val hasCardNumberAlready = fields.any { it.role == AutofillFieldRole.CARD_NUMBER }
        if (hasCardAnchor && !hasCardNumberAlready) {
            val rescued = targetWin.unclassifiedCandidates
                .sortedWith(compareByDescending<UnclassifiedTextNode> { it.isFocused }.thenByDescending { it.isVisible && it.hasBounds }.thenByDescending { it.isVisible })
                .firstOrNull { cand ->
                    val s = cand.labelCombined
                    val blocked = CARD_RESCUE_EXCLUDE_TOKENS.any { tok -> Regex("""\b$tok\b""").containsMatchIn(s) }
                    !blocked && (
                        Regex("""\bnumber\b""").containsMatchIn(s) ||
                            Regex("""\bcard\b""").containsMatchIn(s) ||
                            Regex("""(\d{4}[\s\-]?){3}\d{4}""").containsMatchIn(cand.hintText) ||
                            Regex("""([xX*•]{4}[\s\-]?){2,}""").containsMatchIn(cand.hintText)
                        )
                }
            if (rescued != null) {
                fields.add(
                    ParsedAutofillField(
                        id = rescued.id,
                        role = AutofillFieldRole.CARD_NUMBER,
                        autofillType = rescued.autofillType,
                        textValue = rescued.textValue,
                        options = emptyList(),
                        hintText = rescued.hintText,
                        maxLength = rescued.maxLength,
                        isFocused = rescued.isFocused,
                        isVisible = rescued.isVisible,
                        hasBounds = rescued.hasBounds,
                    )
                )
            }
        }

        // For card-only forms, merge card subfields from sibling windows ONLY when they share the exact same verified host
        // (or both have blank webDomain in the same native package) so payment data never leaks across unrelated origins.
        val initialKind = AutofillMatcher.detectFormKind(fields.map { it.role }.toSet())
        if (initialKind == AutofillFormKind.CARD && windows.size > 1) {
            val existingIds = fields.map { it.id }.toHashSet()
            for (win in windows) {
                if (win === targetWin) continue
                val winDomain = win.focusedWebDomain.ifBlank { win.webDomain }
                val winHost = if (winDomain.isNotBlank() && pkg !in TRUSTED_BROWSER_PACKAGES) "" else AutofillMatcher.normalizeHost(winDomain)
                val sameOrigin = (targetHost.isNotEmpty() && winHost == targetHost) ||
                    (targetHost.isEmpty() && winHost.isEmpty() && resolvedDomain.isBlank() && winDomain.isBlank())
                if (!sameOrigin) continue
                for (f in win.fields) {
                    if (f.role in CARD_ROLE_SET && f.id !in existingIds) {
                        fields.add(f)
                        existingIds.add(f.id)
                    }
                }
            }
        }

        fun pick(vararg roles: AutofillFieldRole): ParsedAutofillField? {
            val matching = fields.filter { it.role in roles }
            return matching.firstOrNull { it.isFocused }
                ?: matching.firstOrNull { it.isVisible && it.hasBounds }
                ?: matching.firstOrNull { it.isVisible }
                ?: matching.firstOrNull()
        }

        val allPwFields = fields.filter { it.role == AutofillFieldRole.PASSWORD || it.role == AutofillFieldRole.NEW_PASSWORD }
        val newPwCandidates = fields.filter { it.role == AutofillFieldRole.NEW_PASSWORD }
        val pickedNewPw = newPwCandidates.firstOrNull { !it.isConfirmPassword && it.textValue.isNotEmpty() }
            ?: newPwCandidates.firstOrNull { !it.isConfirmPassword && it.isVisible && it.hasBounds }
            ?: newPwCandidates.firstOrNull { !it.isConfirmPassword }
            ?: newPwCandidates.firstOrNull { it.isVisible && it.hasBounds }
            ?: newPwCandidates.firstOrNull()

        val kind = AutofillMatcher.detectFormKind(fields.map { it.role }.toSet())
        if (kind == AutofillFormKind.NONE) return null

        val focusedId = targetWin.focusedFieldId
            ?: fields.firstOrNull { it.isFocused }?.id
        val focusedRole = targetWin.focusedFieldRole
            ?: fields.firstOrNull { it.isFocused }?.role

        return ParsedAutofillForm(
            origin = origin,
            kind = kind,
            usernameField = pick(AutofillFieldRole.USERNAME, AutofillFieldRole.EMAIL),
            passwordField = pick(AutofillFieldRole.PASSWORD),
            newPasswordField = pickedNewPw,
            allPasswordFields = allPwFields,
            cardNumberField = pick(AutofillFieldRole.CARD_NUMBER),
            cardHolderField = pick(AutofillFieldRole.CARD_HOLDER),
            cardExpDateField = pick(AutofillFieldRole.CARD_EXP_DATE),
            cardExpMonthField = pick(AutofillFieldRole.CARD_EXP_MONTH),
            cardExpYearField = pick(AutofillFieldRole.CARD_EXP_YEAR),
            cardCvvField = pick(AutofillFieldRole.CARD_CVV),
            focusedFieldId = focusedId,
            focusedFieldRole = focusedRole,
        )
    }

    /**
     * Extracts a save/update candidate across `request.fillContexts` so 2-step login flows
     * (username on screen 1 -> password on screen 2) preserve the username within the same
     * package and verified domain.
     */
    fun extractSaveCandidateFromStructures(structures: List<AssistStructure>): Pair<ParsedAutofillForm, VaultItem>? {
        val forms = structures.mapNotNull { parse(it) }
        if (forms.isEmpty()) return null
        for (idx in forms.indices.reversed()) {
            val form = forms[idx]
            var fallbackUser = ""
            if (form.usernameField?.textValue.isNullOrBlank()) {
                for (prevIdx in (idx - 1) downTo 0) {
                    val prev = forms[prevIdx]
                    if (prev.origin.packageName != form.origin.packageName) continue
                    val prevHost = if (prev.origin.unverifiedWebClaim) "" else prev.origin.normalizedWebHost
                    val curHost = if (form.origin.unverifiedWebClaim) "" else form.origin.normalizedWebHost
                    val compatibleHost = (curHost.isNotEmpty() && prevHost == curHost) ||
                        (curHost.isEmpty() && prevHost.isEmpty())
                    if (!compatibleHost) continue
                    val candUser = prev.usernameField?.textValue.orEmpty().trim()
                    if (candUser.isNotEmpty()) {
                        fallbackUser = candUser
                        break
                    }
                }
            }
            val candidate = extractSaveCandidate(form, fallbackUsername = fallbackUser)
            if (candidate != null) return form to candidate
        }
        return null
    }

    /** Builds a candidate VaultItem from `onSaveRequest` fields, or null if insufficient data. */
    fun extractSaveCandidate(form: ParsedAutofillForm, fallbackUsername: String = ""): VaultItem? {
        val originHost = if (form.origin.unverifiedWebClaim) "" else form.origin.normalizedWebHost
        val label = originHost.ifBlank { form.origin.packageName.substringAfterLast('.') }.take(120)
        val hasCardDigits = CardHelpers.digitsOnly(form.cardNumberField?.textValue.orEmpty()).length >= 12
        val treatAsCard = form.kind == AutofillFormKind.CARD ||
            (form.kind == AutofillFormKind.MIXED && hasCardDigits && (form.isFocusedFieldCard || !form.hasAnyPasswordField))

        if (treatAsCard) {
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

        val pw = selectPasswordForSave(form).take(4_096)
        val user = form.usernameField?.textValue.orEmpty().trim().ifBlank { fallbackUsername.trim() }.take(512)
        if (pw.isEmpty() || (user.isEmpty() && originHost.isEmpty() && form.origin.packageName.isEmpty())) {
            return null
        }
        val url = when {
            originHost.isNotBlank() -> {
                val explicitScheme = form.origin.webScheme.lowercase(Locale.ROOT)
                // Trusted browsers may leave webScheme empty in compatibility mode; default to https://
                // so domain matching & update prompts continue to work (requiresInsecureConfirm guards HTTP).
                if (explicitScheme == "http" || explicitScheme == "https") "$explicitScheme://$originHost"
                else "https://$originHost"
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

    private fun selectPasswordForSave(form: ParsedAutofillForm): String {
        val newPw = form.newPasswordField?.textValue.orEmpty()
        if (newPw.isNotEmpty()) return newPw

        val nonEmptyVisible = form.allPasswordFields.filter { it.isVisible && it.textValue.isNotEmpty() }
        if (nonEmptyVisible.size >= 2) {
            // Change-password forms without explicit `new-password` autocomplete place old first, new last.
            return nonEmptyVisible.last().textValue
        }
        val single = form.passwordField?.textValue.orEmpty()
        if (single.isNotEmpty()) return single
        return form.allPasswordFields.lastOrNull { it.textValue.isNotEmpty() }?.textValue.orEmpty()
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
        val targetPasswordField = form.passwordField ?: form.newPasswordField
        targetPasswordField?.let { field ->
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
    ): Dataset? = buildCardDatasetDetailed(context, form, item, includeCvv).dataset

    fun buildCardDatasetDetailed(
        context: Context,
        form: ParsedAutofillForm,
        item: VaultItem,
        includeCvv: Boolean,
    ): CardFillResult {
        val last4 = item.last4.ifBlank { CardHelpers.digitsOnly(item.number).takeLast(4) }
        val presentation = buildUnlockPresentation(
            context,
            item.nickname.ifBlank { "${item.network} card".trim() },
            if (last4.isNotBlank()) "•••• $last4" else "Fill card",
        )
        val builder = createDatasetBuilder(presentation)
        val filledIds = LinkedHashSet<AutofillId>()

        val digits = CardHelpers.digitsOnly(item.number)
        val missingCardNumber = digits.isEmpty() && form.cardNumberField != null
        form.cardNumberField?.let { field ->
            if (digits.isNotEmpty() && field.autofillType == View.AUTOFILL_TYPE_TEXT) {
                putValue(builder, field.id, AutofillValue.forText(digits), presentation)
                filledIds.add(field.id)
            }
        }
        form.cardHolderField?.let { field ->
            if (item.name.isNotBlank() && field.autofillType == View.AUTOFILL_TYPE_TEXT) {
                putValue(builder, field.id, AutofillValue.forText(item.name), presentation)
                filledIds.add(field.id)
            }
        }
        form.cardExpDateField?.let { field ->
            val txt = AutofillMatcher.formatCardExpiryText(item.expiry, AutofillFieldRole.CARD_EXP_DATE, field.hintText, field.maxLength)
            if (!txt.isNullOrEmpty() && field.autofillType == View.AUTOFILL_TYPE_TEXT) {
                putValue(builder, field.id, AutofillValue.forText(txt), presentation)
                filledIds.add(field.id)
            }
        }
        form.cardExpMonthField?.let { field ->
            if (field.autofillType == View.AUTOFILL_TYPE_LIST) {
                val idx = AutofillMatcher.findExpiryListIndex(item.expiry, AutofillFieldRole.CARD_EXP_MONTH, field.options)
                if (idx != null) {
                    putValue(builder, field.id, AutofillValue.forList(idx), presentation)
                    filledIds.add(field.id)
                }
            } else {
                val txt = AutofillMatcher.formatCardExpiryText(item.expiry, AutofillFieldRole.CARD_EXP_MONTH, field.hintText, field.maxLength)
                if (!txt.isNullOrEmpty()) {
                    putValue(builder, field.id, AutofillValue.forText(txt), presentation)
                    filledIds.add(field.id)
                }
            }
        }
        form.cardExpYearField?.let { field ->
            if (field.autofillType == View.AUTOFILL_TYPE_LIST) {
                val idx = AutofillMatcher.findExpiryListIndex(item.expiry, AutofillFieldRole.CARD_EXP_YEAR, field.options)
                if (idx != null) {
                    putValue(builder, field.id, AutofillValue.forList(idx), presentation)
                    filledIds.add(field.id)
                }
            } else {
                val txt = AutofillMatcher.formatCardExpiryText(item.expiry, AutofillFieldRole.CARD_EXP_YEAR, field.hintText, field.maxLength)
                if (!txt.isNullOrEmpty()) {
                    putValue(builder, field.id, AutofillValue.forText(txt), presentation)
                    filledIds.add(field.id)
                }
            }
        }
        if (includeCvv) {
            form.cardCvvField?.let { field ->
                if (item.cvv.isNotBlank() && field.autofillType == View.AUTOFILL_TYPE_TEXT) {
                    putValue(builder, field.id, AutofillValue.forText(item.cvv), presentation)
                    filledIds.add(field.id)
                }
            }
        }
        val skippedFocusedCvv = !includeCvv &&
            form.focusedFieldId != null &&
            form.focusedFieldId == form.cardCvvField?.id
        return CardFillResult(
            dataset = if (filledIds.isNotEmpty()) builder.build() else null,
            filledIds = filledIds,
            skippedFocusedCvv = skippedFocusedCvv,
            missingCardNumber = missingCardNumber,
        )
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
