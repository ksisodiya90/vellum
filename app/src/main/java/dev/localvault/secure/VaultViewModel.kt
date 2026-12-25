package dev.localvault.secure

import android.app.Application
import android.os.SystemClock
import android.provider.Settings
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import dev.localvault.secure.clipboard.VaultClipboardManager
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
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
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
 * Holds encrypted session state safely across configuration changes (fixes H7),
 * serializes all disk writes via Mutex (fixes C3), copies DEK before async ops (fixes C2),
 * guards all background results with sessionGeneration (fixes C5),
 * and uses elapsedRealtime() for auto-lock & lockout checks (fixes H5).
 */
class VaultViewModel(application: Application) : AndroidViewModel(application) {
    val storage = VaultStorage(application)
    val clipboard = VaultClipboardManager(application, viewModelScope)

    private val vaultMutex = Mutex()
    private val prefsMutex = Mutex()
    private val sessionGeneration = AtomicLong(0L)

    private var envelope: VaultEnvelope? = null
    private var activeDek: ByteArray? = null
    private var stepUpPinConfig: StepUpPinConfig? = null
    private var stepUpFailedAttempts: Int = 0
    private var stepUpLockoutUntilElapsedMs: Long = 0L
    private var lastBackgroundElapsedMs: Long = 0L
    private var suppressAutoLockOnce: Boolean = false
    private var suppressAutoLockDeadlineElapsedMs: Long = 0L
    private var backgroundedForSaf: Boolean = false

    // Buffered export payload prepared BEFORE launching SAF so ON_STOP can't zero it (fixes C4!)
    @Volatile
    private var stagedExportBytes: ByteArray? = null
    @Volatile
    var stagedExportFormat: ExportFormat = ExportFormat.SECURE_VAULT_ENC
        private set
    var pendingEncryptedImportRaw: Pair<String, String>? = null
        private set
    private var lastDeletedItem: VaultItem? = null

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

    private fun currentBootCount(): Int = runCatching {
        Settings.Global.getInt(getApplication<Application>().contentResolver, Settings.Global.BOOT_COUNT)
    }.getOrDefault(-1)

    private fun normalizeLockoutOnBoot(p: AppPrefs): AppPrefs {
        val boot = currentBootCount()
        if (boot != -1 && p.lockoutBootCount != -1 && boot != p.lockoutBootCount) {
            // Device rebooted: fall back to wall-clock deadline only
            return p.copy(lockoutUntilElapsedMs = 0L, lockoutBootCount = boot)
        }
        return p
    }

    fun remainingLockoutMs(): Long {
        val p = _ui.value.prefs
        val byEpoch = (p.lockoutUntilEpochMs - System.currentTimeMillis()).coerceAtLeast(0L)
        val byElapsed = if (p.lockoutUntilElapsedMs > 0L) {
            (p.lockoutUntilElapsedMs - SystemClock.elapsedRealtime()).coerceAtLeast(0L)
        } else 0L
        return maxOf(byEpoch, byElapsed)
    }

    fun refreshDevicePosture() {
        viewModelScope.launch(Dispatchers.IO) {
            val posture = SecurityAudit.inspectDevice(getApplication())
            _ui.update { it.copy(posture = posture, biometricReady = posture.biometricReady) }
        }
    }

    fun updatePrefs(transform: (AppPrefs) -> AppPrefs) {
        val next = transform(_ui.value.prefs)
        _ui.update { it.copy(prefs = next) }
        if (!next.clipboardClear) clipboard.onAutoClearSettingChanged(false)
        viewModelScope.launch(Dispatchers.IO + NonCancellable) {
            prefsMutex.withLock { storage.savePrefs(next) }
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
        if (suppressAutoLockOnce && nowElapsed <= suppressAutoLockDeadlineElapsedMs) {
            // Keep session briefly alive while user picks a file in SAF, but still record timestamp
            // so leaving SAF for >120s auto-locks on return (C4).
            if (_ui.value.loadState == VaultLoadState.Unlocked) {
                lastBackgroundElapsedMs = nowElapsed
                backgroundedForSaf = true
            }
            return
        }
        backgroundedForSaf = false
        clipboard.onBackground(p.clipboardClear)
        if (_ui.value.loadState == VaultLoadState.Unlocked) {
            if (p.autoLock.timeoutMs == 0L) lockVault()
            else lastBackgroundElapsedMs = nowElapsed
        }
    }

    fun onAppForeground() {
        val wasSaf = backgroundedForSaf
        backgroundedForSaf = false
        suppressAutoLockOnce = false
        refreshDevicePosture()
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

    fun remainingStepUpLockoutMs(): Long =
        if (stepUpLockoutUntilElapsedMs > 0L) {
            (stepUpLockoutUntilElapsedMs - SystemClock.elapsedRealtime()).coerceAtLeast(0L)
        } else 0L

    fun resetStepUpLockout() {
        stepUpFailedAttempts = 0
        stepUpLockoutUntilElapsedMs = 0L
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
            if (st.revealedSecrets.isEmpty()) st else st.copy(revealedSecrets = emptyMap())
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
        backgroundedForSaf = false
        suppressAutoLockOnce = false
        lastBackgroundElapsedMs = 0L
        activeDek?.let { Arrays.fill(it, 0.toByte()) }
        activeDek = null
        stepUpPinConfig = null
        stepUpFailedAttempts = 0
        stepUpLockoutUntilElapsedMs = 0L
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
            val plain = storage.encodePayloadBytes(emptyList())
            var dek: ByteArray? = null
            try {
                val (newEnv, createdDek) = VaultCrypto.createEnvelope(passphrase, plain)
                dek = createdDek
                val saved = vaultMutex.withLock {
                    if (sessionGeneration.get() != gen) {
                        false
                    } else {
                        storage.saveEnvelope(newEnv)
                        envelope = newEnv
                        true
                    }
                }
                if (!saved) return@launch
                withContext(Dispatchers.Main) {
                    if (sessionGeneration.get() != gen) return@withContext
                    activeDek = createdDek
                    dek = null
                    stepUpPinConfig = null
                    stepUpFailedAttempts = 0
                    stepUpLockoutUntilElapsedMs = 0L
                    _ui.update {
                        it.copy(
                            loadState = VaultLoadState.Unlocked,
                            items = emptyList(),
                            biometricEnrolled = false,
                            hasStepUpPin = false,
                            revealedSecrets = emptyMap(),
                            authBusy = false,
                            authError = null,
                        )
                    }
                    if (itBioReady()) onSuccessOfferBio()
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    if (sessionGeneration.get() != gen) return@withContext
                    _ui.update { it.copy(authBusy = false, authError = "Could not create vault: ${e.message ?: "error"}") }
                }
            } finally {
                passphrase.fill('\u0000')
                Arrays.fill(plain, 0.toByte())
                dek?.let { Arrays.fill(it, 0.toByte()) }
            }
        }
    }

    private fun itBioReady(): Boolean = BiometricVaultHelper.capability(getApplication()) == BiometricCapability.READY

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
                withContext(Dispatchers.Main) {
                    if (sessionGeneration.get() != gen) return@withContext
                    activeDek = uDek
                    dek = null // ownership moved to activeDek
                    stepUpPinConfig = decoded.stepUpPin
                    stepUpFailedAttempts = 0
                    stepUpLockoutUntilElapsedMs = 0L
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
                    updatePrefs { it.copy(failedAttempts = 0, lockoutUntilEpochMs = 0L, lockoutUntilElapsedMs = 0L) }
                }
            } catch (_: AEADBadTagException) {
                withContext(Dispatchers.Main) {
                    if (sessionGeneration.get() != gen) return@withContext
                    val p = _ui.value.prefs
                    val nextFail = p.failedAttempts + 1
                    if (p.wipeOnMaxFailures && nextFail >= 10) {
                        wipeAndReset("Vault wiped after 10 failed attempts.")
                    } else {
                        val delayMs = storage.computeLockoutDelayMs(nextFail)
                        val untilEpoch = if (delayMs > 0) System.currentTimeMillis() + delayMs else 0L
                        val untilElapsed = if (delayMs > 0) SystemClock.elapsedRealtime() + delayMs else 0L
                        updatePrefs {
                            it.copy(
                                failedAttempts = nextFail,
                                lockoutUntilEpochMs = untilEpoch,
                                lockoutUntilElapsedMs = untilElapsed,
                                lockoutBootCount = currentBootCount(),
                            )
                        }
                        _ui.update { it.copy(authBusy = false, authError = "Wrong master passphrase.") }
                    }
                }
            } catch (_: PayloadDecryptionException) {
                // Separate from AEADBadTagException so payload corruption never increments failedAttempts / triggers auto-wipe (H3!)
                withContext(Dispatchers.Main) {
                    if (sessionGeneration.get() != gen) return@withContext
                    _ui.update { it.copy(authBusy = false, authError = "Vault payload is corrupted or tampered. Unlock rejected without counting as a failed attempt.") }
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    if (sessionGeneration.get() != gen) return@withContext
                    _ui.update { it.copy(authBusy = false, authError = "Vault payload error: ${e.message ?: "corrupted data"}") }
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

    fun onBiometricEnrolled(slot: dev.localvault.secure.crypto.WrappedSlot, expectedGen: Long = sessionGeneration.get()) {
        if (sessionGeneration.get() != expectedGen || _ui.value.loadState != VaultLoadState.Unlocked) return
        viewModelScope.launch(Dispatchers.IO + NonCancellable) {
            val saved = vaultMutex.withLock {
                if (sessionGeneration.get() != expectedGen) return@withLock false
                val cur = envelope ?: return@withLock false
                val updated = cur.copy(biometricSlot = slot)
                storage.saveEnvelope(updated)
                envelope = updated
                true
            }
            if (!saved) return@launch
            refreshDevicePosture()
            withContext(Dispatchers.Main) {
                if (sessionGeneration.get() != expectedGen) return@withContext
                _ui.update { it.copy(biometricEnrolled = true, bioInvalidatedNotice = false) }
                clipboard.showToast("Biometric unlock enabled", "Hardware Keystore key active")
            }
        }
    }

    fun disableBiometric() {
        viewModelScope.launch(Dispatchers.IO + NonCancellable) {
            BiometricVaultHelper.deleteKey()
            vaultMutex.withLock {
                val cur = envelope ?: return@withLock
                val updated = cur.copy(biometricSlot = null)
                storage.saveEnvelope(updated)
                envelope = updated
            }
            refreshDevicePosture()
            withContext(Dispatchers.Main) {
                _ui.update { it.copy(biometricEnrolled = false) }
                clipboard.showToast("Biometric unlock disabled")
            }
        }
    }

    fun onBiometricUnlocked(dek: ByteArray) {
        val env = envelope ?: run { Arrays.fill(dek, 0.toByte()); return }
        val gen = sessionGeneration.incrementAndGet()
        viewModelScope.launch(Dispatchers.IO) {
            var plain: ByteArray? = null
            var dekOwned = false
            try {
                plain = VaultCrypto.decryptPayload(env, dek)
                val decoded = storage.decodePayloadBytes(plain)
                withContext(Dispatchers.Main) {
                    if (sessionGeneration.get() != gen) return@withContext
                    activeDek = dek
                    dekOwned = true
                    stepUpPinConfig = decoded.stepUpPin
                    stepUpFailedAttempts = 0
                    stepUpLockoutUntilElapsedMs = 0L
                    _ui.update {
                        it.copy(
                            loadState = VaultLoadState.Unlocked,
                            items = decoded.items,
                            hasStepUpPin = decoded.stepUpPin != null,
                            revealedSecrets = emptyMap(),
                            authError = null,
                            bioInvalidatedNotice = false,
                        )
                    }
                    updatePrefs { it.copy(failedAttempts = 0, lockoutUntilEpochMs = 0L, lockoutUntilElapsedMs = 0L) }
                }
            } catch (_: Exception) {
                withContext(Dispatchers.Main) {
                    if (sessionGeneration.get() != gen) return@withContext
                    _ui.update { it.copy(authError = "Could not decrypt vault payload. Use master passphrase.") }
                }
            } finally {
                if (!dekOwned) Arrays.fill(dek, 0.toByte())
                plain?.let { Arrays.fill(it, 0.toByte()) }
            }
        }
    }

    fun onBiometricKeyInvalidated() {
        viewModelScope.launch(Dispatchers.IO + NonCancellable) {
            vaultMutex.withLock {
                val cur = envelope ?: return@withLock
                val cleared = cur.copy(biometricSlot = null)
                storage.saveEnvelope(cleared)
                envelope = cleared
            }
            withContext(Dispatchers.Main) {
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
        persistItems(_ui.value.items.filterNot { it.id == item.id })
        clipboard.showToast(
            title = "Deleted ${item.type.singular}",
            subtitle = "Removed from encrypted vault",
            actionLabel = "Undo",
            onAction = {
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

    private fun persistItems(nextItems: List<VaultItem>, nextStepUpPin: StepUpPinConfig? = stepUpPinConfig) {
        val dekCopy = activeDek?.copyOf() ?: return
        val gen = sessionGeneration.get()
        _ui.update { it.copy(items = nextItems) }
        viewModelScope.launch(Dispatchers.IO + NonCancellable) {
            val plain = storage.encodePayloadBytes(nextItems, nextStepUpPin)
            try {
                vaultMutex.withLock {
                    if (sessionGeneration.get() != gen) return@withLock
                    val curEnv = envelope ?: return@withLock
                    val updated = VaultCrypto.updatePayload(curEnv, dekCopy, plain)
                    storage.saveEnvelope(updated)
                    envelope = updated
                }
            } finally {
                Arrays.fill(dekCopy, 0.toByte())
                Arrays.fill(plain, 0.toByte())
            }
        }
    }

    fun setOrChangeStepUpPin(pin: CharArray, onSuccess: () -> Unit) {
        if (!VaultCrypto.isSixDigitAsciiPin(pin)) {
            pin.fill('\u0000')
            _ui.update { it.copy(stepUpError = "Enter exactly 6 digits.") }
            return
        }
        val dekCopy = activeDek?.copyOf() ?: run { pin.fill('\u0000'); return }
        val gen = sessionGeneration.get()
        val itemsSnap = _ui.value.items
        _ui.update { it.copy(stepUpBusy = true, stepUpError = null) }
        viewModelScope.launch(Dispatchers.IO + NonCancellable) {
            var plain: ByteArray? = null
            try {
                val cfg = VaultCrypto.createStepUpPinConfig(pin)
                plain = storage.encodePayloadBytes(itemsSnap, cfg)
                val saved = vaultMutex.withLock {
                    if (sessionGeneration.get() != gen) return@withLock false
                    val curEnv = envelope ?: return@withLock false
                    val updated = VaultCrypto.updatePayload(curEnv, dekCopy, plain!!)
                    storage.saveEnvelope(updated)
                    envelope = updated
                    true
                }
                if (!saved) return@launch
                withContext(Dispatchers.Main) {
                    if (sessionGeneration.get() != gen) return@withContext
                    stepUpPinConfig = cfg
                    stepUpFailedAttempts = 0
                    stepUpLockoutUntilElapsedMs = 0L
                    _ui.update { it.copy(hasStepUpPin = true, stepUpBusy = false, stepUpError = null) }
                    onSuccess()
                    clipboard.showToast("Security PIN saved", "Encrypted with Argon2id inside vault")
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    if (sessionGeneration.get() != gen) return@withContext
                    _ui.update { it.copy(stepUpBusy = false, stepUpError = "Could not save PIN: ${e.message ?: "error"}") }
                }
            } finally {
                pin.fill('\u0000')
                Arrays.fill(dekCopy, 0.toByte())
                plain?.let { Arrays.fill(it, 0.toByte()) }
            }
        }
    }

    fun removeStepUpPin(onSuccess: () -> Unit) {
        val dekCopy = activeDek?.copyOf() ?: return
        val gen = sessionGeneration.get()
        val itemsSnap = _ui.value.items
        _ui.update { it.copy(stepUpBusy = true, stepUpError = null) }
        viewModelScope.launch(Dispatchers.IO + NonCancellable) {
            val plain = storage.encodePayloadBytes(itemsSnap, stepUpPin = null)
            try {
                val saved = vaultMutex.withLock {
                    if (sessionGeneration.get() != gen) return@withLock false
                    val curEnv = envelope ?: return@withLock false
                    val updated = VaultCrypto.updatePayload(curEnv, dekCopy, plain)
                    storage.saveEnvelope(updated)
                    envelope = updated
                    true
                }
                if (!saved) return@launch
                withContext(Dispatchers.Main) {
                    if (sessionGeneration.get() != gen) return@withContext
                    stepUpPinConfig = null
                    stepUpFailedAttempts = 0
                    stepUpLockoutUntilElapsedMs = 0L
                    _ui.update { it.copy(hasStepUpPin = false, stepUpBusy = false, stepUpError = null) }
                    onSuccess()
                    clipboard.showToast("Security PIN removed", "Biometrics or passphrase still required")
                }
            } finally {
                Arrays.fill(dekCopy, 0.toByte())
                Arrays.fill(plain, 0.toByte())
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
            withContext(Dispatchers.Main) {
                if (sessionGeneration.get() != gen) return@withContext
                if (ok) {
                    stepUpFailedAttempts = 0
                    stepUpLockoutUntilElapsedMs = 0L
                    _ui.update { it.copy(stepUpBusy = false, stepUpError = null) }
                    onSuccess()
                } else {
                    stepUpFailedAttempts += 1
                    val cooldownMs = when {
                        stepUpFailedAttempts < 5 -> 0L
                        stepUpFailedAttempts == 5 -> 30_000L
                        stepUpFailedAttempts == 6 -> 60_000L
                        else -> 300_000L
                    }
                    if (cooldownMs > 0L) {
                        stepUpLockoutUntilElapsedMs = SystemClock.elapsedRealtime() + cooldownMs
                    }
                    val msg = if (cooldownMs > 0L) {
                        "Wrong PIN. Locked for ${cooldownMs / 1000L}s (use biometric or passphrase)."
                    } else {
                        "Wrong 6-digit security PIN (${5 - stepUpFailedAttempts} tries before cooldown)."
                    }
                    _ui.update { it.copy(stepUpBusy = false, stepUpError = msg) }
                }
            }
        }
    }

    fun verifyStepUpWithPassphrase(passphrase: CharArray, onSuccess: () -> Unit) {
        val env = envelope ?: run { passphrase.fill('\u0000'); return }
        if (_ui.value.stepUpBusy) {
            passphrase.fill('\u0000')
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
            withContext(Dispatchers.Main) {
                if (sessionGeneration.get() != gen) return@withContext
                if (ok) {
                    stepUpFailedAttempts = 0
                    stepUpLockoutUntilElapsedMs = 0L
                    _ui.update { it.copy(stepUpBusy = false, stepUpError = null) }
                    onSuccess()
                } else {
                    _ui.update { it.copy(stepUpBusy = false, stepUpError = "Incorrect master passphrase.") }
                }
            }
        }
    }

    fun changeMasterPassphrase(oldPass: CharArray, newPass: CharArray, onSuccess: () -> Unit) {
        val gen = sessionGeneration.get()
        if (newPass.size < 8 || newPass.all { it.isWhitespace() }) {
            oldPass.fill('\u0000'); newPass.fill('\u0000')
            _ui.update { it.copy(dialogError = "New passphrase must be at least 8 non-space characters.") }
            return
        }
        val itemsSnapshot = _ui.value.items
        val stepUpSnap = stepUpPinConfig
        _ui.update { it.copy(dialogBusy = true, dialogError = null) }
        viewModelScope.launch(Dispatchers.IO) {
            val envSnap = vaultMutex.withLock { envelope } ?: run {
                oldPass.fill('\u0000'); newPass.fill('\u0000')
                withContext(Dispatchers.Main) { _ui.update { it.copy(dialogBusy = false) } }
                return@launch
            }
            val okOld = try { VaultCrypto.verifyPassphrase(envSnap, oldPass) } finally { oldPass.fill('\u0000') }
            if (!okOld) {
                newPass.fill('\u0000')
                withContext(Dispatchers.Main) {
                    _ui.update { it.copy(dialogBusy = false, dialogError = "Current passphrase is incorrect.") }
                }
                return@launch
            }
            val plain = storage.encodePayloadBytes(itemsSnapshot, stepUpSnap)
            var newDek: ByteArray? = null
            try {
                val (rotatedEnv, createdDek) = VaultCrypto.rotatePassphraseAndDek(newPass, plain)
                newDek = createdDek
                // Persist BEFORE deleting old Keystore key (fixes H2!)
                val committed = vaultMutex.withLock {
                    if (sessionGeneration.get() != gen) {
                        false
                    } else {
                        storage.saveEnvelope(rotatedEnv)
                        envelope = rotatedEnv
                        true
                    }
                }
                if (!committed) {
                    Arrays.fill(createdDek, 0.toByte())
                    return@launch
                }
                BiometricVaultHelper.deleteKey()
                withContext(Dispatchers.Main) {
                    if (sessionGeneration.get() != gen) {
                        Arrays.fill(createdDek, 0.toByte())
                        return@withContext
                    }
                    activeDek?.let { Arrays.fill(it, 0.toByte()) }
                    activeDek = createdDek
                    newDek = null
                    _ui.update { it.copy(dialogBusy = false, biometricEnrolled = false, dialogError = null) }
                    onSuccess()
                    clipboard.showToast("Passphrase rotated", "New DEK active · re-enable biometrics if desired", durationMs = 3400L)
                }
            } catch (e: Exception) {
                newDek?.let { Arrays.fill(it, 0.toByte()) }
                withContext(Dispatchers.Main) {
                    if (sessionGeneration.get() != gen) return@withContext
                    _ui.update { it.copy(dialogBusy = false, dialogError = "Rotation failed: ${e.message ?: "error"}") }
                }
            } finally {
                newPass.fill('\u0000')
                Arrays.fill(plain, 0.toByte())
            }
        }
    }

    /** Prepares export payload bytes in memory BEFORE launching SAF (fixes C4!). */
    fun prepareEncryptedExport(backupPass: CharArray, onReadyToSave: (ExportFormat) -> Unit) {
        if (backupPass.size < 8 || backupPass.all { it.isWhitespace() }) {
            backupPass.fill('\u0000')
            _ui.update { it.copy(dialogError = "Use at least 8 non-space characters.") }
            return
        }
        val gen = sessionGeneration.get()
        val snapshot = _ui.value.items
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
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    if (sessionGeneration.get() != gen) return@withContext
                    _ui.update { it.copy(dialogBusy = false, dialogError = "Export prep failed: ${e.message}") }
                }
            } finally {
                backupPass.fill('\u0000')
            }
        }
    }

    fun verifyAndPreparePlainExport(format: ExportFormat, masterPass: CharArray, onReadyToSave: (ExportFormat) -> Unit) {
        val env = envelope ?: run { masterPass.fill('\u0000'); return }
        val gen = sessionGeneration.get()
        val snapshot = _ui.value.items
        _ui.update { it.copy(dialogBusy = true, dialogError = null) }
        viewModelScope.launch(Dispatchers.IO) {
            val ok = try { VaultCrypto.verifyPassphrase(env, masterPass) } finally { masterPass.fill('\u0000') }
            if (!ok) {
                withContext(Dispatchers.Main) {
                    if (sessionGeneration.get() != gen) return@withContext
                    _ui.update { it.copy(dialogBusy = false, dialogError = "Incorrect master passphrase.") }
                }
                return@launch
            }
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

    fun markBackupCompleted() {
        updatePrefs { it.copy(lastBackupEpochMs = System.currentTimeMillis()) }
    }

    fun stageImportFile(fileName: String, rawText: String, onNeedPassword: () -> Unit) {
        if (_ui.value.loadState != VaultLoadState.Unlocked) {
            clipboard.showToast("Import cancelled", "Vault locked before file loaded")
            return
        }
        _ui.update { it.copy(importError = null, mergePreview = null) }
        if (VaultCrypto.isEncryptedEnvelope(rawText)) {
            pendingEncryptedImportRaw = fileName to rawText
            _ui.update { it.copy(dialogError = null) }
            onNeedPassword()
        } else {
            runCatching {
                storage.parseAnyImportPreview(fileName, rawText, _ui.value.items, sourceEncrypted = false)
            }.onSuccess { preview ->
                _ui.update { it.copy(mergePreview = preview) }
            }.onFailure { err ->
                _ui.update { it.copy(importError = "Import failed: ${err.message ?: "Unsupported file"}") }
            }
        }
    }

    fun decryptStagedImport(backupPass: CharArray, onSuccess: () -> Unit) {
        val (name, raw) = pendingEncryptedImportRaw ?: run { backupPass.fill('\u0000'); return }
        val currentItems = _ui.value.items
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
        val p = _ui.value.mergePreview ?: return
        persistItems(storage.mergeById(_ui.value.items, p.incomingItems, conflictMode))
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
        backgroundedForSaf = false
        suppressAutoLockOnce = false
        lastBackgroundElapsedMs = 0L
        activeDek?.let { Arrays.fill(it, 0.toByte()) }
        activeDek = null
        stepUpPinConfig = null
        stepUpFailedAttempts = 0
        stepUpLockoutUntilElapsedMs = 0L
        envelope = null
        stagedExportBytes?.let { Arrays.fill(it, 0.toByte()) }
        stagedExportBytes = null
        stagedExportFormat = ExportFormat.SECURE_VAULT_ENC
        pendingEncryptedImportRaw = null
        lastDeletedItem = null
        clipboard.onBackground(_ui.value.prefs.clipboardClear)
        viewModelScope.launch(Dispatchers.IO + NonCancellable) {
            vaultMutex.withLock {
                storage.wipeVaultFileAndKey()
                envelope = null
            }
            val cleanPrefs = prefsMutex.withLock {
                val reset = storage.loadPrefs().copy(
                    failedAttempts = 0,
                    lockoutUntilEpochMs = 0L,
                    lockoutUntilElapsedMs = 0L,
                )
                storage.savePrefs(reset)
                reset
            }
            withContext(Dispatchers.Main) {
                _ui.value = VaultUiState(
                    loadState = VaultLoadState.NeedsOnboarding,
                    prefs = cleanPrefs,
                    authError = message,
                    biometricReady = itBioReady(),
                )
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        activeDek?.let { Arrays.fill(it, 0.toByte()) }
        activeDek = null
        stagedExportBytes?.let { Arrays.fill(it, 0.toByte()) }
        stagedExportBytes = null
    }
}
