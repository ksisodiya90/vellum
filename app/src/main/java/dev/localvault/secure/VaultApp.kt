package dev.localvault.secure

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudDownload
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Password
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Password
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Pin
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import dev.localvault.secure.clipboard.ToastState
import dev.localvault.secure.crypto.BiometricResult
import dev.localvault.secure.crypto.BiometricVaultHelper
import dev.localvault.secure.crypto.PasswordGenerator
import dev.localvault.secure.crypto.SecurityAudit
import dev.localvault.secure.crypto.VaultCrypto
import dev.localvault.secure.model.CardHelpers
import dev.localvault.secure.model.ConflictMode
import dev.localvault.secure.model.ExportFormat
import dev.localvault.secure.model.ItemType
import dev.localvault.secure.model.ParsedCardPaste
import dev.localvault.secure.model.VaultItem
import dev.localvault.secure.model.VaultSortOrder
import dev.localvault.secure.ui.components.ExpressiveSegmentedControl
import dev.localvault.secure.ui.components.SecureDialogWindow
import dev.localvault.secure.ui.components.StrengthMeterBar
import dev.localvault.secure.ui.components.VaultSnackbarBanner
import dev.localvault.secure.ui.components.VellumAppIcon
import dev.localvault.secure.ui.screens.BackupScreen
import dev.localvault.secure.ui.screens.CardScannerScreen
import dev.localvault.secure.ui.screens.CorruptVaultRecoveryScreen
import dev.localvault.secure.ui.screens.EditorSheet
import dev.localvault.secure.ui.screens.GeneratorScreen
import dev.localvault.secure.ui.screens.HomeScreen
import dev.localvault.secure.ui.screens.OnboardingCreateVaultScreen
import dev.localvault.secure.ui.screens.SecurityScreen
import dev.localvault.secure.ui.screens.UnlockVaultScreen
import dev.localvault.secure.ui.theme.ExpressiveMotion
import dev.localvault.secure.ui.theme.LocalVaultExtraColors
import dev.localvault.secure.ui.theme.SecureVaultTheme
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.SecureFlagPolicy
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
    VAULT("Home", Icons.Rounded.Home, Icons.Outlined.Home),
    GENERATOR("Generator", Icons.Rounded.Password, Icons.Outlined.Password),
    SECURITY("Settings", Icons.Rounded.VerifiedUser, Icons.Outlined.VerifiedUser),
    BACKUP("Backup", Icons.Rounded.CloudDownload, Icons.Outlined.CloudDownload),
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

    var activeTab by remember { mutableStateOf(SecureTab.VAULT) }
    var activeSection by remember { mutableStateOf<dev.localvault.secure.model.VaultSection?>(null) }
    var searchQuery by remember { mutableStateOf("") }
    var activeFilter by remember { mutableStateOf<ItemType?>(null) }
    var favoritesOnly by remember { mutableStateOf(false) }
    var auditFilterIds by remember { mutableStateOf<Set<String>?>(null) }

    var fabMenuExpanded by remember { mutableStateOf(false) }
    var scannerOpen by remember { mutableStateOf(false) }
    var returnToEditorOnScanCancel by remember { mutableStateOf(false) }
    var editorOpen by remember { mutableStateOf(false) }
    var editorDefaultType by remember { mutableStateOf(ItemType.CARD) }
    var editingItem by remember { mutableStateOf<VaultItem?>(null) }
    var prefillScan by remember { mutableStateOf<ParsedCardPaste?>(null) }
    var prefillPassword by remember { mutableStateOf<String?>(null) }

    var offerBioAfterCreate by remember { mutableStateOf(false) }
    var authDialog by remember { mutableStateOf<AuthDialogKind?>(null) }
    var pendingExportFormat by remember { mutableStateOf(ExportFormat.SECURE_VAULT_ENC) }
    var lockoutRemainingMs by remember { mutableLongStateOf(vm.remainingLockoutMs()) }
    var privacyCoverVisible by remember { mutableStateOf(false) }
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
            authDialog = null
            fabMenuExpanded = false
            offerBioAfterCreate = false
            showStepUpDialog = false
            showSetStepUpPinDialog = false
            pendingStepUpAction = null
            lastToast = null
            activeSection = null
            searchQuery = ""
            activeFilter = null
            favoritesOnly = false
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

    SecureVaultTheme(ui.prefs.theme, ui.prefs.palette, ui.prefs.dynamicColor) {
        val cs = MaterialTheme.colorScheme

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

                    BackHandler(enabled = activeSection != null && !fabMenuExpanded && !scannerOpen) {
                        searchQuery = ""
                        activeSection = null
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

                    val extras = LocalVaultExtraColors.current
                    val haptics = LocalHapticFeedback.current
                    val currentMood = when (activeTab) {
                        SecureTab.VAULT -> when (activeSection) {
                            dev.localvault.secure.model.VaultSection.CARDS -> dev.localvault.secure.ui.components.AuroraMood.CARDS
                            dev.localvault.secure.model.VaultSection.PINS -> dev.localvault.secure.ui.components.AuroraMood.PINS
                            dev.localvault.secure.model.VaultSection.LOGINS -> dev.localvault.secure.ui.components.AuroraMood.LOGINS
                            dev.localvault.secure.model.VaultSection.KEYS -> dev.localvault.secure.ui.components.AuroraMood.KEYS
                            dev.localvault.secure.model.VaultSection.NOTES -> dev.localvault.secure.ui.components.AuroraMood.NOTES
                            dev.localvault.secure.model.VaultSection.PINNED -> dev.localvault.secure.ui.components.AuroraMood.PINNED
                            null -> dev.localvault.secure.ui.components.AuroraMood.VAULT
                        }
                        SecureTab.GENERATOR -> dev.localvault.secure.ui.components.AuroraMood.GENERATOR
                        SecureTab.SECURITY -> dev.localvault.secure.ui.components.AuroraMood.SECURITY
                        SecureTab.BACKUP -> dev.localvault.secure.ui.components.AuroraMood.BACKUP
                    }

                    Box(modifier = Modifier.fillMaxSize()) {
                        dev.localvault.secure.ui.components.DynamicAuroraBackdrop(mood = currentMood)
                        Scaffold(containerColor = Color.Transparent) { innerPadding ->
                        Box(modifier = Modifier.fillMaxSize()) {
                            // 1. Scrollable tab content (respects top status bar, flows edge-to-edge behind floating dock)
                            AnimatedContent(
                                targetState = activeTab,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(top = innerPadding.calculateTopPadding()),
                                transitionSpec = {
                                    val dir = if (targetState.ordinal >= initialState.ordinal) 1 else -1
                                    (slideInHorizontally(ExpressiveMotion.defaultSpatial()) { dir * it / 7 } +
                                        androidx.compose.animation.scaleIn(ExpressiveMotion.defaultSpatial(), initialScale = 0.97f) +
                                        fadeIn(ExpressiveMotion.fastEffects())) togetherWith
                                        (slideOutHorizontally(ExpressiveMotion.defaultSpatial()) { -dir * it / 7 } +
                                            androidx.compose.animation.scaleOut(ExpressiveMotion.fastEffects(), targetScale = 0.97f) +
                                            fadeOut(ExpressiveMotion.fastEffects()))
                                },
                                label = "tabSharedAxis",
                            ) { tab ->
                                when (tab) {
                                    SecureTab.VAULT -> HomeScreen(
                                        items = ui.items,
                                        audit = audit,
                                        activeSection = activeSection,
                                        searchQuery = searchQuery,
                                        activeFilter = activeFilter,
                                        favoritesOnly = favoritesOnly,
                                        auditFilterIds = auditFilterIds,
                                        sortOrder = ui.prefs.sortOrder,
                                        clipboardBanner = clipboardBanner,
                                        revealedSecrets = ui.revealedSecrets,
                                        onSectionChange = { activeSection = it },
                                        onSearchChange = { searchQuery = it },
                                        onFilterChange = { activeFilter = it },
                                        onToggleFavoritesOnly = { favoritesOnly = !favoritesOnly },
                                        onClearAuditFilter = { auditFilterIds = null },
                                        onCycleSort = {
                                            val vals = VaultSortOrder.entries
                                            val next = vals[(ui.prefs.sortOrder.ordinal + 1) % vals.size]
                                            vm.updatePrefs { it.copy(sortOrder = next) }
                                        },
                                        onLockNow = {
                                            activeSection = null; searchQuery = ""; activeFilter = null; favoritesOnly = false; auditFilterIds = null
                                            fabMenuExpanded = false; editorOpen = false
                                            vm.lockVault()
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
                                        onToggleFavorite = vm::toggleFavorite,
                                        onAddNew = { editingItem = null; prefillScan = null; prefillPassword = null; editorOpen = true },
                                        onAddOfType = { type ->
                                            editingItem = null; prefillScan = null; prefillPassword = null
                                            editorDefaultType = type; editorOpen = true
                                        },
                                        onScanCard = { editingItem = null; returnToEditorOnScanCancel = false; scannerOpen = true },
                                        onOpenChromeImport = {
                                            activeSection = null
                                            activeTab = SecureTab.BACKUP
                                        },
                                        onLoadSamples = vm::loadSamples,
                                    )

                                    SecureTab.GENERATOR -> GeneratorScreen(
                                        onCopy = { v, l -> vm.clipboard.copy(v, l, ui.prefs.clipboardClear, ui.prefs.clipboardTimeoutSec) },
                                        onCreateLoginWithPassword = { pw ->
                                            editingItem = null; prefillScan = null; prefillPassword = pw
                                            editorDefaultType = ItemType.LOGIN; editorOpen = true
                                        },
                                    )

                                    SecureTab.SECURITY -> SecurityScreen(
                                        prefs = ui.prefs,
                                        biometricEnrolled = ui.biometricEnrolled,
                                        hasStepUpPin = ui.hasStepUpPin,
                                        audit = audit,
                                        posture = ui.posture,
                                        clipboardBanner = clipboardBanner,
                                        onJumpToAuditItems = { ids ->
                                            activeSection = null; auditFilterIds = ids; activeFilter = null; favoritesOnly = false
                                            activeTab = SecureTab.VAULT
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
                                        onResetVault = {
                                            activeTab = SecureTab.VAULT; activeSection = null; searchQuery = ""; activeFilter = null; auditFilterIds = null
                                            vm.wipeAndReset()
                                        },
                                        autofillEnabled = autofillEnabled,
                                        onOpenAutofillSettings = {
                                            val req = android.content.Intent(
                                                android.provider.Settings.ACTION_REQUEST_SET_AUTOFILL_SERVICE,
                                                android.net.Uri.parse("package:${context.packageName}"),
                                            )
                                            runCatching { context.startActivity(req) }
                                                .onFailure {
                                                    runCatching {
                                                        context.startActivity(android.content.Intent(android.provider.Settings.ACTION_SETTINGS))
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
                                    )

                                    SecureTab.BACKUP -> BackupScreen(
                                        items = ui.items,
                                        lastBackupEpochMs = ui.prefs.lastBackupEpochMs,
                                        mergePreview = ui.mergePreview,
                                        importError = ui.importError,
                                        onExportEncryptedClick = {
                                            pendingExportFormat = ExportFormat.SECURE_VAULT_ENC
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
                                    )
                                }
                            }

                            // 2. Full-screen edge-to-edge dimmed scrim when colored FAB menu is expanded
                            AnimatedVisibility(
                                visible = fabMenuExpanded,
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

                            // 3. Snackbar banner floating cleanly above the floating dock (never overlaps toolbar/FAB!)
                            AnimatedVisibility(
                                visible = toastState != null,
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .padding(bottom = innerPadding.calculateBottomPadding() + 92.dp),
                                enter = slideInHorizontally { it / 4 } + fadeIn(ExpressiveMotion.fastEffects()),
                                exit = fadeOut(ExpressiveMotion.fastEffects()),
                            ) {
                                lastToast?.let { VaultSnackbarBanner(it) }
                            }

                            // 4. Material 3 Expressive Floating Toolbar + Morphing '+' FAB + Colored Staggered FAB Menu
                            Column(
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .padding(
                                        start = 16.dp,
                                        end = 16.dp,
                                        bottom = innerPadding.calculateBottomPadding() + 16.dp,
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
                                    val menuItems = listOf(
                                        ColoredFabItem(
                                            label = "Note",
                                            icon = Icons.Rounded.Description,
                                            startColor = Color(0xFF0A6048),
                                            endColor = Color(0xFF2E8540),
                                            onClick = {
                                                fabMenuExpanded = false; editingItem = null; prefillScan = null; prefillPassword = null
                                                editorDefaultType = ItemType.NOTE; editorOpen = true
                                            },
                                        ),
                                        ColoredFabItem(
                                            label = "Key",
                                            icon = Icons.Rounded.Key,
                                            startColor = Color(0xFFA84705),
                                            endColor = Color(0xFFC96F0A),
                                            onClick = {
                                                fabMenuExpanded = false; editingItem = null; prefillScan = null; prefillPassword = null
                                                editorDefaultType = ItemType.KEY; editorOpen = true
                                            },
                                        ),
                                        ColoredFabItem(
                                            label = "PIN",
                                            icon = Icons.Rounded.Pin,
                                            startColor = Color(0xFF212D7D),
                                            endColor = Color(0xFF0E88A8),
                                            onClick = {
                                                fabMenuExpanded = false; editingItem = null; prefillScan = null; prefillPassword = null
                                                editorDefaultType = ItemType.PIN; editorOpen = true
                                            },
                                        ),
                                        ColoredFabItem(
                                            label = "Login",
                                            icon = Icons.Rounded.Person,
                                            startColor = Color(0xFF4536B8),
                                            endColor = Color(0xFF8F3BAD),
                                            onClick = {
                                                fabMenuExpanded = false; editingItem = null; prefillScan = null; prefillPassword = null
                                                editorDefaultType = ItemType.LOGIN; editorOpen = true
                                            },
                                        ),
                                        ColoredFabItem(
                                            label = "Card",
                                            icon = Icons.Rounded.CreditCard,
                                            startColor = Color(0xFF12429E),
                                            endColor = Color(0xFF0E88A8),
                                            onClick = {
                                                fabMenuExpanded = false; editingItem = null; prefillScan = null; prefillPassword = null
                                                editorDefaultType = ItemType.CARD; editorOpen = true
                                            },
                                        ),
                                        ColoredFabItem(
                                            label = "Scan card",
                                            icon = Icons.Rounded.CameraAlt,
                                            startColor = Color(0xFF961D59),
                                            endColor = Color(0xFFD95843),
                                            onClick = {
                                                fabMenuExpanded = false; editingItem = null; returnToEditorOnScanCancel = false
                                                scannerOpen = true
                                            },
                                        ),
                                    )
                                    Column(
                                        horizontalAlignment = Alignment.End,
                                        verticalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        menuItems.forEachIndexed { idx, entry ->
                                            // Reverse stagger so bottom item closest to '+' springs in first!
                                            val staggerMs = ((menuItems.lastIndex - idx) * 28L)
                                            ColoredFabMenuPill(item = entry, staggerDelayMs = staggerMs)
                                        }
                                    }
                                }

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    FloatingNavToolbar(
                                        activeTab = activeTab,
                                        securityIssueCount = audit.issueCount,
                                        onSelectTab = { tab ->
                                            if (activeTab != tab) {
                                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            } else if (tab == SecureTab.VAULT && activeSection != null) {
                                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                activeSection = null
                                                searchQuery = ""
                                            }
                                            activeTab = tab
                                            fabMenuExpanded = false
                                        },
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

                    if (offerBioAfterCreate) {
                        AlertDialog(
                            onDismissRequest = { offerBioAfterCreate = false },
                            properties = DialogProperties(securePolicy = SecureFlagPolicy.SecureOn),
                            icon = {
                                SecureDialogWindow(ui.prefs.blockScreenshots, forceSecure = true)
                                Icon(Icons.Rounded.Fingerprint, null, modifier = Modifier.size(32.dp))
                            },
                            title = { Text("Enable biometric unlock?") },
                            text = { Text("Bind your encrypted vault key to Android Keystore biometrics for quick 1-tap unlocks.") },
                            confirmButton = {
                                Button(onClick = { offerBioAfterCreate = false; enrollBiometric() }, shape = CircleShape) { Text("Enable") }
                            },
                            dismissButton = { TextButton(onClick = { offerBioAfterCreate = false }) { Text("Not now") } },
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
                            onCopyTotp = { v -> vm.clipboard.copy(v, "2FA code", ui.prefs.clipboardClear, ui.prefs.clipboardTimeoutSec) },
                            onCopyHistoryItem = { v -> vm.clipboard.copy(v, "Previous password", ui.prefs.clipboardClear, ui.prefs.clipboardTimeoutSec) },
                            onDismiss = { editorOpen = false; editingItem = null; prefillScan = null; prefillPassword = null },
                            onSave = { saved ->
                                vm.saveItem(saved)
                                editorOpen = false; editingItem = null; prefillScan = null; prefillPassword = null
                            },
                            onDelete = { removed ->
                                if (removed.cvv.isNotBlank() || removed.pin.isNotBlank()) {
                                    requestStepUp("Delete protected ${removed.type.singular.lowercase()}") {
                                        vm.deleteItemWithUndo(removed)
                                        editorOpen = false; editingItem = null; prefillScan = null; prefillPassword = null
                                    }
                                } else {
                                    vm.deleteItemWithUndo(removed)
                                    editorOpen = false; editingItem = null; prefillScan = null; prefillPassword = null
                                }
                            },
                        )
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
                                        runCatching { exportLauncher.launch("vellum-${LocalDate.now()}.${fmt.extension}") }
                                            .onFailure {
                                                vm.consumeStagedExport()?.first?.let { b -> Arrays.fill(b, 0.toByte()) }
                                                vm.clipboard.showToast("Export unavailable", "No document saver found.")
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
    }
}

private data class ColoredFabItem(
    val label: String,
    val icon: ImageVector,
    val startColor: Color,
    val endColor: Color,
    val onClick: () -> Unit,
)

/** Material 3 Expressive floating pill toolbar where each destination shines with its own joyful accent. */
@Composable
private fun FloatingNavToolbar(
    activeTab: SecureTab,
    securityIssueCount: Int,
    onSelectTab: (SecureTab) -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    Surface(
        shape = CircleShape,
        color = cs.surfaceContainerHigh,
        tonalElevation = 4.dp,
        shadowElevation = 8.dp,
        border = BorderStroke(1.dp, cs.outlineVariant.copy(alpha = 0.28f)),
    ) {
        Row(
            modifier = Modifier
                .height(64.dp)
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            SecureTab.entries.forEach { tab ->
                val isSelected = activeTab == tab
                val (tabStart, tabEnd) = when (tab) {
                    SecureTab.VAULT -> Color(0xFF005F78) to Color(0xFF0E88A8)
                    SecureTab.GENERATOR -> Color(0xFF4536B8) to Color(0xFFC23676)
                    SecureTab.SECURITY -> Color(0xFF0A6048) to Color(0xFF13866B)
                    SecureTab.BACKUP -> Color(0xFFB52F45) to Color(0xFFC96F0A)
                }
                val interaction = remember { MutableInteractionSource() }
                val pressed by interaction.collectIsPressedAsState()
                val fg by animateColorAsState(
                    if (isSelected) Color.White else cs.onSurfaceVariant,
                    ExpressiveMotion.fastEffects(),
                    label = "ftFg_${tab.name}",
                )
                val scale by animateFloatAsState(
                    when {
                        pressed -> 0.88f
                        isSelected -> 1.04f
                        else -> 1f
                    },
                    ExpressiveMotion.fastSpatial(),
                    label = "ftScale_${tab.name}",
                )

                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .scale(scale)
                        .clip(CircleShape)
                        .then(
                            if (isSelected) {
                                Modifier.background(androidx.compose.ui.graphics.Brush.linearGradient(listOf(tabStart, tabEnd)))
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
                        .semantics {
                            selected = isSelected
                            contentDescription = tab.label
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    if (tab == SecureTab.SECURITY && securityIssueCount > 0) {
                        BadgedBox(badge = { Badge { Text(securityIssueCount.toString()) } }) {
                            Icon(
                                imageVector = if (isSelected) tab.selectedIcon else tab.unselectedIcon,
                                contentDescription = null,
                                tint = fg,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    } else {
                        Icon(
                            imageVector = if (isSelected) tab.selectedIcon else tab.unselectedIcon,
                            contentDescription = null,
                            tint = fg,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
            }
        }
    }
}

/** Primary detached gradient '+' FAB morphing smoothly between CircleShape and expressive squircle. */
@Composable
private fun ExpressiveDockFab(
    expanded: Boolean,
    onToggle: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val corner by animateDpAsState(
        when {
            pressed -> 16.dp
            expanded -> 18.dp
            else -> 32.dp
        },
        ExpressiveMotion.fastSpatial(),
        label = "dockFabCorner",
    )
    val scale by animateFloatAsState(if (pressed) 0.90f else 1f, ExpressiveMotion.fastSpatial(), label = "dockFabScale")
    val rotation by animateFloatAsState(if (expanded) 45f else 0f, ExpressiveMotion.fastSpatial(), label = "dockFabRot")
    val c1 by animateColorAsState(if (expanded) Color(0xFFB52F45) else dev.localvault.secure.ui.theme.PlayfulColors.fabGradientStart, ExpressiveMotion.fastEffects(), label = "fabC1")
    val c2 by animateColorAsState(if (expanded) Color(0xFF632180) else dev.localvault.secure.ui.theme.PlayfulColors.fabGradientEnd, ExpressiveMotion.fastEffects(), label = "fabC2")

    Box(
        modifier = Modifier
            .size(60.dp)
            .scale(scale)
            .graphicsLayer {
                shadowElevation = 8.dp.toPx()
                shape = RoundedCornerShape(corner)
                clip = true
            }
            .background(androidx.compose.ui.graphics.Brush.linearGradient(listOf(c1, c2)))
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

/** Vivid single-color gradient M3 Expressive FAB menu pill with staggered spring cascade entrance. */
@Composable
private fun ColoredFabMenuPill(
    item: ColoredFabItem,
    staggerDelayMs: Long,
) {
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
                shadowElevation = 6.dp.toPx()
                shape = CircleShape
                clip = true
            }
            .heightIn(min = 52.dp)
            .background(androidx.compose.ui.graphics.Brush.linearGradient(listOf(item.startColor, item.endColor)))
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
            Text(item.label, style = MaterialTheme.typography.labelLarge, color = Color.White, fontWeight = FontWeight.Bold)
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
                    shape = RoundedCornerShape(16.dp),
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
                        shape = RoundedCornerShape(16.dp),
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
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                val shown = localError ?: errorMessage
                if (!shown.isNullOrBlank()) {
                    Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.errorContainer, modifier = Modifier.fillMaxWidth()) {
                        Text(shown, color = MaterialTheme.colorScheme.onErrorContainer, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(10.dp))
                    }
                }
            }
        },
        confirmButton = {
            Button(enabled = !busy, shape = CircleShape, onClick = ::submit) {
                if (busy) {
                    CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(16.dp), color = MaterialTheme.colorScheme.onPrimary)
                    Spacer(Modifier.size(8.dp))
                    Text("Working…")
                } else {
                    Text("Continue")
                }
            }
        },
        dismissButton = { TextButton(enabled = !busy, onClick = onDismiss) { Text("Cancel") } },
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
                        textStyle = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 18.sp, letterSpacing = 4.sp),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword, autoCorrectEnabled = false, imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { if (!busy) submit() }),
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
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
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                if (biometricAvailable) {
                    OutlinedButton(
                        onClick = onTryBiometric,
                        enabled = !busy,
                        shape = CircleShape,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(Icons.Rounded.Fingerprint, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.size(8.dp))
                        Text("Use fingerprint")
                    }
                }

                val shown = localError ?: errorMessage
                if (!shown.isNullOrBlank()) {
                    Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.errorContainer, modifier = Modifier.fillMaxWidth()) {
                        Text(shown, color = MaterialTheme.colorScheme.onErrorContainer, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(10.dp))
                    }
                }
            }
        },
        confirmButton = {
            Button(enabled = !busy && !(usePinMode && pinLockedOut), shape = CircleShape, onClick = ::submit) {
                if (busy) {
                    CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(16.dp), color = MaterialTheme.colorScheme.onPrimary)
                    Spacer(Modifier.size(8.dp))
                    Text("Checking…")
                } else {
                    Text("Verify")
                }
            }
        },
        dismissButton = { TextButton(enabled = !busy, onClick = onDismiss) { Text("Cancel") } },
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
                    textStyle = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 18.sp, letterSpacing = 4.sp),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword, autoCorrectEnabled = false, imeAction = ImeAction.Next),
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = confirm,
                    onValueChange = { confirm = CardHelpers.digitsOnly(it).take(6); localError = null; onClearError() },
                    enabled = !busy,
                    label = { Text("Confirm 6-digit PIN") },
                    isError = confirm.isNotEmpty() && confirm != first,
                    visualTransformation = PasswordVisualTransformation(),
                    textStyle = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 18.sp, letterSpacing = 4.sp),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword, autoCorrectEnabled = false, imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { if (!busy) submit() }),
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                val shown = localError ?: errorMessage
                if (!shown.isNullOrBlank()) {
                    Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.errorContainer, modifier = Modifier.fillMaxWidth()) {
                        Text(shown, color = MaterialTheme.colorScheme.onErrorContainer, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(10.dp))
                    }
                }
            }
        },
        confirmButton = {
            Button(enabled = !busy, shape = CircleShape, onClick = ::submit) {
                if (busy) {
                    CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(16.dp), color = MaterialTheme.colorScheme.onPrimary)
                    Spacer(Modifier.size(8.dp))
                    Text("Saving…")
                } else {
                    Text("Save PIN")
                }
            }
        },
        dismissButton = { TextButton(enabled = !busy, onClick = onDismiss) { Text("Cancel") } },
    )
}

private fun queryDisplayName(context: Context, uri: Uri): String? = runCatching {
    context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
        if (c.moveToFirst()) c.getString(0) else null
    }
}.getOrNull()
