package dev.localvault.secure.autofill

import dev.localvault.secure.model.CardHelpers
import dev.localvault.secure.model.ItemType
import dev.localvault.secure.model.VaultItem
import java.net.IDN
import java.net.URI
import java.util.Locale

enum class AutofillFieldRole {
    USERNAME,
    EMAIL,
    PASSWORD,
    CARD_NUMBER,
    CARD_HOLDER,
    CARD_EXP_DATE,
    CARD_EXP_MONTH,
    CARD_EXP_YEAR,
    CARD_CVV,
}

enum class AutofillFormKind { LOGIN, CARD, MIXED, NONE }

data class AutofillOrigin(
    val packageName: String = "",
    val webDomain: String = "",
    val webScheme: String = "",
    val unverifiedWebClaim: Boolean = false,
) {
    val normalizedWebHost: String get() = AutofillMatcher.normalizeHost(webDomain)
    val isSchemeUnknown: Boolean
        get() = webDomain.isNotBlank() &&
            !webScheme.equals("http", ignoreCase = true) &&
            !webScheme.equals("https", ignoreCase = true)
    val isPunycode: Boolean
        get() = AutofillMatcher.isPunycode(webDomain)
    val isHttpInsecure: Boolean
        get() = webDomain.isNotBlank() &&
            webScheme.equals("http", ignoreCase = true) &&
            normalizedWebHost !in setOf("localhost", "127.0.0.1", "[::1]", "::1")
    val displayLabel: String
        get() = when {
            unverifiedWebClaim && packageName.isNotBlank() ->
                "$packageName (claimed ${normalizedWebHost.ifBlank { webDomain.take(64) }})"
            normalizedWebHost.isNotEmpty() -> normalizedWebHost
            packageName.isNotBlank() -> packageName
            else -> "Unknown app"
        }
}

data class AutofillMatchResult(
    val item: VaultItem,
    val score: Int,
    val reason: String,
    val isVerifiedMatch: Boolean = true,
)

/**
 * Pure Kotlin domain matching, field classification, and card expiry formatting for
 * Vellum's offline Android AutofillService.
 */
object AutofillMatcher {
    private val MULTI_PART_PUBLIC_SUFFIXES = setOf(
        // India
        "co.in", "net.in", "org.in", "gov.in", "ac.in", "edu.in", "res.in", "gen.in", "firm.in", "ind.in", "bank.in", "fin.in",
        // Global common second-level public suffixes
        "co.uk", "org.uk", "gov.uk", "ac.uk", "net.uk",
        "com.au", "net.au", "org.au", "edu.au", "gov.au",
        "co.jp", "ne.jp", "or.jp", "ac.jp", "go.jp",
        "co.nz", "org.nz", "com.br", "net.br", "co.za",
        "com.sg", "com.hk", "com.mx", "com.my", "co.kr",
        "com.cn", "co.id", "com.tw", "com.tr", "com.ar", "co.il",
        // Shared multi-tenant hosting suffixes
        "github.io", "gitlab.io", "bitbucket.io", "vercel.app", "netlify.app",
        "pages.dev", "workers.dev", "r2.dev", "firebaseapp.com", "web.app",
        "herokuapp.com", "onrender.com", "railway.app", "fly.dev",
        "blogspot.com", "wordpress.com", "appspot.com", "amazonaws.com",
        "cloudfront.net", "azurewebsites.net", "myshopify.com", "wixsite.com",
        "weebly.com", "tumblr.com",
    )

    private val GENERIC_PACKAGE_TOKENS = setOf(
        "com", "org", "net", "edu", "gov", "app", "apps", "android", "mobile", "client",
        "lite", "pro", "beta", "dev", "prod", "main", "home", "core", "ui", "web",
        "wallet", "bank", "pay", "official", "india", "global", "in", "co", "uk", "us",
    )

    private val IPV4_REGEX = Regex("""^\d{1,3}(\.\d{1,3}){3}$""")
    private val PORT_DIGITS_REGEX = Regex("""^\d{1,5}$""")
    private val DANGEROUS_CHARS_REGEX = Regex("""[\u0000-\u0020\u007F\\\u200B-\u200F\u202A-\u202E\u2060-\u206F\uFEFF]""")

    private val MONTH_ABBR = listOf(
        "jan", "feb", "mar", "apr", "may", "jun",
        "jul", "aug", "sep", "oct", "nov", "dec",
    )

    private val MONTH_FULL = listOf(
        "january", "february", "march", "april", "may", "june",
        "july", "august", "september", "october", "november", "december",
    )

    private val NON_ALNUM_REGEX = Regex("""[^a-z0-9]+""")

    fun normalizeHost(raw: String): String {
        val trimmed = raw.trim().take(512)
        if (trimmed.isEmpty() || DANGEROUS_CHARS_REGEX.containsMatchIn(trimmed)) return ""
        val hostCandidate = if (trimmed.contains("://")) {
            val uri = runCatching { URI(trimmed) }.getOrNull() ?: return ""
            val scheme = uri.scheme?.lowercase(Locale.ROOT) ?: return ""
            if (scheme != "http" && scheme != "https") return ""
            uri.host ?: return ""
        } else {
            val lower = trimmed.lowercase(Locale.ROOT)
            if (lower.startsWith("android:") || lower.startsWith("androidapp:") ||
                lower.startsWith("javascript:") || lower.startsWith("data:") ||
                lower.startsWith("file:") || lower.startsWith("content:") ||
                lower.startsWith("intent:") || lower.startsWith("mailto:")
            ) {
                return ""
            }
            val noPath = trimmed.substringBefore('/').substringBefore('?').substringBefore('#')
            val noUserInfo = noPath.substringAfterLast('@')
            if (noUserInfo.startsWith("[")) {
                val close = noUserInfo.indexOf(']')
                if (close <= 1) return ""
                val rest = noUserInfo.substring(close + 1)
                if (rest.isNotEmpty() && !(rest.startsWith(':') && PORT_DIGITS_REGEX.matches(rest.substring(1)))) {
                    return ""
                }
                noUserInfo.substring(0, close + 1)
            } else {
                val colonIdx = noUserInfo.indexOf(':')
                if (colonIdx >= 0) {
                    val portPart = noUserInfo.substring(colonIdx + 1)
                    if (!PORT_DIGITS_REGEX.matches(portPart)) return ""
                    noUserInfo.substring(0, colonIdx)
                } else {
                    noUserInfo
                }
            }
        }
        val stripped = hostCandidate.trim().lowercase(Locale.ROOT)
        if (stripped.isEmpty() || stripped.startsWith('.') || stripped.contains("..")) return ""
        val clean = stripped.trimEnd('.')
        if (clean.isEmpty()) return ""
        val canonical = if (clean.startsWith("[") && clean.endsWith("]")) {
            clean
        } else {
            val ascii = runCatching { IDN.toASCII(clean, IDN.USE_STD3_ASCII_RULES) }.getOrNull() ?: return ""
            ascii.lowercase(Locale.ROOT)
        }
        if (canonical.isEmpty() || canonical.startsWith('.') || canonical.contains("..")) return ""
        return canonical.removePrefix("www.")
    }

    fun isPunycode(hostRaw: String): Boolean {
        val norm = normalizeHost(hostRaw)
        return norm.split('.').any { it.startsWith("xn--") }
    }

    fun extractAndroidAppPackage(rawUrl: String): String {
        val trimmed = rawUrl.trim()
        return when {
            trimmed.startsWith("androidapp://", ignoreCase = true) ->
                trimmed.substring("androidapp://".length)
                    .substringBefore('/')
                    .substringBefore('?')
                    .trim()
                    .lowercase(Locale.ROOT)
            trimmed.startsWith("android://", ignoreCase = true) && trimmed.contains('@') ->
                trimmed.substringAfter('@')
                    .substringBefore('/')
                    .substringBefore('?')
                    .trim()
                    .lowercase(Locale.ROOT)
            else -> ""
        }
    }

    fun registrableDomain(hostRaw: String): String {
        val host = normalizeHost(hostRaw)
        if (host.isEmpty()) return ""
        if (IPV4_REGEX.matches(host) || host.startsWith("[") || host.contains(":")) return host
        val labels = host.split('.').filter { it.isNotEmpty() }
        if (labels.size <= 2) return host
        val lastTwo = "${labels[labels.lastIndex - 1]}.${labels.last()}"
        return if (lastTwo in MULTI_PART_PUBLIC_SUFFIXES && labels.size >= 3) {
            "${labels[labels.lastIndex - 2]}.$lastTwo"
        } else {
            lastTwo
        }
    }

    fun requiresInsecureConfirm(item: VaultItem, origin: AutofillOrigin): Boolean {
        if (item.type != ItemType.LOGIN) return false
        val itemIsHttps = item.url.trim().startsWith("https://", ignoreCase = true)
        return itemIsHttps && (origin.isHttpInsecure || origin.isSchemeUnknown || origin.unverifiedWebClaim)
    }

    fun scoreLoginMatch(item: VaultItem, origin: AutofillOrigin): Pair<Int, String> {
        val detail = scoreLoginMatchDetail(item, origin)
        return detail.first to detail.second
    }

    private fun scoreLoginMatchDetail(item: VaultItem, origin: AutofillOrigin): Triple<Int, String, Boolean> {
        if (item.type != ItemType.LOGIN) return Triple(0, "", false)
        val pkg = origin.packageName.trim().lowercase(Locale.ROOT)
        val originHost = if (origin.unverifiedWebClaim) "" else origin.normalizedWebHost
        val originReg = registrableDomain(originHost)

        val itemPkg = extractAndroidAppPackage(item.url)
        if (pkg.isNotEmpty() && itemPkg.isNotEmpty() && pkg == itemPkg) {
            return Triple(100, "App match", true)
        }

        val itemHost = normalizeHost(item.url)
        val itemReg = registrableDomain(itemHost)

        if (originHost.isNotEmpty() && itemHost.isNotEmpty()) {
            val isBarePublicSuffix = originReg in MULTI_PART_PUBLIC_SUFFIXES
            if (originHost == itemHost) return Triple(100, "Exact domain", true)
            if (originReg.isNotEmpty() && !isBarePublicSuffix && originReg == itemReg) {
                return Triple(80, "Same domain", true)
            }
        }

        // Unverified package-token fallback for native Android apps (e.g. com.github.android -> github.com)
        if (originHost.isEmpty() && !origin.unverifiedWebClaim && pkg.isNotEmpty()) {
            val pkgTokens = pkg.split('.')
                .map { it.trim() }
                .filter { it.length >= 4 && it !in GENERIC_PACKAGE_TOKENS }
            val itemRegLabel = itemReg.substringBefore('.')
            if (itemRegLabel.length >= 4 && pkgTokens.any { it == itemRegLabel }) {
                return Triple(60, "App name (unverified)", false)
            }
            val siteNorm = item.site.trim().lowercase(Locale.ROOT).replace(NON_ALNUM_REGEX, "")
            if (siteNorm.length >= 4 && pkgTokens.any { it == siteNorm }) {
                return Triple(50, "Site name (unverified)", false)
            }
        }

        // Unverified fallback when item has no URL saved yet (never treated as verified domain match)
        if (itemHost.isEmpty() && itemPkg.isEmpty() && originReg.isNotEmpty()) {
            val siteNorm = item.site.trim().lowercase(Locale.ROOT).replace(NON_ALNUM_REGEX, "")
            val originLabel = originReg.substringBefore('.')
            if (siteNorm.length >= 4 && siteNorm == originLabel) {
                return Triple(45, "Site name (unverified)", false)
            }
        }

        return Triple(0, "", false)
    }

    fun matchLogins(items: List<VaultItem>, origin: AutofillOrigin): List<AutofillMatchResult> =
        items.asSequence()
            .filter { it.type == ItemType.LOGIN }
            .mapNotNull { item ->
                val (score, reason, verified) = scoreLoginMatchDetail(item, origin)
                if (score > 0) AutofillMatchResult(item, score, reason, verified) else null
            }
            .sortedWith(
                compareByDescending<AutofillMatchResult> { it.isVerifiedMatch }
                    .thenByDescending { it.score }
                    .thenByDescending { it.item.isFavorite }
                    .thenBy { it.item.site.lowercase(Locale.ROOT) },
            )
            .toList()

    fun orderedCards(items: List<VaultItem>): List<VaultItem> =
        items.filter { it.type == ItemType.CARD }
            .sortedWith(
                compareByDescending<VaultItem> { it.isFavorite }
                    .thenBy { it.nickname.lowercase(Locale.ROOT) },
            )

    fun detectFormKind(roles: Set<AutofillFieldRole>): AutofillFormKind {
        val hasLogin = AutofillFieldRole.PASSWORD in roles ||
            AutofillFieldRole.USERNAME in roles ||
            AutofillFieldRole.EMAIL in roles
        val hasCard = AutofillFieldRole.CARD_NUMBER in roles ||
            AutofillFieldRole.CARD_CVV in roles ||
            AutofillFieldRole.CARD_EXP_DATE in roles ||
            AutofillFieldRole.CARD_EXP_MONTH in roles ||
            AutofillFieldRole.CARD_EXP_YEAR in roles ||
            AutofillFieldRole.CARD_HOLDER in roles
        return when {
            hasLogin && hasCard -> AutofillFormKind.MIXED
            hasCard -> AutofillFormKind.CARD
            hasLogin -> AutofillFormKind.LOGIN
            else -> AutofillFormKind.NONE
        }
    }

    fun classifyField(
        autofillHints: List<String>,
        idEntry: String,
        htmlName: String,
        htmlId: String,
        hintText: String,
        isPasswordInputType: Boolean,
        isEmailInputType: Boolean,
        isNumberInputType: Boolean,
        maxLength: Int = 0,
    ): AutofillFieldRole? {
        val hints = autofillHints.map { it.trim().lowercase(Locale.ROOT) }.filter { it.isNotEmpty() }
        // 1. Trust explicit Android / W3C autocomplete hints first
        for (h in hints) {
            when (h) {
                "creditcardnumber", "cc-number" -> return AutofillFieldRole.CARD_NUMBER
                "creditcardsecuritycode", "cc-csc" -> return AutofillFieldRole.CARD_CVV
                "creditcardexpirationdate", "cc-exp" -> return AutofillFieldRole.CARD_EXP_DATE
                "creditcardexpirationmonth", "cc-exp-month" -> return AutofillFieldRole.CARD_EXP_MONTH
                "creditcardexpirationyear", "cc-exp-year" -> return AutofillFieldRole.CARD_EXP_YEAR
                "cc-name", "cardholder", "cardholdername" -> return AutofillFieldRole.CARD_HOLDER
                "password", "newpassword", "current-password", "new-password" -> return AutofillFieldRole.PASSWORD
                "emailaddress", "email" -> return AutofillFieldRole.EMAIL
                "username", "userid" -> return AutofillFieldRole.USERNAME
            }
        }

        // 2. Heuristic match on resource id / HTML attributes / visible hint
        val combined = listOf(idEntry, htmlName, htmlId, hintText)
            .joinToString(" ") { it.trim().lowercase(Locale.ROOT) }
            .take(512)

        if (isCardCvvSignal(combined)) return AutofillFieldRole.CARD_CVV
        if (isCardNumberSignal(combined)) return AutofillFieldRole.CARD_NUMBER
        if (isCardHolderSignal(combined)) return AutofillFieldRole.CARD_HOLDER
        if (isCardExpMonthSignal(combined)) return AutofillFieldRole.CARD_EXP_MONTH
        if (isCardExpYearSignal(combined)) return AutofillFieldRole.CARD_EXP_YEAR
        if (isCardExpDateSignal(combined)) return AutofillFieldRole.CARD_EXP_DATE

        // Avoid tagging 3-4 digit numeric OTP/CVV boxes as login password
        if (isPasswordInputType && !(isNumberInputType && maxLength in 3..4)) {
            if (combined.contains("cvv") || combined.contains("cvc") || combined.contains("csc")) {
                return AutofillFieldRole.CARD_CVV
            }
            if (combined.contains("otp") || combined.contains("one-time") || combined.contains("verification")) {
                return null
            }
            return AutofillFieldRole.PASSWORD
        }
        if (isEmailInputType || combined.contains("e-mail") || combined.contains("email")) {
            return AutofillFieldRole.EMAIL
        }
        if (combined.contains("username") || combined.contains("user_name") || combined.contains("user id") ||
            combined.contains("login_id") || combined.contains("signin") || combined.contains("account")
        ) {
            return AutofillFieldRole.USERNAME
        }
        return null
    }

    private fun isCardCvvSignal(s: String): Boolean =
        s.contains("cvv") || s.contains("cvc") || s.contains("csc") ||
            s.contains("security code") || s.contains("security_code") || s.contains("securitycode") ||
            s.contains("cc-csc") || s.contains("card code") || s.contains("card_code")

    private fun isCardNumberSignal(s: String): Boolean =
        s.contains("cardnumber") || s.contains("card_number") || s.contains("card number") ||
            s.contains("card-number") || s.contains("ccnumber") || s.contains("cc_number") ||
            s.contains("cc-number") || s.contains("cc_num") || s.contains("pan_number")

    private fun isCardHolderSignal(s: String): Boolean =
        s.contains("cardholder") || s.contains("card_holder") || s.contains("card holder") ||
            s.contains("name on card") || s.contains("name_on_card") || s.contains("cc-name") ||
            s.contains("card_name") || s.contains("holdername")

    private fun isCardExpMonthSignal(s: String): Boolean =
        s.contains("expmonth") || s.contains("exp_month") || s.contains("exp-month") ||
            s.contains("expiration month") || s.contains("expiry month") || s.contains("cc-exp-month") ||
            s.contains("cardmonth") || s.contains("card_month")

    private fun isCardExpYearSignal(s: String): Boolean =
        s.contains("expyear") || s.contains("exp_year") || s.contains("exp-year") ||
            s.contains("expiration year") || s.contains("expiry year") || s.contains("cc-exp-year") ||
            s.contains("cardyear") || s.contains("card_year")

    private fun isCardExpDateSignal(s: String): Boolean =
        s.contains("cc-exp") || s.contains("mm/yy") || s.contains("mm / yy") || s.contains("mm/yyyy") ||
            s.contains("expiry") || s.contains("expiration") || s.contains("exp_date") ||
            s.contains("expdate") || s.contains("exp-date") || s.contains("valid thru") ||
            s.contains("valid_thru") || s.contains("valid till")

    /** Returns formatted expiry text for text inputs, or null if expiry is missing/invalid. */
    fun formatCardExpiryText(
        rawExpiry: String,
        role: AutofillFieldRole,
        hintText: String = "",
        maxLength: Int = 0,
    ): String? {
        val norm = CardHelpers.normalizeExpiry(rawExpiry)
        if (norm.length != 5) return null
        val mm = norm.substring(0, 2)
        val yy = norm.substring(3, 5)
        val yyyy = "20$yy"
        val hintLower = hintText.lowercase(Locale.ROOT)
        return when (role) {
            AutofillFieldRole.CARD_EXP_MONTH -> if (maxLength == 1) mm.trimStart('0').ifEmpty { "0" } else mm
            AutofillFieldRole.CARD_EXP_YEAR -> {
                val wants4 = hintLower.contains("yyyy") || maxLength == 4
                val wants2 = (hintLower.contains("yy") && !hintLower.contains("yyyy")) || maxLength == 2
                when {
                    wants4 -> yyyy
                    wants2 -> yy
                    else -> yyyy
                }
            }
            AutofillFieldRole.CARD_EXP_DATE -> {
                val wants4 = hintLower.contains("yyyy") || maxLength == 7
                if (wants4) "$mm/$yyyy" else "$mm/$yy"
            }
            else -> null
        }
    }

    /** Matches an expiry month or year against Android spinner/list `autofillOptions`. */
    fun findExpiryListIndex(
        rawExpiry: String,
        role: AutofillFieldRole,
        options: List<String>,
    ): Int? {
        if (options.isEmpty()) return null
        val norm = CardHelpers.normalizeExpiry(rawExpiry)
        if (norm.length != 5) return null
        val mm = norm.substring(0, 2)
        val monthInt = mm.toIntOrNull()?.takeIf { it in 1..12 } ?: return null
        val yy = norm.substring(3, 5)
        val yyyy = "20$yy"

        return when (role) {
            AutofillFieldRole.CARD_EXP_MONTH -> {
                val abbr = MONTH_ABBR[monthInt - 1]
                val full = MONTH_FULL[monthInt - 1]
                val mStr = monthInt.toString()
                options.indexOfFirst { optRaw ->
                    val o = optRaw.trim().lowercase(Locale.ROOT)
                    o == mm || o == mStr || o == abbr || o == full ||
                        o.startsWith("$mm ") || o.startsWith("$mm-") || o.startsWith("$mm/") ||
                        o.startsWith("$abbr ") || o.startsWith("$full ")
                }.takeIf { it >= 0 }
            }
            AutofillFieldRole.CARD_EXP_YEAR -> {
                options.indexOfFirst { optRaw ->
                    val o = optRaw.trim()
                    o == yyyy || o == yy || o.endsWith(yyyy)
                }.takeIf { it >= 0 }
            }
            else -> null
        }
    }
}
