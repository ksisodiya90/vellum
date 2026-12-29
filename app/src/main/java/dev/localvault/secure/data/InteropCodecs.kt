package dev.localvault.secure.data

import dev.localvault.secure.crypto.VaultCrypto
import dev.localvault.secure.model.CardHelpers
import dev.localvault.secure.model.ItemType
import dev.localvault.secure.model.VaultItem
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.time.Instant
import java.util.Locale
import java.util.UUID

data class InteropImportResult(
    val formatLabel: String,
    val items: List<VaultItem>,
    val skippedCount: Int,
    val assignedIdCount: Int,
    val generatedIds: Set<String> = emptySet(),
)

/**
 * Pure RFC 4180 CSV parser/writer + multi-vault interoperability codec.
 * Enforces row/column/field limits, strict quote termination, JSON nesting depth caps,
 * and spreadsheet formula neutralization on exported CSV metadata columns (CWE-1236).
 */
object InteropCodecs {
    private const val MAX_CSV_ROWS = 20_000
    private const val MAX_CSV_COLS = 64
    private const val MAX_CSV_FIELD_LEN = 65_536

    fun parseCsv(raw: String): List<List<String>> {
        val text = raw.removePrefix("\uFEFF") // Strip UTF-8 BOM from Excel/Edge/1Password
        val rows = mutableListOf<List<String>>()
        val currentRow = mutableListOf<String>()
        val field = StringBuilder()
        var inQuotes = false
        var afterClosingQuote = false
        var i = 0
        fun appendChar(c: Char) {
            if (field.length >= MAX_CSV_FIELD_LEN) {
                throw IllegalArgumentException("CSV field exceeds safe length limit.")
            }
            field.append(c)
        }
        fun pushField() {
            if (currentRow.size >= MAX_CSV_COLS) {
                throw IllegalArgumentException("CSV exceeds safe column limit ($MAX_CSV_COLS).")
            }
            currentRow.add(field.toString())
            field.setLength(0)
            afterClosingQuote = false
        }
        fun pushRow() {
            if (currentRow.any { it.isNotEmpty() }) {
                if (rows.size >= MAX_CSV_ROWS) {
                    throw IllegalArgumentException("CSV exceeds safe row limit ($MAX_CSV_ROWS).")
                }
                rows.add(currentRow.toList())
            }
            currentRow.clear()
        }
        while (i < text.length) {
            val c = text[i]
            if (inQuotes) {
                if (c == '"') {
                    if (i + 1 < text.length && text[i + 1] == '"') {
                        appendChar('"')
                        i += 1
                    } else {
                        inQuotes = false
                        afterClosingQuote = true
                    }
                } else {
                    appendChar(c)
                }
            } else if (afterClosingQuote) {
                when (c) {
                    ',' -> pushField()
                    '\r' -> {
                        if (i + 1 < text.length && text[i + 1] == '\n') i += 1
                        pushField()
                        pushRow()
                    }
                    '\n' -> {
                        pushField()
                        pushRow()
                    }
                    ' ', '\t' -> Unit // ignore trailing horizontal whitespace after closing quote
                    else -> throw IllegalArgumentException("Malformed CSV: unexpected character after closing quote.")
                }
            } else {
                when (c) {
                    '"' -> {
                        if (field.isNotEmpty()) {
                            throw IllegalArgumentException("Malformed CSV: unexpected quote inside unquoted field.")
                        }
                        inQuotes = true
                    }
                    ',' -> pushField()
                    '\r' -> {
                        if (i + 1 < text.length && text[i + 1] == '\n') i += 1
                        pushField()
                        pushRow()
                    }
                    '\n' -> {
                        pushField()
                        pushRow()
                    }
                    else -> appendChar(c)
                }
            }
            i += 1
        }
        if (inQuotes) {
            throw IllegalArgumentException("Malformed CSV: unclosed quoted field.")
        }
        if (field.isNotEmpty() || currentRow.isNotEmpty() || afterClosingQuote) {
            pushField()
            pushRow()
        }
        return rows
    }

    fun isLikelyCsv(fileName: String, raw: String): Boolean {
        if (fileName.endsWith(".csv", ignoreCase = true)) return true
        val trimmed = raw.removePrefix("\uFEFF").trimStart()
        return !trimmed.startsWith("{") && !trimmed.startsWith("[") && trimmed.contains(",") && (trimmed.contains("\n") || trimmed.contains("\r"))
    }

    fun parseCsvImport(raw: String): InteropImportResult {
        val rows = parseCsv(raw)
        if (rows.size < 2) throw IllegalArgumentException("CSV file has no data rows.")
        val header = rows.first().map { it.trim().lowercase(Locale.ROOT) }
        val nonEmptyHeaders = header.filter { it.isNotEmpty() }
        if (nonEmptyHeaders.size != nonEmptyHeaders.toSet().size) {
            throw IllegalArgumentException("Malformed CSV: duplicate column headers.")
        }
        fun col(row: List<String>, vararg names: String): String {
            for (n in names) {
                val idx = header.indexOf(n)
                if (idx >= 0 && idx < row.size) return row[idx]
            }
            return ""
        }

        val formatLabel = when {
            "login_uri" in header && "login_password" in header -> "Bitwarden CSV"
            "httprealm" in header || "formactionorigin" in header -> "Firefox CSV"
            "otpauth" in header || ("title" in header && "website" in header) -> "1Password CSV"
            "group" in header && "totp" in header -> "KeePassXC CSV"
            "name" in header && "url" in header && "password" in header -> "Chrome / Browser CSV"
            else -> "Generic CSV"
        }

        val items = mutableListOf<VaultItem>()
        val generatedIds = mutableSetOf<String>()
        var skipped = 0
        var assignedIds = 0
        val now = Instant.now().toString()

        for (row in rows.drop(1)) {
            val bwType = col(row, "type").lowercase(Locale.ROOT)
            val title = col(row, "name", "title", "account", "site")
            val url = col(row, "login_uri", "url", "website", "web site")
            val username = col(row, "login_username", "username", "login name", "user", "email")
            val password = col(row, "login_password", "password", "pass")
            val notes = col(row, "notes", "note", "comments")
            val totp = col(row, "login_totp", "totp", "otpauth")
            val favRaw = col(row, "favorite", "starred")
            val isFav = favRaw == "1" || favRaw.equals("true", ignoreCase = true)

            if (bwType == "card" || bwType == "identity") {
                if (notes.isNotBlank()) {
                    val text = listOf(title, notes).filter { it.isNotBlank() }.joinToString("\n")
                    val id = UUID.randomUUID().toString()
                    assignedIds += 1
                    generatedIds.add(id)
                    items.add(VaultItem(id = id, type = ItemType.NOTE, createdAt = now, updatedAt = now, isFavorite = isFav, text = text))
                } else {
                    skipped += 1
                }
                continue
            }

            if (bwType == "note" || (url.isBlank() && username.isBlank() && password.isEmpty() && notes.isNotBlank())) {
                val text = listOf(title, notes).filter { it.isNotBlank() }.joinToString("\n")
                if (text.isBlank()) { skipped += 1; continue }
                val id = UUID.randomUUID().toString()
                assignedIds += 1
                generatedIds.add(id)
                items.add(VaultItem(id = id, type = ItemType.NOTE, createdAt = now, updatedAt = now, isFavorite = isFav, text = text))
                continue
            }

            if (title.isBlank() && url.isBlank() && username.isBlank() && password.isEmpty()) {
                skipped += 1
                continue
            }

            val rawGuid = col(row, "id", "guid").trim()
            val id = rawGuid.ifEmpty {
                val genId = UUID.randomUUID().toString()
                assignedIds += 1
                generatedIds.add(genId)
                genId
            }
            val siteName = title.ifBlank { CardHelpers.displayHost(url).ifBlank { "Imported Login" } }
            items.add(
                VaultItem(
                    id = id,
                    type = ItemType.LOGIN,
                    createdAt = now,
                    updatedAt = now,
                    isFavorite = isFav,
                    site = siteName.trim(),
                    url = url.trim(),
                    username = username.trim(),
                    password = password,
                    totpSecret = totp.trim(),
                    notes = notes.trim(),
                )
            )
        }

        if (items.isEmpty()) throw IllegalArgumentException("No importable logins or notes found in CSV.")
        return InteropImportResult(formatLabel, items, skipped, assignedIds, generatedIds)
    }

    fun isBitwardenJson(raw: String): Boolean {
        return try {
            val trimmed = raw.removePrefix("\uFEFF").trim()
            VaultCrypto.checkJsonDepth(trimmed)
            val obj = JSONObject(trimmed)
            if (obj.optBoolean("encrypted", false) && obj.has("data")) return true
            val items = obj.optJSONArray("items") ?: return false
            if (items.length() == 0) return obj.has("encrypted") && obj.has("folders")
            val first = items.optJSONObject(0) ?: return false
            first.has("login") || first.has("card") || first.has("secureNote") || first.opt("type") is Int
        } catch (_: Exception) {
            false
        }
    }

    fun parseBitwardenJson(raw: String): InteropImportResult {
        val trimmed = raw.removePrefix("\uFEFF").trim()
        VaultCrypto.checkJsonDepth(trimmed)
        val root = try {
            JSONObject(trimmed)
        } catch (_: JSONException) {
            throw IllegalArgumentException("Malformed Bitwarden JSON.")
        }
        if (root.optBoolean("encrypted", false)) {
            throw IllegalArgumentException("Encrypted Bitwarden exports aren't supported directly yet — export unencrypted JSON offline, import, then delete the temp file.")
        }
        val arr = root.optJSONArray("items") ?: throw IllegalArgumentException("Missing items[] in Bitwarden JSON.")
        val items = mutableListOf<VaultItem>()
        var skipped = 0
        var assignedIds = 0
        val now = Instant.now().toString()

        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i)
            if (o == null) { skipped += 1; continue }
            val bwType = o.optInt("type", -1)
            val rawId = o.optClean("id").trim()
            val id = rawId.ifEmpty { assignedIds += 1; UUID.randomUUID().toString() }
            val name = o.optClean("name").trim()
            val notes = o.optClean("notes").trim()
            val isFav = o.optBoolean("favorite", false)

            when (bwType) {
                1 -> {
                    val login = o.optJSONObject("login") ?: JSONObject()
                    val uris = login.optJSONArray("uris")
                    val firstUri = uris?.optJSONObject(0)?.optClean("uri")?.trim().orEmpty()
                    items.add(
                        VaultItem(
                            id = id,
                            type = ItemType.LOGIN,
                            createdAt = now,
                            updatedAt = now,
                            isFavorite = isFav,
                            site = name.ifBlank { CardHelpers.displayHost(firstUri) },
                            url = firstUri,
                            username = login.optClean("username").trim(),
                            password = login.optClean("password"),
                            totpSecret = login.optClean("totp").trim(),
                            notes = notes,
                        )
                    )
                }
                2 -> {
                    val text = when {
                        notes.isBlank() -> name
                        name.isBlank() || notes == name -> notes
                        else -> "$name\n$notes"
                    }
                    if (text.isBlank()) { skipped += 1; continue }
                    items.add(VaultItem(id = id, type = ItemType.NOTE, createdAt = now, updatedAt = now, isFavorite = isFav, text = text))
                }
                3 -> {
                    val card = o.optJSONObject("card") ?: JSONObject()
                    val numDigits = CardHelpers.digitsOnly(card.optClean("number")).take(19)
                    val expMonth = card.optClean("expMonth").trim()
                    val expYear = card.optClean("expYear").trim()
                    val expiry = if (expMonth.isNotEmpty() && expYear.isNotEmpty()) {
                        CardHelpers.normalizeExpiry("$expMonth/$expYear")
                    } else ""
                    val brand = card.optClean("brand").trim().ifEmpty { CardHelpers.detectCardNetwork(numDigits) }
                    items.add(
                        VaultItem(
                            id = id,
                            type = ItemType.CARD,
                            createdAt = now,
                            updatedAt = now,
                            isFavorite = isFav,
                            nickname = name,
                            network = brand,
                            number = if (numDigits.isNotEmpty()) CardHelpers.formatCardFours(numDigits) else "",
                            last4 = numDigits.takeLast(4),
                            expiry = expiry,
                            cvv = CardHelpers.digitsOnly(card.optClean("code")).take(4),
                            name = card.optClean("cardholderName").trim(),
                            notes = notes,
                        )
                    )
                }
                else -> skipped += 1
            }
        }
        if (items.isEmpty()) throw IllegalArgumentException("No supported Bitwarden items found.")
        return InteropImportResult("Bitwarden JSON", items, skipped, assignedIds)
    }

    /** Export entire vault into Bitwarden-compatible JSON (cards + logins + PINs + keys + notes). */
    fun exportBitwardenJson(items: List<VaultItem>): String {
        val root = JSONObject()
        root.put("encrypted", false)
        root.put("folders", JSONArray())
        val arr = JSONArray()

        for (item in items) {
            val o = JSONObject()
            o.put("id", item.id)
            o.put("favorite", item.isFavorite)
            when (item.type) {
                ItemType.LOGIN -> {
                    o.put("type", 1)
                    o.put("name", item.site.ifBlank { CardHelpers.displayHost(item.url) })
                    o.put("notes", item.notes)
                    val login = JSONObject()
                    if (item.url.isNotBlank()) {
                        login.put("uris", JSONArray().put(JSONObject().put("uri", item.url)))
                    }
                    login.put("username", item.username)
                    login.put("password", item.password)
                    if (item.totpSecret.isNotBlank()) login.put("totp", item.totpSecret)
                    o.put("login", login)
                }
                ItemType.CARD -> {
                    o.put("type", 3)
                    o.put("name", item.nickname.ifBlank { "${item.network} ${item.last4}".trim() })
                    val bankName = dev.localvault.secure.model.CardBranding.displayIssuerName(item.bankKey).takeIf { it.isNotBlank() }
                    val tierLabel = dev.localvault.secure.model.CardTier.fromKey(item.cardTier)?.label
                    val extraSchedule = listOfNotNull(
                        bankName?.let { "Bank: $it" },
                        tierLabel?.let { "Tier: $it" },
                        item.billDate.takeIf { it.isNotBlank() }?.let { "Bill date: $it" },
                        item.dueDate.takeIf { it.isNotBlank() }?.let { "Due date: $it" },
                        item.pin.takeIf { it.isNotBlank() }?.let { "Card PIN: $it" },
                    ).joinToString(" | ")
                    o.put("notes", listOf(item.notes, extraSchedule).filter { it.isNotBlank() }.joinToString("\n"))
                    val card = JSONObject()
                    card.put("cardholderName", item.name)
                    card.put("brand", item.network)
                    card.put("number", CardHelpers.digitsOnly(item.number).take(19))
                    val norm = CardHelpers.normalizeExpiry(item.expiry)
                    if (norm.length == 5) {
                        card.put("expMonth", norm.substring(0, 2))
                        card.put("expYear", "20${norm.substring(3, 5)}")
                    }
                    card.put("code", item.cvv)
                    o.put("card", card)
                }
                ItemType.PIN -> {
                    o.put("type", 2)
                    o.put("name", item.label.ifBlank { "PIN" })
                    val bankName = dev.localvault.secure.model.CardBranding.displayIssuerName(item.bankKey).takeIf { it.isNotBlank() }
                    val pinBody = listOfNotNull(
                        bankName?.let { "Bank: $it" },
                        item.pinApp.takeIf { it.isNotBlank() },
                        item.pin.takeIf { it.isNotBlank() }?.let { "PIN: $it" },
                        item.notes.takeIf { it.isNotBlank() },
                    ).joinToString("\n")
                    o.put("notes", pinBody)
                    o.put("secureNote", JSONObject().put("type", 0))
                }
                ItemType.KEY -> {
                    o.put("type", 2)
                    o.put("name", item.label.ifBlank { "Key" })
                    o.put("notes", listOf(item.value, item.notes).filter { it.isNotBlank() }.joinToString("\n\n"))
                    o.put("secureNote", JSONObject().put("type", 0))
                }
                ItemType.NOTE -> {
                    val (t, body) = CardHelpers.noteTitleAndBody(item.text)
                    o.put("type", 2)
                    o.put("name", t)
                    o.put("notes", body)
                    o.put("secureNote", JSONObject().put("type", 0))
                }
            }
            arr.put(o)
        }
        root.put("items", arr)
        return root.toString(2)
    }

    /**
     * Export logins to universal Chrome / Edge / Bitwarden-compatible CSV (RFC 4180 escaped).
     * Metadata columns (site/url/username/notes) neutralize spreadsheet formulas (CWE-1236)
     * while password and totpSecret are left verbatim so imported logins stay functional.
     */
    fun exportLoginsCsv(items: List<VaultItem>): String {
        val sb = StringBuilder()
        sb.append("name,url,username,password,note,totp\n")
        for (item in items) {
            if (item.type != ItemType.LOGIN) continue
            sb.append(
                listOf(
                    csvEscape(neutralizeFormula(item.site)),
                    csvEscape(neutralizeFormula(item.url)),
                    csvEscape(neutralizeFormula(item.username)),
                    csvEscape(item.password),
                    csvEscape(neutralizeFormula(item.notes)),
                    csvEscape(item.totpSecret),
                ).joinToString(",")
            ).append('\n')
        }
        return sb.toString()
    }

    private fun neutralizeFormula(raw: String): String {
        if (raw.isEmpty()) return raw
        val first = raw[0]
        val firstNonWs = raw.firstOrNull { !it.isWhitespace() && it != '\uFEFF' }
        val dangerousLeading = first == '\t' || first == '\r' || first == '\n' || first == '\u000B' || first == '\u000C'
        val dangerousToken = firstNonWs != null && (firstNonWs == '=' || firstNonWs == '+' || firstNonWs == '-' || firstNonWs == '@')
        return if (dangerousLeading || dangerousToken) {
            "'$raw"
        } else {
            raw
        }
    }

    private fun csvEscape(raw: String): String {
        val safe = raw.replace("\r\n", "\n").replace("\r", "\n")
        return if (safe.contains(',') || safe.contains('"') || safe.contains('\n')) {
            "\"${safe.replace("\"", "\"\"")}\""
        } else {
            safe
        }
    }

    private fun JSONObject.optClean(key: String): String = if (isNull(key)) "" else optString(key, "")
}
