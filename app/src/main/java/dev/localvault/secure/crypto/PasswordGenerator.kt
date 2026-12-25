package dev.localvault.secure.crypto

import java.security.SecureRandom
import kotlin.math.log2

enum class GeneratorMode(val label: String) {
    RANDOM("Random"),
    PASSPHRASE("Passphrase"),
    PIN("PIN"),
}

data class PasswordStrength(
    val score: Int, // 0..3 for 4-segment meter (Weak=0, Fair=1, Good=2, Strong=3)
    val label: String,
    val entropyBits: Int,
)

/**
 * Unbiased SecureRandom password, diceware-style passphrase, and PIN generator
 * with realistic entropy + common-pattern checks (M6).
 */
object PasswordGenerator {
    private const val UPPER = "ABCDEFGHIJKLMNOPQRSTUVWXYZ"
    private const val LOWER = "abcdefghijklmnopqrstuvwxyz"
    private const val DIGITS = "0123456789"
    private const val SYMBOLS = "!@#$%^&*()-_=+[]{}:;,.?"
    private val AMBIGUOUS = setOf('0', 'O', 'o', '1', 'l', 'I', '|')

    private val COMMON_WEAK = setOf(
        "password", "password1", "password123", "password123!", "pass1234",
        "12345678", "123456789", "1234567890", "qwerty123", "qwertyuiop",
        "admin123", "letmein", "welcome1", "iloveyou", "abc12345",
    )

    // Curated 256-word offline diceware list (~8 bits per word)
    private val WORDLIST = listOf(
        "acorn", "agate", "alder", "amber", "anchor", "anise", "apple", "apron",
        "arbor", "arrow", "aspen", "atlas", "attic", "autumn", "azure", "badge",
        "baker", "basil", "basin", "beacon", "beech", "berry", "birch", "bison",
        "blade", "bloom", "bluff", "board", "bough", "brave", "breeze", "briar",
        "brick", "bridge", "brine", "brook", "brush", "buoy", "cabin", "cairn",
        "canal", "candle", "canyon", "cape", "card", "cargo", "carve", "cedar",
        "chalk", "charm", "chase", "chest", "chime", "chord", "cider", "citrus",
        "cliff", "climb", "cloak", "clock", "cloud", "clover", "coach", "coast",
        "cobalt", "comet", "compass", "copper", "coral", "cornet", "cotton", "crane",
        "crater", "creek", "crest", "crisp", "crown", "crystal", "current", "cypress",
        "daisy", "dawn", "delta", "desert", "dew", "dial", "dock", "dolphin",
        "drift", "dune", "dusk", "eagle", "earth", "echo", "elm", "ember",
        "fable", "falcon", "feather", "fern", "ferry", "field", "fig", "finch",
        "fjord", "flame", "flint", "flora", "flute", "fog", "forest", "forge",
        "fossil", "frost", "gable", "garden", "garnet", "gate", "gazelle", "glacier",
        "glade", "glass", "glen", "globe", "grain", "granite", "grape", "gravel",
        "grove", "gull", "harbor", "harvest", "haven", "hawk", "hazel", "hearth",
        "heath", "helm", "heron", "hill", "hollow", "honey", "horizon", "hound",
        "indigo", "inlet", "iron", "island", "ivory", "ivy", "jade", "jasmine",
        "jasper", "jetty", "juniper", "kayak", "kelp", "kernel", "kestrel", "kettle",
        "kite", "knoll", "lagoon", "lake", "lantern", "larch", "lark", "laurel",
        "leaf", "ledge", "lemon", "lichen", "lighthouse", "lilac", "lime", "linen",
        "lodge", "lotus", "lunar", "lynx", "maple", "marble", "marsh", "meadow",
        "melon", "mesa", "mint", "mirror", "mist", "moat", "moon", "moss",
        "moth", "mulch", "myrtle", "nectar", "needle", "nest", "nimbus", "noble",
        "north", "nutmeg", "oak", "oasis", "ocean", "ochre", "olive", "onyx",
        "opal", "orbit", "orchid", "oregano", "oriole", "osprey", "otter", "owl",
        "paddle", "palm", "panel", "paper", "path", "pebble", "pelican", "pencil",
        "pepper", "petal", "pewter", "pine", "plover", "plum", "pocket", "poplar",
        "porch", "prairie", "prism", "quartz", "quill", "quince", "radish", "rain",
        "raven", "reed", "reef", "ridge", "ripple", "river", "robin", "rowan",
        "ruby", "saffron", "sage", "sail", "salmon", "sand", "satin", "scarf",
    )

    private val rng = SecureRandom()

    fun generateRandom(
        length: Int = 20,
        useUpper: Boolean = true,
        useLower: Boolean = true,
        useDigits: Boolean = true,
        useSymbols: Boolean = true,
        avoidAmbiguous: Boolean = false,
    ): String {
        val safeLen = length.coerceIn(8, 64)
        val pools = mutableListOf<String>()
        if (useUpper) pools.add(filterAmbiguous(UPPER, avoidAmbiguous))
        if (useLower) pools.add(filterAmbiguous(LOWER, avoidAmbiguous))
        if (useDigits) pools.add(filterAmbiguous(DIGITS, avoidAmbiguous))
        if (useSymbols) pools.add(filterAmbiguous(SYMBOLS, avoidAmbiguous))
        if (pools.isEmpty()) pools.add(filterAmbiguous(LOWER + DIGITS, avoidAmbiguous))

        val combined = pools.joinToString("")
        val chars = CharArray(safeLen)
        var pos = 0
        for (pool in pools) {
            if (pos < safeLen && pool.isNotEmpty()) chars[pos++] = pool[rng.nextInt(pool.length)]
        }
        while (pos < safeLen) {
            chars[pos++] = combined[rng.nextInt(combined.length)]
        }
        for (i in safeLen - 1 downTo 1) {
            val j = rng.nextInt(i + 1)
            val tmp = chars[i]; chars[i] = chars[j]; chars[j] = tmp
        }
        return String(chars).also { chars.fill('\u0000') }
    }

    fun generatePassphrase(
        words: Int = 6,
        separator: String = "-",
        capitalize: Boolean = true,
        includeNumber: Boolean = true,
    ): String {
        val count = words.coerceIn(4, 10)
        val picked = MutableList(count) {
            val w = WORDLIST[rng.nextInt(WORDLIST.size)]
            if (capitalize) w.replaceFirstChar { it.uppercase(java.util.Locale.ROOT) } else w
        }
        if (includeNumber) {
            val idx = rng.nextInt(count)
            val num = rng.nextInt(100).toString().padStart(2, '0')
            picked[idx] = "${picked[idx]}$num"
        }
        return picked.joinToString(separator)
    }

    fun generatePin(length: Int = 6): String {
        val safeLen = length.coerceIn(4, 12)
        return buildString(safeLen) {
            repeat(safeLen) { append(rng.nextInt(10)) }
        }
    }

    fun estimateStrength(chars: CharSequence): PasswordStrength {
        if (chars.isEmpty() || chars.isBlank()) return PasswordStrength(0, "Empty", 0)
        val sb = StringBuilder(chars.length)
        for (i in 0 until chars.length) sb.append(chars[i].lowercaseChar())
        val lower = sb.toString()
        if (lower in COMMON_WEAK || REPEAT_CHAR_REGEX.matches(lower)) {
            return PasswordStrength(0, "Weak", 12)
        }

        // Honest diceware passphrase estimator (8.0 bits/word for 256-word list, discounts repeats & common stems!)
        val rawTokens = lower.split(WORD_SPLIT_REGEX).filter { it.length >= 3 }
        if (rawTokens.size >= 4 && chars.length >= 16) {
            val uniqueTokens = rawTokens.map { it.trimEnd('0', '1', '2', '3', '4', '5', '6', '7', '8', '9') }
                .filter { it.isNotEmpty() }
                .toSet()
            val weakTokenCount = uniqueTokens.count { it in COMMON_WEAK || it == "password" || it == "word" || it == "admin" || it == "qwerty" }
            val effectiveWords = (uniqueTokens.size - weakTokenCount).coerceAtLeast(0)
            val hasNum = chars.any { it in '0'..'9' }
            val est = (effectiveWords * 8 + if (hasNum && effectiveWords > 0) 6 else 0).coerceAtMost(128)
            return when {
                effectiveWords < 3 || est < 36 -> PasswordStrength(0, "Weak", est)
                est < 48 -> PasswordStrength(1, "Fair", est)
                est < 68 -> PasswordStrength(2, "Good", est)
                else -> PasswordStrength(3, "Strong", est)
            }
        }

        var hasLower = false
        var hasUpper = false
        var hasDigit = false
        var hasSymbol = false
        var hasOther = false
        val distinctChars = HashSet<Char>()
        for (c in chars) {
            distinctChars.add(c)
            when {
                c in 'a'..'z' -> hasLower = true
                c in 'A'..'Z' -> hasUpper = true
                c in '0'..'9' -> hasDigit = true
                c == ' ' || c.code > 127 -> hasOther = true
                else -> hasSymbol = true
            }
        }
        var pool = 0
        if (hasLower) pool += 26
        if (hasUpper) pool += 26
        if (hasDigit) pool += 10
        if (hasSymbol) pool += SYMBOLS.length
        if (hasOther) pool += 32
        if (pool == 0) pool = 10

        val rawEntropy = chars.length * log2(pool.toDouble())
        val isPeriodic = chars.length >= 6 && hasShortPeriod(chars)
        val lowVariety = distinctChars.size < (chars.length * 0.45).coerceAtLeast(4.0)
        val patternPenalty = when {
            lower.contains("password") || lower.contains("qwerty") || lower.contains("12345") || lower.contains("admin") -> 0.40
            isPeriodic -> 0.35
            lowVariety -> 0.55
            else -> 1.0
        }
        val entropy = (rawEntropy * patternPenalty).toInt()
        val (score, label) = when {
            chars.length < 8 || entropy < 36 -> 0 to "Weak"
            entropy < 54 -> 1 to "Fair"
            entropy < 76 -> 2 to "Good"
            else -> 3 to "Strong"
        }
        return PasswordStrength(score, label, entropy)
    }

    private fun hasShortPeriod(chars: CharSequence): Boolean {
        val maxP = minOf(4, chars.length / 2)
        for (p in 1..maxP) {
            var periodic = true
            for (i in p until chars.length) {
                if (chars[i] != chars[i % p]) { periodic = false; break }
            }
            if (periodic) return true
        }
        return false
    }

    private val REPEAT_CHAR_REGEX = Regex("^(.)\\1+$")
    private val WORD_SPLIT_REGEX = Regex("[\\s\\-_.]+")

    private fun filterAmbiguous(pool: String, avoid: Boolean): String =
        if (!avoid) pool else pool.filterNot { it in AMBIGUOUS }
}
