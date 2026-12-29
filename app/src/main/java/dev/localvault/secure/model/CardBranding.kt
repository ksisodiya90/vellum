package dev.localvault.secure.model

import java.util.Locale

/**
 * Generic, trademark-free card style/tier labels and issuer helpers.
 * Zero proprietary bank logos, brand hex codes, or co-brand product trademarks are bundled.
 */
enum class CardTier(val key: String, val label: String, val shortBadge: String) {
    STANDARD("standard", "Standard", "STANDARD"),
    CLASSIC("classic", "Classic", "CLASSIC"),
    GOLD("gold", "Gold", "GOLD"),
    PLATINUM("platinum", "Platinum", "PLATINUM"),
    METAL("metal", "Metal", "METAL"),
    REWARDS("rewards", "Rewards", "REWARDS"),
    CASHBACK("cashback", "Cashback", "CASHBACK"),
    TRAVEL("travel", "Travel", "TRAVEL"),
    BUSINESS("business", "Business", "BUSINESS"),
    CORPORATE("corporate", "Corporate", "CORPORATE");

    companion object {
        fun fromKey(raw: String?): CardTier? {
            if (raw.isNullOrBlank()) return null
            val norm = raw.trim().lowercase(Locale.ROOT).replace(' ', '_').replace('-', '_')
            return entries.firstOrNull { it.key == norm || it.label.equals(raw.trim(), ignoreCase = true) }
        }
    }
}

object CardBranding {
    val GENERIC_CATEGORIES = listOf("Bank", "Credit Union", "Digital Wallet", "Corporate", "Store Card")

    /** Returns a clean 1–2 character uppercase monogram for any user-entered issuer/bank name. */
    fun monogramFor(rawIssuer: String): String {
        val clean = rawIssuer.trim()
        if (clean.isEmpty()) return ""
        val words = clean.split(Regex("[\\s\\-_/.]+")).filter { it.isNotEmpty() }
        return when {
            words.size >= 2 -> "${words[0].first()}${words[1].first()}".uppercase(Locale.ROOT)
            clean.length >= 2 -> clean.take(2).uppercase(Locale.ROOT)
            else -> clean.uppercase(Locale.ROOT)
        }
    }

    /** Formats a stored issuer/legacy bank key cleanly for display without any hardcoded trademark table. */
    fun displayIssuerName(raw: String): String {
        val clean = raw.trim()
        if (clean.isEmpty()) return ""
        return if (clean.length <= 4 && clean.all { it.isLetter() } && clean == clean.lowercase(Locale.ROOT)) {
            clean.uppercase(Locale.ROOT)
        } else {
            clean
        }
    }

    fun tiers(): List<CardTier> = CardTier.entries
}
