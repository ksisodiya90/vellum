package dev.localvault.secure.data

import android.content.Context
import dev.localvault.secure.crypto.BiometricVaultHelper
import dev.localvault.secure.crypto.VaultCrypto
import dev.localvault.secure.crypto.VaultEnvelope
import dev.localvault.secure.model.AppPrefs
import dev.localvault.secure.model.AutoLockOption
import dev.localvault.secure.model.BackdropPreset
import dev.localvault.secure.model.BorderPreset
import dev.localvault.secure.model.CardColorMode
import dev.localvault.secure.model.CardHelpers
import dev.localvault.secure.model.ConflictMode
import dev.localvault.secure.model.DecryptedVaultPayload
import dev.localvault.secure.model.FontPreset
import dev.localvault.secure.model.GlowIntensity
import dev.localvault.secure.model.ItemType
import dev.localvault.secure.model.MergePreview
import dev.localvault.secure.model.SeedPalette
import dev.localvault.secure.model.ShapePreset
import dev.localvault.secure.model.StepUpPinConfig
import dev.localvault.secure.model.ThemeMode
import dev.localvault.secure.model.UiDensity
import dev.localvault.secure.model.UiStyle
import dev.localvault.secure.model.VaultItem
import dev.localvault.secure.model.VaultSortOrder
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.nio.channels.FileChannel
import java.nio.charset.StandardCharsets
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.nio.file.StandardOpenOption
import java.time.Instant
import java.time.OffsetDateTime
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
 * Hardened with file-size cap, JSON nesting depth checks, orphaned temp cleanup,
 * parent directory fsync, zero-overwrite wipe, strict timestamp clamping, and cross-type ID isolation.
 */
class VaultStorage(
    private val vaultFile: File,
    private val prefsFile: File,
) {
    constructor(context: Context) : this(
        vaultFile = File(context.filesDir, "vault.enc.json"),
        prefsFile = File(context.filesDir, "app_prefs.json"),
    )

    companion object {
        internal const val MAX_VAULT_FILE_BYTES = 32L * 1024L * 1024L
        private const val MAX_PREFS_FILE_BYTES = 256L * 1024L
        private const val FUTURE_CLOCK_SKEW_MS = 5L * 60L * 1000L
        private const val STALE_TEMP_MAX_AGE_MS = 5L * 60L * 1000L
    }

    private fun cleanupTempFiles(minAgeMs: Long = 0L) {
        runCatching {
            val parent = vaultFile.parentFile ?: return@runCatching
            val now = System.currentTimeMillis()
            parent.listFiles { f ->
                (f.name.startsWith("${vaultFile.name}.") || f.name.startsWith("${prefsFile.name}.")) &&
                    f.name.endsWith(".tmp") &&
                    (minAgeMs <= 0L || (now - f.lastModified()) >= minAgeMs)
            }?.forEach { runCatching { it.delete() } }
        }
    }

    fun pruneStaleTempFiles(maxAgeMs: Long = STALE_TEMP_MAX_AGE_MS) {
        cleanupTempFiles(minAgeMs = maxAgeMs)
    }

    fun hasVaultFile(): Boolean =
        vaultFile.exists() && vaultFile.length() in 1..MAX_VAULT_FILE_BYTES

    fun loadEnvelopeResult(): EnvelopeLoadResult {
        if (!vaultFile.exists()) return EnvelopeLoadResult.Missing
        if (vaultFile.length() > MAX_VAULT_FILE_BYTES) {
            return EnvelopeLoadResult.Corrupt("Vault file exceeds safe size limit.")
        }
        return try {
            val raw = vaultFile.readText(StandardCharsets.UTF_8)
            EnvelopeLoadResult.Loaded(VaultCrypto.decodeEnvelope(raw))
        } catch (_: JSONException) {
            EnvelopeLoadResult.Corrupt("Vault file format is corrupted.")
        } catch (_: Exception) {
            EnvelopeLoadResult.Corrupt("Unreadable or damaged vault file.")
        }
    }

    fun saveEnvelope(envelope: VaultEnvelope) {
        atomicWrite(vaultFile, VaultCrypto.encodeEnvelope(envelope).toString(2))
        pruneStaleTempFiles()
    }

    fun wipeVaultFileAndKey() {
        BiometricVaultHelper.deleteAllVaultKeys()
        if (vaultFile.exists()) {
            overwriteAndDelete(vaultFile)
        }
        cleanupTempFiles(minAgeMs = 0L)
    }

    private fun overwriteAndDelete(file: File) {
        runCatching {
            val len = file.length()
            if (len in 1..MAX_VAULT_FILE_BYTES) {
                FileOutputStream(file).use { fos ->
                    val zeroes = ByteArray(8192)
                    var remaining = len
                    while (remaining > 0L) {
                        val chunk = minOf(remaining, zeroes.size.toLong()).toInt()
                        fos.write(zeroes, 0, chunk)
                        remaining -= chunk
                    }
                    fos.flush()
                    fos.fd.sync()
                }
            }
        }
        file.delete()
    }

    fun loadPrefs(): AppPrefs {
        if (!prefsFile.exists() || prefsFile.length() > MAX_PREFS_FILE_BYTES) return AppPrefs()
        return try {
            val raw = prefsFile.readText(StandardCharsets.UTF_8)
            VaultCrypto.checkJsonDepth(raw)
            val o = JSONObject(raw)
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
                stepUpFailedAttempts = o.optInt("stepUpFailedAttempts", 0).coerceAtLeast(0),
                stepUpLockoutUntilEpochMs = o.optLong("stepUpLockoutUntilEpochMs", 0L).coerceAtLeast(0L),
                stepUpLockoutUntilElapsedMs = o.optLong("stepUpLockoutUntilElapsedMs", 0L).coerceAtLeast(0L),
                stepUpLockoutBootCount = o.optInt("stepUpLockoutBootCount", -1),
                lastBackupEpochMs = o.optLong("lastBackupEpochMs", 0L).coerceAtLeast(0L),
                sortOrder = VaultSortOrder.entries.firstOrNull { it.name == o.optClean("sortOrder") }
                    ?: VaultSortOrder.FAVORITES_FIRST,
                autofillSavePrompt = o.optBoolean("autofillSavePrompt", true),
                autofillRequireStepUpForCvv = o.optBoolean("autofillRequireStepUpForCvv", true),
                autofillCopyTotp = o.optBoolean("autofillCopyTotp", true),
                uiStyle = UiStyle.fromKey(o.optClean("uiStyle")),
                uiDensity = UiDensity.fromKey(o.optClean("uiDensity")),
                crtMode = o.optBoolean("crtMode", false),
                crtBootAnim = o.optBoolean("crtBootAnim", false),
                showTelemetryStrip = o.optBoolean("showTelemetryStrip", false),
                shapePreset = ShapePreset.fromKey(o.optClean("shapePreset")),
                fontPreset = FontPreset.fromKey(o.optClean("fontPreset")),
                borderPreset = BorderPreset.fromKey(o.optClean("borderPreset")),
                backdropPreset = BackdropPreset.fromKey(o.optClean("backdropPreset")),
                cardColorMode = CardColorMode.fromKey(o.optClean("cardColorMode")),
                glowIntensity = GlowIntensity.fromKey(o.optClean("glowIntensity")),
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
        o.put("stepUpFailedAttempts", prefs.stepUpFailedAttempts)
        o.put("stepUpLockoutUntilEpochMs", prefs.stepUpLockoutUntilEpochMs)
        o.put("stepUpLockoutUntilElapsedMs", prefs.stepUpLockoutUntilElapsedMs)
        o.put("stepUpLockoutBootCount", prefs.stepUpLockoutBootCount)
        o.put("lastBackupEpochMs", prefs.lastBackupEpochMs)
        o.put("sortOrder", prefs.sortOrder.name)
        o.put("autofillSavePrompt", prefs.autofillSavePrompt)
        o.put("autofillRequireStepUpForCvv", prefs.autofillRequireStepUpForCvv)
        o.put("autofillCopyTotp", prefs.autofillCopyTotp)
        o.put("uiStyle", prefs.uiStyle.key)
        o.put("uiDensity", prefs.uiDensity.key)
        o.put("crtMode", prefs.crtMode)
        o.put("crtBootAnim", prefs.crtBootAnim)
        o.put("showTelemetryStrip", prefs.showTelemetryStrip)
        o.put("shapePreset", prefs.shapePreset.key)
        o.put("fontPreset", prefs.fontPreset.key)
        o.put("borderPreset", prefs.borderPreset.key)
        o.put("backdropPreset", prefs.backdropPreset.key)
        o.put("cardColorMode", prefs.cardColorMode.key)
        o.put("glowIntensity", prefs.glowIntensity.key)
        atomicWrite(prefsFile, o.toString(2))
        pruneStaleTempFiles()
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
            pObj.put("version", pinCfg.version)
            root.put("stepUpPin", pObj)
        }
        val arr = JSONArray()
        items.forEach { arr.put(encodeItem(it)) }
        root.put("items", arr)
        return root.toString().toByteArray(StandardCharsets.UTF_8)
    }

    fun decodePayloadBytes(bytes: ByteArray): DecryptedVaultPayload {
        val raw = String(bytes, StandardCharsets.UTF_8)
        VaultCrypto.checkJsonDepth(raw)
        val root = try {
            JSONObject(raw)
        } catch (_: JSONException) {
            throw IllegalArgumentException("Vault payload JSON is malformed.")
        }
        val arr = root.optJSONArray("items") ?: JSONArray()
        val seen = HashSet<String>()
        val items = mutableListOf<VaultItem>()
        for (i in 0 until arr.length()) {
            val rawItem = arr.optJSONObject(i)?.let(::decodeItem) ?: continue
            var candidateId = rawItem.id
            while (!seen.add(candidateId)) {
                candidateId = UUID.randomUUID().toString()
            }
            items.add(if (candidateId == rawItem.id) rawItem else rawItem.copy(id = candidateId))
        }
        val stepUpPin = root.optJSONObject("stepUpPin")?.let { pObj ->
            val salt = pObj.optClean("saltB64")
            val hash = pObj.optClean("hashB64")
            val mem = pObj.optInt("memoryKiB", 16_384)
            val iters = pObj.optInt("iterations", 2)
            val par = pObj.optInt("parallelism", 1)
            val ver = pObj.optInt("version", 1)
            val saltBytes = runCatching { VaultCrypto.decodeB64(salt) }.getOrNull()
            val hashBytes = runCatching { VaultCrypto.decodeB64(hash) }.getOrNull()
            val valid = try {
                saltBytes != null && hashBytes != null &&
                    saltBytes.size in 16..64 && hashBytes.size in 16..64 &&
                    mem in 8_192..98_304 && iters in 1..10 && par in 1..4 &&
                    mem.toLong() * iters.toLong() <= 524_288L && ver in 1..2
            } finally {
                saltBytes?.let { Arrays.fill(it, 0.toByte()) }
                hashBytes?.let { Arrays.fill(it, 0.toByte()) }
            }
            if (valid) {
                StepUpPinConfig(
                    saltB64 = salt,
                    hashB64 = hash,
                    memoryKiB = mem,
                    iterations = iters,
                    parallelism = par,
                    version = ver,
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

    private fun parseComparableEpochMs(ts: String, nowMs: Long = System.currentTimeMillis()): Long {
        if (ts.isBlank()) return 0L
        val parsed = runCatching { Instant.parse(ts).toEpochMilli() }.getOrNull()
            ?: runCatching { OffsetDateTime.parse(ts).toInstant().toEpochMilli() }.getOrNull()
            ?: return 0L
        val maxAllowed = nowMs + FUTURE_CLOCK_SKEW_MS
        return parsed.coerceIn(0L, maxAllowed)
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
        var assignedIds: Int
        var generatedCsvIds: Set<String> = emptySet()

        when {
            InteropCodecs.isLikelyCsv(fileName, rawText) -> {
                val res = InteropCodecs.parseCsvImport(rawText)
                formatLabel = res.formatLabel
                rawIncoming = res.items
                skipped = res.skippedCount
                assignedIds = res.assignedIdCount
                generatedCsvIds = res.generatedIds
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
                VaultCrypto.checkJsonDepth(trimmed)
                val rawArray = try {
                    when {
                        trimmed.startsWith("[") -> JSONArray(trimmed)
                        trimmed.startsWith("{") -> JSONObject(trimmed).optJSONArray("items")
                            ?: throw IllegalArgumentException("Expected an items[] array, Bitwarden JSON, or CSV export.")
                        else -> throw IllegalArgumentException("Unsupported file format.")
                    }
                } catch (_: JSONException) {
                    throw IllegalArgumentException("Malformed JSON file.")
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

        val nowMs = System.currentTimeMillis()
        // For ID-less browser/Chrome CSV logins, match unique existing logins by structured (schemeKind, host, port, username)
        // so re-imports merge cleanly without duplicating, colliding on ports/schemes, or wiping TOTP/history/metadata.
        val matchedIncoming = if (generatedCsvIds.isNotEmpty() && existingItems.isNotEmpty()) {
            data class LoginMatchKey(
                val schemeKind: String,
                val host: String,
                val port: Int,
                val username: String,
            )

            fun loginMatchKey(item: VaultItem): LoginMatchKey? {
                if (item.type != ItemType.LOGIN) return null
                val user = item.username.trim().lowercase(java.util.Locale.ROOT)
                val rawUrl = item.url.trim()
                if (user.isEmpty() || rawUrl.isEmpty()) return null
                val appPkg = dev.localvault.secure.autofill.AutofillMatcher.extractAndroidAppPackage(rawUrl)
                if (appPkg.isNotEmpty()) {
                    return LoginMatchKey(schemeKind = "android", host = appPkg, port = 0, username = user)
                }
                val host = dev.localvault.secure.autofill.AutofillMatcher.normalizeHost(rawUrl)
                if (host.isEmpty()) return null
                val port = if (rawUrl.contains("://")) {
                    val uri = runCatching { java.net.URI(rawUrl) }.getOrNull() ?: return null
                    val scheme = uri.scheme?.lowercase(java.util.Locale.ROOT) ?: return null
                    if (scheme != "http" && scheme != "https") return null
                    when {
                        uri.port <= 0 -> 0
                        scheme == "http" && uri.port == 80 -> 0
                        scheme == "https" && uri.port == 443 -> 0
                        else -> uri.port
                    }
                } else 0
                return LoginMatchKey(schemeKind = "web", host = host, port = port, username = user)
            }

            fun mergePreservingExisting(cur: VaultItem, inc: VaultItem): VaultItem {
                val safeUrl = if (
                    cur.url.trim().startsWith("https://", ignoreCase = true) &&
                    inc.url.trim().startsWith("http://", ignoreCase = true)
                ) cur.url else inc.url.ifBlank { cur.url }
                val updatedHistory = if (cur.password.isNotEmpty() && inc.password != cur.password) {
                    (listOf(cur.password) + cur.passwordHistory).distinct().take(5)
                } else {
                    cur.passwordHistory
                }
                return inc.copy(
                    id = cur.id,
                    createdAt = cur.createdAt,
                    isFavorite = cur.isFavorite,
                    colorKey = cur.colorKey.ifBlank { inc.colorKey },
                    totpSecret = cur.totpSecret.ifBlank { inc.totpSecret },
                    url = safeUrl,
                    notes = inc.notes.ifBlank { cur.notes },
                    passwordHistory = updatedHistory,
                )
            }

            val existingByKey = existingItems.mapNotNull { ex -> loginMatchKey(ex)?.let { it to ex } }
                .groupBy({ it.first }, { it.second })
            val incomingKeyCounts = rawIncoming.asSequence()
                .filter { it.id in generatedCsvIds }
                .mapNotNull { loginMatchKey(it) }
                .groupingBy { it }
                .eachCount()
            val claimedExistingIds = HashSet<String>()
            rawIncoming.map { inc ->
                if (inc.id !in generatedCsvIds) return@map inc
                val key = loginMatchKey(inc) ?: return@map inc
                if ((incomingKeyCounts[key] ?: 0) > 1) return@map inc
                val candidates = existingByKey[key].orEmpty()
                if (candidates.size == 1 && claimedExistingIds.add(candidates.first().id)) {
                    assignedIds = (assignedIds - 1).coerceAtLeast(0)
                    mergePreservingExisting(candidates.first(), inc)
                } else {
                    inc
                }
            }
        } else {
            rawIncoming
        }

        // Deduplicate incoming items by (id, type) using strictly parsed & skew-clamped timestamps.
        val dedupMap = LinkedHashMap<String, VaultItem>()
        for (rawItem in matchedIncoming) {
            val prev = dedupMap[rawItem.id]
            val item = if (prev != null && prev.type != rawItem.type) {
                assignedIds += 1
                rawItem.copy(id = UUID.randomUUID().toString())
            } else rawItem
            val existingPrev = dedupMap[item.id]
            if (existingPrev == null ||
                parseComparableEpochMs(item.updatedAt, nowMs) > parseComparableEpochMs(existingPrev.updatedAt, nowMs)
            ) {
                dedupMap[item.id] = item
            }
        }

        // Prevent cross-type ID collisions against existing vault items (e.g. NOTE overwriting CARD).
        val existingById = existingItems.associateBy { it.id }
        val resolvedIncoming = mutableListOf<VaultItem>()
        var adds = 0
        var updates = 0
        var olderConflicts = 0
        for (item in dedupMap.values) {
            val cur = existingById[item.id]
            if (cur == null) {
                adds += 1
                resolvedIncoming.add(item)
            } else if (cur.type != item.type) {
                assignedIds += 1
                adds += 1
                resolvedIncoming.add(item.copy(id = UUID.randomUUID().toString()))
            } else {
                updates += 1
                if (parseComparableEpochMs(cur.updatedAt, nowMs) > parseComparableEpochMs(item.updatedAt, nowMs)) {
                    olderConflicts += 1
                }
                resolvedIncoming.add(item)
            }
        }

        return MergePreview(
            fileName = fileName,
            sourceFormatLabel = formatLabel,
            sourceEncrypted = sourceEncrypted,
            incomingItems = resolvedIncoming,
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
        val nowMs = System.currentTimeMillis()
        val result = existing.toMutableList()
        val indexById = HashMap<String, Int>(result.size)
        result.forEachIndexed { idx, item -> indexById[item.id] = idx }
        for (item in incoming) {
            val existingIdx = indexById[item.id]
            if (existingIdx != null) {
                val cur = result[existingIdx]
                if (cur.type != item.type) {
                    var freshId = UUID.randomUUID().toString()
                    while (freshId in indexById) freshId = UUID.randomUUID().toString()
                    indexById[freshId] = result.size
                    result.add(item.copy(id = freshId))
                } else if (conflictMode == ConflictMode.OVERWRITE ||
                    parseComparableEpochMs(item.updatedAt, nowMs) > parseComparableEpochMs(cur.updatedAt, nowMs)
                ) {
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
                id = "sample-card-primary",
                type = ItemType.CARD,
                createdAt = now,
                updatedAt = now,
                isFavorite = true,
                colorKey = "cobalt",
                nickname = "Travel Rewards (Sample)",
                network = "Credit",
                number = "9001 2345 6789 0129", // Luhn-valid synthetic non-brand number
                last4 = "0129",
                expiry = "08/29",
                cvv = "412",
                pin = "7391",
                bankKey = "Northstar Bank",
                cardTier = "travel",
                name = "Aarav Mehta",
                billDate = "5",
                dueDate = "25",
                notes = "Dummy test card · Domestic lounge 2x/quarter",
            ),
            VaultItem(
                id = "sample-card-debit",
                type = ItemType.CARD,
                createdAt = now,
                updatedAt = now,
                colorKey = "lagoon",
                nickname = "Everyday Debit (Sample)",
                network = "Debit",
                number = "9002 3456 7890 1230", // Luhn-valid synthetic non-brand number
                last4 = "1230",
                expiry = soonExp,
                cvv = "789",
                bankKey = "Harbor Bank",
                cardTier = "standard",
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
                id = "sample-pin-bank",
                type = ItemType.PIN,
                createdAt = now,
                updatedAt = now,
                isFavorite = true,
                colorKey = "sunset",
                label = "Bank PIN (Sample)",
                pinApp = "Primary Checking · 6-digit",
                pin = "482916",
                bankKey = "Harbor Bank",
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
            } catch (_: AtomicMoveNotSupportedException) {
                Files.move(tmp.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING)
            }
            runCatching {
                FileChannel.open(parent.toPath(), StandardOpenOption.READ).use { it.force(true) }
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
                val numberDigits = CardHelpers.digitsOnly(obj.optClean("number")).take(19)
                val network = obj.optClean("network").trim().ifEmpty { CardHelpers.detectCardNetwork(numberDigits) }
                val last4 = CardHelpers.digitsOnly(obj.optClean("last4")).takeLast(4).ifEmpty { numberDigits.takeLast(4) }
                val rawExpiry = obj.optClean("expiry").trim().take(64)
                VaultItem(
                    id = id, type = ItemType.CARD, createdAt = createdAt, updatedAt = updatedAt, isFavorite = isFav, colorKey = colorKey,
                    nickname = obj.optClean("nickname").trim(),
                    network = network, last4 = last4,
                    number = if (numberDigits.isNotEmpty()) CardHelpers.formatCardFours(numberDigits) else obj.optClean("number").trim().take(24),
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
