package dev.localvault.secure.model

import java.net.URI
import java.time.Instant
import java.util.UUID

enum class ItemType(val key: String, val plural: String, val singular: String) {
    CARD("card", "Cards", "Card"),
    LOGIN("login", "Logins", "Login"),
    PIN("pin", "PINs", "PIN"),
    KEY("key", "Keys", "Key"),
    NOTE("note", "Notes", "Note");

    companion object {
        fun fromKey(raw: String?): ItemType? = entries.firstOrNull { it.key.equals(raw, ignoreCase = true) }
    }
}

enum class VaultSection(val key: String, val label: String) {
    CARDS("cards", "Cards"),
    PINS("pins", "PINs"),
    LOGINS("logins", "Logins"),
    KEYS("keys", "Keys"),
    NOTES("notes", "Notes"),
    PINNED("pinned", "Pinned"),
}

enum class ThemeMode(val key: String, val label: String) {
    SYSTEM("system", "System"),
    LIGHT("light", "Light"),
    DARK("dark", "Dark");

    companion object {
        fun fromKey(raw: String?): ThemeMode = entries.firstOrNull { it.key.equals(raw, ignoreCase = true) } ?: SYSTEM
    }
}

enum class SeedPalette(val key: String, val label: String, val lightHex: Long, val darkHex: Long) {
    OCEAN("ocean", "Ocean", 0xFF00637A, 0xFF7CD4EC),
    COBALT("cobalt", "Cobalt", 0xFF1B56B3, 0xFFADC6FF),
    TERRACOTTA("terracotta", "Terracotta", 0xFF9C4223, 0xFFFFB59B),
    SAGE("sage", "Sage", 0xFF2E6A44, 0xFF96D5A9),
    CYBERPUNK("cyberpunk", "Cyberpunk", 0xFFC2005D, 0xFFFF3E9D),
    MATRIX("matrix", "Matrix CRT", 0xFF006E2E, 0xFF39FF6A),
    AMBER_CRT("amber_crt", "Amber CRT", 0xFF9A5200, 0xFFFFB000),
    HUD_CYAN("hud_cyan", "HUD Cyan", 0xFF00687A, 0xFF00E5FF),
    SYNTHWAVE("synthwave", "Synthwave", 0xFF7B1FA2, 0xFFFF59B4);

    companion object {
        fun fromKey(raw: String?): SeedPalette = entries.firstOrNull { it.key.equals(raw, ignoreCase = true) } ?: OCEAN
    }
}

enum class UiStyle(val key: String, val label: String, val subtitle: String) {
    EXPRESSIVE("expressive", "Expressive", "Smooth M3 pills & soft aurora"),
    CYBER("cyber", "Cyber", "Chamfered neon panels & grid"),
    HUD("hud", "HUD", "Reticle corners & tactical radar"),
    CONSOLE("console", "Console", "Sharp monospace terminal frame");

    companion object {
        fun fromKey(raw: String?): UiStyle = entries.firstOrNull { it.key.equals(raw, ignoreCase = true) } ?: EXPRESSIVE
    }
}

enum class UiDensity(val key: String, val label: String) {
    COMFORTABLE("comfortable", "Roomy"),
    COMPACT("compact", "Compact");

    companion object {
        fun fromKey(raw: String?): UiDensity = entries.firstOrNull { it.key.equals(raw, ignoreCase = true) } ?: COMFORTABLE
    }
}

enum class ShapePreset(val key: String, val label: String, val subtitle: String) {
    AUTO("auto", "Auto", "Match style"),
    PILL("pill", "M3 Pill", "Circular pills"),
    CHAMFER("chamfer", "Chamfer", "Angled cyber cuts"),
    TACTICAL("tactical", "Tactical", "Micro-cut squares"),
    SQUARE("square", "Square", "Razor 0dp corners");

    companion object {
        fun fromKey(raw: String?): ShapePreset = entries.firstOrNull { it.key.equals(raw, ignoreCase = true) } ?: AUTO
    }
}

enum class FontPreset(val key: String, val label: String, val subtitle: String) {
    AUTO("auto", "Auto", "Match style"),
    SANS("sans", "Sans", "Clean M3"),
    CONDENSED("condensed", "Condensed", "Cyber angular"),
    TECH_MONO("tech_mono", "Tech HUD", "Condensed + Mono"),
    MONO("mono", "Mono", "CRT terminal"),
    SERIF("serif", "Serif", "Editorial"),
    LIGHT("light", "Light", "Airy sci-fi");

    companion object {
        fun fromKey(raw: String?): FontPreset = entries.firstOrNull { it.key.equals(raw, ignoreCase = true) } ?: AUTO
    }
}

enum class BorderPreset(val key: String, val label: String) {
    AUTO("auto", "Auto"),
    SPECULAR("specular", "Glass"),
    NEON("neon", "Neon"),
    RETICLE("reticle", "Reticle"),
    TERMINAL("terminal", "Terminal"),
    NONE("none", "Flat");

    companion object {
        fun fromKey(raw: String?): BorderPreset = entries.firstOrNull { it.key.equals(raw, ignoreCase = true) } ?: AUTO
    }
}

enum class BackdropPreset(val key: String, val label: String) {
    AUTO("auto", "Auto"),
    AURORA("aurora", "Aurora"),
    CYBER_GRID("cyber_grid", "Grid"),
    RADAR("radar", "Radar"),
    DOT_MATRIX("dot_matrix", "Matrix"),
    MINIMAL("minimal", "Calm");

    companion object {
        fun fromKey(raw: String?): BackdropPreset = entries.firstOrNull { it.key.equals(raw, ignoreCase = true) } ?: AUTO
    }
}

enum class CardColorMode(val key: String, val label: String) {
    AUTO("auto", "Auto"),
    VIBRANT("vibrant", "Vibrant"),
    THEME_SYNC("theme_sync", "Match theme");

    companion object {
        fun fromKey(raw: String?): CardColorMode = entries.firstOrNull { it.key.equals(raw, ignoreCase = true) } ?: AUTO
    }
}

enum class GlowIntensity(val key: String, val label: String, val factor: Float) {
    SUBTLE("subtle", "Subtle", 0.65f),
    BALANCED("balanced", "Balanced", 1.0f),
    BOLD("bold", "Bold", 1.42f);

    companion object {
        fun fromKey(raw: String?): GlowIntensity = entries.firstOrNull { it.key.equals(raw, ignoreCase = true) } ?: BALANCED
    }
}

enum class AutoLockOption(val key: String, val label: String, val timeoutMs: Long) {
    IMMEDIATE("immediate", "Immediate", 0L),
    SEC_30("30s", "30s", 30_000L),
    MIN_1("1m", "1 min", 60_000L),
    MIN_5("5m", "5 min", 300_000L),
    MIN_15("15m", "15 min", 900_000L);

    companion object {
        fun fromKey(raw: String?): AutoLockOption = entries.firstOrNull { it.key == raw } ?: MIN_1
    }
}

enum class ClipboardTimeoutOption(val seconds: Int, val label: String) {
    SEC_30(30, "30s"),
    SEC_45(45, "45s"),
    SEC_60(60, "60s");
}

enum class ConflictMode(val label: String) {
    KEEP_NEWER("Keep newer"),
    OVERWRITE("Overwrite existing"),
}

enum class ExportFormat(val label: String, val extension: String, val mimeType: String, val encrypted: Boolean) {
    SECURE_VAULT_ENC("Encrypted backup", "vault.json", "application/json", true),
    BITWARDEN_JSON("Bitwarden-compatible JSON", "vault-interop.json", "application/json", false),
    GENERIC_LOGIN_CSV("Logins CSV (browser-compatible)", "logins.csv", "text/csv", false),
    PLAIN_JSON("Plaintext JSON", "json", "application/json", false),
}

enum class VaultSortOrder(val label: String) {
    FAVORITES_FIRST("Pinned first"),
    NAME_ASC("Name A–Z"),
    RECENT("Recently updated"),
}

/**
 * Curated joyful gradient presets stored inside the encrypted VaultItem payload.
 * Empty colorKey resolves automatically to a distinct deterministic preset per item.
 */
enum class ItemGradient(val key: String, val label: String) {
    LAGOON("lagoon", "Lagoon"),
    CORAL("coral", "Coral"),
    MANGO("mango", "Mango"),
    BERRY("berry", "Berry"),
    IRIS("iris", "Iris"),
    MINT("mint", "Mint"),
    COBALT("cobalt", "Cobalt"),
    PLUM("plum", "Plum"),
    SUNSET("sunset", "Sunset"),
    MEADOW("meadow", "Meadow"),
    INDIGO("indigo", "Indigo"),
    HARBOR("harbor", "Harbor");

    companion object {
        fun fromKey(raw: String?): ItemGradient? =
            raw?.takeIf { it.isNotBlank() }?.let { k -> entries.firstOrNull { it.key.equals(k, ignoreCase = true) } }

        fun pickForItem(colorKey: String, id: String, assignedIndex: Int = -1): ItemGradient {
            fromKey(colorKey)?.let { return it }
            if (assignedIndex >= 0) {
                return entries[assignedIndex % entries.size]
            }
            val hash = (id.hashCode() and 0x7FFFFFFF)
            return entries[hash % entries.size]
        }

        /** Assigns distinct gradients across auto-colored items within a section before wrapping. */
        fun assignDistinctMap(items: List<VaultItem>): Map<String, ItemGradient> {
            val result = HashMap<String, ItemGradient>(items.size)
            val used = mutableSetOf<ItemGradient>()
            // Reserve user-picked colors first
            for (item in items) {
                val explicit = fromKey(item.colorKey)
                if (explicit != null) {
                    result[item.id] = explicit
                    used.add(explicit)
                }
            }
            // Pick unique presets deterministically for auto-colored items
            for (item in items) {
                if (item.id in result) continue
                val startIdx = (item.id.hashCode() and 0x7FFFFFFF) % entries.size
                var chosen = entries[startIdx]
                if (used.size < entries.size) {
                    for (offset in entries.indices) {
                        val cand = entries[(startIdx + offset) % entries.size]
                        if (cand !in used) {
                            chosen = cand
                            break
                        }
                    }
                }
                result[item.id] = chosen
                used.add(chosen)
            }
            return result
        }
    }
}

/**
 * Non-secret UI & lockout preferences stored separately so the lock screen
 * can render the user's theme and enforce FLAG_SECURE + lockout before decrypting.
 */
data class AppPrefs(
    val theme: ThemeMode = ThemeMode.SYSTEM,
    val palette: SeedPalette = SeedPalette.OCEAN,
    val dynamicColor: Boolean = false,
    val blockScreenshots: Boolean = true,
    val clipboardClear: Boolean = true,
    val clipboardTimeoutSec: Int = 45,
    val autoLock: AutoLockOption = AutoLockOption.MIN_1,
    val wipeOnMaxFailures: Boolean = false,
    val failedAttempts: Int = 0,
    val lockoutUntilEpochMs: Long = 0L,
    val lockoutUntilElapsedMs: Long = 0L,
    val lockoutBootCount: Int = -1,
    val stepUpFailedAttempts: Int = 0,
    val stepUpLockoutUntilEpochMs: Long = 0L,
    val stepUpLockoutUntilElapsedMs: Long = 0L,
    val stepUpLockoutBootCount: Int = -1,
    val lastBackupEpochMs: Long = 0L,
    val sortOrder: VaultSortOrder = VaultSortOrder.FAVORITES_FIRST,
    val autofillSavePrompt: Boolean = true,
    val autofillRequireStepUpForCvv: Boolean = true,
    val autofillCopyTotp: Boolean = true,
    val uiStyle: UiStyle = UiStyle.EXPRESSIVE,
    val uiDensity: UiDensity = UiDensity.COMFORTABLE,
    val crtMode: Boolean = false,
    val crtBootAnim: Boolean = false,
    val showTelemetryStrip: Boolean = false,
    val shapePreset: ShapePreset = ShapePreset.AUTO,
    val fontPreset: FontPreset = FontPreset.AUTO,
    val borderPreset: BorderPreset = BorderPreset.AUTO,
    val backdropPreset: BackdropPreset = BackdropPreset.AUTO,
    val cardColorMode: CardColorMode = CardColorMode.AUTO,
    val glowIntensity: GlowIntensity = GlowIntensity.BALANCED,
)

data class VaultItem(
    val id: String = UUID.randomUUID().toString(),
    val type: ItemType,
    val createdAt: String = Instant.now().toString(),
    val updatedAt: String = Instant.now().toString(),
    val isFavorite: Boolean = false,
    val colorKey: String = "", // Encrypted optional ItemGradient key; "" = Auto distinct gradient
    // Card fields
    val nickname: String = "",
    val network: String = "",
    val last4: String = "",
    val number: String = "",
    val expiry: String = "",
    val cvv: String = "",
    val pin: String = "", // Optional 4–6 digit card PIN or 4–12 digit standalone PIN
    val name: String = "",
    val billDate: String = "",
    val dueDate: String = "",
    // Login fields
    val site: String = "",
    val url: String = "",
    val username: String = "",
    val password: String = "",
    val totpSecret: String = "", // Base32 secret or otpauth:// URI
    val passwordHistory: List<String> = emptyList(), // Last 5 previous passwords
    // Key / PIN fields
    val label: String = "",
    val value: String = "",
    val pinApp: String = "", // Optional bank/app subtitle for standalone PIN items
    val bankKey: String = "", // Optional CardBranding bank key for cards & UPI/bank PINs
    val cardTier: String = "", // Optional CardTier key (infinite, signature, world_elite, select, etc.)
    // Note free text
    val text: String = "",
    // Shared optional notes (card, login, pin, key)
    val notes: String = "",
) {
    override fun toString(): String = "VaultItem(id=$id, type=$type, <redacted>)"
}

/**
 * Dedicated 6-digit Step-Up Security PIN verifier stored STRICTLY inside the encrypted
 * vault.enc.json payload (never plaintext, never in app_prefs.json, never unlocks whole vault).
 * version=2 applies explicit Argon2id domain separation ("vellum-stepup-pin-v1").
 */
data class StepUpPinConfig(
    val saltB64: String,
    val hashB64: String,
    val memoryKiB: Int = 16_384,
    val iterations: Int = 2,
    val parallelism: Int = 1,
    val version: Int = 2,
) {
    override fun toString(): String = "StepUpPinConfig(v=$version, <redacted>)"
}

data class DecryptedVaultPayload(
    val version: Int = 1,
    val updatedAt: String = Instant.now().toString(),
    val items: List<VaultItem> = emptyList(),
    val stepUpPin: StepUpPinConfig? = null,
) {
    override fun toString(): String = "DecryptedVaultPayload(v=$version, items=${items.size}, hasPin=${stepUpPin != null})"
}

data class ParsedCardPaste(
    val number: String,
    val digits: String,
    val last4: String,
    val network: String,
    val expiry: String,
    val cvv: String,
    val cardholderName: String = "",
) {
    override fun toString(): String = "ParsedCardPaste(network=$network, last4=$last4, <redacted>)"
}

data class MergePreview(
    val fileName: String,
    val sourceFormatLabel: String,
    val sourceEncrypted: Boolean,
    val incomingItems: List<VaultItem>,
    val addCount: Int,
    val updateCount: Int,
    val olderConflictCount: Int,
    val skippedCount: Int,
    val assignedIdCount: Int,
)

object CardHelpers {
    val CARD_TYPES = listOf(
        "",
        "Credit",
        "Debit",
        "Prepaid",
        "Virtual",
        "Store / Reward",
        "Other",
    )

    private val EXPLICIT_EXP_REGEX = Regex(
        pattern = """(?:^|[\s|,;:(\-])(?:(?:exp(?:iry|ires)?|valid(?:\s++thru)?)(?:\s*+[:\-]\s*+|\s+))?((?:0?[1-9]|1[0-2])\s*+/\s*+(?:20)?\d{2}|(?:20)\d{2}\s*+[/\-]\s*+(?:0?[1-9]|1[0-2]))(?=$|[\s|,;:)\-])""",
        option = RegexOption.IGNORE_CASE,
    )
    private val LABELED_EXP_REGEX = Regex(
        pattern = """(?:exp(?:iry|ires)?|valid(?:\s++thru)?)(?:\s*+[:\-]\s*+|\s+)((?:0?[1-9]|1[0-2])(?:[-./]|\s+)(?:20)?\d{2}|(?:0[1-9]|1[0-2])(?:20)?\d{2})""",
        option = RegexOption.IGNORE_CASE,
    )
    private val LABELED_CVV_REGEX = Regex(
        pattern = """\b(?:cvv2?|cvc2?|cid|csc|security\s++code)(?:\s*+[:\-]\s*+|\s+)(\d{3,4})\b""",
        option = RegexOption.IGNORE_CASE,
    )
    private val STRUCTURED_CARD_REGEX = Regex(
        """\b\d{4}[\s-]\d{4}[\s-]\d{4}[\s-]\d{1,7}\b|\b\d{4}[\s-]\d{6}[\s-]\d{5}\b|\b\d{13,19}\b"""
    )
    private val FALLBACK_CARD_REGEX = Regex("""(?:\d[\s-]?){12,22}\d""")
    private val EXP_YYYY_MM_REGEX = Regex("^(?:20)?(\\d{2})(?:\\s*[-/.]\\s*|\\s+)(0?[1-9]|1[0-2])$")
    private val EXP_MM_YY_REGEX = Regex("^(0?[1-9]|1[0-2])(?:\\s*[-/.]\\s*|\\s+)(?:20)?(\\d{2})$")
    private val NET_15_PREFIX_RX = Regex("^3[47]")
    private val DIGITS_TOKEN_RX = Regex("^[\\d\\-•*]+$")

    /** Strictly ASCII digits 0..9 (prevents Unicode Devanagari/Arabic digits breaking Luhn math). */
    fun digitsOnly(raw: String): String = raw.filter { it in '0'..'9' }

    /** Card number always formats & copies strictly in groups of four. */
    fun formatCardFours(raw: String): String {
        val d = digitsOnly(raw).take(19)
        if (d.isEmpty()) return ""
        return d.chunked(4).joinToString(" ")
    }

    /** Neutral, trademark-free digit-format hint (never returns proprietary network names). */
    fun detectCardNetwork(raw: String): String = ""

    fun cardBadgeLabel(cardType: String, digits: String = ""): String {
        val clean = cardType.trim()
        if (clean.isNotEmpty()) {
            return when (clean.lowercase(java.util.Locale.ROOT)) {
                "credit" -> "CREDIT"
                "debit" -> "DEBIT"
                "prepaid" -> "PREPAID"
                "virtual" -> "VIRTUAL"
                "store / reward", "reward", "store" -> "REWARD"
                "other" -> "CARD"
                else -> clean.take(6).uppercase(java.util.Locale.ROOT)
            }
        }
        val d = digitsOnly(digits)
        return if (d.length in 13..19) "${d.length}-DIG" else "CARD"
    }

    /** Normalizes and copies expiry strictly as MM/YY. */
    fun normalizeExpiry(raw: String): String {
        val s = raw.trim().take(64)
        if (s.isEmpty()) return ""
        EXP_YYYY_MM_REGEX.matchEntire(s)?.let { m ->
            if (s.startsWith("20") && s.length >= 6) {
                return "${m.groupValues[2].padStart(2, '0')}/${m.groupValues[1]}"
            }
        }
        EXP_MM_YY_REGEX.matchEntire(s)?.let { m ->
            return "${m.groupValues[1].padStart(2, '0')}/${m.groupValues[2]}"
        }
        val d = digitsOnly(s)
        if (d.length == 4) {
            val mm = d.substring(0, 2).toIntOrNull() ?: return ""
            if (mm in 1..12) return "${d.substring(0, 2)}/${d.substring(2, 4)}"
        }
        if (d.length == 6 && d.substring(2, 4) == "20") {
            val mm = d.substring(0, 2).toIntOrNull() ?: return ""
            if (mm in 1..12) return "${d.substring(0, 2)}/${d.substring(4, 6)}"
        }
        return ""
    }

    /** Bounds-safe MM/YY typing formatter (fixes C1 3-digit StringIndexOutOfBoundsException). */
    fun formatExpiryTyping(raw: String): String {
        val d = digitsOnly(raw).take(6)
        if (d.isEmpty()) return ""
        if (d.length == 1) {
            val first = d[0] - '0'
            return if (first >= 2) "0$first/" else d
        }
        if (d.length == 2) return d
        if (d.length == 6 && d.substring(2, 4) == "20") {
            return "${d.substring(0, 2)}/${d.substring(4, 6)}"
        }
        return "${d.substring(0, 2)}/${d.substring(2, minOf(4, d.length))}"
    }

    fun luhnValid(rawDigits: String): Boolean? {
        val d = digitsOnly(rawDigits)
        if (d.length !in 13..19) return null
        var sum = 0
        var alt = false
        for (i in d.length - 1 downTo 0) {
            var n = d[i] - '0'
            if (alt) {
                n *= 2
                if (n > 9) n -= 9
            }
            sum += n
            alt = !alt
        }
        return sum % 10 == 0
    }

    /**
     * Extracts card number, last4, network, expiry (MM/YY), optional CVV, and optional
     * cardholder name (used by both smart paste AND offline OCR scanner).
     */
    fun parseCardPaste(rawText: String): ParsedCardPaste? {
        val text = rawText.take(4096).trim()
        if (text.isEmpty()) return null

        var working = text
        var expiry = ""
        var cvv = ""

        EXPLICIT_EXP_REGEX.find(working)?.let { match ->
            expiry = normalizeExpiry(match.groupValues[1])
            working = working.removeRange(match.range)
                .replaceRange(match.range.first, match.range.first, " ")
        }
        if (expiry.isEmpty()) {
            LABELED_EXP_REGEX.find(working)?.let { match ->
                expiry = normalizeExpiry(match.groupValues[1])
                working = working.replace(match.value, " ")
            }
        }
        LABELED_CVV_REGEX.find(working)?.let { match ->
            cvv = match.groupValues[1]
            working = working.replace(match.value, " ")
        }

        val segments = working.split(Regex("""[\n\r|,;\t]+|\s{2,}"""))
            .map { it.trim() }
            .filter { it.isNotEmpty() }

        var matchedRaw = ""
        var cardDigits = ""
        for (seg in segments) {
            val found = STRUCTURED_CARD_REGEX.find(seg)
            if (found != null) {
                val d = digitsOnly(found.value)
                if (d.length in 13..19) {
                    matchedRaw = found.value
                    cardDigits = d
                    break
                }
            }
        }

        if (cardDigits.isEmpty()) {
            val found = FALLBACK_CARD_REGEX.find(working) ?: return null
            val d = digitsOnly(found.value)
            if (d.length < 13) return null
            matchedRaw = found.value
            if ((d.length == 20 || d.length == 22) && expiry.isEmpty()) {
                val candExp = normalizeExpiry(d.substring(16))
                if (candExp.isNotEmpty()) {
                    cardDigits = d.substring(0, 16)
                    expiry = candExp
                } else {
                    cardDigits = d.take(19)
                }
            } else if (d.length == 19 && expiry.isEmpty() && NET_15_PREFIX_RX.containsMatchIn(d)) {
                val candExp = normalizeExpiry(d.substring(15))
                if (candExp.isNotEmpty()) {
                    cardDigits = d.substring(0, 15)
                    expiry = candExp
                } else {
                    cardDigits = d
                }
            } else {
                cardDigits = d.take(19)
            }
        }

        val leftover = working
            .replace(matchedRaw, " ")
            .replace(Regex("[|,;:\\-]"), " ")
            .trim()
        if (leftover.isNotEmpty()) {
            for (tok in leftover.split(Regex("\\s+")).filter { it.isNotEmpty() }) {
                if (expiry.isEmpty() && Regex("^\\d{4}$").matches(tok)) {
                    val mm = tok.substring(0, 2).toIntOrNull() ?: 0
                    val yy = tok.substring(2, 4).toIntOrNull() ?: 0
                    if (mm in 1..12 && yy in 25..40) {
                        expiry = "${tok.substring(0, 2)}/${tok.substring(2, 4)}"
                        continue
                    }
                }
                if (expiry.isEmpty() && Regex("^\\d{6}$").matches(tok)) {
                    val maybeExp = normalizeExpiry(tok)
                    if (maybeExp.isNotEmpty()) {
                        expiry = maybeExp
                        continue
                    }
                }
                if (cvv.isEmpty() && Regex("^\\d{3,4}$").matches(tok) && !tok.startsWith("20")) {
                    cvv = tok
                }
            }
        }

        // Heuristic cardholder name extraction (for OCR lines: ALL CAPS 2–3 words, ignoring bank/card buzzwords)
        val nameStopWords = setOf(
            "CARD", "DEBIT", "CREDIT", "PREPAID", "VIRTUAL", "VALID", "THRU", "FROM",
            "EXPIRES", "EXP", "GOOD", "MEMBER", "SINCE", "PLATINUM", "GOLD", "CLASSIC",
            "REWARDS", "BUSINESS", "COMMERCIAL", "CORPORATE", "CORP", "BANK",
            "INTERNATIONAL", "ELECTRONIC", "ONLY", "AUTHORIZED",
        )
        val candidateName = text.lines()
            .map { it.trim().replace(Regex("[^A-Za-z\\s.]"), " ").replace(Regex("\\s+"), " ").trim() }
            .firstOrNull { line ->
                val words = line.split(" ").filter { it.length >= 2 }
                words.size in 2..3 &&
                    line.length in 6..28 &&
                    line == line.uppercase(java.util.Locale.ROOT) &&
                    words.none { it in nameStopWords }
            }
            ?.split(" ")
            ?.joinToString(" ") { w -> w.lowercase(java.util.Locale.ROOT).replaceFirstChar { it.uppercase(java.util.Locale.ROOT) } }
            ?: ""

        return ParsedCardPaste(
            number = formatCardFours(cardDigits),
            digits = cardDigits,
            last4 = cardDigits.takeLast(4),
            network = detectCardNetwork(cardDigits),
            expiry = expiry,
            cvv = cvv,
            cardholderName = candidateName,
        )
    }

    fun networkBadgeText(network: String): String = cardBadgeLabel(network)

    fun maskKeyPreview(value: String): String {
        val clean = value.trim().replace(Regex("\\s+"), " ")
        if (clean.isEmpty()) return "Empty"
        if (clean.length <= 12) return "•••• ••••"
        return "•••• •••• ${clean.takeLast(4)}"
    }

    fun noteTitleAndBody(text: String): Pair<String, String> {
        val lines = text.split('\n')
        val idx = lines.indexOfFirst { it.isNotBlank() }
        if (idx == -1) return "Untitled note" to ""
        return lines[idx].trim() to lines.drop(idx + 1).joinToString("\n").trim()
    }

    /** Strips scheme, www., paths, AND user:pass@ credentials safely (M15). */
    fun displayHost(rawUrl: String): String {
        val clean = rawUrl.trim()
        if (clean.isEmpty()) return ""
        val withScheme = if (clean.contains("://")) clean else "https://$clean"
        val host = runCatching { URI(withScheme).host }.getOrNull()
        if (!host.isNullOrBlank()) return host.removePrefix("www.")
        return clean
            .substringAfter("://", clean)
            .substringBefore('/')
            .substringBefore('?')
            .substringAfterLast('@')
            .removePrefix("www.")
    }

    /** Token-based AND matching; NEVER indexes CVV, PIN, or key prefix secrets. */
    fun matchesSearch(item: VaultItem, query: String): Boolean {
        val q = query.trim().lowercase(java.util.Locale.ROOT)
        if (q.isEmpty()) return true
        val tokens = q.split(Regex("\\s+")).filter { it.isNotEmpty() }

        val issuer = CardBranding.displayIssuerName(item.bankKey)
        val tierLabel = CardTier.fromKey(item.cardTier)?.label.orEmpty()
        val textFields = when (item.type) {
            ItemType.CARD -> listOf(
                item.nickname, item.network, item.last4, item.name, item.expiry,
                item.billDate, item.dueDate, item.notes,
                issuer, tierLabel,
            )
            ItemType.LOGIN -> listOf(item.site, item.url, item.username, item.notes)
            ItemType.PIN -> listOf(
                item.label, item.pinApp, item.notes, issuer,
            )
            ItemType.KEY -> listOf(item.label, item.notes)
            ItemType.NOTE -> listOf(item.text)
        }.map { it.lowercase(java.util.Locale.ROOT) }

        val cardDigits = if (item.type == ItemType.CARD) digitsOnly(item.number) else ""

        return tokens.all { tok ->
            if (textFields.any { it.contains(tok) }) return@all true
            if (item.type == ItemType.CARD && DIGITS_TOKEN_RX.matches(tok)) {
                val tokDigits = digitsOnly(tok)
                if (tokDigits.length >= 3 && cardDigits.contains(tokDigits)) return@all true
            }
            false
        }
    }
}
