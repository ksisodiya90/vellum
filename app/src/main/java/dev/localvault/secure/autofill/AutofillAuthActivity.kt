package dev.localvault.secure.autofill

import android.app.assist.AssistStructure
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.provider.Settings
import android.view.View
import android.view.WindowManager
import android.view.autofill.AutofillManager
import android.widget.Toast
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.SecureFlagPolicy
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.lifecycleScope
import dev.localvault.secure.clipboard.VaultClipboardManager
import dev.localvault.secure.crypto.BiometricCapability
import dev.localvault.secure.crypto.BiometricResult
import dev.localvault.secure.crypto.BiometricVaultHelper
import dev.localvault.secure.crypto.PayloadDecryptionException
import dev.localvault.secure.crypto.TotpGenerator
import dev.localvault.secure.crypto.VaultCrypto
import dev.localvault.secure.crypto.VaultEnvelope
import dev.localvault.secure.data.EnvelopeLoadResult
import dev.localvault.secure.data.VaultStorage
import dev.localvault.secure.model.AppPrefs
import dev.localvault.secure.model.CardBranding
import dev.localvault.secure.model.CardHelpers
import dev.localvault.secure.model.ItemGradient
import dev.localvault.secure.model.ItemType
import dev.localvault.secure.model.StepUpPinConfig
import dev.localvault.secure.model.VaultItem
import dev.localvault.secure.ui.components.CardSurfacePattern
import dev.localvault.secure.ui.components.CardTierPill
import dev.localvault.secure.ui.components.CardTypeBadge
import dev.localvault.secure.ui.components.CrtScreenOverlay
import dev.localvault.secure.ui.components.ExpressiveSegmentedControl
import dev.localvault.secure.ui.components.IssuerMonogramBadge
import dev.localvault.secure.ui.components.SecureDialogWindow
import dev.localvault.secure.ui.components.VellumAppIcon
import dev.localvault.secure.ui.theme.LocalVaultExtraColors
import dev.localvault.secure.ui.theme.LocalVaultShapes
import dev.localvault.secure.ui.theme.SecureVaultTheme
import dev.localvault.secure.ui.theme.specularBorder
import dev.localvault.secure.ui.theme.themedSwatch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.util.Arrays
import javax.crypto.AEADBadTagException

/**
 * Non-exported, FLAG_SECURE, overlay-protected activity serving both:
 *  - MODE_FILL: unlocks vault with BiometricPrompt (CryptoObject) or master passphrase,
 *    shows origin-matched logins or cards, gates CVV autofill behind step-up auth,
 *    and optionally copies live 2FA TOTP code via shared sensitive clipboard manager.
 *  - MODE_SAVE: unlocks vault, previews candidate from in-memory `AutofillSaveBuffer`,
 *    and saves encrypted into `vault.enc.json` under process-wide mutex coordination.
 */
class AutofillAuthActivity : FragmentActivity() {
    companion object {
        const val ACTION_FILL = "dev.localvault.secure.AUTOFILL_FILL"
        const val ACTION_SAVE = "dev.localvault.secure.AUTOFILL_SAVE"
        const val EXTRA_MODE = "mode"
        const val MODE_FILL = "fill"
        const val MODE_SAVE = "save"
        const val EXTRA_SAVE_TOKEN = "save_token"
    }

    private lateinit var storage: VaultStorage
    private var envelope: VaultEnvelope? = null
    private var envelopeRevisionAtLoad: Long = VaultEnvelopeRevision.current()
    @Volatile private var destroyedFlag: Boolean = false
    @Volatile private var resultCommitted: Boolean = false
    @Volatile private var biometricPromptActive: Boolean = false
    @Volatile private var activeDek: ByteArray? = null
    private var stepUpPinConfig: StepUpPinConfig? = null
    private var parsedForm: ParsedAutofillForm? = null
    private var saveToken: String? = null
    private var savePending: AutofillSaveBuffer.PendingSave? = null
    private var mode: String = MODE_FILL

    private val prefsState = mutableStateOf(AppPrefs())
    private val itemsState = mutableStateOf<List<VaultItem>>(emptyList())
    private val unlockedState = mutableStateOf(false)
    private val hasStepUpPinState = mutableStateOf(false)
    private val busyState = mutableStateOf(false)
    private val errorState = mutableStateOf<String?>(null)
    private val bioEnrolledState = mutableStateOf(false)
    private val bioReadyState = mutableStateOf(false)
    private val stepUpBusyState = mutableStateOf(false)
    private val stepUpErrorState = mutableStateOf<String?>(null)
    private val pendingCvvCardState = mutableStateOf<VaultItem?>(null)
    private val pendingInsecureLoginState = mutableStateOf<VaultItem?>(null)
    private val showStepUpDialogState = mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        window.decorView.importantForAutofill = View.IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS
        window.decorView.filterTouchesWhenObscured = true
        window.decorView.findViewById<View>(android.R.id.content)?.filterTouchesWhenObscured = true
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            runCatching { window.setHideOverlayWindows(true) }
        }

        storage = VaultStorage(this)
        prefsState.value = normalizeLockout(storage.loadPrefs())
        mode = intent.getStringExtra(EXTRA_MODE) ?: MODE_FILL

        envelopeRevisionAtLoad = VaultEnvelopeRevision.current()
        val envResult = storage.loadEnvelopeResult()
        if (envResult !is EnvelopeLoadResult.Loaded) {
            finishCancelled("Vault not initialized or unreadable.")
            return
        }
        envelope = envResult.envelope
        bioEnrolledState.value = envResult.envelope.biometricSlot != null
        bioReadyState.value = BiometricVaultHelper.capability(this) == BiometricCapability.READY

        if (mode == MODE_SAVE) {
            saveToken = intent.getStringExtra(EXTRA_SAVE_TOKEN)
            savePending = AutofillSaveBuffer.peek(saveToken)
            if (savePending == null) {
                finishCancelled("Save request expired. Please try again.")
                return
            }
        } else {
            val structure: AssistStructure? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                intent.getParcelableExtra(AutofillManager.EXTRA_ASSIST_STRUCTURE, AssistStructure::class.java)
            } else {
                @Suppress("DEPRECATION")
                intent.getParcelableExtra(AutofillManager.EXTRA_ASSIST_STRUCTURE)
            }
            parsedForm = AutofillParser.parse(structure)
            if (parsedForm == null || parsedForm!!.allAuthIds.isEmpty()) {
                finishCancelled("No supported login or card fields found.")
                return
            }
        }

        val origin = if (mode == MODE_SAVE) savePending!!.origin else parsedForm!!.origin

        setContent {
            val prefs by prefsState
            val items by itemsState
            val unlocked by unlockedState
            val busy by busyState
            val err by errorState
            val bioEnrolled by bioEnrolledState
            val bioReady by bioReadyState
            val pendingCvvCard by pendingCvvCardState
            val pendingInsecureLogin by pendingInsecureLoginState
            val showStepUp by showStepUpDialogState
            val hasPin by hasStepUpPinState
            val stepUpBusy by stepUpBusyState
            val stepUpErr by stepUpErrorState

            var lockoutMs by remember { mutableLongStateOf(remainingMasterLockoutMs()) }
            var stepUpLockMs by remember { mutableLongStateOf(remainingStepUpLockoutMs()) }

            LaunchedEffect(prefs.lockoutUntilEpochMs, prefs.lockoutUntilElapsedMs) {
                while (true) {
                    val rem = remainingMasterLockoutMs()
                    lockoutMs = rem
                    if (rem <= 0L) break
                    delay(500L)
                }
            }
            LaunchedEffect(showStepUp, prefs.stepUpLockoutUntilEpochMs, prefs.stepUpLockoutUntilElapsedMs) {
                while (showStepUp) {
                    val rem = remainingStepUpLockoutMs()
                    stepUpLockMs = rem
                    if (rem <= 0L) break
                    delay(500L)
                }
            }

            SecureVaultTheme(
                themeMode = prefs.theme,
                palette = prefs.palette,
                dynamicColor = prefs.dynamicColor,
                uiStyle = prefs.uiStyle,
                uiDensity = prefs.uiDensity,
                crtMode = prefs.crtMode,
                shapePreset = prefs.shapePreset,
                fontPreset = prefs.fontPreset,
                borderPreset = prefs.borderPreset,
                backdropPreset = prefs.backdropPreset,
                cardColorMode = prefs.cardColorMode,
                glowIntensity = prefs.glowIntensity,
            ) {
                val rootShapes = LocalVaultShapes.current
                Box(modifier = Modifier.fillMaxSize()) {
                    if (!unlocked) {
                        AutofillUnlockScreen(
                            origin = origin,
                            isSaveMode = mode == MODE_SAVE,
                            isCardForm = parsedForm?.kind == AutofillFormKind.CARD,
                            biometricEnrolled = bioEnrolled,
                            biometricReady = bioReady,
                            lockoutRemainingMs = lockoutMs,
                            busy = busy,
                            errorMessage = err,
                            onClearError = { errorState.value = null },
                            onUnlockWithBiometric = ::triggerBiometricUnlock,
                            onUnlockWithPassphrase = ::unlockWithPassphrase,
                            onCancel = { finishCancelled() },
                        )
                    } else if (mode == MODE_SAVE) {
                        savePending?.let { pending ->
                            AutofillSaveScreen(
                                pending = pending,
                                existingItems = items,
                                busy = busy,
                                errorMessage = err,
                                onSave = ::saveCandidateItem,
                                onCancel = {
                                    AutofillSaveBuffer.consume(saveToken)
                                    finishCancelled()
                                },
                            )
                        }
                    } else {
                        val form = parsedForm ?: return@Box
                        AutofillPickerScreen(
                            form = form,
                            items = items,
                            onSelectLogin = { item ->
                                if (AutofillMatcher.requiresInsecureConfirm(item, form.origin)) {
                                    pendingInsecureLoginState.value = item
                                } else {
                                    completeLoginFill(item)
                                }
                            },
                            onSelectCard = { card ->
                                val needsCvvStepUp = form.hasCardCvvField &&
                                    card.cvv.isNotBlank() &&
                                    prefs.autofillRequireStepUpForCvv
                                if (needsCvvStepUp) {
                                    pendingCvvCardState.value = card
                                } else {
                                    completeCardFill(card, includeCvv = form.hasCardCvvField && card.cvv.isNotBlank())
                                }
                            },
                            onCancel = { finishCancelled() },
                        )

                        pendingInsecureLogin?.let { login ->
                            AlertDialog(
                                onDismissRequest = { pendingInsecureLoginState.value = null },
                                shape = rootShapes.dialog,
                                properties = DialogProperties(securePolicy = SecureFlagPolicy.SecureOn),
                                icon = {
                                    SecureDialogWindow(blockScreenshots = true, forceSecure = true)
                                    Icon(Icons.Rounded.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                                },
                                title = { Text("Fill on unverified destination?", fontWeight = FontWeight.Bold) },
                                text = {
                                    Text(
                                        "\"${login.site.ifBlank { CardHelpers.displayHost(login.url) }}\" is saved as HTTPS, but this destination is ${form.origin.displayLabel}. Fill anyway?",
                                        style = MaterialTheme.typography.bodySmall,
                                    )
                                },
                                confirmButton = {
                                    Button(
                                        shape = rootShapes.button,
                                        onClick = {
                                            pendingInsecureLoginState.value = null
                                            completeLoginFill(login)
                                        },
                                    ) { Text("Fill anyway") }
                                },
                                dismissButton = {
                                    TextButton(onClick = { pendingInsecureLoginState.value = null }) { Text("Cancel") }
                                },
                            )
                        }

                        pendingCvvCard?.let { card ->
                            CardCvvChoiceDialog(
                                card = card,
                                onFillWithoutCvv = {
                                    pendingCvvCardState.value = null
                                    completeCardFill(card, includeCvv = false)
                                },
                                onVerifyForCvv = {
                                    triggerCardCvvStepUp(card)
                                },
                                onDismiss = { pendingCvvCardState.value = null },
                            )
                        }

                        if (showStepUp) {
                            AutofillStepUpDialog(
                                hasStepUpPin = hasPin,
                                biometricAvailable = bioEnrolled && bioReady && envelope?.biometricSlot != null,
                                busy = stepUpBusy,
                                errorMessage = stepUpErr,
                                lockoutRemainingMs = stepUpLockMs,
                                masterLockoutRemainingMs = lockoutMs,
                                onClearError = { stepUpErrorState.value = null },
                                onTryBiometric = {
                                    pendingCvvCard?.let { triggerCardCvvStepUp(it) }
                                },
                                onVerifyPin = { pinChars ->
                                    verifyStepUpPin(pinChars) {
                                        val c = pendingCvvCardState.value
                                        showStepUpDialogState.value = false
                                        pendingCvvCardState.value = null
                                        if (c != null) completeCardFill(c, includeCvv = true)
                                    }
                                },
                                onVerifyPassphrase = { passChars ->
                                    verifyStepUpPassphrase(passChars) {
                                        val c = pendingCvvCardState.value
                                        showStepUpDialogState.value = false
                                        pendingCvvCardState.value = null
                                        if (c != null) completeCardFill(c, includeCvv = true)
                                    }
                                },
                                onDismiss = {
                                    showStepUpDialogState.value = false
                                    stepUpErrorState.value = null
                                },
                            )
                        }
                    }
                    CrtScreenOverlay(enabled = prefs.crtMode)
                }
            }
        }
    }

    override fun onStop() {
        super.onStop()
        if (!isChangingConfigurations && !isFinishing && !resultCommitted && !biometricPromptActive) {
            finishCancelled()
        }
    }

    private fun currentBootCount(): Int = runCatching {
        Settings.Global.getInt(contentResolver, Settings.Global.BOOT_COUNT)
    }.getOrDefault(-1)

    private fun normalizeLockout(p: AppPrefs): AppPrefs {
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

    private fun remainingMasterLockoutMs(p: AppPrefs = prefsState.value): Long {
        val byEpoch = (p.lockoutUntilEpochMs - System.currentTimeMillis()).coerceAtLeast(0L)
        val byElapsed = if (p.lockoutUntilElapsedMs > 0L) {
            (p.lockoutUntilElapsedMs - SystemClock.elapsedRealtime()).coerceAtLeast(0L)
        } else 0L
        return maxOf(byEpoch, byElapsed)
    }

    private fun remainingStepUpLockoutMs(p: AppPrefs = prefsState.value): Long {
        val byEpoch = (p.stepUpLockoutUntilEpochMs - System.currentTimeMillis()).coerceAtLeast(0L)
        val byElapsed = if (p.stepUpLockoutUntilElapsedMs > 0L) {
            (p.stepUpLockoutUntilElapsedMs - SystemClock.elapsedRealtime()).coerceAtLeast(0L)
        } else 0L
        return maxOf(byEpoch, byElapsed)
    }

    private suspend fun recordMasterFailure(): Pair<Boolean, String> {
        val updated = VaultCoordination.prefsMutex.withLock {
            val cur = storage.loadPrefs()
            val nextFail = cur.failedAttempts + 1
            val delayMs = storage.computeLockoutDelayMs(nextFail)
            val next = cur.copy(
                failedAttempts = nextFail,
                lockoutUntilEpochMs = if (delayMs > 0L) System.currentTimeMillis() + delayMs else 0L,
                lockoutUntilElapsedMs = if (delayMs > 0L) SystemClock.elapsedRealtime() + delayMs else 0L,
                lockoutBootCount = currentBootCount(),
            )
            storage.savePrefs(next)
            next
        }
        withContext(Dispatchers.Main) { prefsState.value = updated }
        VaultEnvelopeRevision.bump()
        if (updated.wipeOnMaxFailures && updated.failedAttempts >= 10) {
            VaultCoordination.vaultMutex.withLock {
                storage.wipeVaultFileAndKey()
            }
            AutofillSaveBuffer.clearAll()
            VaultClipboardManager.shared(this).clearNow("vault wiped", showFeedback = false, force = true)
            val reset = VaultCoordination.prefsMutex.withLock {
                val r = updated.copy(
                    failedAttempts = 0,
                    lockoutUntilEpochMs = 0L,
                    lockoutUntilElapsedMs = 0L,
                    stepUpFailedAttempts = 0,
                    stepUpLockoutUntilEpochMs = 0L,
                    stepUpLockoutUntilElapsedMs = 0L,
                )
                storage.savePrefs(r)
                r
            }
            withContext(Dispatchers.Main) { prefsState.value = reset }
            VaultEnvelopeRevision.bump()
            return true to "Vault wiped after 10 failed attempts."
        }
        val rem = remainingMasterLockoutMs(updated)
        val msg = if (rem > 0L) {
            "Incorrect master passphrase. Wait ${((rem + 999L) / 1000L).coerceAtLeast(1L)}s."
        } else "Incorrect master passphrase."
        return false to msg
    }

    private suspend fun resetMasterFailures() {
        val updated = VaultCoordination.prefsMutex.withLock {
            val next = storage.loadPrefs().copy(
                failedAttempts = 0,
                lockoutUntilEpochMs = 0L,
                lockoutUntilElapsedMs = 0L,
                lockoutBootCount = currentBootCount(),
            )
            storage.savePrefs(next)
            next
        }
        withContext(Dispatchers.Main) { prefsState.value = updated }
    }

    private suspend fun resetStepUpFailures() {
        val updated = VaultCoordination.prefsMutex.withLock {
            val next = storage.loadPrefs().copy(
                stepUpFailedAttempts = 0,
                stepUpLockoutUntilEpochMs = 0L,
                stepUpLockoutUntilElapsedMs = 0L,
                stepUpLockoutBootCount = currentBootCount(),
            )
            storage.savePrefs(next)
            next
        }
        withContext(Dispatchers.Main) { prefsState.value = updated }
    }

    private fun triggerBiometricUnlock() {
        val slot = envelope?.biometricSlot ?: return
        if (remainingMasterLockoutMs() > 0L || busyState.value) return
        biometricPromptActive = true
        BiometricVaultHelper.unlockWithBiometric(this, slot) { result ->
            biometricPromptActive = false
            when (result) {
                is BiometricResult.Unlocked -> onBiometricUnlocked(result.dek)
                BiometricResult.KeyInvalidated -> {
                    lifecycleScope.launch(Dispatchers.IO) {
                        val updated = VaultCoordination.vaultMutex.withLock {
                            envelope?.let { env ->
                                val cleared = env.copy(biometricSlot = null)
                                storage.saveEnvelope(cleared)
                                envelope = cleared
                                VaultEnvelopeRevision.bump()
                                envelopeRevisionAtLoad = VaultEnvelopeRevision.current()
                                cleared
                            }
                        }
                        if (updated != null) BiometricVaultHelper.deleteAllVaultKeys()
                        withContext(Dispatchers.Main) {
                            bioEnrolledState.value = false
                            errorState.value = "Biometric key invalidated. Unlock with your master passphrase."
                        }
                    }
                }
                is BiometricResult.Error -> errorState.value = result.message
                else -> Unit
            }
        }
    }

    private fun onBiometricUnlocked(dek: ByteArray) {
        val env = envelope ?: run { Arrays.fill(dek, 0.toByte()); return }
        busyState.value = true
        lifecycleScope.launch(Dispatchers.IO) {
            var plain: ByteArray? = null
            var kept = false
            try {
                plain = VaultCrypto.decryptPayload(env, dek)
                val decoded = storage.decodePayloadBytes(plain)
                resetMasterFailures()
                val committed = withContext(Dispatchers.Main) {
                    if (destroyedFlag || isFinishing || isDestroyed) {
                        false
                    } else {
                        activeDek?.let { Arrays.fill(it, 0.toByte()) }
                        activeDek = dek
                        stepUpPinConfig = decoded.stepUpPin
                        itemsState.value = decoded.items
                        hasStepUpPinState.value = decoded.stepUpPin != null
                        busyState.value = false
                        errorState.value = null
                        unlockedState.value = true
                        true
                    }
                }
                kept = committed
            } catch (_: Exception) {
                withContext(Dispatchers.Main) {
                    busyState.value = false
                    errorState.value = "Could not decrypt vault. Use master passphrase."
                }
            } finally {
                if (!kept) Arrays.fill(dek, 0.toByte())
                plain?.let { Arrays.fill(it, 0.toByte()) }
            }
        }
    }

    private fun unlockWithPassphrase(passphrase: CharArray) {
        val env = envelope ?: run { passphrase.fill('\u0000'); return }
        if (remainingMasterLockoutMs() > 0L || busyState.value) {
            passphrase.fill('\u0000')
            return
        }
        busyState.value = true
        errorState.value = null
        lifecycleScope.launch(Dispatchers.IO) {
            var dek: ByteArray? = null
            var plain: ByteArray? = null
            try {
                val (uDek, uPlain) = VaultCrypto.unlockWithPassphrase(env, passphrase)
                dek = uDek
                plain = uPlain
                val decoded = storage.decodePayloadBytes(uPlain)
                resetMasterFailures()
                val committed = withContext(Dispatchers.Main) {
                    if (destroyedFlag || isFinishing || isDestroyed) {
                        false
                    } else {
                        activeDek?.let { Arrays.fill(it, 0.toByte()) }
                        activeDek = uDek
                        stepUpPinConfig = decoded.stepUpPin
                        itemsState.value = decoded.items
                        hasStepUpPinState.value = decoded.stepUpPin != null
                        busyState.value = false
                        errorState.value = null
                        unlockedState.value = true
                        true
                    }
                }
                if (committed) dek = null
            } catch (_: AEADBadTagException) {
                val (wiped, msg) = recordMasterFailure()
                withContext(Dispatchers.Main) {
                    if (wiped) finishCancelled(msg)
                    else {
                        busyState.value = false
                        errorState.value = msg
                    }
                }
            } catch (_: PayloadDecryptionException) {
                withContext(Dispatchers.Main) {
                    busyState.value = false
                    errorState.value = "Vault payload is corrupted or tampered."
                }
            } catch (_: Exception) {
                withContext(Dispatchers.Main) {
                    busyState.value = false
                    errorState.value = "Could not open vault."
                }
            } finally {
                passphrase.fill('\u0000')
                dek?.let { Arrays.fill(it, 0.toByte()) }
                plain?.let { Arrays.fill(it, 0.toByte()) }
            }
        }
    }

    private fun triggerCardCvvStepUp(card: VaultItem) {
        val slot = envelope?.biometricSlot
        val dekCopy = activeDek?.copyOf()
        if (bioEnrolledState.value && bioReadyState.value && slot != null && dekCopy != null) {
            biometricPromptActive = true
            BiometricVaultHelper.authenticateStepUp(
                activity = this,
                slot = slot,
                expectedDek = dekCopy,
                title = "Verify to fill CVV",
                subtitle = "${card.nickname.ifBlank { card.network }} · •••• ${card.last4}",
                negativeText = if (hasStepUpPinState.value) "Use PIN / passphrase" else "Use passphrase",
            ) { result ->
                biometricPromptActive = false
                when (result) {
                    BiometricResult.StepUpVerified -> {
                        lifecycleScope.launch(Dispatchers.IO) { resetStepUpFailures() }
                        showStepUpDialogState.value = false
                        pendingCvvCardState.value = null
                        completeCardFill(card, includeCvv = true)
                    }
                    BiometricResult.NegativeButton -> {
                        stepUpErrorState.value = null
                        showStepUpDialogState.value = true
                    }
                    BiometricResult.KeyInvalidated -> {
                        bioEnrolledState.value = false
                        stepUpErrorState.value = "Biometric invalidated. Use PIN or passphrase."
                        showStepUpDialogState.value = true
                    }
                    is BiometricResult.Error -> {
                        stepUpErrorState.value = result.message
                        showStepUpDialogState.value = true
                    }
                    else -> Unit
                }
            }
        } else {
            dekCopy?.let { Arrays.fill(it, 0.toByte()) }
            stepUpErrorState.value = null
            showStepUpDialogState.value = true
        }
    }

    private fun verifyStepUpPin(pin: CharArray, onSuccess: () -> Unit) {
        val cfg = stepUpPinConfig ?: run { pin.fill('\u0000'); return }
        if (remainingStepUpLockoutMs() > 0L || stepUpBusyState.value) {
            pin.fill('\u0000'); return
        }
        stepUpBusyState.value = true
        stepUpErrorState.value = null
        lifecycleScope.launch(Dispatchers.IO) {
            val ok = try { VaultCrypto.verifyStepUpPin(pin, cfg) } finally { pin.fill('\u0000') }
            if (ok) {
                resetStepUpFailures()
                withContext(Dispatchers.Main) {
                    stepUpBusyState.value = false
                    onSuccess()
                }
            } else {
                val updated = VaultCoordination.prefsMutex.withLock {
                    val cur = storage.loadPrefs()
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
                    val next = cur.copy(
                        stepUpFailedAttempts = nextFail,
                        stepUpLockoutUntilEpochMs = if (cooldownMs > 0L) System.currentTimeMillis() + cooldownMs else 0L,
                        stepUpLockoutUntilElapsedMs = if (cooldownMs > 0L) SystemClock.elapsedRealtime() + cooldownMs else 0L,
                        stepUpLockoutBootCount = currentBootCount(),
                    )
                    storage.savePrefs(next)
                    next
                }
                VaultEnvelopeRevision.bump()
                val msg = if (updated.stepUpLockoutUntilElapsedMs > 0L) {
                    val sec = ((remainingStepUpLockoutMs(updated) + 999L) / 1000L).coerceAtLeast(1L)
                    "Wrong PIN. Locked for ${sec}s."
                } else {
                    "Wrong 6-digit security PIN (${(5 - updated.stepUpFailedAttempts).coerceAtLeast(1)} tries left)."
                }
                withContext(Dispatchers.Main) {
                    prefsState.value = updated
                    stepUpBusyState.value = false
                    stepUpErrorState.value = msg
                }
            }
        }
    }

    private fun verifyStepUpPassphrase(passphrase: CharArray, onSuccess: () -> Unit) {
        val env = envelope ?: run { passphrase.fill('\u0000'); return }
        if (remainingMasterLockoutMs() > 0L || stepUpBusyState.value) {
            passphrase.fill('\u0000'); return
        }
        stepUpBusyState.value = true
        stepUpErrorState.value = null
        lifecycleScope.launch(Dispatchers.IO) {
            val ok = try { VaultCrypto.verifyPassphrase(env, passphrase) } finally { passphrase.fill('\u0000') }
            if (ok) {
                resetMasterFailures()
                resetStepUpFailures()
                withContext(Dispatchers.Main) {
                    stepUpBusyState.value = false
                    onSuccess()
                }
            } else {
                val (wiped, msg) = recordMasterFailure()
                withContext(Dispatchers.Main) {
                    if (wiped) finishCancelled(msg)
                    else {
                        stepUpBusyState.value = false
                        stepUpErrorState.value = msg
                    }
                }
            }
        }
    }

    private fun completeLoginFill(item: VaultItem) {
        val form = parsedForm ?: run { finishCancelled(); return }
        val dataset = AutofillParser.buildLoginDataset(this, form, item)
        if (dataset == null) {
            finishCancelled("No matching fields to fill.")
            return
        }
        val originUnsafe = form.origin.isHttpInsecure || form.origin.isSchemeUnknown || form.origin.unverifiedWebClaim
        if (prefsState.value.autofillCopyTotp && item.totpSecret.isNotBlank() && !originUnsafe) {
            TotpGenerator.generate(item.totpSecret)?.let { totp ->
                VaultClipboardManager.shared(this).copy(
                    text = totp.code,
                    label = "2FA code",
                    autoClearEnabled = prefsState.value.clipboardClear,
                    timeoutSec = prefsState.value.clipboardTimeoutSec,
                )
            }
        }
        resultCommitted = true
        val reply = Intent().putExtra(AutofillManager.EXTRA_AUTHENTICATION_RESULT, dataset)
        setResult(RESULT_OK, reply)
        clearSecrets()
        finish()
    }

    private fun completeCardFill(item: VaultItem, includeCvv: Boolean) {
        val form = parsedForm ?: run { finishCancelled(); return }
        val result = AutofillParser.buildCardDatasetDetailed(this, form, item, includeCvv)
        val dataset = result.dataset
        if (dataset == null) {
            val msg = when {
                result.skippedFocusedCvv -> "CVV skipped. Choose Verify & fill CVV to fill this field."
                result.missingCardNumber -> "Card number is empty in Vellum."
                else -> "No matching card fields to fill."
            }
            finishCancelled(msg)
            return
        }
        if (result.skippedFocusedCvv) {
            Toast.makeText(this, "Card details filled (CVV skipped)", Toast.LENGTH_SHORT).show()
        }
        resultCommitted = true
        val reply = Intent().putExtra(AutofillManager.EXTRA_AUTHENTICATION_RESULT, dataset)
        setResult(RESULT_OK, reply)
        clearSecrets()
        finish()
    }

    private fun saveCandidateItem(editedTitle: String, updateExistingId: String?) {
        val dekCopy = activeDek?.copyOf() ?: run { finishCancelled(); return }
        val pending = savePending ?: run { Arrays.fill(dekCopy, 0.toByte()); finishCancelled(); return }
        val snapshotItems = itemsState.value
        val snapshotStepUp = stepUpPinConfig
        busyState.value = true
        errorState.value = null
        lifecycleScope.launch(Dispatchers.IO) {
            var plain: ByteArray? = null
            var wasUpdate = false
            try {
                val saveOutcome = VaultCoordination.vaultMutex.withLock {
                    if (VaultEnvelopeRevision.current() != envelopeRevisionAtLoad) {
                        return@withLock "Vault was updated in another window. Please close and try again."
                    }
                    val curEnv = envelope ?: return@withLock "Vault unavailable."
                    val raw = pending.item
                    val existingIdx = if (updateExistingId != null && raw.type == ItemType.LOGIN) {
                        snapshotItems.indexOfFirst { it.id == updateExistingId && it.type == ItemType.LOGIN }
                    } else -1
                    val updatedItems = if (existingIdx >= 0) {
                        wasUpdate = true
                        val updatedItem = AutofillMatcher.applyLoginUpdate(
                            existing = snapshotItems[existingIdx],
                            candidate = raw,
                            editedTitle = editedTitle,
                        )
                        snapshotItems.toMutableList().also { it[existingIdx] = updatedItem }
                    } else {
                        val finalItem = when (raw.type) {
                            ItemType.CARD -> raw.copy(nickname = editedTitle.trim().take(120).ifBlank { raw.nickname })
                            ItemType.LOGIN -> raw.copy(site = editedTitle.trim().take(120).ifBlank { raw.site })
                            else -> raw
                        }
                        listOf(finalItem) + snapshotItems
                    }
                    plain = storage.encodePayloadBytes(updatedItems, snapshotStepUp)
                    if (plain!!.size.toLong() > VaultStorage.MAX_VAULT_FILE_BYTES) {
                        return@withLock "Vault size limit reached."
                    }
                    val updatedEnv = VaultCrypto.updatePayload(curEnv, dekCopy, plain!!)
                    storage.saveEnvelope(updatedEnv)
                    envelope = updatedEnv
                    VaultEnvelopeRevision.bump()
                    envelopeRevisionAtLoad = VaultEnvelopeRevision.current()
                    null
                }
                if (saveOutcome != null) {
                    withContext(Dispatchers.Main) {
                        busyState.value = false
                        errorState.value = saveOutcome
                    }
                    return@launch
                }
                AutofillSaveBuffer.consume(saveToken)
                withContext(Dispatchers.Main) {
                    Toast.makeText(
                        this@AutofillAuthActivity,
                        if (wasUpdate) "Password updated in Vellum" else "Saved encrypted to Vellum",
                        Toast.LENGTH_SHORT,
                    ).show()
                    resultCommitted = true
                    clearSecrets()
                    finish()
                }
            } catch (_: Exception) {
                withContext(Dispatchers.Main) {
                    busyState.value = false
                    errorState.value = "Could not save item."
                }
            } finally {
                Arrays.fill(dekCopy, 0.toByte())
                plain?.let { Arrays.fill(it, 0.toByte()) }
            }
        }
    }

    private fun finishCancelled(toastMsg: String? = null) {
        if (!toastMsg.isNullOrBlank()) {
            Toast.makeText(this, toastMsg, Toast.LENGTH_SHORT).show()
        }
        setResult(RESULT_CANCELED)
        clearSecrets()
        finish()
    }

    private fun clearSecrets() {
        activeDek?.let { Arrays.fill(it, 0.toByte()) }
        activeDek = null
        stepUpPinConfig = null
        savePending = null
        parsedForm = null
        itemsState.value = emptyList()
        pendingCvvCardState.value = null
        pendingInsecureLoginState.value = null
    }

    override fun onDestroy() {
        destroyedFlag = true
        super.onDestroy()
        if (isFinishing && mode == MODE_SAVE) {
            AutofillSaveBuffer.consume(saveToken)
        }
        clearSecrets()
    }
}

@Composable
private fun AutofillUnlockScreen(
    origin: AutofillOrigin,
    isSaveMode: Boolean,
    isCardForm: Boolean,
    biometricEnrolled: Boolean,
    biometricReady: Boolean,
    lockoutRemainingMs: Long,
    busy: Boolean,
    errorMessage: String?,
    onClearError: () -> Unit,
    onUnlockWithBiometric: () -> Unit,
    onUnlockWithPassphrase: (CharArray) -> Unit,
    onCancel: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val extras = LocalVaultExtraColors.current
    val shapes = LocalVaultShapes.current
    var pass by remember { mutableStateOf("") }
    var showPass by remember { mutableStateOf(false) }
    var autoPrompted by remember { mutableStateOf(false) }
    val lockSec = ((lockoutRemainingMs + 999L) / 1000L).coerceAtLeast(0L)
    val lockedOut = lockSec > 0L

    LaunchedEffect(Unit) {
        if (!autoPrompted && biometricEnrolled && biometricReady && !lockedOut) {
            autoPrompted = true
            onUnlockWithBiometric()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(cs.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding(),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            VellumAppIcon(size = 64.dp, cornerRadius = 20.dp, contentDescription = "Vellum")
            Text(
                text = when {
                    isSaveMode -> "Unlock to save"
                    isCardForm -> "Unlock to fill card"
                    else -> "Unlock to autofill"
                },
                style = MaterialTheme.typography.headlineSmall,
                color = cs.onSurface,
            )
            OriginBanner(origin = origin, prefix = if (isSaveMode) "From:" else "Filling into:")

            if (biometricEnrolled && biometricReady) {
                Button(
                    onClick = onUnlockWithBiometric,
                    enabled = !busy && !lockedOut,
                    shape = shapes.button,
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                ) {
                    Icon(Icons.Rounded.Fingerprint, contentDescription = null, modifier = Modifier.size(22.dp))
                    Spacer(Modifier.size(8.dp))
                    Text("Use biometrics", fontWeight = FontWeight.Bold)
                }
            }

            Surface(
                shape = shapes.card,
                color = extras.cardSurface,
                modifier = Modifier
                    .fillMaxWidth()
                    .specularBorder(shapes.card, isOnGradient = false, isDark = extras.isDark, accent = cs.primary),
            ) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    val afPassTransform = dev.localvault.secure.ui.components.rememberSecretFieldTransformation(
                        revealed = showPass,
                        charset = dev.localvault.secure.ui.components.ScrambleCharset.PASSWORD,
                        durationMs = 300,
                        triggerKey = showPass,
                    )
                    OutlinedTextField(
                        value = pass,
                        onValueChange = { pass = it; onClearError() },
                        label = { Text("Master passphrase") },
                        enabled = !busy && !lockedOut,
                        visualTransformation = afPassTransform,
                        trailingIcon = {
                            IconButton(onClick = { showPass = !showPass }) {
                                Icon(if (showPass) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility, contentDescription = "Toggle visibility")
                            }
                        },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, autoCorrectEnabled = false, imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(
                            onDone = {
                                if (pass.isNotEmpty() && !busy && !lockedOut) {
                                    val c = pass.toCharArray(); pass = ""; onUnlockWithPassphrase(c)
                                }
                            }
                        ),
                        shape = shapes.input,
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    AnimatedVisibility(visible = lockedOut || !errorMessage.isNullOrBlank()) {
                        Surface(shape = shapes.cardCompact, color = cs.errorContainer, modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = if (lockedOut) "Too many attempts. Wait ${lockSec}s." else errorMessage.orEmpty(),
                                color = cs.onErrorContainer,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(10.dp),
                            )
                        }
                    }
                    Button(
                        onClick = {
                            val c = pass.toCharArray(); pass = ""; onUnlockWithPassphrase(c)
                        },
                        enabled = pass.isNotEmpty() && !busy && !lockedOut,
                        shape = shapes.button,
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                    ) {
                        if (busy) {
                            CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(18.dp), color = cs.onPrimary)
                        } else {
                            Text("Unlock", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
            TextButton(onClick = onCancel) { Text("Cancel") }
        }
    }
}

@Composable
private fun AutofillPickerScreen(
    form: ParsedAutofillForm,
    items: List<VaultItem>,
    onSelectLogin: (VaultItem) -> Unit,
    onSelectCard: (VaultItem) -> Unit,
    onCancel: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val extras = LocalVaultExtraColors.current
    val shapes = LocalVaultShapes.current
    var tab by remember(form.kind, form.focusedFieldRole) {
        mutableStateOf(
            if (form.kind == AutofillFormKind.CARD || (form.kind == AutofillFormKind.MIXED && form.isFocusedFieldCard)) {
                AutofillFormKind.CARD
            } else {
                AutofillFormKind.LOGIN
            }
        )
    }
    var search by remember { mutableStateOf("") }
    var showAllLogins by remember { mutableStateOf(false) }

    val matchedLogins = remember(items, form.origin) { AutofillMatcher.matchLogins(items, form.origin) }
    val allLogins = remember(items) { items.filter { it.type == ItemType.LOGIN } }
    val cards = remember(items) { AutofillMatcher.orderedCards(items) }

    val visibleLogins = remember(matchedLogins, allLogins, showAllLogins, search) {
        val base = if (showAllLogins || matchedLogins.isEmpty() || search.isNotBlank()) {
            allLogins.map { item ->
                val hit = matchedLogins.firstOrNull { it.item.id == item.id }
                AutofillMatchResult(item, hit?.score ?: 0, hit?.reason.orEmpty(), hit?.isVerifiedMatch ?: false)
            }
        } else matchedLogins
        val q = search.trim()
        if (q.isEmpty()) base else base.filter { CardHelpers.matchesSearch(it.item, q) }
    }

    val visibleCards = remember(cards, search) {
        val q = search.trim()
        if (q.isEmpty()) cards else cards.filter { CardHelpers.matchesSearch(it, q) }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(cs.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding(),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            IconButton(onClick = onCancel) { Icon(Icons.Rounded.Close, contentDescription = "Cancel") }
            VellumAppIcon(size = 34.dp, cornerRadius = 11.dp, contentDescription = null)
            Text("Choose item to fill", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
        }

        Box(modifier = Modifier.padding(horizontal = 16.dp)) {
            OriginBanner(origin = form.origin, prefix = "Filling into:")
        }
        Spacer(Modifier.height(10.dp))

        if (form.kind == AutofillFormKind.MIXED) {
            Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                ExpressiveSegmentedControl(
                    options = listOf(AutofillFormKind.LOGIN to "Logins", AutofillFormKind.CARD to "Cards"),
                    selected = tab,
                    onSelect = { tab = it },
                )
            }
            Spacer(Modifier.height(10.dp))
        }

        OutlinedTextField(
            value = search,
            onValueChange = { search = it },
            placeholder = { Text(if (tab == AutofillFormKind.CARD) "Search cards…" else "Search logins…") },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
            keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, imeAction = ImeAction.Search),
            shape = shapes.searchBar,
            singleLine = true,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        )
        Spacer(Modifier.height(10.dp))

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (tab == AutofillFormKind.CARD) {
                if (visibleCards.isEmpty()) {
                    item {
                        EmptyAutofillCard("No saved cards found in Vellum.")
                    }
                } else {
                    items(visibleCards, key = { it.id }) { card ->
                        val sw = ItemGradient.pickForItem(card.colorKey, card.id).themedSwatch()
                        val issuer = remember(card.bankKey) { CardBranding.displayIssuerName(card.bankKey) }
                        val last4 = card.last4.ifBlank { CardHelpers.digitsOnly(card.number).takeLast(4) }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(shapes.card)
                                .background(Brush.linearGradient(listOf(sw.start, sw.end)))
                                .specularBorder(shapes.card, isOnGradient = true, isDark = extras.isDark)
                                .clickable { onSelectCard(card) },
                        ) {
                            CardSurfacePattern(modifier = Modifier.matchParentSize(), doubleCorner = false)
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                if (issuer.isNotBlank()) {
                                    IssuerMonogramBadge(issuer = issuer, size = 38.dp, corner = 10.dp)
                                } else {
                                    Box(
                                        modifier = Modifier.size(38.dp).clip(shapes.tileSmall).background(Color.White.copy(alpha = 0.22f)),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(Icons.Rounded.CreditCard, contentDescription = null, tint = Color.White)
                                    }
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        card.nickname.ifBlank { card.network.ifBlank { "Card" } },
                                        color = Color.White,
                                        style = MaterialTheme.typography.titleMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        listOfNotNull(
                                            if (last4.isNotBlank()) "•••• $last4" else null,
                                            CardHelpers.normalizeExpiry(card.expiry).takeIf { it.isNotBlank() },
                                        ).joinToString(" · "),
                                        color = Color.White.copy(alpha = 0.88f),
                                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = extras.codeFont),
                                    )
                                }
                                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    CardTypeBadge(cardType = card.network, compact = true)
                                    CardTierPill(tierKey = card.cardTier)
                                }
                            }
                        }
                    }
                }
            } else {
                if (matchedLogins.isNotEmpty() && !showAllLogins && search.isBlank()) {
                    item {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("Matched for ${form.origin.displayLabel}", style = MaterialTheme.typography.labelLarge, color = cs.primary, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            TextButton(onClick = { showAllLogins = true }) { Text("Show all") }
                        }
                    }
                }
                if (visibleLogins.isEmpty()) {
                    item { EmptyAutofillCard("No matching logins found.") }
                } else {
                    items(visibleLogins, key = { it.item.id }) { res ->
                        val item = res.item
                        val sw = ItemGradient.pickForItem(item.colorKey, item.id).themedSwatch()
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(shapes.card)
                                .background(Brush.linearGradient(listOf(sw.start, sw.end)))
                                .specularBorder(shapes.card, isOnGradient = true, isDark = extras.isDark)
                                .clickable { onSelectLogin(item) },
                        ) {
                            CardSurfacePattern(modifier = Modifier.matchParentSize(), doubleCorner = false)
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Box(
                                    modifier = Modifier.size(40.dp).clip(shapes.tileSmall).background(Color.White.copy(alpha = 0.22f)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(Icons.Rounded.Person, contentDescription = null, tint = Color.White)
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        item.site.ifBlank { CardHelpers.displayHost(item.url).ifBlank { "Login" } },
                                        color = Color.White,
                                        style = MaterialTheme.typography.titleMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    if (item.username.isNotBlank()) {
                                        Text(
                                            item.username,
                                            color = Color.White.copy(alpha = 0.88f),
                                            style = MaterialTheme.typography.bodySmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                                if (res.reason.isNotBlank()) {
                                    Box(
                                        modifier = Modifier
                                            .clip(shapes.badge)
                                            .background(if (res.isVerifiedMatch) Color.White.copy(alpha = 0.24f) else cs.errorContainer.copy(alpha = 0.92f))
                                            .padding(horizontal = 8.dp, vertical = 4.dp),
                                    ) {
                                        Text(
                                            res.reason,
                                            color = if (res.isVerifiedMatch) Color.White else cs.onErrorContainer,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AutofillSaveScreen(
    pending: AutofillSaveBuffer.PendingSave,
    existingItems: List<VaultItem>,
    busy: Boolean,
    errorMessage: String?,
    onSave: (editedTitle: String, updateExistingId: String?) -> Unit,
    onCancel: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val extras = LocalVaultExtraColors.current
    val shapes = LocalVaultShapes.current
    val raw = pending.item
    val matches = remember(existingItems, raw, pending.origin) {
        if (raw.type == ItemType.LOGIN) {
            AutofillMatcher.findMatchingLoginsForUpdate(existingItems, raw, pending.origin)
        } else {
            emptyList()
        }
    }
    val unchangedMatch = remember(matches, raw.password) {
        matches.firstOrNull { it.isExactUserMatch && it.existing.password == raw.password }
    }
    val updatableMatches = remember(matches, raw.password) {
        matches.filter { it.existing.password != raw.password }
    }

    var saveAsNew by remember(updatableMatches) { mutableStateOf(updatableMatches.isEmpty()) }
    var selectedExistingId by remember(updatableMatches) { mutableStateOf(updatableMatches.firstOrNull()?.existing?.id) }
    val selectedExisting = updatableMatches.firstOrNull { it.existing.id == selectedExistingId }?.existing

    var title by remember(raw, saveAsNew, selectedExistingId) {
        mutableStateOf(
            when {
                !saveAsNew && selectedExisting != null -> selectedExisting.site.ifBlank { raw.site }
                raw.type == ItemType.CARD -> raw.nickname
                else -> raw.site
            }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(cs.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        VellumAppIcon(size = 60.dp, cornerRadius = 18.dp, contentDescription = "Vellum")

        if (unchangedMatch != null) {
            val savedSite = unchangedMatch.existing.site.ifBlank { raw.site }
            Text("Already saved in Vellum", style = MaterialTheme.typography.headlineSmall, color = cs.onSurface)
            OriginBanner(origin = pending.origin, prefix = "From:")
            Surface(
                shape = shapes.card,
                color = extras.cardSurface,
                modifier = Modifier
                    .fillMaxWidth()
                    .specularBorder(shapes.card, isOnGradient = false, isDark = extras.isDark, accent = cs.primary),
            ) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(savedSite, style = MaterialTheme.typography.titleMedium, color = cs.onSurface)
                    if (unchangedMatch.existing.username.isNotBlank()) {
                        Text("User: ${unchangedMatch.existing.username}", style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant)
                    }
                    Text(
                        "This password already matches your saved login. No duplicate was created.",
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant,
                    )
                    Button(
                        onClick = onCancel,
                        shape = shapes.button,
                        modifier = Modifier.fillMaxWidth().height(50.dp),
                    ) {
                        Text("Done", fontWeight = FontWeight.Bold)
                    }
                }
            }
            return@Column
        }

        val isUpdateMode = raw.type == ItemType.LOGIN && !saveAsNew && selectedExisting != null
        Text(
            when {
                raw.type == ItemType.CARD -> "Save card to Vellum?"
                isUpdateMode -> "Update password?"
                else -> "Save login to Vellum?"
            },
            style = MaterialTheme.typography.headlineSmall,
            color = cs.onSurface,
        )
        OriginBanner(origin = pending.origin, prefix = "From:")
        Surface(
            shape = shapes.card,
            color = extras.cardSurface,
            modifier = Modifier
                .fillMaxWidth()
                .specularBorder(shapes.card, isOnGradient = false, isDark = extras.isDark, accent = cs.primary),
        ) {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (isUpdateMode && updatableMatches.size > 1) {
                    Text(
                        "Select the saved account to update:",
                        style = MaterialTheme.typography.labelLarge,
                        color = cs.onSurfaceVariant,
                    )
                    updatableMatches.forEach { m ->
                        val picked = m.existing.id == selectedExistingId
                        Surface(
                            shape = shapes.cardCompact,
                            color = if (picked) cs.primaryContainer else cs.surfaceContainerHigh,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(enabled = !busy) { selectedExistingId = m.existing.id },
                        ) {
                            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                                Text(
                                    m.existing.site.ifBlank { CardHelpers.displayHost(m.existing.url).ifBlank { "Login" } },
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (picked) cs.onPrimaryContainer else cs.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    m.existing.username.ifBlank { "(no username)" },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (picked) cs.onPrimaryContainer.copy(alpha = 0.85f) else cs.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text(if (raw.type == ItemType.CARD) "Card nickname" else "Site name") },
                    keyboardOptions = KeyboardOptions(autoCorrectEnabled = false),
                    shape = shapes.input,
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (raw.type == ItemType.CARD) {
                    Text("${raw.network.ifBlank { "Card" }} · •••• ${raw.last4}", style = MaterialTheme.typography.bodyMedium.copy(fontFamily = extras.codeFont))
                    if (raw.expiry.isNotBlank()) Text("Expiry: ${raw.expiry}", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                    if (raw.cvv.isNotBlank()) Text("CVV: ••• (protected behind step-up lock)", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                } else {
                    val displayUser = if (isUpdateMode) {
                        selectedExisting?.username?.ifBlank { raw.username }.orEmpty()
                    } else raw.username
                    if (displayUser.isNotBlank()) Text("User: $displayUser", style = MaterialTheme.typography.bodyMedium)
                    Text(
                        if (isUpdateMode) {
                            "New password: •••••••••• (previous password kept in history)"
                        } else {
                            "Password: •••••••••• (encrypted with AES-256-GCM)"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant,
                    )
                }
                if (!errorMessage.isNullOrBlank()) {
                    Text(errorMessage, color = cs.error, style = MaterialTheme.typography.bodySmall)
                }
                Button(
                    onClick = { onSave(title, if (isUpdateMode) selectedExisting?.id else null) },
                    enabled = !busy,
                    shape = shapes.button,
                    modifier = Modifier.fillMaxWidth().height(50.dp),
                ) {
                    if (busy) CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(18.dp), color = cs.onPrimary)
                    else Text(if (isUpdateMode) "Update password" else "Save encrypted", fontWeight = FontWeight.Bold)
                }
                if (raw.type == ItemType.LOGIN && updatableMatches.isNotEmpty()) {
                    TextButton(
                        onClick = { saveAsNew = !saveAsNew },
                        enabled = !busy,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(if (saveAsNew) "Update existing login instead" else "Save as new login instead")
                    }
                }
                OutlinedButton(onClick = onCancel, enabled = !busy, shape = shapes.button, modifier = Modifier.fillMaxWidth()) {
                    Text("Skip")
                }
            }
        }
    }
}

@Composable
private fun OriginBanner(origin: AutofillOrigin, prefix: String) {
    val cs = MaterialTheme.colorScheme
    val shapes = LocalVaultShapes.current
    val warnMsg = when {
        origin.unverifiedWebClaim -> "This app isn't a verified browser — confirm its package name before filling."
        origin.isHttpInsecure -> "Insecure HTTP page — verify carefully before filling."
        origin.isSchemeUnknown -> "Connection security could not be verified — check before filling."
        origin.isPunycode -> "Internationalized (punycode) domain — verify spelling carefully."
        else -> null
    }
    val warn = warnMsg != null
    Surface(
        shape = shapes.cardCompact,
        color = if (warn) cs.errorContainer else cs.secondaryContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                if (warn) Icons.Rounded.Warning else Icons.Rounded.Lock,
                contentDescription = null,
                tint = if (warn) cs.onErrorContainer else cs.onSecondaryContainer,
                modifier = Modifier.size(18.dp),
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    "$prefix ${origin.displayLabel}",
                    style = MaterialTheme.typography.labelLarge,
                    color = if (warn) cs.onErrorContainer else cs.onSecondaryContainer,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (warnMsg != null) {
                    Text(
                        warnMsg,
                        style = MaterialTheme.typography.labelSmall,
                        color = cs.onErrorContainer,
                    )
                }
            }
        }
    }
}

@Composable
private fun EmptyAutofillCard(message: String) {
    val shapes = LocalVaultShapes.current
    Surface(shape = shapes.cardCompact, color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
        Text(message, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(20.dp))
    }
}

@Composable
private fun CardCvvChoiceDialog(
    card: VaultItem,
    onFillWithoutCvv: () -> Unit,
    onVerifyForCvv: () -> Unit,
    onDismiss: () -> Unit,
) {
    val shapes = LocalVaultShapes.current
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = shapes.dialog,
        properties = DialogProperties(securePolicy = SecureFlagPolicy.SecureOn),
        icon = {
            SecureDialogWindow(blockScreenshots = true, forceSecure = true)
            Icon(Icons.Rounded.Lock, contentDescription = null)
        },
        title = { Text("Fill CVV too?", fontWeight = FontWeight.Bold) },
        text = {
            Text(
                "${card.nickname.ifBlank { card.network }} (•••• ${card.last4}) has a saved CVV protected by Reveal Lock. Verify once to include it, or fill the card without CVV.",
                style = MaterialTheme.typography.bodySmall,
            )
        },
        confirmButton = {
            Button(onClick = onVerifyForCvv, shape = shapes.button) { Text("Verify & fill CVV") }
        },
        dismissButton = {
            Row {
                TextButton(onClick = onDismiss) { Text("Cancel") }
                TextButton(onClick = onFillWithoutCvv) { Text("Without CVV") }
            }
        },
    )
}

@Composable
private fun AutofillStepUpDialog(
    hasStepUpPin: Boolean,
    biometricAvailable: Boolean,
    busy: Boolean,
    errorMessage: String?,
    lockoutRemainingMs: Long,
    masterLockoutRemainingMs: Long,
    onClearError: () -> Unit,
    onTryBiometric: () -> Unit,
    onVerifyPin: (CharArray) -> Unit,
    onVerifyPassphrase: (CharArray) -> Unit,
    onDismiss: () -> Unit,
) {
    val extras = LocalVaultExtraColors.current
    val shapes = LocalVaultShapes.current
    var usePin by remember(hasStepUpPin) { mutableStateOf(hasStepUpPin) }
    var pinInput by remember { mutableStateOf("") }
    var passInput by remember { mutableStateOf("") }
    val lockSec = ((lockoutRemainingMs + 999L) / 1000L).coerceAtLeast(0L)
    val lockedOut = lockSec > 0L
    val masterLockSec = ((masterLockoutRemainingMs + 999L) / 1000L).coerceAtLeast(0L)
    val masterLockedOut = masterLockSec > 0L

    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        shape = shapes.dialog,
        properties = DialogProperties(securePolicy = SecureFlagPolicy.SecureOn),
        icon = {
            SecureDialogWindow(blockScreenshots = true, forceSecure = true)
            Icon(Icons.Rounded.Lock, contentDescription = null)
        },
        title = { Text("Verify to fill CVV", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (hasStepUpPin) {
                    ExpressiveSegmentedControl(
                        options = listOf(true to "6-digit PIN", false to "Passphrase"),
                        selected = usePin,
                        onSelect = { usePin = it; onClearError() },
                    )
                }
                if (usePin) {
                    OutlinedTextField(
                        value = pinInput,
                        onValueChange = { raw ->
                            val clean = CardHelpers.digitsOnly(raw).take(6)
                            pinInput = clean
                            onClearError()
                            if (clean.length == 6 && !busy && !lockedOut) {
                                val chars = clean.toCharArray(); pinInput = ""; onVerifyPin(chars)
                            }
                        },
                        enabled = !busy && !lockedOut,
                        label = { Text("6-digit security PIN") },
                        visualTransformation = PasswordVisualTransformation(),
                        textStyle = TextStyle(fontFamily = extras.codeFont, fontSize = 18.sp, letterSpacing = 4.sp),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword, autoCorrectEnabled = false, imeAction = ImeAction.Done),
                        singleLine = true,
                        shape = shapes.input,
                        modifier = Modifier.fillMaxWidth(),
                    )
                } else {
                    OutlinedTextField(
                        value = passInput,
                        onValueChange = { passInput = it; onClearError() },
                        enabled = !busy && !masterLockedOut,
                        label = { Text("Master passphrase") },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, autoCorrectEnabled = false, imeAction = ImeAction.Done),
                        singleLine = true,
                        shape = shapes.input,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                if (biometricAvailable) {
                    OutlinedButton(onClick = onTryBiometric, enabled = !busy && !masterLockedOut, shape = shapes.button, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Rounded.Fingerprint, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.size(8.dp))
                        Text("Use fingerprint")
                    }
                }
                val msg = when {
                    usePin && lockedOut -> "Too many attempts · wait ${lockSec}s"
                    !usePin && masterLockedOut -> "Too many attempts · wait ${masterLockSec}s"
                    else -> errorMessage
                }
                if (!msg.isNullOrBlank()) {
                    Text(msg, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !busy && if (usePin) !lockedOut else !masterLockedOut,
                shape = shapes.button,
                onClick = {
                    if (usePin && pinInput.length == 6) {
                        val c = pinInput.toCharArray(); pinInput = ""; onVerifyPin(c)
                    } else if (!usePin && passInput.isNotEmpty()) {
                        val c = passInput.toCharArray(); passInput = ""; onVerifyPassphrase(c)
                    }
                },
            ) { Text("Verify") }
        },
        dismissButton = { TextButton(enabled = !busy, onClick = onDismiss) { Text("Cancel") } },
    )
}
