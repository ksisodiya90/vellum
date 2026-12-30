package dev.localvault.secure

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.CreditCard
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.LockClock
import androidx.compose.material.icons.outlined.Password
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockClock
import androidx.compose.material.icons.rounded.Password
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Pin
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.SecureFlagPolicy
import androidx.core.content.FileProvider
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import dev.localvault.secure.clipboard.ToastState
import dev.localvault.secure.crypto.BiometricResult
import dev.localvault.secure.crypto.BiometricVaultHelper
import dev.localvault.secure.crypto.PasswordGenerator
import dev.localvault.secure.crypto.SecurityAudit
import dev.localvault.secure.crypto.TotpGenerator
import dev.localvault.secure.crypto.VaultCrypto
import dev.localvault.secure.model.CardHelpers
import dev.localvault.secure.model.ConflictMode
import dev.localvault.secure.model.ExportFormat
import dev.localvault.secure.model.ItemType
import dev.localvault.secure.model.ParsedCardPaste
import dev.localvault.secure.model.VaultItem
import dev.localvault.secure.model.VaultSortOrder
import dev.localvault.secure.ui.components.AuroraMood
import dev.localvault.secure.ui.components.CrtBootOverlay
import dev.localvault.secure.ui.components.CrtScreenOverlay
import dev.localvault.secure.ui.components.DynamicAuroraBackdrop
import dev.localvault.secure.ui.components.ExpressiveSegmentedControl
import dev.localvault.secure.ui.components.SecureDialogWindow
import dev.localvault.secure.ui.components.StrengthMeterBar
import dev.localvault.secure.ui.components.TelemetryStatusStrip
import dev.localvault.secure.ui.components.VaultSnackbarBanner
import dev.localvault.secure.ui.components.VellumAppIcon
import dev.localvault.secure.ui.screens.AddTotpDialog
import dev.localvault.secure.ui.screens.AuthenticatorScreen
import dev.localvault.secure.ui.screens.BackupScreen
import dev.localvault.secure.ui.screens.CardScannerScreen
import dev.localvault.secure.ui.screens.CardsTabContent
import dev.localvault.secure.ui.screens.CorruptVaultRecoveryScreen
import dev.localvault.secure.ui.screens.EditorSheet
import dev.localvault.secure.ui.screens.MoreTabContent
import dev.localvault.secure.ui.screens.OnboardingCreateVaultScreen
import dev.localvault.secure.ui.screens.PinPassTab
import dev.localvault.secure.ui.screens.PinsAndPasswordsScreen
import dev.localvault.secure.ui.screens.ScannedTotpPayload
import dev.localvault.secure.ui.screens.SecurityScreen
import dev.localvault.secure.ui.screens.TotpQrScannerScreen
import dev.localvault.secure.ui.screens.UnlockVaultScreen
import dev.localvault.secure.ui.screens.readClipboardText
import dev.localvault.secure.ui.theme.ExpressiveMotion
import dev.localvault.secure.ui.theme.LocalVaultExtraColors
import dev.localvault.secure.ui.theme.LocalVaultShapes
import dev.localvault.secure.ui.theme.SecureVaultTheme
import dev.localvault.secure.ui.theme.specularBorder
import dev.localvault.secure.ui.theme.tintedElevation
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.charset.CodingErrorAction
import java.time.LocalDate
import java.util.Arrays

private const val MAX_IMPORT_BYTES = 16 * 1024 * 1024 // 16 MiB bound

private enum class SecureTab(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
) {
    CARDS("Cards", Icons.Rounded.CreditCard, Icons.Outlined.CreditCard),
    PIN_PASS("PIN & Pass", Icons.Rounded.Password, Icons.Outlined.Password),
    TWO_FA("2FA", Icons.Rounded.LockClock, Icons.Outlined.LockClock),
    MORE("More", Icons.Rounded.GridView, Icons.Outlined.GridView),
}

private enum class TopBarPage {
    BACKUP,
    SECURITY,
}

private enum class EncryptedExportAction {
    SAVE_LOCAL,
    SAVE_GOOGLE_DRIVE,
    SHARE_GOOGLE_DRIVE,
}

private enum class TotpScanTarget {
    ADD_DIALOG,
    EDITOR,
}

private enum class AuthDialogKind {
    ENCRYPTED_EXPORT_REAUTH,
    ENCRYPTED_EXPORT_PASS,
    PLAIN_EXPORT_REAUTH,
    IMPORT_DECRYPT_PASS,
    CHANGE_MASTER_PASS,
}

@Composable
fun SecureVaultApp(
    activity: FragmentActivity,
    vm: VaultViewModel,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val lifecycleOwner = LocalLifecycleOwner.current

    val ui by vm.ui.collectAsState()
    val clipboardBanner by vm.clipboard.banner.collectAsState()
    val toastState by vm.clipboard.toast.collectAsState()
    var lastToast by remember { mutableStateOf<ToastState?>(null) }
    if (toastState != null) lastToast = toastState

    var activeTab by remember { mutableStateOf(SecureTab.CARDS) }
    var activeOverlayPage by remember { mutableStateOf<TopBarPage?>(null) }
    var pinPassSubTab by remember { mutableStateOf(PinPassTab.PINS) }
    var searchQuery by remember { mutableStateOf("") }
    var auditFilterIds by remember { mutableStateOf<Set<String>?>(null) }

    var fabMenuExpanded by remember { mutableStateOf(false) }
    var scannerOpen by remember { mutableStateOf(false) }
    var returnToEditorOnScanCancel by remember { mutableStateOf(false) }
    var editorOpen by remember { mutableStateOf(false) }
    var editorDefaultType by remember { mutableStateOf(ItemType.CARD) }
    var editingItem by remember { mutableStateOf<VaultItem?>(null) }
    var prefillScan by remember { mutableStateOf<ParsedCardPaste?>(null) }
    var prefillPassword by remember { mutableStateOf<String?>(null) }

    var showAddTotpDialog by remember { mutableStateOf(false) }
    var totpPrefillSite by remember { mutableStateOf("") }
    var totpPrefillAccount by remember { mutableStateOf("") }
    var totpPrefillSecret by remember { mutableStateOf("") }
    var totpScannerOpen by remember { mutableStateOf(false) }
    var totpScanTarget by remember { mutableStateOf(TotpScanTarget.ADD_DIALOG) }
    var pendingEditorTotp by remember { mutableStateOf<ScannedTotpPayload?>(null) }

    var offerBioAfterCreate by remember { mutableStateOf(false) }
    var authDialog by remember { mutableStateOf<AuthDialogKind?>(null) }
    var pendingExportFormat by remember { mutableStateOf(ExportFormat.SECURE_VAULT_ENC) }
    var pendingEncryptedAction by remember { mutableStateOf(EncryptedExportAction.SAVE_LOCAL) }
    var lockoutRemainingMs by remember { mutableLongStateOf(vm.remainingLockoutMs()) }
    var privacyCoverVisible by remember { mutableStateOf(false) }
    var crtBootTrigger by remember { mutableIntStateOf(0) }
    var previewCrtBootActive by remember { mutableStateOf(false) }
    var autofillEnabled by remember {
        mutableStateOf(
            runCatching {
                context.getSystemService(android.view.autofill.AutofillManager::class.java)
                    ?.hasEnabledAutofillServices() == true
            }.getOrDefault(false)
        )
    }

    // Step-up Reveal Lock UI state (for CVV, Card PIN, standalone PIN & Security PIN management)
    var showStepUpDialog by remember { mutableStateOf(false) }
    var stepUpPromptLabel by remember { mutableStateOf("Verify to reveal") }
    var pendingStepUpAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    var stepUpLockoutMs by remember { mutableLongStateOf(0L) }
    var showSetStepUpPinDialog by remember { mutableStateOf(false) }

    // Clear all transient unlocked UI state (including stale toast) whenever vault locks, resets, or errors.
    LaunchedEffect(ui.loadState) {
        if (ui.loadState != VaultLoadState.Unlocked) {
            scannerOpen = false
            returnToEditorOnScanCancel = false
            editorOpen = false
            editingItem = null
            prefillScan = null
            prefillPassword = null
            showAddTotpDialog = false
            totpPrefillSite = ""
            totpPrefillAccount = ""
            totpPrefillSecret = ""
            totpScannerOpen = false
            pendingEditorTotp = null
            authDialog = null
            fabMenuExpanded = false
            offerBioAfterCreate = false
            showStepUpDialog = false
            showSetStepUpPinDialog = false
            pendingStepUpAction = null
            lastToast = null
            activeOverlayPage = null
            searchQuery = ""
            auditFilterIds = null
        }
    }

    // Auto-prune expired 20s revealed CVV/PIN entries
    LaunchedEffect(ui.revealedSecrets.isNotEmpty()) {
        while (ui.revealedSecrets.isNotEmpty()) {
            vm.pruneExpiredReveals()
            delay(500L)
        }
    }

    // Drive Step-Up 6-digit PIN cooldown countdown monotonically
    LaunchedEffect(showStepUpDialog, ui.stepUpError, ui.prefs.stepUpLockoutUntilEpochMs, ui.prefs.stepUpLockoutUntilElapsedMs) {
        while (showStepUpDialog) {
            val rem = vm.remainingStepUpLockoutMs()
            stepUpLockoutMs = rem
            if (rem <= 0L) break
            delay(500L)
        }
    }

    // Drive UnlockVaultScreen countdown from monotonic elapsedRealtime()
    LaunchedEffect(ui.loadState, ui.prefs.lockoutUntilEpochMs, ui.prefs.lockoutUntilElapsedMs) {
        while (ui.loadState == VaultLoadState.Locked) {
            val rem = vm.remainingLockoutMs()
            lockoutRemainingMs = rem
            if (rem <= 0L) break
            delay(500L)
        }
    }

    // Lifecycle hook: ON_PAUSE privacy veil + immediate hide; ON_STOP auto-lock + clipboard clear; ON_START retry clear
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE -> {
                    privacyCoverVisible = true
                    vm.hideAllSecrets()
                }
                Lifecycle.Event.ON_RESUME -> {
                    privacyCoverVisible = false
                    vm.onAppForeground()
                    autofillEnabled = runCatching {
                        context.getSystemService(android.view.autofill.AutofillManager::class.java)
                            ?.hasEnabledAutofillServices() == true
                    }.getOrDefault(false)
                }
                Lifecycle.Event.ON_STOP -> vm.onAppBackground()
                Lifecycle.Event.ON_START -> vm.onAppForeground()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // SAF Document Launchers (using stagedExportBytes/format from ViewModel so recreation can't lose format — C4!)
    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("*/*")
    ) { uri: Uri? ->
        val staged = vm.consumeStagedExport()
        if (uri == null || staged == null) {
            staged?.first?.let { Arrays.fill(it, 0.toByte()) }
            return@rememberLauncherForActivityResult
        }
        val (bytes, fmt) = staged
        scope.launch(Dispatchers.IO) {
            val ok = try {
                val stream = try {
                    context.contentResolver.openOutputStream(uri, "wt")
                } catch (_: IllegalArgumentException) {
                    context.contentResolver.openOutputStream(uri)
                }
                stream?.use { it.write(bytes) } != null
            } catch (_: Exception) {
                false
            } finally {
                Arrays.fill(bytes, 0.toByte())
            }
            if (ok && fmt.encrypted) vm.markBackupCompleted()
            vm.clipboard.showToast(
                title = if (ok) "Exported ${fmt.label}" else "Export failed",
                subtitle = if (ok && !fmt.encrypted) "Delete plaintext file after transfer" else if (ok) "Argon2id + AES-256-GCM" else "",
                durationMs = 3200L,
            )
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            val gen = vm.currentSessionGen()
            scope.launch(Dispatchers.IO) {
                var rawBytes: ByteArray? = null
                try {
                    val name = queryDisplayName(context, uri) ?: "backup.json"
                    rawBytes = context.contentResolver.openInputStream(uri)?.use { input ->
                        val out = ByteArrayOutputStream()
                        val buf = ByteArray(8192)
                        var total = 0
                        while (true) {
                            val r = input.read(buf)
                            if (r == -1) break
                            total += r
                            if (total > MAX_IMPORT_BYTES) throw IllegalArgumentException("File exceeds 16 MB limit.")
                            out.write(buf, 0, r)
                        }
                        out.toByteArray()
                    } ?: throw IllegalArgumentException("Could not read file.")
                    val decoder = Charsets.UTF_8.newDecoder()
                        .onMalformedInput(CodingErrorAction.REPORT)
                        .onUnmappableCharacter(CodingErrorAction.REPORT)
                    val rawText = decoder.decode(ByteBuffer.wrap(rawBytes)).toString()
                    withContext(Dispatchers.Main) {
                        vm.stageImportFile(name, rawText, expectedGen = gen) { authDialog = AuthDialogKind.IMPORT_DECRYPT_PASS }
                    }
                } catch (e: IllegalArgumentException) {
                    vm.clipboard.showToast("Import failed", e.message ?: "Invalid file")
                } catch (_: Exception) {
                    vm.clipboard.showToast("Import failed", "File is not valid UTF-8 text or could not be read.")
                } finally {
                    rawBytes?.let { Arrays.fill(it, 0.toByte()) }
                }
            }
        }
    }

    fun enrollBiometric() {
        val dekCopy = vm.getActiveDekCopy() ?: return
        val gen = vm.currentSessionGen()
        val dekGen = vm.currentDekGen()
        BiometricVaultHelper.enrollBiometric(activity, dekCopy) { result ->
            when (result) {
                is BiometricResult.Enrolled -> vm.onBiometricEnrolled(result.slot, gen, dekGen)
                BiometricResult.Cancelled -> Unit
                is BiometricResult.Error -> vm.clipboard.showToast("Biometric setup failed", result.message, durationMs = 3200L)
                else -> Unit
            }
        }
    }

    fun unlockBiometric() {
        val slot = vm.getBiometricSlotSnapshot() ?: return
        if (vm.remainingLockoutMs() > 0L) return
        BiometricVaultHelper.unlockWithBiometric(activity, slot) { result ->
            when (result) {
                is BiometricResult.Unlocked -> vm.onBiometricUnlocked(result.dek)
                BiometricResult.KeyInvalidated -> vm.onBiometricKeyInvalidated()
                BiometricResult.Cancelled, BiometricResult.NegativeButton -> Unit
                is BiometricResult.Error -> vm.onBiometricError(result.message)
                is BiometricResult.Enrolled, BiometricResult.StepUpVerified -> Unit
            }
        }
    }

    fun openStepUpFallback(label: String, onVerified: () -> Unit) {
        stepUpPromptLabel = label
        pendingStepUpAction = onVerified
        stepUpLockoutMs = vm.remainingStepUpLockoutMs()
        vm.clearStepUpError()
        showStepUpDialog = true
    }

    fun requestStepUp(label: String, onVerified: () -> Unit) {
        val slot = vm.getBiometricSlotSnapshot()
        val dekCopy = vm.getActiveDekCopy()
        if (ui.biometricEnrolled && ui.biometricReady && slot != null && dekCopy != null) {
            val gen = vm.currentSessionGen()
            BiometricVaultHelper.authenticateStepUp(
                activity = activity,
                slot = slot,
                expectedDek = dekCopy,
                title = "Verify to continue",
                subtitle = label,
                negativeText = if (ui.hasStepUpPin) "Use PIN / passphrase" else "Use passphrase",
            ) { result ->
                when (result) {
                    BiometricResult.StepUpVerified -> {
                        if (vm.currentSessionGen() == gen) {
                            vm.resetStepUpLockout()
                            onVerified()
                        }
                    }
                    BiometricResult.NegativeButton -> {
                        if (vm.currentSessionGen() == gen) openStepUpFallback(label, onVerified)
                    }
                    BiometricResult.KeyInvalidated -> {
                        vm.onBiometricKeyInvalidated()
                        if (vm.currentSessionGen() == gen) openStepUpFallback(label, onVerified)
                    }
                    BiometricResult.Cancelled -> Unit
                    is BiometricResult.Error -> {
                        vm.clipboard.showToast("Biometric unavailable", result.message, durationMs = 2600L)
                        if (vm.currentSessionGen() == gen) openStepUpFallback(label, onVerified)
                    }
                    else -> Unit
                }
            }
        } else {
            dekCopy?.let { Arrays.fill(it, 0.toByte()) }
            openStepUpFallback(label, onVerified)
        }
    }

    SecureVaultTheme(
        themeMode = ui.prefs.theme,
        palette = ui.prefs.palette,
        dynamicColor = ui.prefs.dynamicColor,
        uiStyle = ui.prefs.uiStyle,
        uiDensity = ui.prefs.uiDensity,
        crtMode = ui.prefs.crtMode,
        shapePreset = ui.prefs.shapePreset,
        fontPreset = ui.prefs.fontPreset,
        borderPreset = ui.prefs.borderPreset,
        backdropPreset = ui.prefs.backdropPreset,
        cardColorMode = ui.prefs.cardColorMode,
        glowIntensity = ui.prefs.glowIntensity,
    ) {
        val cs = MaterialTheme.colorScheme

        LaunchedEffect(ui.loadState) {
            if (ui.prefs.crtBootAnim && (ui.loadState == VaultLoadState.Locked || ui.loadState == VaultLoadState.Unlocked)) {
                crtBootTrigger += 1
            }
        }

        Box(modifier = Modifier.fillMaxSize()) {
            AnimatedContent(
            targetState = ui.loadState,
            transitionSpec = { fadeIn(ExpressiveMotion.defaultEffects()) togetherWith fadeOut(ExpressiveMotion.fastEffects()) },
            label = "rootState",
        ) { loadState ->
            when (loadState) {
                VaultLoadState.Loading -> Box(Modifier.fillMaxSize())

                VaultLoadState.NeedsOnboarding -> OnboardingCreateVaultScreen(
                    isBusy = ui.authBusy,
                    errorMessage = ui.authError,
                    onClearError = vm::clearAuthError,
                    onCreateVault = { chars ->
                        vm.createVault(chars) { offerBioAfterCreate = true }
                    },
                )

                is VaultLoadState.Corrupt -> CorruptVaultRecoveryScreen(
                    reason = loadState.reason,
                    onResetVault = { vm.wipeAndReset() },
                )

                VaultLoadState.Locked -> UnlockVaultScreen(
                    biometricEnrolled = ui.biometricEnrolled,
                    biometricReady = ui.biometricReady,
                    bioInvalidatedNotice = ui.bioInvalidatedNotice,
                    lockoutRemainingMs = lockoutRemainingMs,
                    failedAttempts = ui.prefs.failedAttempts,
                    wipeOnMaxFailures = ui.prefs.wipeOnMaxFailures,
                    isBusy = ui.authBusy,
                    errorMessage = ui.authError,
                    onClearError = vm::clearAuthError,
                    onUnlockWithPassphrase = vm::unlockWithPassphrase,
                    onUnlockWithBiometric = ::unlockBiometric,
                )

                VaultLoadState.Unlocked -> {
                    val audit = remember(ui.items) { SecurityAudit.analyzeVault(ui.items) }
                    val backupOverdue = remember(ui.prefs.lastBackupEpochMs) {
                        ui.prefs.lastBackupEpochMs <= 0L ||
                            (System.currentTimeMillis() - ui.prefs.lastBackupEpochMs) > 30L * 24 * 60 * 60 * 1000
                    }

                    fun lockNow() {
                        activeOverlayPage = null
                        searchQuery = ""
                        auditFilterIds = null
                        fabMenuExpanded = false
                        editorOpen = false
                        showAddTotpDialog = false
                        vm.lockVault()
                    }

                    fun openTotpPasteFromClipboard() {
                        val raw = readClipboardText(context).orEmpty().trim()
                        val meta = TotpGenerator.parseOtpAuthMetadata(raw)
                        if (meta != null) {
                            totpPrefillSite = meta.issuer
                            totpPrefillAccount = meta.account
                            totpPrefillSecret = raw
                        } else {
                            totpPrefillSite = ""
                            totpPrefillAccount = ""
                            totpPrefillSecret = ""
                            vm.clipboard.showToast(
                                "No 2FA setup key found",
                                "Paste an otpauth:// link or Base32 key manually.",
                                durationMs = 2800L,
                            )
                        }
                        showAddTotpDialog = true
                    }

                    BackHandler(enabled = activeOverlayPage != null && !fabMenuExpanded && !scannerOpen) {
                        activeOverlayPage = null
                    }
                    BackHandler(enabled = fabMenuExpanded && !scannerOpen) {
                        fabMenuExpanded = false
                    }

                    // Fullscreen Offline Card Scanner Overlay
                    if (scannerOpen) {
                        BackHandler(enabled = true) {
                            scannerOpen = false
                            if (returnToEditorOnScanCancel) {
                                returnToEditorOnScanCancel = false
                                editorOpen = true
                            }
                        }
                        CardScannerScreen(
                            onScanned = { scan ->
                                scannerOpen = false
                                returnToEditorOnScanCancel = false
                                prefillPassword = null
                                prefillScan = scan
                                editorDefaultType = ItemType.CARD
                                editorOpen = true
                            },
                            onCancel = {
                                scannerOpen = false
                                if (returnToEditorOnScanCancel) {
                                    returnToEditorOnScanCancel = false
                                    editorOpen = true
                                }
                            },
                        )
                        return@AnimatedContent
                    }

                    val haptics = LocalHapticFeedback.current
                    val currentMood = when (activeOverlayPage) {
                        TopBarPage.BACKUP -> AuroraMood.BACKUP
                        TopBarPage.SECURITY -> AuroraMood.SECURITY
                        null -> when (activeTab) {
                            SecureTab.CARDS -> AuroraMood.CARDS
                            SecureTab.PIN_PASS -> when (pinPassSubTab) {
                                PinPassTab.PINS -> AuroraMood.PINS
                                PinPassTab.PASSWORDS -> AuroraMood.LOGINS
                                PinPassTab.GENERATOR -> AuroraMood.GENERATOR
                            }
                            SecureTab.TWO_FA -> AuroraMood.TWO_FA
                            SecureTab.MORE -> AuroraMood.MORE
                        }
                    }

                    val cardsCount = remember(ui.items) { ui.items.count { it.type == ItemType.CARD } }
                    val pinsCount = remember(ui.items) {
                        ui.items.count { it.type == ItemType.PIN } + ui.items.count { it.type == ItemType.CARD && it.pin.isNotBlank() }
                    }
                    val loginsCount = remember(ui.items) { ui.items.count { it.type == ItemType.LOGIN } }
                    val totpCount = remember(ui.items) { ui.items.count { it.type == ItemType.LOGIN && it.totpSecret.isNotBlank() } }

                    Box(modifier = Modifier.fillMaxSize()) {
                        DynamicAuroraBackdrop(mood = currentMood)
                        Scaffold(containerColor = Color.Transparent) { innerPadding ->
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                                Column(
                                    modifier = Modifier
                                        .widthIn(max = 680.dp)
                                        .fillMaxSize()
                                        .padding(top = innerPadding.calculateTopPadding()),
                                ) {
                                    // Shared Top App Bar: Backup, Security & Lock cluster on primary tabs; Back arrow on overlays
                                    if (activeOverlayPage == null) {
                                        val tabSubtitle = when (activeTab) {
                                            SecureTab.CARDS -> "$cardsCount ${if (cardsCount == 1) "card" else "cards"} · Offline"
                                            SecureTab.PIN_PASS -> "$pinsCount PINs · $loginsCount passwords"
                                            SecureTab.TWO_FA -> "$totpCount live ${if (totpCount == 1) "code" else "codes"} · Offline"
                                            SecureTab.MORE -> "${ui.items.size} total · Offline"
                                        }
                                        VaultTopBar(
                                            title = activeTab.label,
                                            subtitle = tabSubtitle,
                                            securityIssueCount = audit.issueCount,
                                            backupOverdue = backupOverdue,
                                            onOpenBackup = {
                                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                fabMenuExpanded = false
                                                activeOverlayPage = TopBarPage.BACKUP
                                            },
                                            onOpenSecurity = {
                                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                fabMenuExpanded = false
                                                activeOverlayPage = TopBarPage.SECURITY
                                            },
                                            onLockNow = ::lockNow,
                                        )
                                    } else {
                                        val isBackup = activeOverlayPage == TopBarPage.BACKUP
                                        VaultSubPageTopBar(
                                            title = if (isBackup) "Backup & Drive" else "Security & Settings",
                                            subtitle = if (isBackup) "Encrypted offline & Google Drive" else "Locks, privacy, look & legal info",
                                            onBack = { activeOverlayPage = null },
                                            onLockNow = ::lockNow,
                                        )
                                    }
                                    if (ui.prefs.showTelemetryStrip) {
                                        val stripLabel = when (activeOverlayPage) {
                                            TopBarPage.BACKUP -> "BACKUP"
                                            TopBarPage.SECURITY -> "CONFIG"
                                            null -> activeTab.label
                                        }
                                        TelemetryStatusStrip(tabLabel = stripLabel, itemCount = ui.items.size)
                                    }

                                    // Active Body (Primary 4-tab view OR Top-bar Security / Backup page)
                                    AnimatedContent(
                                        targetState = activeOverlayPage to activeTab,
                                        modifier = Modifier.weight(1f).fillMaxWidth(),
                                        transitionSpec = {
                                            val overlayChanged = targetState.first != initialState.first
                                            if (overlayChanged) {
                                                val entering = targetState.first != null
                                                val dir = if (entering) 1 else -1
                                                (slideInHorizontally(ExpressiveMotion.defaultSpatial()) { dir * it / 6 } +
                                                    fadeIn(ExpressiveMotion.fastEffects())) togetherWith
                                                    (slideOutHorizontally(ExpressiveMotion.defaultSpatial()) { -dir * it / 6 } +
                                                        fadeOut(ExpressiveMotion.fastEffects()))
                                            } else {
                                                val dir = if (targetState.second.ordinal >= initialState.second.ordinal) 1 else -1
                                                (slideInHorizontally(ExpressiveMotion.defaultSpatial()) { dir * it / 7 } +
                                                    androidx.compose.animation.scaleIn(ExpressiveMotion.defaultSpatial(), initialScale = 0.97f) +
                                                    fadeIn(ExpressiveMotion.fastEffects())) togetherWith
                                                    (slideOutHorizontally(ExpressiveMotion.defaultSpatial()) { -dir * it / 7 } +
                                                        androidx.compose.animation.scaleOut(ExpressiveMotion.fastEffects(), targetScale = 0.97f) +
                                                        fadeOut(ExpressiveMotion.fastEffects()))
                                            }
                                        },
                                        label = "pageSharedAxis",
                                    ) { (overlay, tab) ->
                                        when (overlay) {
                                            TopBarPage.SECURITY -> SecurityScreen(
                                                prefs = ui.prefs,
                                                biometricEnrolled = ui.biometricEnrolled,
                                                hasStepUpPin = ui.hasStepUpPin,
                                                audit = audit,
                                                posture = ui.posture,
                                                clipboardBanner = clipboardBanner,
                                                onJumpToAuditItems = { ids ->
                                                    activeOverlayPage = null
                                                    auditFilterIds = ids
                                                    searchQuery = ""
                                                    activeTab = SecureTab.MORE
                                                },
                                                onToggleBiometric = { enable -> if (enable) enrollBiometric() else vm.disableBiometric() },
                                                onChangePassphraseClick = { vm.clearDialogError(); authDialog = AuthDialogKind.CHANGE_MASTER_PASS },
                                                onSetOrChangeStepUpPin = {
                                                    requestStepUp(if (ui.hasStepUpPin) "Change 6-digit security PIN" else "Create 6-digit security PIN") {
                                                        vm.clearStepUpError()
                                                        showSetStepUpPinDialog = true
                                                    }
                                                },
                                                onRemoveStepUpPin = {
                                                    requestStepUp("Remove 6-digit security PIN") {
                                                        vm.removeStepUpPin {}
                                                    }
                                                },
                                                onAutoLockChange = { opt -> vm.updatePrefs { it.copy(autoLock = opt) } },
                                                onToggleBlockScreenshots = { b -> vm.updatePrefs { it.copy(blockScreenshots = b) } },
                                                onToggleClipboardClear = { c -> vm.updatePrefs { it.copy(clipboardClear = c) } },
                                                onClipboardTimeoutChange = { s -> vm.updatePrefs { it.copy(clipboardTimeoutSec = s) } },
                                                onClearClipboardNow = { vm.clipboard.clearNow("cleared") },
                                                onToggleWipeOnFailure = { w -> vm.updatePrefs { it.copy(wipeOnMaxFailures = w) } },
                                                onThemeModeChange = { t -> vm.updatePrefs { it.copy(theme = t) } },
                                                onPaletteChange = { p -> vm.updatePrefs { it.copy(palette = p) } },
                                                onDynamicColorChange = { d -> vm.updatePrefs { it.copy(dynamicColor = d) } },
                                                onUiStyleChange = { s -> vm.updatePrefs { it.copy(uiStyle = s) } },
                                                onUiDensityChange = { d -> vm.updatePrefs { it.copy(uiDensity = d) } },
                                                onShapePresetChange = { sp -> vm.updatePrefs { it.copy(shapePreset = sp) } },
                                                onFontPresetChange = { fp -> vm.updatePrefs { it.copy(fontPreset = fp) } },
                                                onBorderPresetChange = { bp -> vm.updatePrefs { it.copy(borderPreset = bp) } },
                                                onBackdropPresetChange = { bp -> vm.updatePrefs { it.copy(backdropPreset = bp) } },
                                                onCardColorModeChange = { cm -> vm.updatePrefs { it.copy(cardColorMode = cm) } },
                                                onGlowIntensityChange = { gi -> vm.updatePrefs { it.copy(glowIntensity = gi) } },
                                                onToggleCrtMode = { c -> vm.updatePrefs { it.copy(crtMode = c) } },
                                                onToggleCrtBootAnim = { b ->
                                                    vm.updatePrefs { it.copy(crtBootAnim = b) }
                                                    if (b) {
                                                        previewCrtBootActive = true
                                                        crtBootTrigger += 1
                                                    }
                                                },
                                                onToggleTelemetryStrip = { t -> vm.updatePrefs { it.copy(showTelemetryStrip = t) } },
                                                onApplyUiPreset = { theme, pal, style, crt, boot, strip ->
                                                    vm.updatePrefs {
                                                        it.copy(
                                                            theme = theme,
                                                            palette = pal,
                                                            dynamicColor = false,
                                                            uiStyle = style,
                                                            crtMode = crt,
                                                            crtBootAnim = boot,
                                                            showTelemetryStrip = strip,
                                                            shapePreset = dev.localvault.secure.model.ShapePreset.AUTO,
                                                            fontPreset = dev.localvault.secure.model.FontPreset.AUTO,
                                                            borderPreset = dev.localvault.secure.model.BorderPreset.AUTO,
                                                            backdropPreset = dev.localvault.secure.model.BackdropPreset.AUTO,
                                                            cardColorMode = dev.localvault.secure.model.CardColorMode.AUTO,
                                                            glowIntensity = dev.localvault.secure.model.GlowIntensity.BALANCED,
                                                        )
                                                    }
                                                    if (boot) {
                                                        previewCrtBootActive = true
                                                        crtBootTrigger += 1
                                                    }
                                                },
                                                onPreviewCrtBoot = {
                                                    previewCrtBootActive = true
                                                    crtBootTrigger += 1
                                                },
                                                onResetVault = {
                                                    activeOverlayPage = null
                                                    activeTab = SecureTab.CARDS
                                                    searchQuery = ""
                                                    auditFilterIds = null
                                                    vm.wipeAndReset()
                                                },
                                                autofillEnabled = autofillEnabled,
                                                onOpenAutofillSettings = {
                                                    val req = Intent(
                                                        android.provider.Settings.ACTION_REQUEST_SET_AUTOFILL_SERVICE,
                                                        Uri.parse("package:${context.packageName}"),
                                                    )
                                                    runCatching { context.startActivity(req) }
                                                        .onFailure {
                                                            runCatching {
                                                                context.startActivity(Intent(android.provider.Settings.ACTION_SETTINGS))
                                                            }
                                                            vm.clipboard.showToast(
                                                                "Open Autofill settings",
                                                                "Settings → Passwords & accounts → Autofill service → Vellum",
                                                                durationMs = 4000L,
                                                            )
                                                        }
                                                },
                                                onToggleAutofillSavePrompt = { v -> vm.updatePrefs { it.copy(autofillSavePrompt = v) } },
                                                onToggleAutofillStepUpCvv = { v ->
                                                    if (!v) {
                                                        requestStepUp("Disable extra lock for CVV autofill") {
                                                            vm.updatePrefs { it.copy(autofillRequireStepUpForCvv = false) }
                                                        }
                                                    } else {
                                                        vm.updatePrefs { it.copy(autofillRequireStepUpForCvv = true) }
                                                    }
                                                },
                                                onToggleAutofillCopyTotp = { v -> vm.updatePrefs { it.copy(autofillCopyTotp = v) } },
                                                showScreenHeader = false,
                                                bottomContentPaddingDp = 44,
                                            )

                                            TopBarPage.BACKUP -> BackupScreen(
                                                items = ui.items,
                                                lastBackupEpochMs = ui.prefs.lastBackupEpochMs,
                                                mergePreview = ui.mergePreview,
                                                importError = ui.importError,
                                                onExportEncryptedClick = {
                                                    pendingExportFormat = ExportFormat.SECURE_VAULT_ENC
                                                    pendingEncryptedAction = EncryptedExportAction.SAVE_LOCAL
                                                    vm.clearDialogError()
                                                    authDialog = AuthDialogKind.ENCRYPTED_EXPORT_REAUTH
                                                },
                                                onSaveToGoogleDriveClick = {
                                                    pendingExportFormat = ExportFormat.SECURE_VAULT_ENC
                                                    pendingEncryptedAction = EncryptedExportAction.SAVE_GOOGLE_DRIVE
                                                    vm.clearDialogError()
                                                    authDialog = AuthDialogKind.ENCRYPTED_EXPORT_REAUTH
                                                },
                                                onShareToGoogleDriveClick = {
                                                    pendingExportFormat = ExportFormat.SECURE_VAULT_ENC
                                                    pendingEncryptedAction = EncryptedExportAction.SHARE_GOOGLE_DRIVE
                                                    vm.clearDialogError()
                                                    authDialog = AuthDialogKind.ENCRYPTED_EXPORT_REAUTH
                                                },
                                                onExportFormatClick = { fmt ->
                                                    pendingExportFormat = fmt
                                                    vm.clearDialogError()
                                                    authDialog = AuthDialogKind.PLAIN_EXPORT_REAUTH
                                                },
                                                onPickImportClick = {
                                                    vm.suppressNextAutoLockForSaf()
                                                    runCatching { importLauncher.launch(arrayOf("*/*")) }
                                                        .onFailure { vm.clipboard.showToast("Import unavailable", "No document picker found.") }
                                                },
                                                onConfirmMerge = { mode ->
                                                    val preview = ui.mergePreview
                                                    val existingById = ui.items.associateBy { it.id }
                                                    val touchesProtected = preview?.incomingItems?.any { inc ->
                                                        val cur = existingById[inc.id]
                                                        cur != null && cur.type == inc.type &&
                                                            (cur.cvv.isNotBlank() || cur.pin.isNotBlank() || cur.totpSecret.isNotBlank()) &&
                                                            (mode == ConflictMode.OVERWRITE || inc.cvv != cur.cvv || inc.pin != cur.pin || inc.totpSecret != cur.totpSecret)
                                                    } == true
                                                    if (touchesProtected) {
                                                        requestStepUp("Confirm overwriting protected card, PIN, or 2FA entries") {
                                                            vm.confirmMerge(mode)
                                                        }
                                                    } else {
                                                        vm.confirmMerge(mode)
                                                    }
                                                },
                                                onCancelMerge = vm::cancelMerge,
                                                showScreenHeader = false,
                                                bottomContentPaddingDp = 44,
                                            )

                                            null -> when (tab) {
                                                SecureTab.CARDS -> CardsTabContent(
                                                    items = ui.items,
                                                    audit = audit,
                                                    searchQuery = searchQuery,
                                                    sortOrder = ui.prefs.sortOrder,
                                                    clipboardBanner = clipboardBanner,
                                                    revealedSecrets = ui.revealedSecrets,
                                                    onSearchChange = { searchQuery = it },
                                                    onCycleSort = {
                                                        val vals = VaultSortOrder.entries
                                                        val next = vals[(ui.prefs.sortOrder.ordinal + 1) % vals.size]
                                                        vm.updatePrefs { it.copy(sortOrder = next) }
                                                    },
                                                    onClearClipboard = { vm.clipboard.clearNow("cleared") },
                                                    onCopy = { v, l -> vm.clipboard.copy(v, l, ui.prefs.clipboardClear, ui.prefs.clipboardTimeoutSec) },
                                                    onRequestReveal = { secretKey, label ->
                                                        requestStepUp(label) { vm.revealSecret(secretKey) }
                                                    },
                                                    onHideSecret = vm::hideSecret,
                                                    onPeekChanged = vm::onPeekChanged,
                                                    onEdit = { item ->
                                                        editingItem = item; prefillScan = null; prefillPassword = null; editorOpen = true
                                                    },
                                                    onAddCard = {
                                                        editingItem = null; prefillScan = null; prefillPassword = null
                                                        editorDefaultType = ItemType.CARD; editorOpen = true
                                                    },
                                                    onScanCard = { editingItem = null; returnToEditorOnScanCancel = false; scannerOpen = true },
                                                    onOpenBrowserImport = { activeOverlayPage = TopBarPage.BACKUP },
                                                    onLoadSamples = vm::loadSamples,
                                                )

                                                SecureTab.PIN_PASS -> PinsAndPasswordsScreen(
                                                    items = ui.items,
                                                    audit = audit,
                                                    searchQuery = searchQuery,
                                                    sortOrder = ui.prefs.sortOrder,
                                                    clipboardBanner = clipboardBanner,
                                                    revealedSecrets = ui.revealedSecrets,
                                                    selectedSubTab = pinPassSubTab,
                                                    onSubTabChange = { pinPassSubTab = it; searchQuery = "" },
                                                    onSearchChange = { searchQuery = it },
                                                    onCycleSort = {
                                                        val vals = VaultSortOrder.entries
                                                        val next = vals[(ui.prefs.sortOrder.ordinal + 1) % vals.size]
                                                        vm.updatePrefs { it.copy(sortOrder = next) }
                                                    },
                                                    onClearClipboard = { vm.clipboard.clearNow("cleared") },
                                                    onCopy = { v, l -> vm.clipboard.copy(v, l, ui.prefs.clipboardClear, ui.prefs.clipboardTimeoutSec) },
                                                    onRequestReveal = { secretKey, label ->
                                                        requestStepUp(label) { vm.revealSecret(secretKey) }
                                                    },
                                                    onHideSecret = vm::hideSecret,
                                                    onPeekChanged = vm::onPeekChanged,
                                                    onEdit = { item ->
                                                        editingItem = item; prefillScan = null; prefillPassword = null; editorOpen = true
                                                    },
                                                    onAddOfType = { type ->
                                                        editingItem = null; prefillScan = null; prefillPassword = null
                                                        editorDefaultType = type; editorOpen = true
                                                    },
                                                    onCreateLoginWithPassword = { pw ->
                                                        editingItem = null; prefillScan = null; prefillPassword = pw
                                                        editorDefaultType = ItemType.LOGIN; editorOpen = true
                                                    },
                                                    onOpenCardsTab = { activeTab = SecureTab.CARDS; searchQuery = "" },
                                                    onOpenBrowserImport = { activeOverlayPage = TopBarPage.BACKUP },
                                                )

                                                SecureTab.TWO_FA -> AuthenticatorScreen(
                                                    items = ui.items,
                                                    searchQuery = searchQuery,
                                                    clipboardBanner = clipboardBanner,
                                                    onSearchChange = { searchQuery = it },
                                                    onClearClipboard = { vm.clipboard.clearNow("cleared") },
                                                    onCopy = { v, l -> vm.clipboard.copy(v, l, ui.prefs.clipboardClear, ui.prefs.clipboardTimeoutSec) },
                                                    onEdit = { item ->
                                                        editingItem = item; prefillScan = null; prefillPassword = null; editorOpen = true
                                                    },
                                                    onAddTotpClick = {
                                                        totpPrefillSite = ""
                                                        totpPrefillAccount = ""
                                                        totpPrefillSecret = ""
                                                        showAddTotpDialog = true
                                                    },
                                                    onScanQrClick = {
                                                        totpScanTarget = TotpScanTarget.ADD_DIALOG
                                                        totpScannerOpen = true
                                                    },
                                                    onPasteTotpFromClipboard = ::openTotpPasteFromClipboard,
                                                )

                                                SecureTab.MORE -> MoreTabContent(
                                                    items = ui.items,
                                                    audit = audit,
                                                    searchQuery = searchQuery,
                                                    auditFilterIds = auditFilterIds,
                                                    sortOrder = ui.prefs.sortOrder,
                                                    clipboardBanner = clipboardBanner,
                                                    revealedSecrets = ui.revealedSecrets,
                                                    onSearchChange = { searchQuery = it },
                                                    onClearAuditFilter = { auditFilterIds = null },
                                                    onCycleSort = {
                                                        val vals = VaultSortOrder.entries
                                                        val next = vals[(ui.prefs.sortOrder.ordinal + 1) % vals.size]
                                                        vm.updatePrefs { it.copy(sortOrder = next) }
                                                    },
                                                    onClearClipboard = { vm.clipboard.clearNow("cleared") },
                                                    onCopy = { v, l -> vm.clipboard.copy(v, l, ui.prefs.clipboardClear, ui.prefs.clipboardTimeoutSec) },
                                                    onRequestReveal = { secretKey, label ->
                                                        requestStepUp(label) { vm.revealSecret(secretKey) }
                                                    },
                                                    onHideSecret = vm::hideSecret,
                                                    onPeekChanged = vm::onPeekChanged,
                                                    onEdit = { item ->
                                                        editingItem = item; prefillScan = null; prefillPassword = null; editorOpen = true
                                                    },
                                                    onAddOfType = { type ->
                                                        editingItem = null; prefillScan = null; prefillPassword = null
                                                        editorDefaultType = type; editorOpen = true
                                                    },
                                                    onScanCard = { editingItem = null; returnToEditorOnScanCancel = false; scannerOpen = true },
                                                    onJumpToCards = { activeTab = SecureTab.CARDS; searchQuery = "" },
                                                    onJumpToPins = { activeTab = SecureTab.PIN_PASS; pinPassSubTab = PinPassTab.PINS; searchQuery = "" },
                                                    onJumpToLogins = { activeTab = SecureTab.PIN_PASS; pinPassSubTab = PinPassTab.PASSWORDS; searchQuery = "" },
                                                )
                                            }
                                        }
                                    }
                                }

                                // 2. Full-screen dimmed scrim when colored FAB menu is expanded
                                AnimatedVisibility(
                                    visible = fabMenuExpanded && activeOverlayPage == null,
                                    enter = fadeIn(ExpressiveMotion.fastEffects()),
                                    exit = fadeOut(ExpressiveMotion.fastEffects()),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .background(Color.Black.copy(alpha = 0.36f))
                                            .clickable(
                                                interactionSource = remember { MutableInteractionSource() },
                                                indication = null,
                                            ) { fabMenuExpanded = false },
                                    )
                                }

                                // 3. Snackbar banner floating cleanly above the dock (or safe bottom padding on overlay pages)
                                AnimatedVisibility(
                                    visible = toastState != null,
                                    modifier = Modifier
                                        .align(Alignment.BottomCenter)
                                        .padding(
                                            bottom = innerPadding.calculateBottomPadding() +
                                                if (activeOverlayPage == null) 92.dp else 20.dp,
                                        ),
                                    enter = slideInHorizontally { it / 4 } + fadeIn(ExpressiveMotion.fastEffects()),
                                    exit = fadeOut(ExpressiveMotion.fastEffects()),
                                ) {
                                    lastToast?.let { VaultSnackbarBanner(it) }
                                }

                                // 4. Floating Expandable 4-Tab Nav Dock + Morphing '+' FAB (hidden on Backup/Security pages)
                                AnimatedVisibility(
                                    visible = activeOverlayPage == null,
                                    modifier = Modifier.align(Alignment.BottomCenter),
                                    enter = fadeIn(ExpressiveMotion.fastEffects()),
                                    exit = fadeOut(ExpressiveMotion.fastEffects()),
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(
                                                start = 12.dp,
                                                end = 12.dp,
                                                bottom = innerPadding.calculateBottomPadding() + 14.dp,
                                            ),
                                        horizontalAlignment = Alignment.End,
                                        verticalArrangement = Arrangement.spacedBy(12.dp),
                                    ) {
                                        AnimatedVisibility(
                                            visible = fabMenuExpanded,
                                            enter = fadeIn(ExpressiveMotion.fastEffects()) + expandVertically(
                                                animationSpec = ExpressiveMotion.fastSpatial(),
                                                expandFrom = Alignment.Bottom,
                                            ),
                                            exit = fadeOut(ExpressiveMotion.fastEffects()) + shrinkVertically(
                                                animationSpec = ExpressiveMotion.fastEffects(),
                                                shrinkTowards = Alignment.Bottom,
                                            ),
                                        ) {
                                            val menuExtras = LocalVaultExtraColors.current
                                            val menuItems = listOf(
                                                ColoredFabItem(
                                                    label = "Note",
                                                    icon = Icons.Rounded.Description,
                                                    startColor = menuExtras.brandToneStart,
                                                    endColor = menuExtras.brandEnd,
                                                    onClick = {
                                                        fabMenuExpanded = false; editingItem = null; prefillScan = null; prefillPassword = null
                                                        editorDefaultType = ItemType.NOTE; editorOpen = true
                                                    },
                                                ),
                                                ColoredFabItem(
                                                    label = "Key",
                                                    icon = Icons.Rounded.Key,
                                                    startColor = menuExtras.accentStart,
                                                    endColor = menuExtras.accentEnd,
                                                    onClick = {
                                                        fabMenuExpanded = false; editingItem = null; prefillScan = null; prefillPassword = null
                                                        editorDefaultType = ItemType.KEY; editorOpen = true
                                                    },
                                                ),
                                                ColoredFabItem(
                                                    label = "Scan 2FA QR",
                                                    icon = Icons.Rounded.QrCodeScanner,
                                                    startColor = menuExtras.brandStart,
                                                    endColor = menuExtras.brandToneEnd,
                                                    onClick = {
                                                        fabMenuExpanded = false
                                                        totpScanTarget = TotpScanTarget.ADD_DIALOG
                                                        totpScannerOpen = true
                                                    },
                                                ),
                                                ColoredFabItem(
                                                    label = "2FA code",
                                                    icon = Icons.Rounded.LockClock,
                                                    startColor = menuExtras.brandToneStart,
                                                    endColor = menuExtras.brandToneEnd,
                                                    onClick = {
                                                        fabMenuExpanded = false
                                                        totpPrefillSite = ""
                                                        totpPrefillAccount = ""
                                                        totpPrefillSecret = ""
                                                        showAddTotpDialog = true
                                                    },
                                                ),
                                                ColoredFabItem(
                                                    label = "PIN",
                                                    icon = Icons.Rounded.Pin,
                                                    startColor = menuExtras.brandToneStart,
                                                    endColor = menuExtras.brandEnd,
                                                    onClick = {
                                                        fabMenuExpanded = false; editingItem = null; prefillScan = null; prefillPassword = null
                                                        editorDefaultType = ItemType.PIN; editorOpen = true
                                                    },
                                                ),
                                                ColoredFabItem(
                                                    label = "Login",
                                                    icon = Icons.Rounded.Person,
                                                    startColor = menuExtras.brandStart,
                                                    endColor = menuExtras.brandToneEnd,
                                                    onClick = {
                                                        fabMenuExpanded = false; editingItem = null; prefillScan = null; prefillPassword = null
                                                        editorDefaultType = ItemType.LOGIN; editorOpen = true
                                                    },
                                                ),
                                                ColoredFabItem(
                                                    label = "Card",
                                                    icon = Icons.Rounded.CreditCard,
                                                    startColor = menuExtras.brandStart,
                                                    endColor = menuExtras.brandEnd,
                                                    onClick = {
                                                        fabMenuExpanded = false; editingItem = null; prefillScan = null; prefillPassword = null
                                                        editorDefaultType = ItemType.CARD; editorOpen = true
                                                    },
                                                ),
                                                ColoredFabItem(
                                                    label = "Scan card",
                                                    icon = Icons.Rounded.CameraAlt,
                                                    startColor = menuExtras.brandStart,
                                                    endColor = menuExtras.accentEnd,
                                                    onClick = {
                                                        fabMenuExpanded = false; editingItem = null; returnToEditorOnScanCancel = false
                                                        scannerOpen = true
                                                    },
                                                ),
                                            )
                                            Column(
                                                modifier = Modifier
                                                    .heightIn(max = 460.dp)
                                                    .verticalScroll(rememberScrollState()),
                                                horizontalAlignment = Alignment.End,
                                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                            ) {
                                                menuItems.forEachIndexed { idx, entry ->
                                                    val staggerMs = ((menuItems.lastIndex - idx) * 26L)
                                                    ColoredFabMenuPill(item = entry, staggerDelayMs = staggerMs)
                                                }
                                            }
                                        }

                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        ) {
                                            FloatingNavToolbar(
                                                activeTab = activeTab,
                                                onSelectTab = { tab ->
                                                    if (activeTab != tab) {
                                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                        searchQuery = ""
                                                        auditFilterIds = null
                                                    }
                                                    activeTab = tab
                                                    fabMenuExpanded = false
                                                },
                                                modifier = Modifier.weight(1f),
                                            )
                                            ExpressiveDockFab(
                                                expanded = fabMenuExpanded,
                                                onToggle = {
                                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                    fabMenuExpanded = !fabMenuExpanded
                                                },
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (showAddTotpDialog) {
                        AddTotpDialog(
                            initialSite = totpPrefillSite,
                            initialAccount = totpPrefillAccount,
                            initialSecret = totpPrefillSecret,
                            blockScreenshots = ui.prefs.blockScreenshots,
                            onPeekChanged = vm::onPeekChanged,
                            onRequestScanQr = {
                                showAddTotpDialog = false
                                totpScanTarget = TotpScanTarget.ADD_DIALOG
                                totpScannerOpen = true
                            },
                            onSave = { newItem ->
                                vm.saveItem(newItem)
                                showAddTotpDialog = false
                                activeTab = SecureTab.TWO_FA
                            },
                            onDismiss = { showAddTotpDialog = false },
                        )
                    }

                    if (offerBioAfterCreate) {
                        val dlgShapes = LocalVaultShapes.current
                        AlertDialog(
                            onDismissRequest = { offerBioAfterCreate = false },
                            shape = dlgShapes.dialog,
                            properties = DialogProperties(securePolicy = SecureFlagPolicy.SecureOn),
                            icon = {
                                SecureDialogWindow(ui.prefs.blockScreenshots, forceSecure = true)
                                Icon(Icons.Rounded.Fingerprint, null, modifier = Modifier.size(32.dp))
                            },
                            title = { Text("Enable biometric unlock?") },
                            text = { Text("Bind your encrypted vault key to Android Keystore biometrics for quick 1-tap unlocks.") },
                            confirmButton = {
                                Button(onClick = { offerBioAfterCreate = false; enrollBiometric() }, shape = dlgShapes.button) { Text("Enable") }
                            },
                            dismissButton = { TextButton(onClick = { offerBioAfterCreate = false }, shape = dlgShapes.button) { Text("Not now") } },
                        )
                    }

                    if (editorOpen) {
                        EditorSheet(
                            existingItem = editingItem,
                            defaultType = editorDefaultType,
                            blockScreenshots = ui.prefs.blockScreenshots,
                            prefillScan = prefillScan,
                            prefillPassword = prefillPassword,
                            revealedSecrets = ui.revealedSecrets,
                            onRequestReveal = { secretKey, label ->
                                requestStepUp(label) { vm.revealSecret(secretKey) }
                            },
                            onHideSecret = vm::hideSecret,
                            onPeekChanged = vm::onPeekChanged,
                            onRequestScanCard = {
                                returnToEditorOnScanCancel = true
                                editorOpen = false
                                scannerOpen = true
                            },
                            scannedTotp = pendingEditorTotp,
                            onConsumeScannedTotp = { pendingEditorTotp = null },
                            onRequestScanTotpQr = {
                                totpScanTarget = TotpScanTarget.EDITOR
                                totpScannerOpen = true
                            },
                            onCopyTotp = { v -> vm.clipboard.copy(v, "2FA code", ui.prefs.clipboardClear, ui.prefs.clipboardTimeoutSec) },
                            onCopyHistoryItem = { v -> vm.clipboard.copy(v, "Previous password", ui.prefs.clipboardClear, ui.prefs.clipboardTimeoutSec) },
                            onDismiss = { editorOpen = false; editingItem = null; prefillScan = null; prefillPassword = null; pendingEditorTotp = null },
                            onSave = { saved ->
                                vm.saveItem(saved)
                                editorOpen = false; editingItem = null; prefillScan = null; prefillPassword = null; pendingEditorTotp = null
                            },
                            onDelete = { removed ->
                                if (removed.cvv.isNotBlank() || removed.pin.isNotBlank()) {
                                    requestStepUp("Delete protected ${removed.type.singular.lowercase()}") {
                                        vm.deleteItemWithUndo(removed)
                                        editorOpen = false; editingItem = null; prefillScan = null; prefillPassword = null; pendingEditorTotp = null
                                    }
                                } else {
                                    vm.deleteItemWithUndo(removed)
                                    editorOpen = false; editingItem = null; prefillScan = null; prefillPassword = null; pendingEditorTotp = null
                                }
                            },
                        )
                    }

                    // Fullscreen Secure 2FA QR Scanner Dialog (renders cleanly above both AddTotpDialog and EditorSheet!)
                    if (totpScannerOpen) {
                        Dialog(
                            onDismissRequest = { totpScannerOpen = false },
                            properties = DialogProperties(
                                usePlatformDefaultWidth = false,
                                decorFitsSystemWindows = false,
                                securePolicy = SecureFlagPolicy.SecureOn,
                            ),
                        ) {
                            SecureDialogWindow(ui.prefs.blockScreenshots, forceSecure = true)
                            TotpQrScannerScreen(
                                onScanned = { payload ->
                                    totpScannerOpen = false
                                    if (totpScanTarget == TotpScanTarget.EDITOR) {
                                        pendingEditorTotp = payload
                                    } else {
                                        totpPrefillSite = payload.metadata.issuer
                                        totpPrefillAccount = payload.metadata.account
                                        totpPrefillSecret = payload.rawUri
                                        showAddTotpDialog = true
                                    }
                                },
                                onBeforeLaunchPicker = { vm.suppressNextAutoLockForSaf() },
                                onCancel = { totpScannerOpen = false },
                            )
                        }
                    }

                    if (showStepUpDialog) {
                        StepUpAuthDialog(
                            subtitle = stepUpPromptLabel,
                            hasStepUpPin = ui.hasStepUpPin,
                            biometricAvailable = ui.biometricEnrolled && ui.biometricReady && vm.getBiometricSlotSnapshot() != null,
                            blockScreenshots = ui.prefs.blockScreenshots,
                            busy = ui.stepUpBusy,
                            errorMessage = ui.stepUpError,
                            lockoutRemainingMs = stepUpLockoutMs,
                            onClearError = vm::clearStepUpError,
                            onTryBiometric = {
                                val slot = vm.getBiometricSlotSnapshot()
                                val dekCopy = vm.getActiveDekCopy()
                                val gen = vm.currentSessionGen()
                                if (slot != null && dekCopy != null) {
                                    BiometricVaultHelper.authenticateStepUp(
                                        activity = activity,
                                        slot = slot,
                                        expectedDek = dekCopy,
                                        title = "Verify to continue",
                                        subtitle = stepUpPromptLabel,
                                        negativeText = if (ui.hasStepUpPin) "Use PIN / passphrase" else "Use passphrase",
                                    ) { result ->
                                        when (result) {
                                            BiometricResult.StepUpVerified -> {
                                                if (vm.currentSessionGen() == gen) {
                                                    vm.resetStepUpLockout()
                                                    val act = pendingStepUpAction
                                                    showStepUpDialog = false
                                                    pendingStepUpAction = null
                                                    act?.invoke()
                                                }
                                            }
                                            BiometricResult.KeyInvalidated -> {
                                                vm.onBiometricKeyInvalidated()
                                                vm.clipboard.showToast("Biometric invalidated", "Use your PIN or master passphrase.", durationMs = 2800L)
                                            }
                                            is BiometricResult.Error -> {
                                                vm.clipboard.showToast("Biometric unavailable", result.message, durationMs = 2800L)
                                            }
                                            else -> Unit
                                        }
                                    }
                                } else {
                                    dekCopy?.let { Arrays.fill(it, 0.toByte()) }
                                }
                            },
                            onVerifyPin = { pinChars ->
                                vm.verifyStepUpWithPin(pinChars) {
                                    val act = pendingStepUpAction
                                    showStepUpDialog = false
                                    pendingStepUpAction = null
                                    act?.invoke()
                                }
                            },
                            onVerifyPassphrase = { passChars ->
                                vm.verifyStepUpWithPassphrase(passChars) {
                                    val act = pendingStepUpAction
                                    showStepUpDialog = false
                                    pendingStepUpAction = null
                                    act?.invoke()
                                }
                            },
                            onDismiss = {
                                showStepUpDialog = false
                                pendingStepUpAction = null
                                vm.clearStepUpError()
                            },
                        )
                    }

                    if (showSetStepUpPinDialog) {
                        SetStepUpPinDialog(
                            isChanging = ui.hasStepUpPin,
                            blockScreenshots = ui.prefs.blockScreenshots,
                            busy = ui.stepUpBusy,
                            errorMessage = ui.stepUpError,
                            onClearError = vm::clearStepUpError,
                            onSavePin = { pinChars ->
                                vm.setOrChangeStepUpPin(pinChars) {
                                    showSetStepUpPinDialog = false
                                }
                            },
                            onDismiss = {
                                showSetStepUpPinDialog = false
                                vm.clearStepUpError()
                            },
                        )
                    }

                    authDialog?.let { kind ->
                        PassphraseActionDialog(
                            kind = kind,
                            exportFormat = pendingExportFormat,
                            blockScreenshots = ui.prefs.blockScreenshots,
                            errorMessage = ui.dialogError,
                            busy = ui.dialogBusy,
                            onDismiss = {
                                authDialog = null; vm.clearDialogError()
                                if (kind == AuthDialogKind.IMPORT_DECRYPT_PASS) vm.clearPendingEncryptedImport()
                            },
                            onConfirm = { first, second ->
                                when (kind) {
                                    AuthDialogKind.ENCRYPTED_EXPORT_REAUTH -> vm.verifyMasterForEncryptedExport(first) {
                                        authDialog = AuthDialogKind.ENCRYPTED_EXPORT_PASS
                                    }
                                    AuthDialogKind.ENCRYPTED_EXPORT_PASS -> vm.prepareEncryptedExport(first) { fmt ->
                                        authDialog = null
                                        val fileName = "vellum-${LocalDate.now()}.${fmt.extension}"
                                        when (pendingEncryptedAction) {
                                            EncryptedExportAction.SAVE_LOCAL -> {
                                                runCatching { exportLauncher.launch(fileName) }
                                                    .onFailure {
                                                        vm.consumeStagedExport()?.first?.let { b -> Arrays.fill(b, 0.toByte()) }
                                                        vm.clipboard.showToast("Export unavailable", "No document saver found.")
                                                    }
                                            }
                                            EncryptedExportAction.SAVE_GOOGLE_DRIVE -> {
                                                vm.clipboard.showToast(
                                                    "Choose Google Drive",
                                                    "Open the menu in the save picker and select Drive.",
                                                    durationMs = 3400L,
                                                )
                                                runCatching { exportLauncher.launch(fileName) }
                                                    .onFailure {
                                                        vm.consumeStagedExport()?.first?.let { b -> Arrays.fill(b, 0.toByte()) }
                                                        vm.clipboard.showToast("Export unavailable", "No document saver found.")
                                                    }
                                            }
                                            EncryptedExportAction.SHARE_GOOGLE_DRIVE -> {
                                                scope.launch(Dispatchers.IO) {
                                                    val file = vm.writeStagedEncryptedShareFile(fileName)
                                                    withContext(Dispatchers.Main) {
                                                        if (file == null) {
                                                            vm.clipboard.showToast("Share failed", "Could not stage encrypted backup.")
                                                            return@withContext
                                                        }
                                                        val ok = launchEncryptedDriveShare(context, file)
                                                        if (ok) {
                                                            vm.suppressNextAutoLockForSaf()
                                                            vm.clipboard.showToast(
                                                                "Encrypted backup ready",
                                                                "Confirm saving inside Google Drive.",
                                                                durationMs = 3200L,
                                                            )
                                                        } else {
                                                            scope.launch(Dispatchers.IO) { vm.wipeExportCache(maxAgeMs = 0L) }
                                                            vm.clipboard.showToast("Share unavailable", "No Drive or share app found.")
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                    AuthDialogKind.PLAIN_EXPORT_REAUTH -> vm.verifyAndPreparePlainExport(pendingExportFormat, first) { fmt ->
                                        authDialog = null
                                        runCatching { exportLauncher.launch("vellum-${LocalDate.now()}.${fmt.extension}") }
                                            .onFailure {
                                                vm.consumeStagedExport()?.first?.let { b -> Arrays.fill(b, 0.toByte()) }
                                                vm.clipboard.showToast("Export unavailable", "No document saver found.")
                                            }
                                    }
                                    AuthDialogKind.IMPORT_DECRYPT_PASS -> vm.decryptStagedImport(first) {
                                        authDialog = null
                                    }
                                    AuthDialogKind.CHANGE_MASTER_PASS -> vm.changeMasterPassphrase(first, second ?: CharArray(0)) {
                                        authDialog = null
                                    }
                                }
                            },
                        )
                    }

                    if (privacyCoverVisible) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(cs.background),
                            contentAlignment = Alignment.Center,
                        ) {
                            VellumAppIcon(size = 76.dp, cornerRadius = 24.dp, contentDescription = "Vellum protected")
                        }
                    }
                }
            }
        }
            CrtScreenOverlay(enabled = ui.prefs.crtMode)
            CrtBootOverlay(
                triggerKey = crtBootTrigger,
                enabled = ui.prefs.crtBootAnim || previewCrtBootActive,
            )
        }
    }
}

private fun launchEncryptedDriveShare(context: Context, file: java.io.File): Boolean {
    return runCatching {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val baseIntent = Intent(Intent.ACTION_SEND).apply {
            type = "application/json"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_TITLE, file.name)
            putExtra(Intent.EXTRA_SUBJECT, "Vellum Encrypted Backup")
            clipData = ClipData.newRawUri(file.name, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val drivePkg = "com.google.android.apps.docs"
        val hasDrive = runCatching {
            context.packageManager.getPackageInfo(drivePkg, 0)
            true
        }.getOrDefault(false)
        if (hasDrive) {
            baseIntent.setPackage(drivePkg)
            context.startActivity(baseIntent)
        } else {
            context.startActivity(Intent.createChooser(baseIntent, "Save encrypted backup to…"))
        }
        true
    }.getOrDefault(false)
}

@Composable
private fun VaultTopBar(
    title: String,
    subtitle: String,
    securityIssueCount: Int,
    backupOverdue: Boolean,
    onOpenBackup: () -> Unit,
    onOpenSecurity: () -> Unit,
    onLockNow: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val extras = LocalVaultExtraColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 12.dp, top = 12.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            VellumAppIcon(size = 40.dp, cornerRadius = 12.dp, contentDescription = "Vellum")
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = cs.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = cs.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        // Tonal action cluster putting Backup, Security & Lock right on the top bar
        val shapes = LocalVaultShapes.current
        Surface(
            shape = shapes.panel,
            color = extras.cardSurface.copy(alpha = if (extras.isDark) 0.88f else 0.94f),
            tonalElevation = 1.dp,
            modifier = Modifier
                .tintedElevation(if (extras.isDark) 0.dp else 4.dp, shapes.panel, cs.primary, ambientAlpha = 0.08f, spotAlpha = 0.14f)
                .specularBorder(shapes.panel, isOnGradient = false, isDark = extras.isDark, accent = cs.primary),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onOpenBackup, modifier = Modifier.size(48.dp)) {
                    BadgedBox(
                        badge = {
                            if (backupOverdue) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(shapes.indicator)
                                        .background(extras.warning),
                                )
                            }
                        },
                    ) {
                        Icon(
                            Icons.Rounded.CloudUpload,
                            contentDescription = "Backup & Google Drive",
                            tint = extras.brandInk,
                            modifier = Modifier.size(21.dp),
                        )
                    }
                }
                IconButton(onClick = onOpenSecurity, modifier = Modifier.size(48.dp)) {
                    if (securityIssueCount > 0) {
                        BadgedBox(badge = { Badge { Text(securityIssueCount.toString()) } }) {
                            Icon(
                                Icons.Rounded.VerifiedUser,
                                contentDescription = "Security & Settings",
                                tint = extras.brandInk,
                                modifier = Modifier.size(21.dp),
                            )
                        }
                    } else {
                        Icon(
                            Icons.Rounded.VerifiedUser,
                            contentDescription = "Security & Settings",
                            tint = extras.success,
                            modifier = Modifier.size(21.dp),
                        )
                    }
                }
                IconButton(onClick = onLockNow, modifier = Modifier.size(48.dp)) {
                    Icon(
                        Icons.Rounded.Lock,
                        contentDescription = "Lock Vellum",
                        tint = cs.onSurfaceVariant,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun VaultSubPageTopBar(
    title: String,
    subtitle: String,
    onBack: () -> Unit,
    onLockNow: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val extras = LocalVaultExtraColors.current
    val shapes = LocalVaultShapes.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(shapes.iconButton)
                .background(cs.secondaryContainer)
                .specularBorder(shapes.iconButton, isOnGradient = false, isDark = extras.isDark, accent = cs.primary)
                .clickable(role = Role.Button, onClick = onBack),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = cs.onSecondaryContainer)
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = cs.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = cs.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(shapes.iconButton)
                .background(cs.secondaryContainer)
                .specularBorder(shapes.iconButton, isOnGradient = false, isDark = extras.isDark, accent = cs.primary)
                .clickable(role = Role.Button, onClick = onLockNow),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Rounded.Lock, contentDescription = "Lock Vellum", tint = cs.onSecondaryContainer)
        }
    }
}

private data class ColoredFabItem(
    val label: String,
    val icon: ImageVector,
    val startColor: Color,
    val endColor: Color,
    val onClick: () -> Unit,
)

/** Theme-cohesive floating navigation dock: circular pills only in Material 3; chamfered/tactical/0dp square otherwise. */
@Composable
private fun FloatingNavToolbar(
    activeTab: SecureTab,
    onSelectTab: (SecureTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    val extras = LocalVaultExtraColors.current
    val shapes = LocalVaultShapes.current
    val activeAccent = extras.brandStart
    Surface(
        modifier = modifier
            .tintedElevation(if (extras.isDark) 6.dp else 12.dp, shapes.panel, activeAccent, ambientAlpha = 0.14f, spotAlpha = 0.22f)
            .specularBorder(shapes.panel, isOnGradient = false, isDark = extras.isDark, accent = if (extras.isDark) cs.primary else activeAccent),
        shape = shapes.panel,
        color = if (extras.isDark) cs.surfaceContainerHigh.copy(alpha = 0.96f) else extras.cardSurface.copy(alpha = 0.96f),
        tonalElevation = 2.dp,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(64.dp)
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            SecureTab.entries.forEach { tab ->
                val isSelected = activeTab == tab
                val tabStart = extras.brandStart
                val tabEnd = extras.brandEnd
                val interaction = remember { MutableInteractionSource() }
                val pressed by interaction.collectIsPressedAsState()
                val fg by animateColorAsState(
                    if (isSelected) Color.White else cs.onSurfaceVariant,
                    ExpressiveMotion.fastEffects(),
                    label = "ftFg_${tab.name}",
                )
                val scale by animateFloatAsState(
                    when {
                        pressed -> 0.90f
                        isSelected -> 1.02f
                        else -> 1f
                    },
                    ExpressiveMotion.fastSpatial(),
                    label = "ftScale_${tab.name}",
                )

                Row(
                    modifier = Modifier
                        .height(48.dp)
                        .scale(scale)
                        .animateContentSize(ExpressiveMotion.fastSpatial())
                        .clip(shapes.chip)
                        .then(
                            if (isSelected) {
                                Modifier
                                    .background(androidx.compose.ui.graphics.Brush.linearGradient(listOf(tabStart, tabEnd)))
                                    .specularBorder(shapes.chip, isOnGradient = true)
                            } else {
                                Modifier.background(Color.Transparent)
                            },
                        )
                        .clickable(
                            interactionSource = interaction,
                            indication = ripple(color = if (isSelected) Color.White else tabStart),
                            role = Role.Tab,
                            onClick = { onSelectTab(tab) },
                        )
                        .padding(horizontal = 12.dp)
                        .semantics {
                            selected = isSelected
                            contentDescription = tab.label
                        },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                ) {
                    Icon(
                        imageVector = if (isSelected) tab.selectedIcon else tab.unselectedIcon,
                        contentDescription = null,
                        tint = fg,
                        modifier = Modifier.size(20.dp),
                    )
                    if (isSelected) {
                        Text(
                            text = if (extras.uppercaseLabels) tab.label.uppercase() else tab.label,
                            color = Color.White,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

/** Primary detached gradient '+' FAB matching VaultShapes (round/squircle in M3, chamfered/tactical/0dp square otherwise). */
@Composable
private fun ExpressiveDockFab(
    expanded: Boolean,
    onToggle: () -> Unit,
) {
    val extras = LocalVaultExtraColors.current
    val shapes = LocalVaultShapes.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val corner by animateDpAsState(
        when {
            pressed -> 16.dp
            expanded -> 18.dp
            else -> 28.dp
        },
        ExpressiveMotion.fastSpatial(),
        label = "dockFabCorner",
    )
    val scale by animateFloatAsState(if (pressed) 0.90f else 1f, ExpressiveMotion.fastSpatial(), label = "dockFabScale")
    val rotation by animateFloatAsState(if (expanded) 45f else 0f, ExpressiveMotion.fastSpatial(), label = "dockFabRot")
    val c1 by animateColorAsState(if (expanded) extras.brandToneStart else extras.brandStart, ExpressiveMotion.fastEffects(), label = "fabC1")
    val c2 by animateColorAsState(if (expanded) extras.brandToneEnd else extras.brandEnd, ExpressiveMotion.fastEffects(), label = "fabC2")
    val fabShape = if (shapes.isCircular) RoundedCornerShape(corner) else shapes.fab

    Box(
        modifier = Modifier
            .size(56.dp)
            .scale(scale)
            .tintedElevation(12.dp, fabShape, c1, ambientAlpha = 0.24f, spotAlpha = 0.36f)
            .clip(fabShape)
            .background(androidx.compose.ui.graphics.Brush.linearGradient(listOf(c1, c2)))
            .specularBorder(fabShape, isOnGradient = true)
            .clickable(
                interactionSource = interaction,
                indication = ripple(color = Color.White),
                role = Role.Button,
                onClick = onToggle,
            )
            .semantics {
                contentDescription = if (expanded) "Close add menu" else "Add item"
            },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = Icons.Rounded.Add,
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier
                .size(26.dp)
                .graphicsLayer { rotationZ = rotation },
        )
    }
}

/** Theme-cohesive FAB menu button with staggered spring cascade entrance. */
@Composable
private fun ColoredFabMenuPill(
    item: ColoredFabItem,
    staggerDelayMs: Long,
) {
    val shapes = LocalVaultShapes.current
    val extras = LocalVaultExtraColors.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val pressScale by animateFloatAsState(if (pressed) 0.93f else 1f, ExpressiveMotion.fastSpatial(), label = "fmP")
    val popScale = remember { Animatable(0.82f) }
    val popAlpha = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        if (staggerDelayMs > 0L) delay(staggerDelayMs)
        launch { popAlpha.animateTo(1f, ExpressiveMotion.fastEffects()) }
        popScale.animateTo(1f, ExpressiveMotion.fastSpatial())
    }

    Box(
        modifier = Modifier
            .graphicsLayer {
                scaleX = popScale.value * pressScale
                scaleY = popScale.value * pressScale
                alpha = popAlpha.value
                shadowElevation = if (shapes.isCircular) 6.dp.toPx() else 2.dp.toPx()
                shape = shapes.button
                clip = true
            }
            .heightIn(min = 52.dp)
            .background(androidx.compose.ui.graphics.Brush.linearGradient(listOf(item.startColor, item.endColor)))
            .specularBorder(shapes.button, isOnGradient = true)
            .clickable(
                interactionSource = interaction,
                indication = ripple(color = Color.White),
                role = Role.Button,
                onClick = item.onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            modifier = Modifier.padding(start = 16.dp, end = 22.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(item.icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(22.dp))
            Text(
                if (extras.uppercaseLabels) item.label.uppercase() else item.label,
                style = MaterialTheme.typography.labelLarge,
                color = Color.White,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

@Composable
private fun PassphraseActionDialog(
    kind: AuthDialogKind,
    exportFormat: ExportFormat,
    blockScreenshots: Boolean,
    errorMessage: String?,
    busy: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (first: CharArray, second: CharArray?) -> Unit,
) {
    val shapes = LocalVaultShapes.current
    var first by remember(kind) { mutableStateOf("") }
    var second by remember(kind) { mutableStateOf("") }
    var confirm by remember(kind) { mutableStateOf("") }
    var showPass by remember(kind) { mutableStateOf(false) }
    var localError by remember(kind) { mutableStateOf<String?>(null) }

    val needsConfirm = kind == AuthDialogKind.ENCRYPTED_EXPORT_PASS || kind == AuthDialogKind.CHANGE_MASTER_PASS
    val title = when (kind) {
        AuthDialogKind.ENCRYPTED_EXPORT_REAUTH -> "Verify master passphrase"
        AuthDialogKind.ENCRYPTED_EXPORT_PASS -> "Encrypt backup"
        AuthDialogKind.PLAIN_EXPORT_REAUTH -> "Verify master passphrase"
        AuthDialogKind.IMPORT_DECRYPT_PASS -> "Decrypt backup"
        AuthDialogKind.CHANGE_MASTER_PASS -> "Change master passphrase"
    }
    val desc = when (kind) {
        AuthDialogKind.ENCRYPTED_EXPORT_REAUTH -> "Confirm your master passphrase before exporting an encrypted backup."
        AuthDialogKind.ENCRYPTED_EXPORT_PASS -> "Choose a passphrase for this exported backup file (8+ chars)."
        AuthDialogKind.PLAIN_EXPORT_REAUTH -> "Confirm your master passphrase before exporting unencrypted ${exportFormat.label}."
        AuthDialogKind.IMPORT_DECRYPT_PASS -> "Enter the passphrase used to encrypt this backup."
        AuthDialogKind.CHANGE_MASTER_PASS -> "Rotates the encryption key (DEK) and salt. Re-enable biometrics afterward."
    }

    fun submit() {
        localError = null
        when (kind) {
            AuthDialogKind.ENCRYPTED_EXPORT_PASS -> {
                if (first.length < 8 || first.isBlank()) { localError = "Use at least 8 non-space characters."; return }
                if (first != confirm) { localError = "Passphrases do not match."; return }
            }
            AuthDialogKind.CHANGE_MASTER_PASS -> {
                if (second.length < 8 || second.isBlank()) { localError = "New passphrase needs 8+ non-space characters."; return }
                if (second != confirm) { localError = "New passphrases do not match."; return }
            }
            else -> if (first.isEmpty()) { localError = "Enter your passphrase."; return }
        }
        val fChars = first.toCharArray()
        val sChars = if (kind == AuthDialogKind.CHANGE_MASTER_PASS) second.toCharArray() else null
        first = ""
        second = ""
        confirm = ""
        onConfirm(fChars, sChars)
    }

    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        shape = shapes.dialog,
        properties = DialogProperties(securePolicy = SecureFlagPolicy.SecureOn),
        title = {
            SecureDialogWindow(blockScreenshots, forceSecure = true)
            Text(title, fontWeight = FontWeight.Bold)
        },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(desc, style = MaterialTheme.typography.bodySmall)
                OutlinedTextField(
                    value = first,
                    onValueChange = { first = it; localError = null },
                    label = {
                        Text(
                            when (kind) {
                                AuthDialogKind.CHANGE_MASTER_PASS -> "Current passphrase"
                                AuthDialogKind.ENCRYPTED_EXPORT_REAUTH, AuthDialogKind.PLAIN_EXPORT_REAUTH -> "Master passphrase"
                                else -> "Passphrase"
                            }
                        )
                    },
                    visualTransformation = dev.localvault.secure.ui.components.rememberSecretFieldTransformation(revealed = showPass, charset = dev.localvault.secure.ui.components.ScrambleCharset.PASSWORD, durationMs = 300, triggerKey = showPass),
                    trailingIcon = {
                        IconButton(onClick = { showPass = !showPass }) { Icon(if (showPass) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility, contentDescription = "Toggle visibility") }
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, autoCorrectEnabled = false, imeAction = if (needsConfirm || kind == AuthDialogKind.CHANGE_MASTER_PASS) ImeAction.Next else ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { if (!needsConfirm && !busy) submit() }),
                    singleLine = true,
                    shape = shapes.input,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (kind == AuthDialogKind.ENCRYPTED_EXPORT_PASS) StrengthMeterBar(PasswordGenerator.estimateStrength(first))
                if (kind == AuthDialogKind.CHANGE_MASTER_PASS) {
                    OutlinedTextField(
                        value = second,
                        onValueChange = { second = it; localError = null },
                        label = { Text("New passphrase") },
                        visualTransformation = dev.localvault.secure.ui.components.rememberSecretFieldTransformation(revealed = showPass, charset = dev.localvault.secure.ui.components.ScrambleCharset.PASSWORD, durationMs = 300, triggerKey = showPass),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, autoCorrectEnabled = false, imeAction = ImeAction.Next),
                        singleLine = true,
                        shape = shapes.input,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    StrengthMeterBar(PasswordGenerator.estimateStrength(second))
                }
                if (needsConfirm) {
                    OutlinedTextField(
                        value = confirm,
                        onValueChange = { confirm = it; localError = null },
                        label = { Text("Confirm passphrase") },
                        isError = confirm.isNotEmpty() && confirm != (if (kind == AuthDialogKind.CHANGE_MASTER_PASS) second else first),
                        visualTransformation = dev.localvault.secure.ui.components.rememberSecretFieldTransformation(revealed = showPass, charset = dev.localvault.secure.ui.components.ScrambleCharset.PASSWORD, durationMs = 300, triggerKey = showPass),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, autoCorrectEnabled = false, imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { if (!busy) submit() }),
                        singleLine = true,
                        shape = shapes.input,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                val shown = localError ?: errorMessage
                if (!shown.isNullOrBlank()) {
                    Surface(shape = shapes.cardCompact, color = MaterialTheme.colorScheme.errorContainer, modifier = Modifier.fillMaxWidth()) {
                        Text(shown, color = MaterialTheme.colorScheme.onErrorContainer, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(10.dp))
                    }
                }
            }
        },
        confirmButton = {
            Button(enabled = !busy, shape = shapes.button, onClick = ::submit) {
                if (busy) {
                    CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(16.dp), color = MaterialTheme.colorScheme.onPrimary)
                    Spacer(Modifier.size(8.dp))
                    Text("Working…")
                } else {
                    Text("Continue")
                }
            }
        },
        dismissButton = { TextButton(enabled = !busy, shape = shapes.button, onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun StepUpAuthDialog(
    subtitle: String,
    hasStepUpPin: Boolean,
    biometricAvailable: Boolean,
    blockScreenshots: Boolean,
    busy: Boolean,
    errorMessage: String?,
    lockoutRemainingMs: Long,
    onClearError: () -> Unit,
    onTryBiometric: () -> Unit,
    onVerifyPin: (CharArray) -> Unit,
    onVerifyPassphrase: (CharArray) -> Unit,
    onDismiss: () -> Unit,
) {
    val shapes = LocalVaultShapes.current
    val extras = LocalVaultExtraColors.current
    var usePinMode by remember(hasStepUpPin) { mutableStateOf(hasStepUpPin) }
    var pinInput by remember { mutableStateOf("") }
    var passInput by remember { mutableStateOf("") }
    var showPass by remember { mutableStateOf(false) }
    var localError by remember { mutableStateOf<String?>(null) }

    val pinLockedOut = lockoutRemainingMs > 0L
    val pinCooldownSec = ((lockoutRemainingMs + 999L) / 1000L).coerceAtLeast(1L)

    fun submit() {
        localError = null
        if (usePinMode) {
            if (pinLockedOut) {
                localError = "Wait ${pinCooldownSec}s or use biometric / passphrase."
                return
            }
            if (pinInput.length != 6) {
                localError = "Enter all 6 digits."
                return
            }
            val chars = pinInput.toCharArray()
            pinInput = ""
            onVerifyPin(chars)
        } else {
            if (passInput.isEmpty()) {
                localError = "Enter your master passphrase."
                return
            }
            val chars = passInput.toCharArray()
            passInput = ""
            onVerifyPassphrase(chars)
        }
    }

    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        shape = shapes.dialog,
        properties = DialogProperties(securePolicy = SecureFlagPolicy.SecureOn),
        icon = {
            SecureDialogWindow(blockScreenshots, forceSecure = true)
            Icon(Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.size(28.dp))
        },
        title = { Text("Verify identity", fontWeight = FontWeight.Bold) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

                if (hasStepUpPin) {
                    ExpressiveSegmentedControl(
                        options = listOf(true to "6-digit PIN", false to "Passphrase"),
                        selected = usePinMode,
                        onSelect = {
                            usePinMode = it
                            localError = null
                            onClearError()
                        },
                    )
                }

                if (usePinMode) {
                    OutlinedTextField(
                        value = pinInput,
                        onValueChange = { raw ->
                            val clean = CardHelpers.digitsOnly(raw).take(6)
                            pinInput = clean
                            localError = null
                            onClearError()
                            if (clean.length == 6 && !busy && !pinLockedOut) {
                                val chars = clean.toCharArray()
                                pinInput = ""
                                onVerifyPin(chars)
                            }
                        },
                        enabled = !busy && !pinLockedOut,
                        label = { Text("6-digit security PIN") },
                        placeholder = { Text("••••••") },
                        supportingText = {
                            if (pinLockedOut) {
                                Text("Too many attempts · wait ${pinCooldownSec}s", color = MaterialTheme.colorScheme.error)
                            } else {
                                Text("Stored encrypted with Argon2id inside vault.")
                            }
                        },
                        visualTransformation = PasswordVisualTransformation(),
                        textStyle = TextStyle(fontFamily = extras.codeFont, fontSize = 18.sp, letterSpacing = 4.sp),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword, autoCorrectEnabled = false, imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { if (!busy) submit() }),
                        singleLine = true,
                        shape = shapes.input,
                        modifier = Modifier.fillMaxWidth(),
                    )
                } else {
                    OutlinedTextField(
                        value = passInput,
                        onValueChange = { passInput = it; localError = null; onClearError() },
                        enabled = !busy,
                        label = { Text("Master passphrase") },
                        visualTransformation = dev.localvault.secure.ui.components.rememberSecretFieldTransformation(revealed = showPass, charset = dev.localvault.secure.ui.components.ScrambleCharset.PASSWORD, durationMs = 300, triggerKey = showPass),
                        trailingIcon = {
                            IconButton(onClick = { showPass = !showPass }) {
                                Icon(if (showPass) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility, contentDescription = "Toggle visibility")
                            }
                        },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, autoCorrectEnabled = false, imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { if (!busy) submit() }),
                        singleLine = true,
                        shape = shapes.input,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                if (biometricAvailable) {
                    OutlinedButton(
                        onClick = onTryBiometric,
                        enabled = !busy,
                        shape = shapes.button,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(Icons.Rounded.Fingerprint, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.size(8.dp))
                        Text("Use fingerprint")
                    }
                }

                val shown = localError ?: errorMessage
                if (!shown.isNullOrBlank()) {
                    Surface(shape = shapes.cardCompact, color = MaterialTheme.colorScheme.errorContainer, modifier = Modifier.fillMaxWidth()) {
                        Text(shown, color = MaterialTheme.colorScheme.onErrorContainer, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(10.dp))
                    }
                }
            }
        },
        confirmButton = {
            Button(enabled = !busy && !(usePinMode && pinLockedOut), shape = shapes.button, onClick = ::submit) {
                if (busy) {
                    CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(16.dp), color = MaterialTheme.colorScheme.onPrimary)
                    Spacer(Modifier.size(8.dp))
                    Text("Checking…")
                } else {
                    Text("Verify")
                }
            }
        },
        dismissButton = { TextButton(enabled = !busy, shape = shapes.button, onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun SetStepUpPinDialog(
    isChanging: Boolean,
    blockScreenshots: Boolean,
    busy: Boolean,
    errorMessage: String?,
    onClearError: () -> Unit,
    onSavePin: (CharArray) -> Unit,
    onDismiss: () -> Unit,
) {
    val shapes = LocalVaultShapes.current
    val extras = LocalVaultExtraColors.current
    var first by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var localError by remember { mutableStateOf<String?>(null) }

    fun submit() {
        localError = null
        if (first.length != 6) { localError = "Enter exactly 6 digits."; return }
        if (first != confirm) { localError = "PIN entries do not match."; return }
        val chars = first.toCharArray()
        if (!VaultCrypto.isStrongSixDigitPin(chars)) {
            chars.fill('\u0000')
            localError = "Avoid repeating or sequential PINs (e.g. 000000, 123456, 121212)."
            return
        }
        first = ""
        confirm = ""
        onSavePin(chars)
    }

    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        shape = shapes.dialog,
        properties = DialogProperties(securePolicy = SecureFlagPolicy.SecureOn),
        icon = {
            SecureDialogWindow(blockScreenshots, forceSecure = true)
            Icon(Icons.Rounded.Pin, contentDescription = null, modifier = Modifier.size(28.dp))
        },
        title = { Text(if (isChanging) "Change 6-digit PIN" else "Create 6-digit PIN", fontWeight = FontWeight.Bold) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "Unlocks CVV & PIN reveals only (never the whole vault). Hashed with domain-separated Argon2id inside vault.enc.json.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = first,
                    onValueChange = { first = CardHelpers.digitsOnly(it).take(6); localError = null; onClearError() },
                    enabled = !busy,
                    label = { Text("New 6-digit PIN") },
                    visualTransformation = PasswordVisualTransformation(),
                    textStyle = TextStyle(fontFamily = extras.codeFont, fontSize = 18.sp, letterSpacing = 4.sp),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword, autoCorrectEnabled = false, imeAction = ImeAction.Next),
                    singleLine = true,
                    shape = shapes.input,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = confirm,
                    onValueChange = { confirm = CardHelpers.digitsOnly(it).take(6); localError = null; onClearError() },
                    enabled = !busy,
                    label = { Text("Confirm 6-digit PIN") },
                    isError = confirm.isNotEmpty() && confirm != first,
                    visualTransformation = PasswordVisualTransformation(),
                    textStyle = TextStyle(fontFamily = extras.codeFont, fontSize = 18.sp, letterSpacing = 4.sp),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword, autoCorrectEnabled = false, imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { if (!busy) submit() }),
                    singleLine = true,
                    shape = shapes.input,
                    modifier = Modifier.fillMaxWidth(),
                )
                val shown = localError ?: errorMessage
                if (!shown.isNullOrBlank()) {
                    Surface(shape = shapes.cardCompact, color = MaterialTheme.colorScheme.errorContainer, modifier = Modifier.fillMaxWidth()) {
                        Text(shown, color = MaterialTheme.colorScheme.onErrorContainer, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(10.dp))
                    }
                }
            }
        },
        confirmButton = {
            Button(enabled = !busy, shape = shapes.button, onClick = ::submit) {
                if (busy) {
                    CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(16.dp), color = MaterialTheme.colorScheme.onPrimary)
                    Spacer(Modifier.size(8.dp))
                    Text("Saving…")
                } else {
                    Text("Save PIN")
                }
            }
        },
        dismissButton = { TextButton(enabled = !busy, shape = shapes.button, onClick = onDismiss) { Text("Cancel") } },
    )
}

private fun queryDisplayName(context: Context, uri: Uri): String? = runCatching {
    context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
        if (c.moveToFirst()) c.getString(0) else null
    }
}.getOrNull()
