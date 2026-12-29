package dev.localvault.secure

import android.app.Application
import android.os.SystemClock
import android.provider.Settings
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import dev.localvault.secure.autofill.VaultCoordination
import dev.localvault.secure.autofill.VaultEnvelopeRevision
import dev.localvault.secure.clipboard.VaultClipboardManager
import dev.localvault.secure.crypto.BIO_KEY_ALIAS
import dev.localvault.secure.crypto.BiometricCapability
import dev.localvault.secure.crypto.BiometricResult
import dev.localvault.secure.crypto.BiometricVaultHelper
import dev.localvault.secure.crypto.DevicePosture
import dev.localvault.secure.crypto.PayloadDecryptionException
import dev.localvault.secure.crypto.SecurityAudit
import dev.localvault.secure.crypto.VaultCrypto
import dev.localvault.secure.crypto.VaultEnvelope
import dev.localvault.secure.data.EnvelopeLoadResult
import dev.localvault.secure.data.InteropCodecs
import dev.localvault.secure.data.VaultStorage
import dev.localvault.secure.model.AppPrefs
import dev.localvault.secure.model.ConflictMode
import dev.localvault.secure.model.ExportFormat
import dev.localvault.secure.model.MergePreview
import dev.localvault.secure.model.StepUpPinConfig
import dev.localvault.secure.model.VaultItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.util.Arrays
import java.util.concurrent.atomic.AtomicLong
import javax.crypto.AEADBadTagException

sealed interface VaultLoadState {
    data object Loading : VaultLoadState
    data object NeedsOnboarding : VaultLoadState
    data class Corrupt(val reason: String) : VaultLoadState
    data object Locked : VaultLoadState
    data object Unlocked : VaultLoadState
}

data class VaultUiState(
    val loadState: VaultLoadState = VaultLoadState.Loading,
    val prefs: AppPrefs = AppPrefs(),
    val items: List<VaultItem> = emptyList(),
    val biometricEnrolled: Boolean = false,
    val biometricReady: Boolean = false,
    val bioInvalidatedNotice: Boolean = false,
    val hasStepUpPin: Boolean = false,
    val revealedSecrets: Map<String, Long> = emptyMap(), // secretKey -> elapsedRealtime deadline
    val activePeekCount: Int = 0, // local inline/editor peeks forcing FLAG_SECURE while active
    val stepUpBusy: Boolean = false,
    val stepUpError: String? = null,
    val authBusy: Boolean = false,
    val dialogBusy: Boolean = false,
    val authError: String? = null,
    val dialogError: String? = null,
    val mergePreview: MergePreview? = null,
    val importError: String? = null,
    val posture: DevicePosture = DevicePosture(false, false, dev.localvault.secure.crypto.KeySecurityLevel.UNKNOWN, false),
)

/**
 * Hardened session ViewModel:
 * - Process-wide VaultCoordination mutexes + revision tracking prevent cross-activity races (H3).
 * - Atomic sessionGeneration + dekGeneration + authoritative encoding prevent DEK-rotation races.
 * - Master passphrase re-auth gates encrypted backup creation and shares lockout/auto-wipe.
 * - Step-Up PIN lockout persists across lock/unlock/process kill in AppPrefs.
 * - Active background auto-lock coroutine zeroizes DEK & staged exports even if app never resumes.
 * - Shared VaultClipboardManager enforces consistent marker/timer clearing across app & autofill.
 */
class VaultViewModel(application: Application) : AndroidViewModel(application) {
    val storage = VaultStorage(application)
    val clipboard = VaultClipboardManager.shared(application)

    private val vaultMutex get() = VaultCoordination.vaultMutex
    private val prefsMutex get() = VaultCoordination.prefsMutex
    private val sessionGeneration = AtomicLong(0L)
    private val dekGeneration = AtomicLong(0L)

    @Volatile private var envelope: VaultEnvelope? = null
    @Volatile private var activeDek: ByteArray? = null
    @Volatile private var latestItems: List<VaultItem> = emptyList()
    @Volatile private var stepUpPinConfig: StepUpPinConfig? = null

    private var lastBackgroundElapsedMs: Long = 0L
    private var suppressAutoLockOnce: Boolean = false
    private var suppressAutoLockDeadlineElapsedMs: Long = 0L
    private var backgroundedForSaf: Boolean = false
    private var autoLockJob: Job? = null
    private var undoExpiryJob: Job? = null
    @Volatile private var lastSeenEnvelopeRev: Long = VaultEnvelopeRevision.current()

    // One-shot master-auth grant required before creating an encrypted backup export.
    @Volatile private var encryptedExportAuthDeadlineElapsedMs: Long = 0L
    @Volatile private var stagedExportBytes: ByteArray? = null
    @Volatile var stagedExportFormat: ExportFormat = ExportFormat.SECURE_VAULT_ENC
        private set
    @Volatile private var pendingEncryptedImportRaw: Pair<String, String>? = null
    @Volatile private var lastDeletedItem: VaultItem? = null

    private val _ui = MutableStateFlow(VaultUiState())
    val ui: StateFlow<VaultUiState> = _ui.asStateFlow()

    init {
        val loadedPrefs = normalizeLockoutOnBoot(storage.loadPrefs())
        val envResult = storage.loadEnvelopeResult()
        val bioReady = BiometricVaultHelper.capability(application) == BiometricCapability.READY

        val initialState = when (envResult) {
            EnvelopeLoadResult.Missing -> VaultLoadState.NeedsOnboarding
            is EnvelopeLoadResult.Corrupt -> VaultLoadState.Corrupt(envResult.reason)
            is EnvelopeLoadResult.Loaded -> {
                envelope = envResult.envelope
                VaultLoadState.Locked
            }
        }
        _ui.value = VaultUiState(
            loadState = initialState,
            prefs = loadedPrefs,
            biometricEnrolled = envelope?.biometricSlot != null,
            biometricReady = bioReady,
        )
        refreshDevicePosture()
    }

    private fun bumpEnvelopeRev() {
        VaultEnvelopeRevision.bump()
        lastSeenEnvelopeRev = VaultEnvelopeRevision.current()
    }

    private fun currentBootCount(): Int = runCatching {
        Settings.Global.getInt(getApplication<Application>().contentResolver, Settings.Global.BOOT_COUNT)
    }.getOrDefault(-1)

    private fun normalizeLockoutOnBoot(p: AppPrefs): AppPrefs {
        val boot = currentBootCount()
        var out = p
        if (boot != -1 && out.lockoutBootCount != -1 && boot != out.lockoutBootCount) {
            out = out.copy(lockoutUntilElapsedMs = 0L, lockoutBootCount = boot)
        }
        if (boot != -1 && out.stepUpLockoutBootCount != -1 && boot != out.stepUpLockoutBootCount) {
            out = out.copy(stepUpLockoutUntilElapsedMs = 0L, stepUpLockoutBootCount = boot)
        }
        return out
    }

    fun remainingLockoutMs(): Long {
        val p = _ui.value.prefs
        val byEpoch = (p.lockoutUntilEpochMs - System.currentTimeMillis()).coerceAtLeast(0L)
        val byElapsed = if (p.lockoutUntilElapsedMs > 0L) {
            (p.lockoutUntilElapsedMs - SystemClock.elapsedRealtime()).coerceAtLeast(0L)
        } else 0L
        return maxOf(byEpoch, byElapsed)
    }

    fun remainingStepUpLockoutMs(): Long {
        val p = _ui.value.prefs
        val byEpoch = (p.stepUpLockoutUntilEpochMs - System.currentTimeMillis()).coerceAtLeast(0L)
        val byElapsed = if (p.stepUpLockoutUntilElapsedMs > 0L) {
            (p.stepUpLockoutUntilElapsedMs - SystemClock.elapsedRealtime()).coerceAtLeast(0L)
        } else 0L
        return maxOf(byEpoch, byElapsed)
    }

    fun onPeekChanged(active: Boolean) {
        _ui.update { st ->
            val next = if (active) st.activePeekCount + 1 else (st.activePeekCount - 1).coerceAtLeast(0)
            if (next == st.activePeekCount) st else st.copy(activePeekCount = next)
        }
    }

    fun refreshDevicePosture() {
        viewModelScope.launch(Dispatchers.IO) {
            val posture = SecurityAudit.inspectDevice(getApplication())
            _ui.update { it.copy(posture = posture, biometricReady = posture.biometricReady) }
        }
    }

    fun updatePrefs(transform: (AppPrefs) -> AppPrefs) {
        viewModelScope.launch(Dispatchers.IO + NonCancellable) {
            val next = prefsMutex.withLock {
                val updated = transform(storage.loadPrefs())
                storage.savePrefs(updated)
                updated
            }
            _ui.update { it.copy(prefs = next) }
            if (!next.clipboardClear) clipboard.onAutoClearSettingChanged(false)
        }
    }

    private suspend fun savePrefsLocked(transform: (AppPrefs) -> AppPrefs): AppPrefs {
        val next = prefsMutex.withLock {
            val updated = transform(storage.loadPrefs())
            storage.savePrefs(updated)
            updated
        }
        _ui.update { it.copy(prefs = next) }
        return next
    }

    private suspend fun recordMasterFailureSync(): Pair<Boolean, String> {
        val p = savePrefsLocked { cur ->
            val nextFail = cur.failedAttempts + 1
            val delayMs = storage.computeLockoutDelayMs(nextFail)
            cur.copy(
                failedAttempts = nextFail,
                lockoutUntilEpochMs = if (delayMs > 0) System.currentTimeMillis() + delayMs else 0L,
                lockoutUntilElapsedMs = if (delayMs > 0) SystemClock.elapsedRealtime() + delayMs else 0L,
                lockoutBootCount = currentBootCount(),
            )
        }
        bumpEnvelopeRev()
        if (p.wipeOnMaxFailures && p.failedAttempts >= 10) {
            withContext(Dispatchers.Main) {
                wipeAndReset("Vault wiped after 10 failed attempts.")
            }
            return true to "Vault wiped after 10 failed attempts."
        }
        val rem = remainingLockoutMs()
        val msg = if (rem > 0L) {
            val sec = ((rem + 999L) / 1000L).coerceAtLeast(1L)
            "Incorrect master passphrase. Wait ${sec}s before trying again."
        } else {
            "Incorrect master passphrase."
        }
        return false to msg
    }

    private suspend fun resetMasterFailuresSync() {
        savePrefsLocked {
            it.copy(
                failedAttempts = 0,
                lockoutUntilEpochMs = 0L,
                lockoutUntilElapsedMs = 0L,
                lockoutBootCount = currentBootCount(),
            )
        }
    }

    fun suppressNextAutoLockForSaf() {
        suppressAutoLockOnce = true
        suppressAutoLockDeadlineElapsedMs = SystemClock.elapsedRealtime() + 120_000L
    }

    fun onAppBackground() {
        hideAllSecrets()
        val p = _ui.value.prefs
        val nowElapsed = SystemClock.elapsedRealtime()
        clipboard.onBackground(p.clipboardClear)

        val isSaf = suppressAutoLockOnce && nowElapsed <= suppressAutoLockDeadlineElapsedMs
        backgroundedForSaf = isSaf && _ui.value.loadState == VaultLoadState.Unlocked
        val thresholdMs = if (isSaf) maxOf(p.autoLock.timeoutMs, 120_000L) else p.autoLock.timeoutMs

        if (_ui.value.loadState == VaultLoadState.Unlocked) {
            autoLockJob?.cancel()
            autoLockJob = null
            if (thresholdMs == 0L) {
                lockVault()
            } else {
                lastBackgroundElapsedMs = nowElapsed
                autoLockJob = viewModelScope.launch {
                    delay(thresholdMs)
                    if (_ui.value.loadState == VaultLoadState.Unlocked && lastBackgroundElapsedMs > 0L) {
                        lockVault()
                    }
                }
            }
        }
    }

    fun onAppForeground() {
        autoLockJob?.cancel()
        autoLockJob = null
        val wasSaf = backgroundedForSaf
        backgroundedForSaf = false
        suppressAutoLockOnce = false
        clipboard.onForeground()
        refreshDevicePosture()
        viewModelScope.launch(Dispatchers.IO) { wipeExportCache(maxAgeMs = 5 * 60_000L) }
        val curRev = VaultEnvelopeRevision.current()
        if (curRev != lastSeenEnvelopeRev) {
            lastSeenEnvelopeRev = curRev
            val reloadedPrefs = normalizeLockoutOnBoot(storage.loadPrefs())
            val envRes = storage.loadEnvelopeResult()
            when (envRes) {
                EnvelopeLoadResult.Missing -> {
                    envelope = null
                    lockVault()
                    _ui.update { it.copy(loadState = VaultLoadState.NeedsOnboarding, prefs = reloadedPrefs, biometricEnrolled = false) }
                }
                is EnvelopeLoadResult.Corrupt -> {
                    envelope = null
                    lockVault()
                    _ui.update { it.copy(loadState = VaultLoadState.Corrupt(envRes.reason), prefs = reloadedPrefs, biometricEnrolled = false) }
                }
                is EnvelopeLoadResult.Loaded -> {
                    envelope = envRes.envelope
                    val wasUnlocked = _ui.value.loadState == VaultLoadState.Unlocked
                    _ui.update { it.copy(prefs = reloadedPrefs, biometricEnrolled = envRes.envelope.biometricSlot != null) }
                    if (wasUnlocked) lockVault()
                }
            }
            lastBackgroundElapsedMs = 0L
            return
        }
        if (_ui.value.loadState == VaultLoadState.Unlocked && lastBackgroundElapsedMs > 0L) {
            val elapsed = SystemClock.elapsedRealtime() - lastBackgroundElapsedMs
            val thresholdMs = if (wasSaf) maxOf(_ui.value.prefs.autoLock.timeoutMs, 120_000L) else _ui.value.prefs.autoLock.timeoutMs
            if (elapsed >= thresholdMs) lockVault()
            lastBackgroundElapsedMs = 0L
        }
    }

    fun clearAuthError() {
        _ui.update { it.copy(authError = null) }
    }

    fun clearDialogError() {
        _ui.update { it.copy(dialogError = null) }
    }

    fun clearStepUpError() {
        _ui.update { it.copy(stepUpError = null) }
    }

    fun resetStepUpLockout() {
        viewModelScope.launch(Dispatchers.IO + NonCancellable) {
            savePrefsLocked {
                it.copy(
                    stepUpFailedAttempts = 0,
                    stepUpLockoutUntilEpochMs = 0L,
                    stepUpLockoutUntilElapsedMs = 0L,
                    stepUpLockoutBootCount = currentBootCount(),
                )
            }
        }
        _ui.update { it.copy(stepUpError = null) }
    }

    fun revealSecret(secretKey: String, durationMs: Long = 20_000L) {
        if (_ui.value.loadState != VaultLoadState.Unlocked) return
        val deadline = SystemClock.elapsedRealtime() + durationMs
        _ui.update { st -> st.copy(revealedSecrets = st.revealedSecrets + (secretKey to deadline)) }
    }

    fun hideSecret(secretKey: String) {
        _ui.update { st -> st.copy(revealedSecrets = st.revealedSecrets - secretKey) }
    }

    fun hideAllSecrets() {
        _ui.update { st ->
            if (st.revealedSecrets.isEmpty() && st.activePeekCount == 0) st
            else st.copy(revealedSecrets = emptyMap(), activePeekCount = 0)
        }
    }

    fun pruneExpiredReveals() {
        val now = SystemClock.elapsedRealtime()
        _ui.update { st ->
            if (st.revealedSecrets.isEmpty()) return@update st
            val kept = st.revealedSecrets.filterValues { it > now }
            if (kept.size == st.revealedSecrets.size) st else st.copy(revealedSecrets = kept)
        }
    }

    fun lockVault() {
        sessionGeneration.incrementAndGet()
        dekGeneration.incrementAndGet()
        autoLockJob?.cancel()
        autoLockJob = null
        undoExpiryJob?.cancel()
        undoExpiryJob = null
        backgroundedForSaf = false
        suppressAutoLockOnce = false
        lastBackgroundElapsedMs = 0L
        encryptedExportAuthDeadlineElapsedMs = 0L
        activeDek?.let { Arrays.fill(it, 0.toByte()) }
        activeDek = null
        latestItems = emptyList()
        stepUpPinConfig = null
        stagedExportBytes?.let { Arrays.fill(it, 0.toByte()) }
        stagedExportBytes = null
        stagedExportFormat = ExportFormat.SECURE_VAULT_ENC
        pendingEncryptedImportRaw = null
        lastDeletedItem = null
        clipboard.onBackground(_ui.value.prefs.clipboardClear)
        _ui.update {
            it.copy(
                loadState = if (envelope != null) VaultLoadState.Locked else it.loadState,
                items = emptyList(),
                biometricEnrolled = envelope?.biometricSlot != null,
                hasStepUpPin = false,
                revealedSecrets = emptyMap(),
                activePeekCount = 0,
                stepUpBusy = false,
                stepUpError = null,
                authBusy = false,
                dialogBusy = false,
                authError = null,
                dialogError = null,
                mergePreview = null,
                importError = null,
            )
        }
    }

    fun createVault(passphrase: CharArray, onSuccessOfferBio: () -> Unit) {
        if (_ui.value.authBusy) { passphrase.fill('\u0000'); return }
        _ui.update { it.copy(authBusy = true, authError = null) }
        val gen = sessionGeneration.incrementAndGet()
        viewModelScope.launch(Dispatchers.IO) {
            var plain: ByteArray? = null
            var dek: ByteArray? = null
            try {
                plain = storage.encodePayloadBytes(emptyList())
                val (newEnv, createdDek) = VaultCrypto.createEnvelope(passphrase, plain!!)
                dek = createdDek
                val saved = vaultMutex.withLock {
                    if (sessionGeneration.get() != gen) {
                        false
                    } else {
                        storage.saveEnvelope(newEnv)
                        envelope = newEnv
                        bumpEnvelopeRev()
                        activeDek = createdDek
                        dekGeneration.incrementAndGet()
                        latestItems = emptyList()
                        stepUpPinConfig = null
                        dek = null
                        true
                    }
                }
                if (!saved) return@launch
                withContext(Dispatchers.Main) {
                    if (sessionGeneration.get() != gen) return@withContext
                    _ui.update {
                        it.copy(
                            loadState = VaultLoadState.Unlocked,
                            items = emptyList(),
                            biometricEnrolled = false,
                            hasStepUpPin = false,
                            revealedSecrets = emptyMap(),
                            activePeekCount = 0,
                            authBusy = false,
                            authError = null,
                        )
                    }
                    if (isBioReady()) onSuccessOfferBio()
                }
            } catch (_: Exception) {
                withContext(Dispatchers.Main) {
                    if (sessionGeneration.get() != gen) return@withContext
                    _ui.update { it.copy(authBusy = false, authError = "Could not create vault. Please try again.") }
                }
            } finally {
                passphrase.fill('\u0000')
                plain?.let { Arrays.fill(it, 0.toByte()) }
                dek?.let { Arrays.fill(it, 0.toByte()) }
            }
        }
    }

    private fun isBioReady(): Boolean = BiometricVaultHelper.capability(getApplication()) == BiometricCapability.READY

    fun unlockWithPassphrase(passphrase: CharArray) {
        val env = envelope ?: run { passphrase.fill('\u0000'); return }
        if (remainingLockoutMs() > 0L || _ui.value.authBusy) {
            passphrase.fill('\u0000')
            return
        }
        val gen = sessionGeneration.incrementAndGet()
        _ui.update { it.copy(authBusy = true, authError = null) }
        viewModelScope.launch(Dispatchers.IO) {
            var plain: ByteArray? = null
            var dek: ByteArray? = null
            try {
                val (uDek, uPlain) = VaultCrypto.unlockWithPassphrase(env, passphrase)
                dek = uDek
                plain = uPlain
                val decoded = storage.decodePayloadBytes(uPlain)
                val committed = vaultMutex.withLock {
                    if (sessionGeneration.get() != gen) false
                    else {
                        activeDek?.let { Arrays.fill(it, 0.toByte()) }
                        activeDek = uDek
                        dek = null
                        dekGeneration.incrementAndGet()
                        latestItems = decoded.items
                        stepUpPinConfig = decoded.stepUpPin
                        true
                    }
                }
                if (!committed) return@launch
                resetMasterFailuresSync()
                withContext(Dispatchers.Main) {
                    if (sessionGeneration.get() != gen) return@withContext
                    _ui.update {
                        it.copy(
                            loadState = VaultLoadState.Unlocked,
                            items = decoded.items,
                            hasStepUpPin = decoded.stepUpPin != null,
                            revealedSecrets = emptyMap(),
                            authBusy = false,
                            authError = null,
                            bioInvalidatedNotice = false,
                        )
                    }
                }
            } catch (_: AEADBadTagException) {
                if (sessionGeneration.get() != gen) return@launch
                val (wiped, msg) = recordMasterFailureSync()
                if (!wiped) {
                    withContext(Dispatchers.Main) {
                        if (sessionGeneration.get() != gen) return@withContext
                        _ui.update { it.copy(authBusy = false, authError = msg) }
                    }
                }
            } catch (_: PayloadDecryptionException) {
                // Separate from AEADBadTagException so payload corruption never triggers failedAttempts / auto-wipe.
                withContext(Dispatchers.Main) {
                    if (sessionGeneration.get() != gen) return@withContext
                    _ui.update { it.copy(authBusy = false, authError = "Vault payload is corrupted or tampered. Unlock rejected without counting as a failed attempt.") }
                }
            } catch (_: Exception) {
                withContext(Dispatchers.Main) {
                    if (sessionGeneration.get() != gen) return@withContext
                    _ui.update { it.copy(authBusy = false, authError = "Vault payload could not be decoded.") }
                }
            } finally {
                passphrase.fill('\u0000')
                plain?.let { Arrays.fill(it, 0.toByte()) }
                dek?.let { Arrays.fill(it, 0.toByte()) }
            }
        }
    }

    fun getBiometricSlotSnapshot() = envelope?.biometricSlot

    fun getActiveDekCopy(): ByteArray? = activeDek?.copyOf()

    fun currentDekGen(): Long = dekGeneration.get()

    fun onBiometricEnrolled(
        slot: dev.localvault.secure.crypto.WrappedSlot,
        expectedGen: Long = sessionGeneration.get(),
        expectedDekGen: Long = dekGeneration.get(),
    ) {
        if (sessionGeneration.get() != expectedGen ||
            dekGeneration.get() != expectedDekGen ||
            _ui.value.loadState != VaultLoadState.Unlocked
        ) {
            slot.keyAlias?.let { BiometricVaultHelper.deleteKey(it) }
            return
        }
        viewModelScope.launch(Dispatchers.IO + NonCancellable) {
            val (saved, oldAlias) = vaultMutex.withLock {
                if (sessionGeneration.get() != expectedGen || dekGeneration.get() != expectedDekGen) {
                    return@withLock false to null
                }
                val cur = envelope ?: return@withLock false to null
                val previousAlias = cur.biometricSlot?.keyAlias
                val updated = cur.copy(biometricSlot = slot)
                storage.saveEnvelope(updated)
                envelope = updated
                bumpEnvelopeRev()
                true to previousAlias
            }
            if (!saved) {
                slot.keyAlias?.let { BiometricVaultHelper.deleteKey(it) }
                return@launch
            }
            if (oldAlias != null && oldAlias != slot.keyAlias) {
                BiometricVaultHelper.deleteKey(oldAlias)
            }
            val level = BiometricVaultHelper.keySecurityLevel(slot.keyAlias ?: BIO_KEY_ALIAS)
            refreshDevicePosture()
            withContext(Dispatchers.Main) {
                if (sessionGeneration.get() != expectedGen) return@withContext
                _ui.update { it.copy(biometricEnrolled = true, bioInvalidatedNotice = false) }
                clipboard.showToast("Biometric unlock enabled", level.description, durationMs = 3000L)
            }
        }
    }

    fun disableBiometric() {
        val gen = sessionGeneration.get()
        viewModelScope.launch(Dispatchers.IO + NonCancellable) {
            val oldAlias = vaultMutex.withLock {
                if (sessionGeneration.get() != gen) return@withLock null
                val cur = envelope ?: return@withLock null
                val prev = cur.biometricSlot?.keyAlias
                val updated = cur.copy(biometricSlot = null)
                // Persist null slot BEFORE deleting Keystore key to avoid dangling reference.
                storage.saveEnvelope(updated)
                envelope = updated
                bumpEnvelopeRev()
                prev
            }
            if (oldAlias != null) BiometricVaultHelper.deleteKey(oldAlias)
            BiometricVaultHelper.deleteAllVaultKeys()
            refreshDevicePosture()
            withContext(Dispatchers.Main) {
                if (sessionGeneration.get() != gen) return@withContext
                _ui.update { it.copy(biometricEnrolled = false) }
                clipboard.showToast("Biometric unlock disabled")
            }
        }
    }

    fun onBiometricUnlocked(dek: ByteArray) {
        val env = envelope ?: run { Arrays.fill(dek, 0.toByte()); return }
        if (remainingLockoutMs() > 0L || _ui.value.authBusy) {
            Arrays.fill(dek, 0.toByte())
            return
        }
        val gen = sessionGeneration.incrementAndGet()
        _ui.update { it.copy(authBusy = true, authError = null) }
        viewModelScope.launch(Dispatchers.IO) {
            var plain: ByteArray? = null
            var dekOwned = false
            try {
                plain = VaultCrypto.decryptPayload(env, dek)
                val decoded = storage.decodePayloadBytes(plain)
                val committed = vaultMutex.withLock {
                    if (sessionGeneration.get() != gen) false
                    else {
                        activeDek?.let { Arrays.fill(it, 0.toByte()) }
                        activeDek = dek
                        dekOwned = true
                        dekGeneration.incrementAndGet()
                        latestItems = decoded.items
                        stepUpPinConfig = decoded.stepUpPin
                        true
                    }
                }
                if (!committed) return@launch
                resetMasterFailuresSync()
                withContext(Dispatchers.Main) {
                    if (sessionGeneration.get() != gen) return@withContext
                    _ui.update {
                        it.copy(
                            loadState = VaultLoadState.Unlocked,
                            items = decoded.items,
                            hasStepUpPin = decoded.stepUpPin != null,
                            revealedSecrets = emptyMap(),
                            activePeekCount = 0,
                            authBusy = false,
                            authError = null,
                            bioInvalidatedNotice = false,
                        )
                    }
                }
            } catch (_: Exception) {
                withContext(Dispatchers.Main) {
                    if (sessionGeneration.get() != gen) return@withContext
                    _ui.update { it.copy(authBusy = false, authError = "Could not decrypt vault payload. Use master passphrase.") }
                }
            } finally {
                if (!dekOwned) Arrays.fill(dek, 0.toByte())
                plain?.let { Arrays.fill(it, 0.toByte()) }
            }
        }
    }

    fun onBiometricKeyInvalidated() {
        val gen = sessionGeneration.get()
        viewModelScope.launch(Dispatchers.IO + NonCancellable) {
            val oldAlias = vaultMutex.withLock {
                if (sessionGeneration.get() != gen) return@withLock null
                val cur = envelope ?: return@withLock null
                val prev = cur.biometricSlot?.keyAlias
                val cleared = cur.copy(biometricSlot = null)
                storage.saveEnvelope(cleared)
                envelope = cleared
                bumpEnvelopeRev()
                prev
            }
            oldAlias?.let { BiometricVaultHelper.deleteKey(it) }
            BiometricVaultHelper.deleteAllVaultKeys()
            withContext(Dispatchers.Main) {
                if (sessionGeneration.get() != gen) return@withContext
                _ui.update { it.copy(biometricEnrolled = false, bioInvalidatedNotice = true) }
            }
        }
    }

    fun onBiometricError(msg: String) {
        _ui.update { it.copy(authError = msg) }
    }

    fun currentSessionGen(): Long = sessionGeneration.get()

    fun saveItem(item: VaultItem) {
        val current = _ui.value.items
        val idx = current.indexOfFirst { it.id == item.id }
        val next = if (idx >= 0) {
            val prev = current[idx]
            val withHistory = if (item.type == dev.localvault.secure.model.ItemType.LOGIN &&
                prev.password.isNotEmpty() && prev.password != item.password
            ) {
                val hist = (listOf(prev.password) + prev.passwordHistory.filter { it != prev.password }).take(5)
                item.copy(passwordHistory = hist)
            } else {
                item.copy(passwordHistory = prev.passwordHistory)
            }
            current.toMutableList().also { it[idx] = withHistory }
        } else {
            listOf(item) + current
        }
        persistItems(next)
        clipboard.showToast(if (idx >= 0) "Updated" else "Saved", item.type.singular, durationMs = 2000L)
    }

    fun toggleFavorite(itemId: String) {
        val next = _ui.value.items.map {
            if (it.id == itemId) it.copy(isFavorite = !it.isFavorite) else it
        }
        persistItems(next)
    }

    fun deleteItemWithUndo(item: VaultItem) {
        lastDeletedItem = item
        undoExpiryJob?.cancel()
        undoExpiryJob = viewModelScope.launch {
            delay(5_500L)
            lastDeletedItem = null
        }
        hideSecret("${item.id}:cvv")
        hideSecret("${item.id}:pin")
        persistItems(_ui.value.items.filterNot { it.id == item.id })
        clipboard.showToast(
            title = "Deleted ${item.type.singular}",
            subtitle = "Removed from encrypted vault",
            actionLabel = "Undo",
            onAction = {
                undoExpiryJob?.cancel()
                undoExpiryJob = null
                val restore = lastDeletedItem ?: return@showToast
                lastDeletedItem = null
                if (_ui.value.loadState == VaultLoadState.Unlocked && _ui.value.items.none { it.id == restore.id }) {
                    persistItems(listOf(restore) + _ui.value.items)
                    clipboard.showToast("Restored", restore.type.singular, durationMs = 1800L)
                }
            },
            progressDurationMs = 5200L,
            durationMs = 5200L,
        )
    }

    fun loadSamples() {
        val existingIds = _ui.value.items.mapTo(mutableSetOf()) { it.id }
        val additions = storage.sampleItems().filter { it.id !in existingIds }
        if (additions.isNotEmpty()) {
            persistItems(additions + _ui.value.items)
            clipboard.showToast("Sample items added", "Encrypted inside vault.enc.json")
        }
    }

    /** Encodes authoritative latestItems + stepUpPinConfig INSIDE vaultMutex using live activeDek (fixes C1, M8). */
    private fun persistItems(nextItems: List<VaultItem>) {
        if (_ui.value.loadState != VaultLoadState.Unlocked) return
        val gen = sessionGeneration.get()
        latestItems = nextItems
        _ui.update { it.copy(items = nextItems) }
        viewModelScope.launch(Dispatchers.IO + NonCancellable) {
            vaultMutex.withLock {
                if (sessionGeneration.get() != gen) return@withLock
                val curEnv = envelope ?: return@withLock
                val dekCopy = activeDek?.copyOf() ?: return@withLock
                var plain: ByteArray? = null
                try {
                    plain = storage.encodePayloadBytes(latestItems, stepUpPinConfig)
                    val updated = VaultCrypto.updatePayload(curEnv, dekCopy, plain!!)
                    storage.saveEnvelope(updated)
                    envelope = updated
                    bumpEnvelopeRev()
                } finally {
                    Arrays.fill(dekCopy, 0.toByte())
                    plain?.let { Arrays.fill(it, 0.toByte()) }
                }
            }
        }
    }

    fun setOrChangeStepUpPin(pin: CharArray, onSuccess: () -> Unit) {
        if (!VaultCrypto.isSixDigitAsciiPin(pin)) {
            pin.fill('\u0000')
            _ui.update { it.copy(stepUpError = "Enter exactly 6 digits.") }
            return
        }
        if (!VaultCrypto.isStrongSixDigitPin(pin)) {
            pin.fill('\u0000')
            _ui.update { it.copy(stepUpError = "Choose a stronger 6-digit PIN (avoid repeating or sequential digits).") }
            return
        }
        if (_ui.value.stepUpBusy) { pin.fill('\u0000'); return }
        val gen = sessionGeneration.get()
        _ui.update { it.copy(stepUpBusy = true, stepUpError = null) }
        viewModelScope.launch(Dispatchers.IO + NonCancellable) {
            try {
                val cfg = VaultCrypto.createStepUpPinConfig(pin)
                val saved = vaultMutex.withLock {
                    if (sessionGeneration.get() != gen) return@withLock false
                    val curEnv = envelope ?: return@withLock false
                    val dekCopy = activeDek?.copyOf() ?: return@withLock false
                    var plain: ByteArray? = null
                    try {
                        plain = storage.encodePayloadBytes(latestItems, cfg)
                        val updated = VaultCrypto.updatePayload(curEnv, dekCopy, plain!!)
                        storage.saveEnvelope(updated)
                        envelope = updated
                        stepUpPinConfig = cfg
                        bumpEnvelopeRev()
                        true
                    } finally {
                        Arrays.fill(dekCopy, 0.toByte())
                        plain?.let { Arrays.fill(it, 0.toByte()) }
                    }
                }
                if (!saved) return@launch
                savePrefsLocked {
                    it.copy(
                        stepUpFailedAttempts = 0,
                        stepUpLockoutUntilEpochMs = 0L,
                        stepUpLockoutUntilElapsedMs = 0L,
                        stepUpLockoutBootCount = currentBootCount(),
                    )
                }
                withContext(Dispatchers.Main) {
                    if (sessionGeneration.get() != gen) return@withContext
                    _ui.update { it.copy(hasStepUpPin = true, stepUpBusy = false, stepUpError = null) }
                    onSuccess()
                    clipboard.showToast("Security PIN saved", "Encrypted with Argon2id inside vault")
                }
            } catch (_: Exception) {
                withContext(Dispatchers.Main) {
                    if (sessionGeneration.get() != gen) return@withContext
                    _ui.update { it.copy(stepUpBusy = false, stepUpError = "Could not save security PIN.") }
                }
            } finally {
                pin.fill('\u0000')
            }
        }
    }

    fun removeStepUpPin(onSuccess: () -> Unit) {
        if (_ui.value.stepUpBusy) return
        val gen = sessionGeneration.get()
        _ui.update { it.copy(stepUpBusy = true, stepUpError = null) }
        viewModelScope.launch(Dispatchers.IO + NonCancellable) {
            val saved = vaultMutex.withLock {
                if (sessionGeneration.get() != gen) return@withLock false
                val curEnv = envelope ?: return@withLock false
                val dekCopy = activeDek?.copyOf() ?: return@withLock false
                var plain: ByteArray? = null
                try {
                    plain = storage.encodePayloadBytes(latestItems, stepUpPin = null)
                    val updated = VaultCrypto.updatePayload(curEnv, dekCopy, plain!!)
                    storage.saveEnvelope(updated)
                    envelope = updated
                    stepUpPinConfig = null
                    bumpEnvelopeRev()
                    true
                } finally {
                    Arrays.fill(dekCopy, 0.toByte())
                    plain?.let { Arrays.fill(it, 0.toByte()) }
                }
            }
            if (!saved) return@launch
            savePrefsLocked {
                it.copy(
                    stepUpFailedAttempts = 0,
                    stepUpLockoutUntilEpochMs = 0L,
                    stepUpLockoutUntilElapsedMs = 0L,
                    stepUpLockoutBootCount = currentBootCount(),
                )
            }
            withContext(Dispatchers.Main) {
                if (sessionGeneration.get() != gen) return@withContext
                _ui.update { it.copy(hasStepUpPin = false, stepUpBusy = false, stepUpError = null) }
                onSuccess()
                clipboard.showToast("Security PIN removed", "Biometrics or passphrase still required")
            }
        }
    }

    fun verifyStepUpWithPin(pin: CharArray, onSuccess: () -> Unit) {
        val cfg = stepUpPinConfig ?: run {
            pin.fill('\u0000')
            _ui.update { it.copy(stepUpError = "No 6-digit security PIN is configured.") }
            return
        }
        val rem = remainingStepUpLockoutMs()
        if (rem > 0L || _ui.value.stepUpBusy) {
            pin.fill('\u0000')
            if (rem > 0L) {
                val sec = ((rem + 999L) / 1000L).coerceAtLeast(1L)
                _ui.update { it.copy(stepUpError = "Too many attempts. Wait ${sec}s or use biometric/passphrase.") }
            }
            return
        }
        val gen = sessionGeneration.get()
        _ui.update { it.copy(stepUpBusy = true, stepUpError = null) }
        viewModelScope.launch(Dispatchers.IO) {
            val ok = try {
                VaultCrypto.verifyStepUpPin(pin, cfg)
            } finally {
                pin.fill('\u0000')
            }
            if (sessionGeneration.get() != gen) return@launch
            if (ok) {
                savePrefsLocked {
                    it.copy(
                        stepUpFailedAttempts = 0,
                        stepUpLockoutUntilEpochMs = 0L,
                        stepUpLockoutUntilElapsedMs = 0L,
                        stepUpLockoutBootCount = currentBootCount(),
                    )
                }
                withContext(Dispatchers.Main) {
                    if (sessionGeneration.get() != gen) return@withContext
                    _ui.update { it.copy(stepUpBusy = false, stepUpError = null) }
                    onSuccess()
                }
            } else {
                val p = savePrefsLocked { cur ->
                    val nextFail = cur.stepUpFailedAttempts + 1
                    val cooldownMs = when {
                        nextFail < 5 -> 0L
                        nextFail == 5 -> 30_000L
                        nextFail == 6 -> 60_000L
                        nextFail == 7 -> 180_000L
                        nextFail == 8 -> 300_000L
                        nextFail == 9 -> 600_000L
                        else -> 900_000L
                    }
                    cur.copy(
                        stepUpFailedAttempts = nextFail,
                        stepUpLockoutUntilEpochMs = if (cooldownMs > 0L) System.currentTimeMillis() + cooldownMs else 0L,
                        stepUpLockoutUntilElapsedMs = if (cooldownMs > 0L) SystemClock.elapsedRealtime() + cooldownMs else 0L,
                        stepUpLockoutBootCount = currentBootCount(),
                    )
                }
                bumpEnvelopeRev()
                val remNow = remainingStepUpLockoutMs()
                val msg = if (remNow > 0L) {
                    val sec = ((remNow + 999L) / 1000L).coerceAtLeast(1L)
                    if (p.stepUpFailedAttempts >= 10) "PIN locked for ${sec}s. Use biometric or master passphrase."
                    else "Wrong PIN. Locked for ${sec}s (use biometric or passphrase)."
                } else {
                    "Wrong 6-digit security PIN (${(5 - p.stepUpFailedAttempts).coerceAtLeast(1)} tries before cooldown)."
                }
                withContext(Dispatchers.Main) {
                    if (sessionGeneration.get() != gen) return@withContext
                    _ui.update { it.copy(stepUpBusy = false, stepUpError = msg) }
                }
            }
        }
    }

    fun verifyStepUpWithPassphrase(passphrase: CharArray, onSuccess: () -> Unit) {
        val env = envelope ?: run { passphrase.fill('\u0000'); return }
        if (remainingLockoutMs() > 0L || _ui.value.stepUpBusy) {
            passphrase.fill('\u0000')
            if (remainingLockoutMs() > 0L) {
                val sec = ((remainingLockoutMs() + 999L) / 1000L).coerceAtLeast(1L)
                _ui.update { it.copy(stepUpError = "Too many attempts. Wait ${sec}s.") }
            }
            return
        }
        val gen = sessionGeneration.get()
        _ui.update { it.copy(stepUpBusy = true, stepUpError = null) }
        viewModelScope.launch(Dispatchers.IO) {
            val ok = try {
                VaultCrypto.verifyPassphrase(env, passphrase)
            } finally {
                passphrase.fill('\u0000')
            }
            if (sessionGeneration.get() != gen) return@launch
            if (ok) {
                resetMasterFailuresSync()
                savePrefsLocked {
                    it.copy(
                        stepUpFailedAttempts = 0,
                        stepUpLockoutUntilEpochMs = 0L,
                        stepUpLockoutUntilElapsedMs = 0L,
                        stepUpLockoutBootCount = currentBootCount(),
                    )
                }
                withContext(Dispatchers.Main) {
                    if (sessionGeneration.get() != gen) return@withContext
                    _ui.update { it.copy(stepUpBusy = false, stepUpError = null) }
                    onSuccess()
                }
            } else {
                val (wiped, msg) = recordMasterFailureSync()
                if (!wiped) {
                    withContext(Dispatchers.Main) {
                        if (sessionGeneration.get() != gen) return@withContext
                        _ui.update { it.copy(stepUpBusy = false, stepUpError = msg) }
                    }
                }
            }
        }
    }

    fun changeMasterPassphrase(oldPass: CharArray, newPass: CharArray, onSuccess: () -> Unit) {
        if (_ui.value.dialogBusy || remainingLockoutMs() > 0L) {
            oldPass.fill('\u0000'); newPass.fill('\u0000')
            if (remainingLockoutMs() > 0L) {
                val sec = ((remainingLockoutMs() + 999L) / 1000L).coerceAtLeast(1L)
                _ui.update { it.copy(dialogError = "Too many attempts. Wait ${sec}s.") }
            }
            return
        }
        val gen = sessionGeneration.get()
        if (newPass.size < 8 || newPass.all { it.isWhitespace() }) {
            oldPass.fill('\u0000'); newPass.fill('\u0000')
            _ui.update { it.copy(dialogError = "New passphrase must be at least 8 non-space characters.") }
            return
        }
        _ui.update { it.copy(dialogBusy = true, dialogError = null) }
        viewModelScope.launch(Dispatchers.IO + NonCancellable) {
            val envSnap = vaultMutex.withLock { envelope } ?: run {
                oldPass.fill('\u0000'); newPass.fill('\u0000')
                withContext(Dispatchers.Main) { _ui.update { it.copy(dialogBusy = false) } }
                return@launch
            }
            val okOld = try { VaultCrypto.verifyPassphrase(envSnap, oldPass) } finally { oldPass.fill('\u0000') }
            if (!okOld) {
                newPass.fill('\u0000')
                val (wiped, msg) = recordMasterFailureSync()
                if (!wiped) {
                    withContext(Dispatchers.Main) {
                        if (sessionGeneration.get() != gen) return@withContext
                        _ui.update { it.copy(dialogBusy = false, dialogError = msg) }
                    }
                }
                return@launch
            }
            resetMasterFailuresSync()
            var newDek: ByteArray? = null
            try {
                // Serialize full encode + DEK rotation + envelope commit inside vaultMutex (fixes C1, M8).
                val oldAlias = vaultMutex.withLock {
                    if (sessionGeneration.get() != gen) return@withLock null
                    val curEnv = envelope ?: return@withLock null
                    val prevAlias = curEnv.biometricSlot?.keyAlias
                    var plain: ByteArray? = null
                    try {
                        plain = storage.encodePayloadBytes(latestItems, stepUpPinConfig)
                        val (rotatedEnv, createdDek) = VaultCrypto.rotatePassphraseAndDek(newPass, plain!!)
                        newDek = createdDek
                        storage.saveEnvelope(rotatedEnv)
                        envelope = rotatedEnv
                        bumpEnvelopeRev()
                        activeDek?.let { Arrays.fill(it, 0.toByte()) }
                        activeDek = createdDek
                        newDek = null
                        dekGeneration.incrementAndGet()
                        prevAlias
                    } finally {
                        plain?.let { Arrays.fill(it, 0.toByte()) }
                    }
                }
                if (sessionGeneration.get() != gen) return@launch
                oldAlias?.let { BiometricVaultHelper.deleteKey(it) }
                BiometricVaultHelper.deleteAllVaultKeys()
                withContext(Dispatchers.Main) {
                    if (sessionGeneration.get() != gen) return@withContext
                    _ui.update { it.copy(dialogBusy = false, biometricEnrolled = false, dialogError = null) }
                    onSuccess()
                    clipboard.showToast("Passphrase rotated", "New DEK active · re-enable biometrics if desired", durationMs = 3400L)
                }
            } catch (_: Exception) {
                newDek?.let { Arrays.fill(it, 0.toByte()) }
                withContext(Dispatchers.Main) {
                    if (sessionGeneration.get() != gen) return@withContext
                    _ui.update { it.copy(dialogBusy = false, dialogError = "Passphrase rotation failed.") }
                }
            } finally {
                newPass.fill('\u0000')
            }
        }
    }

    /** Gate step required before choosing an encrypted export passphrase (fixes C2). */
    fun verifyMasterForEncryptedExport(masterPass: CharArray, onVerified: () -> Unit) {
        val env = envelope ?: run { masterPass.fill('\u0000'); return }
        if (_ui.value.dialogBusy || remainingLockoutMs() > 0L) {
            masterPass.fill('\u0000')
            if (remainingLockoutMs() > 0L) {
                val sec = ((remainingLockoutMs() + 999L) / 1000L).coerceAtLeast(1L)
                _ui.update { it.copy(dialogError = "Too many attempts. Wait ${sec}s.") }
            }
            return
        }
        val gen = sessionGeneration.get()
        _ui.update { it.copy(dialogBusy = true, dialogError = null) }
        viewModelScope.launch(Dispatchers.IO) {
            val ok = try { VaultCrypto.verifyPassphrase(env, masterPass) } finally { masterPass.fill('\u0000') }
            if (sessionGeneration.get() != gen) return@launch
            if (!ok) {
                val (wiped, msg) = recordMasterFailureSync()
                if (!wiped) {
                    withContext(Dispatchers.Main) {
                        if (sessionGeneration.get() != gen) return@withContext
                        _ui.update { it.copy(dialogBusy = false, dialogError = msg) }
                    }
                }
                return@launch
            }
            resetMasterFailuresSync()
            encryptedExportAuthDeadlineElapsedMs = SystemClock.elapsedRealtime() + 120_000L
            withContext(Dispatchers.Main) {
                if (sessionGeneration.get() != gen) return@withContext
                _ui.update { it.copy(dialogBusy = false, dialogError = null) }
                onVerified()
            }
        }
    }

    /** Prepares encrypted backup payload ONLY after recent master passphrase verification (fixes C2). */
    fun prepareEncryptedExport(backupPass: CharArray, onReadyToSave: (ExportFormat) -> Unit) {
        if (_ui.value.dialogBusy) { backupPass.fill('\u0000'); return }
        if (SystemClock.elapsedRealtime() > encryptedExportAuthDeadlineElapsedMs) {
            backupPass.fill('\u0000')
            _ui.update { it.copy(dialogError = "Master passphrase verification expired. Please try again.") }
            return
        }
        if (backupPass.size < 8 || backupPass.all { it.isWhitespace() }) {
            backupPass.fill('\u0000')
            _ui.update { it.copy(dialogError = "Use at least 8 non-space characters.") }
            return
        }
        encryptedExportAuthDeadlineElapsedMs = 0L
        val gen = sessionGeneration.get()
        val snapshot = latestItems
        val stepUpSnap = stepUpPinConfig
        _ui.update { it.copy(dialogBusy = true, dialogError = null) }
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val json = storage.exportEncryptedBackup(snapshot, backupPass, stepUpSnap)
                val bytes = json.toByteArray(Charsets.UTF_8)
                withContext(Dispatchers.Main) {
                    if (sessionGeneration.get() != gen) {
                        Arrays.fill(bytes, 0.toByte())
                        return@withContext
                    }
                    stagedExportBytes?.let { Arrays.fill(it, 0.toByte()) }
                    stagedExportBytes = bytes
                    stagedExportFormat = ExportFormat.SECURE_VAULT_ENC
                    suppressNextAutoLockForSaf()
                    _ui.update { it.copy(dialogBusy = false, dialogError = null) }
                    onReadyToSave(ExportFormat.SECURE_VAULT_ENC)
                }
            } catch (_: Exception) {
                withContext(Dispatchers.Main) {
                    if (sessionGeneration.get() != gen) return@withContext
                    _ui.update { it.copy(dialogBusy = false, dialogError = "Encrypted export failed.") }
                }
            } finally {
                backupPass.fill('\u0000')
            }
        }
    }

    fun verifyAndPreparePlainExport(format: ExportFormat, masterPass: CharArray, onReadyToSave: (ExportFormat) -> Unit) {
        val env = envelope ?: run { masterPass.fill('\u0000'); return }
        if (_ui.value.dialogBusy || remainingLockoutMs() > 0L) {
            masterPass.fill('\u0000')
            if (remainingLockoutMs() > 0L) {
                val sec = ((remainingLockoutMs() + 999L) / 1000L).coerceAtLeast(1L)
                _ui.update { it.copy(dialogError = "Too many attempts. Wait ${sec}s.") }
            }
            return
        }
        val gen = sessionGeneration.get()
        val snapshot = latestItems
        _ui.update { it.copy(dialogBusy = true, dialogError = null) }
        viewModelScope.launch(Dispatchers.IO) {
            val ok = try { VaultCrypto.verifyPassphrase(env, masterPass) } finally { masterPass.fill('\u0000') }
            if (sessionGeneration.get() != gen) return@launch
            if (!ok) {
                val (wiped, msg) = recordMasterFailureSync()
                if (!wiped) {
                    withContext(Dispatchers.Main) {
                        if (sessionGeneration.get() != gen) return@withContext
                        _ui.update { it.copy(dialogBusy = false, dialogError = msg) }
                    }
                }
                return@launch
            }
            resetMasterFailuresSync()
            val text = when (format) {
                ExportFormat.BITWARDEN_JSON -> InteropCodecs.exportBitwardenJson(snapshot)
                ExportFormat.GENERIC_LOGIN_CSV -> InteropCodecs.exportLoginsCsv(snapshot)
                else -> storage.exportPlainJson(snapshot)
            }
            val bytes = text.toByteArray(Charsets.UTF_8)
            withContext(Dispatchers.Main) {
                if (sessionGeneration.get() != gen) {
                    Arrays.fill(bytes, 0.toByte())
                    return@withContext
                }
                stagedExportBytes?.let { Arrays.fill(it, 0.toByte()) }
                stagedExportBytes = bytes
                stagedExportFormat = format
                suppressNextAutoLockForSaf()
                _ui.update { it.copy(dialogBusy = false, dialogError = null) }
                onReadyToSave(format)
            }
        }
    }

    fun consumeStagedExport(): Pair<ByteArray, ExportFormat>? {
        val b = stagedExportBytes ?: return null
        val fmt = stagedExportFormat
        stagedExportBytes = null
        stagedExportFormat = ExportFormat.SECURE_VAULT_ENC
        return b to fmt
    }

    /** Writes ONLY ciphertext-only SECURE_VAULT_ENC backups to cacheDir/exports/ for FileProvider sharing. */
    fun writeStagedEncryptedShareFile(safeName: String): java.io.File? {
        val staged = consumeStagedExport() ?: return null
        val (bytes, fmt) = staged
        if (fmt != ExportFormat.SECURE_VAULT_ENC) {
            Arrays.fill(bytes, 0.toByte())
            return null
        }
        return try {
            wipeExportCache(maxAgeMs = 0L)
            val dir = java.io.File(getApplication<Application>().cacheDir, "exports").apply { mkdirs() }
            val cleanName = safeName.replace(Regex("[^A-Za-z0-9._-]"), "_")
            val target = java.io.File(dir, cleanName)
            target.outputStream().use { it.write(bytes) }
            target
        } catch (_: Exception) {
            null
        } finally {
            Arrays.fill(bytes, 0.toByte())
        }
    }

    fun wipeExportCache(maxAgeMs: Long = 0L) {
        val dir = java.io.File(getApplication<Application>().cacheDir, "exports")
        val files = dir.listFiles() ?: return
        val now = System.currentTimeMillis()
        val zeros = ByteArray(8192)
        for (file in files) {
            if (!file.isFile) continue
            if (maxAgeMs > 0L && (now - file.lastModified()) < maxAgeMs) continue
            runCatching {
                val len = file.length().coerceAtMost(32L * 1024L * 1024L)
                if (len > 0L) {
                    java.io.RandomAccessFile(file, "rws").use { raf ->
                        raf.seek(0L)
                        var remaining = len
                        while (remaining > 0L) {
                            val chunk = remaining.coerceAtMost(zeros.size.toLong()).toInt()
                            raf.write(zeros, 0, chunk)
                            remaining -= chunk
                        }
                    }
                }
            }
            runCatching { file.delete() }
        }
    }

    fun markBackupCompleted() {
        updatePrefs { it.copy(lastBackupEpochMs = System.currentTimeMillis()) }
    }

    fun stageImportFile(
        fileName: String,
        rawText: String,
        expectedGen: Long = sessionGeneration.get(),
        onNeedPassword: () -> Unit,
    ) {
        if (sessionGeneration.get() != expectedGen || _ui.value.loadState != VaultLoadState.Unlocked) {
            clipboard.showToast("Import cancelled", "Vault locked before file loaded")
            return
        }
        _ui.update { it.copy(importError = null, mergePreview = null) }
        val existingSnap = latestItems
        viewModelScope.launch(Dispatchers.IO) {
            val isEnc = try {
                VaultCrypto.isEncryptedEnvelope(rawText)
            } catch (_: Throwable) {
                false
            }
            if (sessionGeneration.get() != expectedGen) return@launch
            if (isEnc) {
                pendingEncryptedImportRaw = fileName to rawText
                withContext(Dispatchers.Main) {
                    if (sessionGeneration.get() != expectedGen) return@withContext
                    _ui.update { it.copy(dialogError = null) }
                    onNeedPassword()
                }
                return@launch
            }
            try {
                val preview = storage.parseAnyImportPreview(fileName, rawText, existingSnap, sourceEncrypted = false)
                withContext(Dispatchers.Main) {
                    if (sessionGeneration.get() != expectedGen) return@withContext
                    _ui.update { it.copy(mergePreview = preview) }
                }
            } catch (_: StackOverflowError) {
                withContext(Dispatchers.Main) {
                    if (sessionGeneration.get() != expectedGen) return@withContext
                    _ui.update { it.copy(importError = "Import failed: file structure is too deeply nested.") }
                }
            } catch (_: OutOfMemoryError) {
                withContext(Dispatchers.Main) {
                    if (sessionGeneration.get() != expectedGen) return@withContext
                    _ui.update { it.copy(importError = "Import failed: file is too large to parse safely.") }
                }
            } catch (err: Exception) {
                val safeMsg = if (err is IllegalArgumentException && !err.message.isNullOrBlank()) err.message else "Unsupported or malformed file."
                withContext(Dispatchers.Main) {
                    if (sessionGeneration.get() != expectedGen) return@withContext
                    _ui.update { it.copy(importError = "Import failed: $safeMsg") }
                }
            }
        }
    }

    fun decryptStagedImport(backupPass: CharArray, onSuccess: () -> Unit) {
        if (_ui.value.dialogBusy) { backupPass.fill('\u0000'); return }
        val (name, raw) = pendingEncryptedImportRaw ?: run { backupPass.fill('\u0000'); return }
        val currentItems = latestItems
        val gen = sessionGeneration.get()
        _ui.update { it.copy(dialogBusy = true, dialogError = null) }
        viewModelScope.launch(Dispatchers.IO) {
            var plain: ByteArray? = null
            try {
                plain = storage.decryptEncryptedBackup(raw, backupPass)
                val preview = storage.parseAnyImportPreview(name, String(plain, Charsets.UTF_8), currentItems, sourceEncrypted = true)
                withContext(Dispatchers.Main) {
                    if (sessionGeneration.get() != gen) return@withContext
                    pendingEncryptedImportRaw = null
                    _ui.update { it.copy(dialogBusy = false, dialogError = null, mergePreview = preview) }
                    onSuccess()
                }
            } catch (_: StackOverflowError) {
                withContext(Dispatchers.Main) {
                    if (sessionGeneration.get() != gen) return@withContext
                    _ui.update { it.copy(dialogBusy = false, dialogError = "Backup structure is too deeply nested.") }
                }
            } catch (_: OutOfMemoryError) {
                withContext(Dispatchers.Main) {
                    if (sessionGeneration.get() != gen) return@withContext
                    _ui.update { it.copy(dialogBusy = false, dialogError = "Backup exceeds available memory.") }
                }
            } catch (_: Exception) {
                withContext(Dispatchers.Main) {
                    if (sessionGeneration.get() != gen) return@withContext
                    _ui.update { it.copy(dialogBusy = false, dialogError = "Wrong backup passphrase or tampered file.") }
                }
            } finally {
                backupPass.fill('\u0000')
                plain?.let { Arrays.fill(it, 0.toByte()) }
            }
        }
    }

    fun confirmMerge(conflictMode: ConflictMode) {
        if (_ui.value.loadState != VaultLoadState.Unlocked) return
        val p = _ui.value.mergePreview ?: return
        hideAllSecrets()
        persistItems(storage.mergeById(latestItems, p.incomingItems, conflictMode))
        _ui.update { it.copy(mergePreview = null, importError = null) }
        clipboard.showToast("Merged ${p.sourceFormatLabel}", "+${p.addCount} new · ${p.updateCount} updated")
    }

    fun cancelMerge() {
        pendingEncryptedImportRaw = null
        _ui.update { it.copy(mergePreview = null, importError = null) }
    }

    fun clearPendingEncryptedImport() {
        pendingEncryptedImportRaw = null
    }

    fun wipeAndReset(message: String? = null) {
        sessionGeneration.incrementAndGet()
        dekGeneration.incrementAndGet()
        autoLockJob?.cancel()
        autoLockJob = null
        undoExpiryJob?.cancel()
        undoExpiryJob = null
        backgroundedForSaf = false
        suppressAutoLockOnce = false
        lastBackgroundElapsedMs = 0L
        encryptedExportAuthDeadlineElapsedMs = 0L
        activeDek?.let { Arrays.fill(it, 0.toByte()) }
        activeDek = null
        latestItems = emptyList()
        stepUpPinConfig = null
        envelope = null
        stagedExportBytes?.let { Arrays.fill(it, 0.toByte()) }
        stagedExportBytes = null
        stagedExportFormat = ExportFormat.SECURE_VAULT_ENC
        pendingEncryptedImportRaw = null
        lastDeletedItem = null
        // Clear clipboard unconditionally on wipe regardless of auto-clear setting.
        clipboard.clearNow("vault wiped", showFeedback = false, force = true)
        // Synchronously clear UI state so no stale vault items remain visible during IO wipe.
        _ui.value = VaultUiState(
            loadState = VaultLoadState.NeedsOnboarding,
            prefs = _ui.value.prefs,
            authBusy = true,
            authError = message,
            biometricReady = isBioReady(),
        )
        viewModelScope.launch(Dispatchers.IO + NonCancellable) {
            wipeExportCache(maxAgeMs = 0L)
            vaultMutex.withLock {
                storage.wipeVaultFileAndKey()
                envelope = null
                bumpEnvelopeRev()
            }
            val cleanPrefs = prefsMutex.withLock {
                val reset = storage.loadPrefs().copy(
                    failedAttempts = 0,
                    lockoutUntilEpochMs = 0L,
                    lockoutUntilElapsedMs = 0L,
                    lockoutBootCount = currentBootCount(),
                    stepUpFailedAttempts = 0,
                    stepUpLockoutUntilEpochMs = 0L,
                    stepUpLockoutUntilElapsedMs = 0L,
                    stepUpLockoutBootCount = currentBootCount(),
                )
                storage.savePrefs(reset)
                reset
            }
            withContext(Dispatchers.Main) {
                _ui.value = VaultUiState(
                    loadState = VaultLoadState.NeedsOnboarding,
                    prefs = cleanPrefs,
                    authBusy = false,
                    authError = message,
                    biometricReady = isBioReady(),
                )
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        autoLockJob?.cancel()
        undoExpiryJob?.cancel()
        val hadActiveSession = activeDek != null || clipboard.banner.value.active
        activeDek?.let { Arrays.fill(it, 0.toByte()) }
        activeDek = null
        stagedExportBytes?.let { Arrays.fill(it, 0.toByte()) }
        stagedExportBytes = null
        pendingEncryptedImportRaw = null
        lastDeletedItem = null
        clipboard.clearNow("app closed", showFeedback = false, force = hadActiveSession)
    }
}
