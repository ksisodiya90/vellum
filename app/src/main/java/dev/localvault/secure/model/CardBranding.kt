package dev.localvault.secure.model

import java.util.Locale

enum class BankCategory(val label: String) {
    POPULAR("Popular"),
    PRIVATE("Private"),
    PUBLIC("Public Sector"),
    GLOBAL("Global in India"),
    COBRAND("Co-brand"),
}

data class IndianBank(
    val key: String,
    val shortName: String,
    val fullName: String,
    val category: BankCategory,
    val primaryHex: Long,
    val secondaryHex: Long,
    val suggestedGradient: ItemGradient,
    val isPopular: Boolean = false,
    val aliases: List<String> = emptyList(),
)

enum class CardTier(val key: String, val label: String, val shortBadge: String) {
    INFINITE("infinite", "Infinite", "INFINITE"),
    SIGNATURE("signature", "Signature", "SIGNATURE"),
    WORLD_ELITE("world_elite", "World Elite", "WORLD ELITE"),
    WORLD("world", "World", "WORLD"),
    BLACK("black", "Black", "BLACK"),
    PRIVILEGE("privilege", "Privilege", "PRIVILEGE"),
    SELECT("select", "Select", "SELECT"),
    RESERVE("reserve", "Reserve", "RESERVE"),
    METAL("metal", "Metal", "METAL"),
    PLATINUM("platinum", "Platinum", "PLATINUM"),
    GOLD("gold", "Gold", "GOLD"),
    BUSINESS("business", "Business", "BUSINESS"),
    CORPORATE("corporate", "Corporate", "CORPORATE"),
    CLASSIC("classic", "Classic", "CLASSIC"),
    STANDARD("standard", "Standard", "STANDARD");

    companion object {
        fun fromKey(raw: String?): CardTier? {
            if (raw.isNullOrBlank()) return null
            val norm = raw.trim().lowercase().replace(' ', '_').replace('-', '_')
            return entries.firstOrNull { it.key == norm || it.label.equals(raw.trim(), ignoreCase = true) }
        }
    }
}

/**
 * Offline registry of 35 major Indian & India-active banks/issuers, card tier variants
 * (Visa Infinite/Signature/Platinum, Mastercard World Elite/World, RuPay Select, Amex, Diners),
 * and smart nickname/issuer auto-detection.
 */
object CardBranding {
    val BANKS: List<IndianBank> = listOf(
        // Popular Private & Card Leaders
        IndianBank(
            key = "hdfc", shortName = "HDFC", fullName = "HDFC Bank",
            category = BankCategory.PRIVATE, primaryHex = 0xFF004C8F, secondaryHex = 0xFFED232A,
            suggestedGradient = ItemGradient.COBALT, isPopular = true,
            aliases = listOf("hdfc", "regalia", "millennia", "infinia", "diners privilege", "swiggy", "tata neu"),
        ),
        IndianBank(
            key = "icici", shortName = "ICICI", fullName = "ICICI Bank",
            category = BankCategory.PRIVATE, primaryHex = 0xFFB02A30, secondaryHex = 0xFFF37E20,
            suggestedGradient = ItemGradient.SUNSET, isPopular = true,
            aliases = listOf("icici", "sapphiro", "rubyx", "emeralde", "amazon pay"),
        ),
        IndianBank(
            key = "sbi", shortName = "SBI", fullName = "State Bank of India",
            category = BankCategory.PUBLIC, primaryHex = 0xFF280071, secondaryHex = 0xFF00AEEF,
            suggestedGradient = ItemGradient.LAGOON, isPopular = true,
            aliases = listOf("sbi", "state bank", "simplyclick", "simplysave", "sbi card", "aurum", "cashback sbi"),
        ),
        IndianBank(
            key = "axis", shortName = "Axis", fullName = "Axis Bank",
            category = BankCategory.PRIVATE, primaryHex = 0xFF97144D, secondaryHex = 0xFFC23676,
            suggestedGradient = ItemGradient.PLUM, isPopular = true,
            aliases = listOf("axis", "magnus", "atlas", "ace", "flipkart axis", "vistara"),
        ),
        IndianBank(
            key = "kotak", shortName = "Kotak", fullName = "Kotak Mahindra Bank",
            category = BankCategory.PRIVATE, primaryHex = 0xFFED1C24, secondaryHex = 0xFF003874,
            suggestedGradient = ItemGradient.CORAL, isPopular = true,
            aliases = listOf("kotak", "811", "zen", "royale", "privy"),
        ),
        IndianBank(
            key = "bob", shortName = "BoB", fullName = "Bank of Baroda",
            category = BankCategory.PUBLIC, primaryHex = 0xFFF26522, secondaryHex = 0xFFC94A0D,
            suggestedGradient = ItemGradient.MANGO, isPopular = true,
            aliases = listOf("bank of baroda", "bob", "bobcard", "eterna"),
        ),
        IndianBank(
            key = "idfc", shortName = "IDFC", fullName = "IDFC FIRST Bank",
            category = BankCategory.PRIVATE, primaryHex = 0xFF9C1D26, secondaryHex = 0xFF6B1218,
            suggestedGradient = ItemGradient.BERRY, isPopular = true,
            aliases = listOf("idfc", "idfc first", "wealth", "mayura", "ashva"),
        ),
        IndianBank(
            key = "indusind", shortName = "IndusInd", fullName = "IndusInd Bank",
            category = BankCategory.PRIVATE, primaryHex = 0xFF98272A, secondaryHex = 0xFFC59B27,
            suggestedGradient = ItemGradient.BERRY, isPopular = true,
            aliases = listOf("indusind", "legend", "pinnacle", "eazydiner"),
        ),
        IndianBank(
            key = "pnb", shortName = "PNB", fullName = "Punjab National Bank",
            category = BankCategory.PUBLIC, primaryHex = 0xFFA20A3A, secondaryHex = 0xFFFDB913,
            suggestedGradient = ItemGradient.PLUM, isPopular = true,
            aliases = listOf("pnb", "punjab national"),
        ),
        IndianBank(
            key = "canara", shortName = "Canara", fullName = "Canara Bank",
            category = BankCategory.PUBLIC, primaryHex = 0xFF009FE3, secondaryHex = 0xFFFFD100,
            suggestedGradient = ItemGradient.LAGOON, isPopular = true,
            aliases = listOf("canara"),
        ),
        IndianBank(
            key = "yes", shortName = "YES", fullName = "YES Bank",
            category = BankCategory.PRIVATE, primaryHex = 0xFF0060AA, secondaryHex = 0xFFED1C24,
            suggestedGradient = ItemGradient.COBALT, isPopular = false,
            aliases = listOf("yes bank", "yesbank", "marquee"),
        ),
        IndianBank(
            key = "rbl", shortName = "RBL", fullName = "RBL Bank",
            category = BankCategory.PRIVATE, primaryHex = 0xFF1A3A7E, secondaryHex = 0xFFE31E24,
            suggestedGradient = ItemGradient.INDIGO, isPopular = false,
            aliases = listOf("rbl", "ratnakar"),
        ),
        IndianBank(
            key = "federal", shortName = "Federal", fullName = "Federal Bank",
            category = BankCategory.PRIVATE, primaryHex = 0xFF00488E, secondaryHex = 0xFFF7941D,
            suggestedGradient = ItemGradient.HARBOR, isPopular = false,
            aliases = listOf("federal", "scapia", "celesta", "imperio"),
        ),
        IndianBank(
            key = "au", shortName = "AU", fullName = "AU Small Finance Bank",
            category = BankCategory.PRIVATE, primaryHex = 0xFF6A2B85, secondaryHex = 0xFFF58220,
            suggestedGradient = ItemGradient.IRIS, isPopular = false,
            aliases = listOf("au bank", "au small", "ixigo au", "zenith"),
        ),
        IndianBank(
            key = "idbi", shortName = "IDBI", fullName = "IDBI Bank",
            category = BankCategory.PRIVATE, primaryHex = 0xFF006B47, secondaryHex = 0xFFF37021,
            suggestedGradient = ItemGradient.MINT, isPopular = false,
            aliases = listOf("idbi"),
        ),
        IndianBank(
            key = "bandhan", shortName = "Bandhan", fullName = "Bandhan Bank",
            category = BankCategory.PRIVATE, primaryHex = 0xFF004A8F, secondaryHex = 0xFFD62828,
            suggestedGradient = ItemGradient.COBALT, isPopular = false,
            aliases = listOf("bandhan"),
        ),
        IndianBank(
            key = "sib", shortName = "SIB", fullName = "South Indian Bank",
            category = BankCategory.PRIVATE, primaryHex = 0xFFB71C1C, secondaryHex = 0xFF7F1D1D,
            suggestedGradient = ItemGradient.CORAL, isPopular = false,
            aliases = listOf("south indian"),
        ),
        IndianBank(
            key = "ktk", shortName = "KBL", fullName = "Karnataka Bank",
            category = BankCategory.PRIVATE, primaryHex = 0xFF4A1C6B, secondaryHex = 0xFFE3A924,
            suggestedGradient = ItemGradient.PLUM, isPopular = false,
            aliases = listOf("karnataka bank", "kbl"),
        ),
        IndianBank(
            key = "kvb", shortName = "KVB", fullName = "Karur Vysya Bank",
            category = BankCategory.PRIVATE, primaryHex = 0xFF0A6C44, secondaryHex = 0xFFF4B41A,
            suggestedGradient = ItemGradient.MEADOW, isPopular = false,
            aliases = listOf("karur vysya", "kvb"),
        ),
        IndianBank(
            key = "dcb", shortName = "DCB", fullName = "DCB Bank",
            category = BankCategory.PRIVATE, primaryHex = 0xFF0D4A8C, secondaryHex = 0xFF2874C4,
            suggestedGradient = ItemGradient.HARBOR, isPopular = false,
            aliases = listOf("dcb"),
        ),
        IndianBank(
            key = "equitas", shortName = "Equitas", fullName = "Equitas Small Finance Bank",
            category = BankCategory.PRIVATE, primaryHex = 0xFF1B3B6F, secondaryHex = 0xFF6F3D96,
            suggestedGradient = ItemGradient.INDIGO, isPopular = false,
            aliases = listOf("equitas"),
        ),
        // Public Sector Banks (PSU)
        IndianBank(
            key = "union", shortName = "Union", fullName = "Union Bank of India",
            category = BankCategory.PUBLIC, primaryHex = 0xFF004F9F, secondaryHex = 0xFFE31837,
            suggestedGradient = ItemGradient.COBALT, isPopular = false,
            aliases = listOf("union bank"),
        ),
        IndianBank(
            key = "boi", shortName = "BoI", fullName = "Bank of India",
            category = BankCategory.PUBLIC, primaryHex = 0xFF0054A6, secondaryHex = 0xFFF7941D,
            suggestedGradient = ItemGradient.HARBOR, isPopular = false,
            aliases = listOf("bank of india", "boi"),
        ),
        IndianBank(
            key = "indianbank", shortName = "Indian", fullName = "Indian Bank",
            category = BankCategory.PUBLIC, primaryHex = 0xFF004C97, secondaryHex = 0xFFF9B233,
            suggestedGradient = ItemGradient.COBALT, isPopular = false,
            aliases = listOf("indian bank", "allahabad"),
        ),
        IndianBank(
            key = "cbi", shortName = "CBI", fullName = "Central Bank of India",
            category = BankCategory.PUBLIC, primaryHex = 0xFF004D9F, secondaryHex = 0xFFE31E24,
            suggestedGradient = ItemGradient.INDIGO, isPopular = false,
            aliases = listOf("central bank"),
        ),
        IndianBank(
            key = "iob", shortName = "IOB", fullName = "Indian Overseas Bank",
            category = BankCategory.PUBLIC, primaryHex = 0xFF004C97, secondaryHex = 0xFF19A7CE,
            suggestedGradient = ItemGradient.LAGOON, isPopular = false,
            aliases = listOf("indian overseas", "iob"),
        ),
        IndianBank(
            key = "uco", shortName = "UCO", fullName = "UCO Bank",
            category = BankCategory.PUBLIC, primaryHex = 0xFF003B73, secondaryHex = 0xFFFDB913,
            suggestedGradient = ItemGradient.HARBOR, isPopular = false,
            aliases = listOf("uco"),
        ),
        IndianBank(
            key = "bom", shortName = "BoM", fullName = "Bank of Maharashtra",
            category = BankCategory.PUBLIC, primaryHex = 0xFF0072BC, secondaryHex = 0xFFF4B41A,
            suggestedGradient = ItemGradient.LAGOON, isPopular = false,
            aliases = listOf("bank of maharashtra", "mahabank", "bom"),
        ),
        IndianBank(
            key = "psb", shortName = "PSB", fullName = "Punjab & Sind Bank",
            category = BankCategory.PUBLIC, primaryHex = 0xFF0A6B3F, secondaryHex = 0xFFF2B705,
            suggestedGradient = ItemGradient.MEADOW, isPopular = false,
            aliases = listOf("punjab & sind", "punjab and sind", "psb"),
        ),
        // Major Global Banks in India
        IndianBank(
            key = "hsbc", shortName = "HSBC", fullName = "HSBC India",
            category = BankCategory.GLOBAL, primaryHex = 0xFFDB0011, secondaryHex = 0xFF8F000B,
            suggestedGradient = ItemGradient.CORAL, isPopular = true,
            aliases = listOf("hsbc", "live+"),
        ),
        IndianBank(
            key = "sc", shortName = "SC", fullName = "Standard Chartered",
            category = BankCategory.GLOBAL, primaryHex = 0xFF0473EA, secondaryHex = 0xFF38D200,
            suggestedGradient = ItemGradient.MINT, isPopular = false,
            aliases = listOf("standard chartered", "stanchart", "sc ultimate"),
        ),
        IndianBank(
            key = "citi", shortName = "Citi", fullName = "Citibank",
            category = BankCategory.GLOBAL, primaryHex = 0xFF003B70, secondaryHex = 0xFFEE1C25,
            suggestedGradient = ItemGradient.INDIGO, isPopular = false,
            aliases = listOf("citi", "citibank"),
        ),
        IndianBank(
            key = "amex_bank", shortName = "Amex", fullName = "American Express",
            category = BankCategory.GLOBAL, primaryHex = 0xFF006FCF, secondaryHex = 0xFF004F99,
            suggestedGradient = ItemGradient.LAGOON, isPopular = true,
            aliases = listOf("american express", "amex", "mrcc", "plat travel"),
        ),
        IndianBank(
            key = "dbs", shortName = "DBS", fullName = "DBS Bank India",
            category = BankCategory.GLOBAL, primaryHex = 0xFFE31E24, secondaryHex = 0xFF212121,
            suggestedGradient = ItemGradient.BERRY, isPopular = false,
            aliases = listOf("dbs", "digibank"),
        ),
        // Popular Digital / Co-brand Metal Card
        IndianBank(
            key = "onecard", shortName = "OneCard", fullName = "OneCard (Metal)",
            category = BankCategory.COBRAND, primaryHex = 0xFF18181B, secondaryHex = 0xFF64748B,
            suggestedGradient = ItemGradient.HARBOR, isPopular = false,
            aliases = listOf("onecard", "one card"),
        ),
    )

    private val BANK_BY_KEY = BANKS.associateBy { it.key }
    private val ORDERED_BANK_PATTERNS: List<Triple<String, Regex?, IndianBank>> = BANKS.flatMap { bank ->
        val keys = (listOf(bank.fullName.lowercase(Locale.ROOT), bank.shortName.lowercase(Locale.ROOT)) +
            bank.aliases.map { it.lowercase(Locale.ROOT) }).distinct()
        keys.map { token ->
            val rx = if (token.length <= 3) Regex("""\b${Regex.escape(token)}\b""") else null
            Triple(token, rx, bank)
        }
    }.sortedByDescending { it.first.length }

    private val ORDERED_TIER_PATTERNS: List<Pair<Regex, CardTier>> = CardTier.entries
        .sortedByDescending { it.label.length }
        .map { tier -> Regex("""\b${Regex.escape(tier.label.lowercase(Locale.ROOT))}\b""") to tier }

    fun findBank(key: String?): IndianBank? =
        key?.trim()?.lowercase(Locale.ROOT)?.takeIf { it.isNotEmpty() }?.let { BANK_BY_KEY[it] }

    fun banksForCategory(category: BankCategory?): List<IndianBank> = when (category) {
        null -> BANKS
        BankCategory.POPULAR -> BANKS.filter { it.isPopular }
        else -> BANKS.filter { it.category == category }
    }

    fun searchBanks(query: String, category: BankCategory? = null): List<IndianBank> {
        val base = banksForCategory(category)
        val q = query.trim().take(128).lowercase(Locale.ROOT)
        if (q.isEmpty()) return base
        return base.filter { bank ->
            bank.shortName.lowercase(Locale.ROOT).contains(q) ||
                bank.fullName.lowercase(Locale.ROOT).contains(q) ||
                bank.key.contains(q) ||
                bank.aliases.any { it.contains(q) }
        }
    }

    fun tiersForNetwork(network: String): List<CardTier> = when (network) {
        "Visa" -> listOf(CardTier.INFINITE, CardTier.SIGNATURE, CardTier.PLATINUM, CardTier.GOLD, CardTier.CLASSIC, CardTier.BUSINESS, CardTier.CORPORATE)
        "Mastercard" -> listOf(CardTier.WORLD_ELITE, CardTier.WORLD, CardTier.PLATINUM, CardTier.GOLD, CardTier.STANDARD, CardTier.BUSINESS, CardTier.CORPORATE)
        "RuPay" -> listOf(CardTier.SELECT, CardTier.PLATINUM, CardTier.CLASSIC, CardTier.BUSINESS)
        "Amex" -> listOf(CardTier.PLATINUM, CardTier.RESERVE, CardTier.GOLD, CardTier.METAL, CardTier.BUSINESS)
        "Diners Club" -> listOf(CardTier.BLACK, CardTier.PRIVILEGE, CardTier.CLASSIC)
        else -> listOf(
            CardTier.INFINITE, CardTier.SIGNATURE, CardTier.WORLD_ELITE, CardTier.WORLD,
            CardTier.SELECT, CardTier.BLACK, CardTier.PRIVILEGE, CardTier.PLATINUM,
            CardTier.GOLD, CardTier.METAL, CardTier.BUSINESS, CardTier.CLASSIC, CardTier.STANDARD,
        )
    }

    /** Detects a bank from card nickname, PIN label, or bank/app text using word-aware matching. */
    fun detectBankFromText(text: String): IndianBank? {
        val lower = text.trim().take(256).lowercase(Locale.ROOT)
        if (lower.length < 2) return null
        return ORDERED_BANK_PATTERNS.firstOrNull { (token, rx, _) ->
            rx?.containsMatchIn(lower) ?: lower.contains(token)
        }?.third
    }

    /** Detects a card tier (Visa Infinite/Signature, Mastercard World Elite/World, RuPay Select, etc.). */
    fun detectTierFromText(text: String): CardTier? {
        val lower = text.trim().take(256).lowercase(Locale.ROOT)
        if (lower.isEmpty()) return null
        return ORDERED_TIER_PATTERNS.firstOrNull { (rx, _) -> rx.containsMatchIn(lower) }?.second
    }
}
