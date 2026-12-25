package dev.localvault.secure.data

import android.content.Context
import dev.localvault.secure.crypto.BiometricVaultHelper
import dev.localvault.secure.crypto.VaultCrypto
import dev.localvault.secure.crypto.VaultEnvelope
import dev.localvault.secure.model.AppPrefs
import dev.localvault.secure.model.AutoLockOption
import dev.localvault.secure.model.CardHelpers
import dev.localvault.secure.model.ConflictMode
import dev.localvault.secure.model.DecryptedVaultPayload
import dev.localvault.secure.model.ItemType
import dev.localvault.secure.model.MergePreview
import dev.localvault.secure.model.SeedPalette
import dev.localvault.secure.model.StepUpPinConfig
import dev.localvault.secure.model.ThemeMode
import dev.localvault.secure.model.VaultItem
import dev.localvault.secure.model.VaultSortOrder
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.time.Instant
import java.time.YearMonth
import java.util.Arrays
import java.util.UUID

sealed interface EnvelopeLoadResult {
    data object Missing : EnvelopeLoadResult
    data class Loaded(val envelope: VaultEnvelope) : EnvelopeLoadResult
    data class Corrupt(val reason: String) : EnvelopeLoadResult
}

/**
 * Atomic file repository separating:
 *  - vault.enc.json (AES-256-GCM encrypted envelope; zero plaintext items/titles/counts)
 *  - app_prefs.json (non-secret UI theme, FLAG_SECURE, auto-lock, lockout counters, lastBackupEpochMs)
 *
 * Fixes C3 (unique temp file + fd.sync() + ATOMIC_MOVE), H1 (sealed Corrupt result),
 * M1 (optCleanString avoiding literal "null"), M10 (dedup preview + ConflictMode), L1 (dedup IDs).
 */
class VaultStorage(
    private val vaultFile: File,
    private val prefsFile: File,
) {
    constructor(context: Context) : this(
        vaultFile = File(context.filesDir, "vault.enc.json"),
        prefsFile = File(context.filesDir, "app_prefs.json"),
    )

    fun loadEnvelopeResult(): EnvelopeLoadResult {
        if (!vaultFile.exists()) return EnvelopeLoadResult.Missing
        return try {
            val raw = vaultFile.readText(StandardCharsets.UTF_8)
            EnvelopeLoadResult.Loaded(VaultCrypto.decodeEnvelope(raw))
        } catch (e: Exception) {
            EnvelopeLoadResult.Corrupt(e.message ?: "Unreadable or damaged vault file")
        }
    }

    fun saveEnvelope(envelope: VaultEnvelope) {
        atomicWrite(vaultFile, VaultCrypto.encodeEnvelope(envelope).toString(2))
    }

    fun wipeVaultFileAndKey() {
        BiometricVaultHelper.deleteKey()
        vaultFile.delete()
        vaultFile.parentFile?.listFiles { f -> f.name.startsWith("${vaultFile.name}.") && f.name.endsWith(".tmp") }
            ?.forEach { it.delete() }
    }

    fun wipeAllData() {
        wipeVaultFileAndKey()
        val prefs = loadPrefs()
        savePrefs(prefs.copy(failedAttempts = 0, lockoutUntilEpochMs = 0L, lockoutUntilElapsedMs = 0L))
    }

    fun loadPrefs(): AppPrefs {
        if (!prefsFile.exists()) return AppPrefs()
        return try {
            val o = JSONObject(prefsFile.readText(StandardCharsets.UTF_8))
            AppPrefs(
                theme = ThemeMode.fromKey(o.optClean("theme")),
                palette = SeedPalette.fromKey(o.optClean("palette")),
                dynamicColor = o.optBoolean("dynamicColor", false),
                blockScreenshots = o.optBoolean("blockScreenshots", true),
                clipboardClear = o.optBoolean("clipboardClear", true),
                clipboardTimeoutSec = o.optInt("clipboardTimeoutSec", 45).coerceIn(15, 120),
                autoLock = AutoLockOption.fromKey(o.optClean("autoLock")),
                wipeOnMaxFailures = o.optBoolean("wipeOnMaxFailures", false),
                failedAttempts = o.optInt("failedAttempts", 0).coerceAtLeast(0),
                lockoutUntilEpochMs = o.optLong("lockoutUntilEpochMs", 0L).coerceAtLeast(0L),
                lockoutUntilElapsedMs = o.optLong("lockoutUntilElapsedMs", 0L).coerceAtLeast(0L),
                lockoutBootCount = o.optInt("lockoutBootCount", -1),
                lastBackupEpochMs = o.optLong("lastBackupEpochMs", 0L).coerceAtLeast(0L),
                sortOrder = VaultSortOrder.entries.firstOrNull { it.name == o.optClean("sortOrder") }
                    ?: VaultSortOrder.FAVORITES_FIRST,
            )
        } catch (_: Exception) {
            AppPrefs()
        }
    }

    fun savePrefs(prefs: AppPrefs) {
        val o = JSONObject()
        o.put("theme", prefs.theme.key)
        o.put("palette", prefs.palette.key)
        o.put("dynamicColor", prefs.dynamicColor)
        o.put("blockScreenshots", prefs.blockScreenshots)
        o.put("clipboardClear", prefs.clipboardClear)
        o.put("clipboardTimeoutSec", prefs.clipboardTimeoutSec)
        o.put("autoLock", prefs.autoLock.key)
        o.put("wipeOnMaxFailures", prefs.wipeOnMaxFailures)
        o.put("failedAttempts", prefs.failedAttempts)
        o.put("lockoutUntilEpochMs", prefs.lockoutUntilEpochMs)
        o.put("lockoutUntilElapsedMs", prefs.lockoutUntilElapsedMs)
        o.put("lockoutBootCount", prefs.lockoutBootCount)
        o.put("lastBackupEpochMs", prefs.lastBackupEpochMs)
        o.put("sortOrder", prefs.sortOrder.name)
        atomicWrite(prefsFile, o.toString(2))
    }

    fun encodePayloadBytes(items: List<VaultItem>, stepUpPin: StepUpPinConfig? = null): ByteArray {
        val root = JSONObject()
        root.put("version", 1)
        root.put("updatedAt", Instant.now().toString())
        stepUpPin?.let { pinCfg ->
            val pObj = JSONObject()
            pObj.put("saltB64", pinCfg.saltB64)
            pObj.put("hashB64", pinCfg.hashB64)
            pObj.put("memoryKiB", pinCfg.memoryKiB)
            pObj.put("iterations", pinCfg.iterations)
            pObj.put("parallelism", pinCfg.parallelism)
            root.put("stepUpPin", pObj)
        }
        val arr = JSONArray()
        items.forEach { arr.put(encodeItem(it)) }
        root.put("items", arr)
        return root.toString().toByteArray(StandardCharsets.UTF_8)
    }

    fun decodePayloadBytes(bytes: ByteArray): DecryptedVaultPayload {
        val root = JSONObject(String(bytes, StandardCharsets.UTF_8))
        val arr = root.optJSONArray("items") ?: JSONArray()
        val seen = HashSet<String>()
        val items = mutableListOf<VaultItem>()
        for (i in 0 until arr.length()) {
            val raw = arr.optJSONObject(i)?.let(::decodeItem) ?: continue
            // Deduplicate IDs to prevent LazyColumn key crash (L1)
            val safeItem = if (seen.add(raw.id)) raw else raw.copy(id = UUID.randomUUID().toString()).also { seen.add(it.id) }
            items.add(safeItem)
        }
        val stepUpPin = root.optJSONObject("stepUpPin")?.let { pObj ->
            val salt = pObj.optClean("saltB64")
            val hash = pObj.optClean("hashB64")
            if (salt.isNotBlank() && hash.isNotBlank()) {
                StepUpPinConfig(
                    saltB64 = salt,
                    hashB64 = hash,
                    memoryKiB = pObj.optInt("memoryKiB", 16_384),
                    iterations = pObj.optInt("iterations", 2),
                    parallelism = pObj.optInt("parallelism", 1),
                )
            } else null
        }
        return DecryptedVaultPayload(
            version = root.optInt("version", 1),
            updatedAt = root.optClean("updatedAt").ifEmpty { Instant.now().toString() },
            items = items,
            stepUpPin = stepUpPin,
        )
    }

    fun exportEncryptedBackup(
        items: List<VaultItem>,
        backupPassphrase: CharArray,
        stepUpPin: StepUpPinConfig? = null,
    ): String {
        val plain = encodePayloadBytes(items, stepUpPin)
        var dek: ByteArray? = null
        return try {
            val (env, createdDek) = VaultCrypto.createEnvelope(backupPassphrase, plain)
            dek = createdDek
            VaultCrypto.encodeEnvelope(env).toString(2)
        } finally {
            Arrays.fill(plain, 0.toByte())
            dek?.let { Arrays.fill(it, 0.toByte()) }
        }
    }

    fun exportPlainJson(items: List<VaultItem>): String {
        val root = JSONObject()
        root.put("version", 1)
        root.put("exportedAt", Instant.now().toString())
        root.put("warning", "UNENCRYPTED PLAINTEXT BACKUP — delete immediately after moving.")
        val arr = JSONArray()
        items.forEach { arr.put(encodeItem(it)) }
        root.put("items", arr)
        return root.toString(2)
    }

    fun decryptEncryptedBackup(rawJson: String, backupPassphrase: CharArray): ByteArray {
        val env = VaultCrypto.decodeEnvelope(rawJson)
        val (dek, plaintext) = VaultCrypto.unlockWithPassphrase(env, backupPassphrase)
        Arrays.fill(dek, 0.toByte())
        return plaintext
    }

    /** Auto-detects SecureVault JSON, Bitwarden JSON, and Chrome/Edge/Firefox/1Password/KeePassXC CSV. */
    fun parseAnyImportPreview(
        fileName: String,
        rawText: String,
        existingItems: List<VaultItem>,
        sourceEncrypted: Boolean = false,
    ): MergePreview {
        val formatLabel: String
        val rawIncoming: List<VaultItem>
        val skipped: Int
        val assignedIds: Int

        when {
            InteropCodecs.isLikelyCsv(fileName, rawText) -> {
                val res = InteropCodecs.parseCsvImport(rawText)
                formatLabel = res.formatLabel
                rawIncoming = res.items
                skipped = res.skippedCount
                assignedIds = res.assignedIdCount
            }
            InteropCodecs.isBitwardenJson(rawText) -> {
                val res = InteropCodecs.parseBitwardenJson(rawText)
                formatLabel = res.formatLabel
                rawIncoming = res.items
                skipped = res.skippedCount
                assignedIds = res.assignedIdCount
            }
            else -> {
                val trimmed = rawText.removePrefix("\uFEFF").trim()
                val rawArray = when {
                    trimmed.startsWith("[") -> JSONArray(trimmed)
                    trimmed.startsWith("{") -> JSONObject(trimmed).optJSONArray("items")
                        ?: throw IllegalArgumentException("Expected an items[] array, Bitwarden JSON, or CSV export.")
                    else -> throw IllegalArgumentException("Unsupported file format.")
                }
                val parsed = mutableListOf<VaultItem>()
                var s = 0
                var a = 0
                for (i in 0 until rawArray.length()) {
                    val obj = rawArray.optJSONObject(i)
                    if (obj == null) { s += 1; continue }
                    val hadId = obj.optClean("id").trim().isNotEmpty()
                    val item = decodeItem(obj)
                    if (item == null) { s += 1; continue }
                    if (!hadId) a += 1
                    parsed.add(item)
                }
                if (parsed.isEmpty()) throw IllegalArgumentException("No valid vault items found.")
                formatLabel = if (sourceEncrypted) "Vellum encrypted" else "Vellum JSON"
                rawIncoming = parsed
                skipped = s
                assignedIds = a
            }
        }

        // Deduplicate incoming items by ID (keep latest updatedAt) so preview counts match actual merge (M10)
        val dedupMap = LinkedHashMap<String, VaultItem>()
        for (item in rawIncoming) {
            val prev = dedupMap[item.id]
            if (prev == null || item.updatedAt >= prev.updatedAt) dedupMap[item.id] = item
        }
        val incoming = dedupMap.values.toList()

        val existingById = existingItems.associateBy { it.id }
        var adds = 0
        var updates = 0
        var olderConflicts = 0
        for (item in incoming) {
            val cur = existingById[item.id]
            if (cur == null) adds += 1
            else {
                updates += 1
                if (cur.updatedAt > item.updatedAt) olderConflicts += 1
            }
        }

        return MergePreview(
            fileName = fileName,
            sourceFormatLabel = formatLabel,
            sourceEncrypted = sourceEncrypted,
            incomingItems = incoming,
            addCount = adds,
            updateCount = updates,
            olderConflictCount = olderConflicts,
            skippedCount = skipped,
            assignedIdCount = assignedIds,
        )
    }

    fun mergeById(
        existing: List<VaultItem>,
        incoming: List<VaultItem>,
        conflictMode: ConflictMode = ConflictMode.KEEP_NEWER,
    ): List<VaultItem> {
        val result = existing.toMutableList()
        val indexById = HashMap<String, Int>(result.size)
        result.forEachIndexed { idx, item -> indexById[item.id] = idx }
        for (item in incoming) {
            val existingIdx = indexById[item.id]
            if (existingIdx != null) {
                val cur = result[existingIdx]
                if (conflictMode == ConflictMode.OVERWRITE || item.updatedAt >= cur.updatedAt) {
                    result[existingIdx] = item
                }
            } else {
                indexById[item.id] = result.size
                result.add(item)
            }
        }
        return result
    }

    fun computeLockoutDelayMs(failedAttempts: Int): Long = when {
        failedAttempts < 5 -> 0L
        failedAttempts == 5 -> 5_000L
        failedAttempts == 6 -> 15_000L
        failedAttempts == 7 -> 30_000L
        failedAttempts == 8 -> 60_000L
        else -> 300_000L
    }

    fun sampleItems(): List<VaultItem> {
        val now = Instant.now().toString()
        val nextMonth = YearMonth.now().plusMonths(1)
        val soonExp = "%02d/%02d".format(nextMonth.monthValue, nextMonth.year % 100)
        return listOf(
            VaultItem(
                id = "sample-card-visa",
                type = ItemType.CARD,
                createdAt = now,
                updatedAt = now,
                isFavorite = true,
                colorKey = "cobalt",
                nickname = "Regalia Gold (Sample)",
                network = "Visa",
                number = "4532 0151 1283 0366", // Luhn-valid Visa
                last4 = "0366",
                expiry = "08/29",
                cvv = "412",
                pin = "7391",
                bankKey = "hdfc",
                cardTier = "signature",
                name = "Aarav Mehta",
                billDate = "5",
                dueDate = "25",
                notes = "Dummy test card · Domestic lounge 2x/quarter",
            ),
            VaultItem(
                id = "sample-card-rupay",
                type = ItemType.CARD,
                createdAt = now,
                updatedAt = now,
                colorKey = "lagoon",
                nickname = "SBI RuPay Select (Sample)",
                network = "RuPay",
                number = "6070 9311 4520 8847", // Luhn-valid RuPay test number
                last4 = "8847",
                expiry = soonExp,
                cvv = "789",
                bankKey = "sbi",
                cardTier = "select",
                name = "Aarav Mehta",
                billDate = "12",
                dueDate = "2",
                notes = "Expiring soon example · Auto-bill enabled",
            ),
            VaultItem(
                id = "sample-login-bank",
                type = ItemType.LOGIN,
                createdAt = now,
                updatedAt = now,
                isFavorite = true,
                colorKey = "berry",
                site = "Example Banking (Sample)",
                url = "https://example-bank.test",
                username = "aarav@example.test",
                password = "K9!mP2#qR7@vX4\$nL8&z",
                totpSecret = "JBSWY3DPEHPK3PXP",
                notes = "Includes live demo 2FA TOTP code",
            ),
            VaultItem(
                id = "sample-pin-upi",
                type = ItemType.PIN,
                createdAt = now,
                updatedAt = now,
                isFavorite = true,
                colorKey = "sunset",
                label = "UPI PIN (Sample)",
                pinApp = "ICICI Bank · 6-digit UPI",
                pin = "482916",
                bankKey = "icici",
                notes = "Dummy PIN · Requires re-auth to reveal or copy",
            ),
            VaultItem(
                id = "sample-key-dev",
                type = ItemType.KEY,
                createdAt = now,
                updatedAt = now,
                colorKey = "mango",
                label = "Recovery Codes (Sample)",
                value = "ABCD-1234-EFGH-5678",
                notes = "Single-use backup code",
            ),
            VaultItem(
                id = "sample-note-wifi",
                type = ItemType.NOTE,
                createdAt = now,
                updatedAt = now,
                colorKey = "mint",
                text = "Guest Wi-Fi (Sample)\nSSID: CedarGuest_5G\nPass: lantern-48-rain",
            ),
        )
    }

    private fun atomicWrite(target: File, content: String) {
        val parent = target.parentFile ?: error("Missing parent directory for ${target.name}")
        if (!parent.exists()) parent.mkdirs()
        val tmp = File.createTempFile("${target.name}.", ".tmp", parent)
        try {
            FileOutputStream(tmp).use { fos ->
                fos.write(content.toByteArray(StandardCharsets.UTF_8))
                fos.flush()
                fos.fd.sync()
            }
            try {
                Files.move(tmp.toPath(), target.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
            } catch (_: Exception) {
                Files.move(tmp.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING)
            }
        } catch (t: Throwable) {
            tmp.delete()
            throw t
        }
    }

    private fun encodeItem(item: VaultItem): JSONObject {
        val obj = JSONObject()
        obj.put("id", item.id)
        obj.put("type", item.type.key)
        obj.put("createdAt", item.createdAt)
        obj.put("updatedAt", item.updatedAt)
        obj.put("isFavorite", item.isFavorite)
        if (item.colorKey.isNotBlank()) obj.put("colorKey", item.colorKey)
        when (item.type) {
            ItemType.CARD -> {
                obj.put("nickname", item.nickname)
                obj.put("network", item.network)
                obj.put("last4", item.last4)
                obj.put("number", item.number)
                obj.put("expiry", item.expiry)
                obj.put("cvv", item.cvv)
                obj.put("pin", item.pin)
                if (item.bankKey.isNotBlank()) obj.put("bankKey", item.bankKey)
                if (item.cardTier.isNotBlank()) obj.put("cardTier", item.cardTier)
                obj.put("name", item.name)
                obj.put("billDate", item.billDate)
                obj.put("dueDate", item.dueDate)
                obj.put("notes", item.notes)
            }
            ItemType.LOGIN -> {
                obj.put("site", item.site)
                obj.put("url", item.url)
                obj.put("username", item.username)
                obj.put("password", item.password)
                obj.put("totpSecret", item.totpSecret)
                if (item.passwordHistory.isNotEmpty()) {
                    val hist = JSONArray()
                    item.passwordHistory.take(5).forEach { hist.put(it) }
                    obj.put("passwordHistory", hist)
                }
                obj.put("notes", item.notes)
            }
            ItemType.PIN -> {
                obj.put("label", item.label)
                obj.put("pinApp", item.pinApp)
                obj.put("pin", item.pin)
                if (item.bankKey.isNotBlank()) obj.put("bankKey", item.bankKey)
                obj.put("notes", item.notes)
            }
            ItemType.KEY -> {
                obj.put("label", item.label)
                obj.put("value", item.value)
                obj.put("notes", item.notes)
            }
            ItemType.NOTE -> obj.put("text", item.text)
        }
        return obj
    }

    private fun decodeItem(obj: JSONObject): VaultItem? {
        val type = ItemType.fromKey(obj.optClean("type")) ?: return null
        val now = Instant.now().toString()
        val id = obj.optClean("id").trim().ifEmpty { UUID.randomUUID().toString() }
        val createdAt = obj.optClean("createdAt").ifEmpty { now }
        val updatedAt = obj.optClean("updatedAt").ifEmpty { now }
        val isFav = obj.optBoolean("isFavorite", false)
        val colorKey = obj.optClean("colorKey").trim()

        return when (type) {
            ItemType.CARD -> {
                val numberDigits = CardHelpers.digitsOnly(obj.optClean("number"))
                val network = obj.optClean("network").trim().ifEmpty { CardHelpers.detectCardNetwork(numberDigits) }
                val last4 = CardHelpers.digitsOnly(obj.optClean("last4")).takeLast(4).ifEmpty { numberDigits.takeLast(4) }
                val rawExpiry = obj.optClean("expiry").trim()
                VaultItem(
                    id = id, type = ItemType.CARD, createdAt = createdAt, updatedAt = updatedAt, isFavorite = isFav, colorKey = colorKey,
                    nickname = obj.optClean("nickname").trim(),
                    network = network, last4 = last4,
                    number = if (numberDigits.isNotEmpty()) CardHelpers.formatCardFours(numberDigits) else obj.optClean("number").trim(),
                    expiry = CardHelpers.normalizeExpiry(rawExpiry).ifEmpty { rawExpiry },
                    cvv = CardHelpers.digitsOnly(obj.optClean("cvv")).take(4),
                    pin = CardHelpers.digitsOnly(obj.optClean("pin")).take(6),
                    bankKey = obj.optClean("bankKey").trim(),
                    cardTier = obj.optClean("cardTier").trim(),
                    name = obj.optClean("name").trim(),
                    billDate = obj.optClean("billDate").trim(),
                    dueDate = obj.optClean("dueDate").trim(),
                    notes = obj.optClean("notes").trim(),
                )
            }
            ItemType.LOGIN -> {
                val histArr = obj.optJSONArray("passwordHistory")
                val hist = mutableListOf<String>()
                if (histArr != null) {
                    for (i in 0 until minOf(histArr.length(), 5)) {
                        histArr.optString(i)?.takeIf { it.isNotEmpty() && !histArr.isNull(i) }?.let(hist::add)
                    }
                }
                VaultItem(
                    id = id, type = ItemType.LOGIN, createdAt = createdAt, updatedAt = updatedAt, isFavorite = isFav, colorKey = colorKey,
                    site = obj.optClean("site").trim(),
                    url = obj.optClean("url").trim(),
                    username = obj.optClean("username").trim(),
                    password = obj.optClean("password"),
                    totpSecret = obj.optClean("totpSecret").trim(),
                    passwordHistory = hist,
                    notes = obj.optClean("notes").trim(),
                )
            }
            ItemType.PIN -> VaultItem(
                id = id, type = ItemType.PIN, createdAt = createdAt, updatedAt = updatedAt, isFavorite = isFav, colorKey = colorKey,
                label = obj.optClean("label").trim(),
                pinApp = obj.optClean("pinApp").trim(),
                pin = CardHelpers.digitsOnly(obj.optClean("pin")).take(12),
                bankKey = obj.optClean("bankKey").trim(),
                notes = obj.optClean("notes").trim(),
            )
            ItemType.KEY -> VaultItem(
                id = id, type = ItemType.KEY, createdAt = createdAt, updatedAt = updatedAt, isFavorite = isFav, colorKey = colorKey,
                label = obj.optClean("label").trim(),
                value = obj.optClean("value"),
                notes = obj.optClean("notes").trim(),
            )
            ItemType.NOTE -> {
                val title = obj.optClean("title").trim()
                val rawBody = when {
                    obj.has("text") -> obj.optClean("text")
                    obj.has("content") -> obj.optClean("content")
                    else -> obj.optClean("notes")
                }
                val text = if (title.isNotEmpty() && !rawBody.startsWith(title)) "$title\n$rawBody" else rawBody
                VaultItem(id = id, type = ItemType.NOTE, createdAt = createdAt, updatedAt = updatedAt, isFavorite = isFav, colorKey = colorKey, text = text)
            }
        }
    }

    private fun JSONObject.optClean(key: String): String = if (isNull(key)) "" else optString(key, "")
}
