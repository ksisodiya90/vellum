package dev.localvault.secure.ui.screens

import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Pin
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.ViewAgenda
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.SecureFlagPolicy
import dev.localvault.secure.clipboard.ClipboardBannerState
import dev.localvault.secure.crypto.DevicePosture
import dev.localvault.secure.crypto.VaultAuditReport
import dev.localvault.secure.model.AppPrefs
import dev.localvault.secure.model.AutoLockOption
import dev.localvault.secure.model.ClipboardTimeoutOption
import dev.localvault.secure.model.SeedPalette
import dev.localvault.secure.model.ThemeMode
import dev.localvault.secure.model.UiDensity
import dev.localvault.secure.model.UiStyle
import dev.localvault.secure.ui.components.ExpressiveSegmentedControl
import dev.localvault.secure.ui.components.SecureDialogWindow
import dev.localvault.secure.ui.components.VellumAppIcon
import dev.localvault.secure.ui.components.VibrantIconTile
import dev.localvault.secure.ui.components.segmentedRowShape
import dev.localvault.secure.ui.theme.ExpressiveMotion
import dev.localvault.secure.ui.theme.LocalVaultExtraColors
import dev.localvault.secure.ui.theme.PlayfulColors
import dev.localvault.secure.ui.theme.specularBorder
import dev.localvault.secure.ui.theme.tintedElevation
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private fun pluralize(count: Int, singular: String, plural: String = "${singular}s"): String =
    if (count == 1) "$count $singular" else "$count $plural"

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SecurityScreen(
    prefs: AppPrefs,
    biometricEnrolled: Boolean,
    hasStepUpPin: Boolean,
    audit: VaultAuditReport,
    posture: DevicePosture,
    clipboardBanner: ClipboardBannerState,
    onJumpToAuditItems: (Set<String>) -> Unit,
    onToggleBiometric: (Boolean) -> Unit,
    onChangePassphraseClick: () -> Unit,
    onSetOrChangeStepUpPin: () -> Unit,
    onRemoveStepUpPin: () -> Unit,
    onAutoLockChange: (AutoLockOption) -> Unit,
    onToggleBlockScreenshots: (Boolean) -> Unit,
    onToggleClipboardClear: (Boolean) -> Unit,
    onClipboardTimeoutChange: (Int) -> Unit,
    onClearClipboardNow: () -> Unit,
    onToggleWipeOnFailure: (Boolean) -> Unit,
    onThemeModeChange: (ThemeMode) -> Unit,
    onPaletteChange: (SeedPalette) -> Unit,
    onDynamicColorChange: (Boolean) -> Unit,
    onUiStyleChange: (UiStyle) -> Unit = {},
    onUiDensityChange: (UiDensity) -> Unit = {},
    onToggleCrtMode: (Boolean) -> Unit = {},
    onToggleCrtBootAnim: (Boolean) -> Unit = {},
    onToggleTelemetryStrip: (Boolean) -> Unit = {},
    onApplyUiPreset: (ThemeMode, SeedPalette, UiStyle, Boolean, Boolean, Boolean) -> Unit = { _, _, _, _, _, _ -> },
    onPreviewCrtBoot: () -> Unit = {},
    onResetVault: () -> Unit,
    autofillEnabled: Boolean = false,
    onOpenAutofillSettings: () -> Unit = {},
    onToggleAutofillSavePrompt: (Boolean) -> Unit = {},
    onToggleAutofillStepUpCvv: (Boolean) -> Unit = {},
    onToggleAutofillCopyTotp: (Boolean) -> Unit = {},
    showScreenHeader: Boolean = true,
    bottomContentPaddingDp: Int = 148,
) {
    val context = LocalContext.current
    val cs = MaterialTheme.colorScheme
    val extras = LocalVaultExtraColors.current
    var showWipeConfirmDialog by remember { mutableStateOf(false) }
    var showAutoWipeDialog by remember { mutableStateOf(false) }
    var showLicensesDialog by remember { mutableStateOf(false) }
    var advancedExpanded by remember { mutableStateOf(false) }
    var healthExpanded by remember(audit.issueCount) { mutableStateOf(audit.issueCount > 0) }

    val scoreSweep by animateFloatAsState((audit.healthScore / 100f * 360f).coerceIn(0f, 360f), ExpressiveMotion.slowSpatial(), label = "scoreArc")
    val scoreColor = when {
        audit.healthScore >= 85 -> extras.success
        audit.healthScore >= 60 -> extras.warning
        else -> cs.error
    }

    if (showAutoWipeDialog) {
        AlertDialog(
            onDismissRequest = { showAutoWipeDialog = false },
            properties = DialogProperties(securePolicy = SecureFlagPolicy.SecureOn),
            title = {
                SecureDialogWindow(prefs.blockScreenshots, forceSecure = true)
                Text("Turn on auto-erase?")
            },
            text = { Text("If someone enters the wrong main password 10 times, Vellum will permanently erase your saved items from this phone. Keep an encrypted backup somewhere safe first.") },
            confirmButton = {
                Button(onClick = { showAutoWipeDialog = false; onToggleWipeOnFailure(true) }, shape = CircleShape) { Text("Turn on") }
            },
            dismissButton = {
                TextButton(onClick = { showAutoWipeDialog = false }) { Text("Cancel") }
            },
        )
    }

    if (showWipeConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showWipeConfirmDialog = false },
            properties = DialogProperties(securePolicy = SecureFlagPolicy.SecureOn),
            title = {
                SecureDialogWindow(prefs.blockScreenshots, forceSecure = true)
                Text("Erase everything?")
            },
            text = { Text("This permanently deletes your saved cards, logins, PINs, keys, notes, and unlock keys from this phone. This cannot be undone.") },
            confirmButton = {
                Button(
                    onClick = { showWipeConfirmDialog = false; onResetVault() },
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(containerColor = extras.exportDanger, contentColor = Color.White),
                ) { Text("Erase vault") }
            },
            dismissButton = {
                TextButton(onClick = { showWipeConfirmDialog = false }) { Text("Cancel") }
            },
        )
    }

    if (showLicensesDialog) {
        OpenSourceLicensesDialog(
            blockScreenshots = prefs.blockScreenshots,
            loadNotices = {
                runCatching {
                    context.assets.open("licenses/open_source_notices.txt").bufferedReader().use { it.readText() }
                }.getOrDefault("Open-source notices file could not be loaded.")
            },
            loadFullMlKitLicenses = {
                runCatching {
                    context.assets.open("licenses/mlkit_third_party_licenses.txt").bufferedReader().use { it.readLines() }
                }.getOrDefault(listOf("Full third-party license text could not be loaded."))
            },
            onDismiss = { showLicensesDialog = false },
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = if (showScreenHeader) 16.dp else 8.dp, bottom = bottomContentPaddingDp.dp),
        verticalArrangement = Arrangement.spacedBy(if (prefs.uiDensity == UiDensity.COMPACT) 12.dp else 20.dp),
    ) {
        if (showScreenHeader) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    VibrantIconTile(
                        icon = Icons.Rounded.Tune,
                        startColor = extras.brandStart,
                        endColor = extras.brandEnd,
                        size = 46.dp,
                        corner = 15.dp,
                    )
                    Column {
                        Text("Settings", style = MaterialTheme.typography.displaySmall, color = cs.onSurface)
                        Text("Unlocking, privacy, look & legal info", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                    }
                }
            }
        }

        // Compact Vault Checkup Ring
        item {
            val cardShape = RoundedCornerShape(24.dp)
            Surface(
                shape = cardShape,
                color = extras.cardSurface,
                modifier = Modifier
                    .fillMaxWidth()
                    .tintedElevation(if (extras.isDark) 0.dp else 8.dp, cardShape, scoreColor, ambientAlpha = 0.08f, spotAlpha = 0.16f)
                    .specularBorder(cardShape, isOnGradient = false, isDark = extras.isDark, accent = scoreColor),
            ) {
                Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { if (audit.issueCount > 0) healthExpanded = !healthExpanded },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        Box(modifier = Modifier.size(64.dp), contentAlignment = Alignment.Center) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                drawArc(cs.surfaceContainerHighest, 0f, 360f, false, style = Stroke(7.dp.toPx()))
                                drawArc(
                                    brush = Brush.sweepGradient(
                                        listOf(extras.brandStart, extras.brandEnd, extras.brandToneEnd, extras.success, extras.brandStart),
                                    ),
                                    startAngle = -90f,
                                    sweepAngle = scoreSweep,
                                    useCenter = false,
                                    style = Stroke(7.dp.toPx(), cap = StrokeCap.Round),
                                )
                            }
                            Text(
                                audit.healthScore.toString(),
                                style = MaterialTheme.typography.titleMedium.copy(fontFamily = FontFamily.Monospace, fontFeatureSettings = "tnum"),
                                fontWeight = FontWeight.ExtraBold,
                                color = scoreColor,
                            )
                        }
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    if (audit.issueCount == 0) "Everything looks safe"
                                    else "${pluralize(audit.issueCount, "item")} to review",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.weight(1f, fill = false),
                                )
                                if (audit.issueCount == 0) {
                                    Surface(shape = CircleShape, color = extras.successContainer) {
                                        Text(
                                            "All clear",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = extras.onSuccessContainer,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                        )
                                    }
                                }
                            }
                            Text(
                                if (audit.issueCount == 0) "Zero weak, reused, or expired items found offline."
                                else "Checked offline on this phone — tap any tip to fix it.",
                                style = MaterialTheme.typography.bodySmall,
                                color = cs.onSurfaceVariant,
                            )
                        }
                        if (audit.issueCount > 0) {
                            Icon(
                                if (healthExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                contentDescription = null,
                                tint = cs.onSurfaceVariant,
                            )
                        }
                    }

                    AnimatedVisibility(visible = healthExpanded && audit.issueCount > 0) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (audit.weakPasswordItemIds.isNotEmpty()) {
                                AuditFindingRow("${pluralize(audit.weakPasswordItemIds.size, "weak password")}", false) {
                                    onJumpToAuditItems(audit.weakPasswordItemIds.toSet())
                                }
                            }
                            if (audit.emptyPasswordItemIds.isNotEmpty()) {
                                AuditFindingRow("${pluralize(audit.emptyPasswordItemIds.size, "login")} missing a password", false) {
                                    onJumpToAuditItems(audit.emptyPasswordItemIds.toSet())
                                }
                            }
                            if (audit.reusedPasswordGroups.isNotEmpty()) {
                                val allIds = audit.reusedPasswordGroups.flatten().toSet()
                                AuditFindingRow("${pluralize(audit.reusedLoginCount, "login")} share a reused password", false) {
                                    onJumpToAuditItems(allIds)
                                }
                            }
                            if (audit.weakPinItemIds.isNotEmpty()) {
                                AuditFindingRow("${pluralize(audit.weakPinItemIds.size, "easy-to-guess PIN")}", false) {
                                    onJumpToAuditItems(audit.weakPinItemIds.toSet())
                                }
                            }
                            if (audit.reusedPinGroups.isNotEmpty()) {
                                val allPinIds = audit.reusedPinGroups.flatten().toSet()
                                AuditFindingRow("${pluralize(audit.reusedPinCount, "item")} share a reused PIN", false) {
                                    onJumpToAuditItems(allPinIds)
                                }
                            }
                            if (audit.insecureHttpLoginIds.isNotEmpty()) {
                                AuditFindingRow("${pluralize(audit.insecureHttpLoginIds.size, "login")} use unencrypted http://", false) {
                                    onJumpToAuditItems(audit.insecureHttpLoginIds.toSet())
                                }
                            }
                            if (audit.expiredCardIds.isNotEmpty()) {
                                AuditFindingRow("${pluralize(audit.expiredCardIds.size, "expired card")}", false) {
                                    onJumpToAuditItems(audit.expiredCardIds.toSet())
                                }
                            }
                            if (audit.expiringSoonCardIds.isNotEmpty()) {
                                AuditFindingRow("${pluralize(audit.expiringSoonCardIds.size, "card")} expiring soon", false) {
                                    onJumpToAuditItems(audit.expiringSoonCardIds.toSet())
                                }
                            }
                        }
                    }

                    if (audit.issueCount == 0) {
                        StatusLine(true, "No weak, reused, missing, or expired items found.")
                    }
                }
            }
        }

        // Unlock & Access
        item {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                GroupLabel("UNLOCK & ACCESS")
                Spacer(Modifier.height(4.dp))
                GroupedSwitchItem(
                    shape = segmentedRowShape(0, 4),
                    icon = Icons.Rounded.Fingerprint,
                    iconStart = extras.brandStart,
                    iconEnd = extras.brandEnd,
                    title = "Fingerprint or face unlock",
                    desc = "Open Vellum quickly using your phone's biometrics.",
                    checked = biometricEnrolled,
                    enabled = posture.biometricReady || biometricEnrolled,
                    onCheckedChange = onToggleBiometric,
                )
                Surface(shape = segmentedRowShape(1, 4), color = extras.cardSurface, modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        VibrantIconTile(Icons.Rounded.Key, extras.brandStart, extras.brandEnd, size = 38.dp, corner = 12.dp)
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Main password", style = MaterialTheme.typography.titleMedium)
                            Text("Change the passphrase used to lock this vault.", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                        }
                        FilledTonalButton(onClick = onChangePassphraseClick, shape = CircleShape) { Text("Change") }
                    }
                }
                Surface(shape = segmentedRowShape(2, 4), color = extras.cardSurface, modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            VibrantIconTile(Icons.Rounded.Pin, extras.brandStart, extras.brandEnd, size = 38.dp, corner = 12.dp)
                            Column(modifier = Modifier.weight(1f)) {
                                Text("6-digit security PIN", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    if (hasStepUpPin) "Set up · Quick backup when viewing card CVVs or PINs."
                                    else "Optional quick check alongside biometrics when revealing CVVs or PINs.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = cs.onSurfaceVariant,
                                )
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilledTonalButton(onClick = onSetOrChangeStepUpPin, shape = CircleShape) {
                                Text(if (hasStepUpPin) "Change PIN" else "Set PIN")
                            }
                            if (hasStepUpPin) {
                                OutlinedButton(onClick = onRemoveStepUpPin, shape = CircleShape) {
                                    Text("Remove", color = cs.error)
                                }
                            }
                        }
                    }
                }
                Surface(shape = segmentedRowShape(3, 4), color = extras.cardSurface, modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            VibrantIconTile(Icons.Rounded.Schedule, extras.brandToneStart, extras.brandToneEnd, size = 38.dp, corner = 12.dp)
                            Column {
                                Text("Auto-lock", style = MaterialTheme.typography.titleMedium)
                                Text("Lock after leaving the app.", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                            }
                        }
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            for (opt in AutoLockOption.entries) {
                                FilterChip(selected = prefs.autoLock == opt, onClick = { onAutoLockChange(opt) }, label = { Text(opt.label) })
                            }
                        }
                    }
                }
            }
        }

        // Autofill
        item {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                GroupLabel("AUTOFILL")
                Spacer(Modifier.height(4.dp))
                Surface(shape = segmentedRowShape(0, 4), color = extras.cardSurface, modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            VibrantIconTile(Icons.Rounded.VerifiedUser, extras.brandStart, extras.brandToneEnd, size = 38.dp, corner = 12.dp)
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text("System Autofill", style = MaterialTheme.typography.titleMedium)
                                    Box(
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .background(if (autofillEnabled) extras.successContainer else cs.surfaceContainerHighest)
                                            .padding(horizontal = 8.dp, vertical = 2.dp),
                                    ) {
                                        Text(
                                            if (autofillEnabled) "On" else "Off",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = if (autofillEnabled) extras.onSuccessContainer else cs.onSurfaceVariant,
                                        )
                                    }
                                }
                                Text(
                                    if (autofillEnabled) "Ready in apps and browsers."
                                    else "Turn on to fill logins and cards without leaving your app.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = cs.onSurfaceVariant,
                                )
                            }
                        }
                        Text(
                            "Tip: In Chrome, open Settings → Autofill services and choose \"Autofill using another service\".",
                            style = MaterialTheme.typography.bodySmall,
                            color = cs.onSurfaceVariant,
                        )
                        FilledTonalButton(onClick = onOpenAutofillSettings, shape = CircleShape) {
                            Text(if (autofillEnabled) "Manage in Android" else "Turn on Autofill")
                        }
                    }
                }
                GroupedSwitchItem(
                    shape = segmentedRowShape(1, 4),
                    icon = Icons.Rounded.Lock,
                    iconStart = extras.brandToneStart,
                    iconEnd = extras.brandToneEnd,
                    title = "Ask again before filling CVV",
                    desc = "Extra confirmation before entering your card security code.",
                    checked = prefs.autofillRequireStepUpForCvv,
                    onCheckedChange = onToggleAutofillStepUpCvv,
                )
                GroupedSwitchItem(
                    shape = segmentedRowShape(2, 4),
                    icon = Icons.Rounded.Key,
                    iconStart = extras.brandToneStart,
                    iconEnd = extras.brandToneEnd,
                    title = "Copy 2FA code automatically",
                    desc = "Copies your 6-digit code when filling a verified site.",
                    checked = prefs.autofillCopyTotp,
                    onCheckedChange = onToggleAutofillCopyTotp,
                )
                GroupedSwitchItem(
                    shape = segmentedRowShape(3, 4),
                    icon = Icons.Rounded.ContentPaste,
                    iconStart = extras.brandToneStart,
                    iconEnd = extras.brandToneEnd,
                    title = "Offer to save & update logins and cards",
                    desc = "Prompts to save new entries or update changed passwords after submitting.",
                    checked = prefs.autofillSavePrompt,
                    onCheckedChange = onToggleAutofillSavePrompt,
                )
            }
        }

        // Privacy & Clipboard
        item {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                GroupLabel("PRIVACY & CLIPBOARD")
                Spacer(Modifier.height(4.dp))
                GroupedSwitchItem(
                    shape = segmentedRowShape(0, 2),
                    icon = Icons.Rounded.VisibilityOff,
                    iconStart = extras.brandStart,
                    iconEnd = extras.brandToneEnd,
                    title = "Block screenshots & previews",
                    desc = "Hides Vellum from screenshots and the recent-apps switcher.",
                    checked = prefs.blockScreenshots,
                    onCheckedChange = onToggleBlockScreenshots,
                )
                Surface(shape = segmentedRowShape(1, 2), color = extras.cardSurface, modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth().clickable { onToggleClipboardClear(!prefs.clipboardClear) },
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            VibrantIconTile(Icons.Rounded.ContentPaste, extras.brandToneStart, extras.brandToneEnd, size = 38.dp, corner = 12.dp)
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Clear clipboard automatically", style = MaterialTheme.typography.titleMedium)
                                Text("Removes copied secrets after a timer or when leaving Vellum.", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                            }
                            ExpressiveSwitch(prefs.clipboardClear, onToggleClipboardClear)
                        }
                        AnimatedVisibility(visible = prefs.clipboardClear) {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                ExpressiveSegmentedControl(
                                    options = ClipboardTimeoutOption.entries.map { it.seconds to it.label },
                                    selected = prefs.clipboardTimeoutSec,
                                    onSelect = onClipboardTimeoutChange,
                                )
                                OutlinedButton(onClick = onClearClipboardNow, shape = CircleShape, modifier = Modifier.fillMaxWidth()) {
                                    Text(if (clipboardBanner.active) "Clear now (${clipboardBanner.remainingSec}s left)" else "Clear clipboard now")
                                }
                            }
                        }
                    }
                }
            }
        }

        // Appearance & Funky UI Studio
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                GroupLabel("APPEARANCE & UI SKINS")
                val previewShape = MaterialTheme.shapes.large
                Surface(
                    shape = previewShape,
                    color = extras.cardSurface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .specularBorder(previewShape, isOnGradient = false, isDark = extras.isDark, accent = cs.primary),
                ) {
                    Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        // Live miniature card preview reacting immediately to style, palette & CRT settings
                        val miniShape = MaterialTheme.shapes.large
                        Surface(
                            shape = miniShape,
                            color = Color.Transparent,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(miniShape)
                                .background(Brush.linearGradient(listOf(extras.brandStart, extras.brandEnd)))
                                .specularBorder(miniShape, isOnGradient = true, isDark = extras.isDark),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                VellumAppIcon(size = 38.dp, cornerRadius = 11.dp, contentDescription = null)
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        "${prefs.uiStyle.label.uppercase(java.util.Locale.ROOT)} · ${prefs.palette.label.uppercase(java.util.Locale.ROOT)}",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = Color.White,
                                        maxLines = 1,
                                    )
                                    Text(
                                        "•••• 4242 · 10/31${if (prefs.crtMode) " · CRT" else ""}${if (prefs.showTelemetryStrip) " · HUD" else ""}",
                                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                                        color = Color.White.copy(alpha = 0.88f),
                                        maxLines = 1,
                                    )
                                }
                            }
                        }

                        // 1-tap curated theme presets
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Quick presets", style = MaterialTheme.typography.labelLarge, color = cs.onSurfaceVariant)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilterChip(
                                    selected = prefs.palette == SeedPalette.OCEAN && prefs.uiStyle == UiStyle.EXPRESSIVE && !prefs.crtMode && !prefs.showTelemetryStrip,
                                    onClick = { onApplyUiPreset(ThemeMode.SYSTEM, SeedPalette.OCEAN, UiStyle.EXPRESSIVE, false, false, false) },
                                    label = { Text("Clean") },
                                )
                                FilterChip(
                                    selected = prefs.palette == SeedPalette.CYBERPUNK && prefs.uiStyle == UiStyle.CYBER,
                                    onClick = { onApplyUiPreset(ThemeMode.DARK, SeedPalette.CYBERPUNK, UiStyle.CYBER, true, true, true) },
                                    label = { Text("Night City") },
                                )
                                FilterChip(
                                    selected = prefs.palette == SeedPalette.MATRIX && prefs.uiStyle == UiStyle.CONSOLE,
                                    onClick = { onApplyUiPreset(ThemeMode.DARK, SeedPalette.MATRIX, UiStyle.CONSOLE, true, true, true) },
                                    label = { Text("Matrix CRT") },
                                )
                                FilterChip(
                                    selected = prefs.palette == SeedPalette.AMBER_CRT && prefs.uiStyle == UiStyle.CONSOLE,
                                    onClick = { onApplyUiPreset(ThemeMode.DARK, SeedPalette.AMBER_CRT, UiStyle.CONSOLE, true, true, true) },
                                    label = { Text("Retro Tube") },
                                )
                                FilterChip(
                                    selected = prefs.palette == SeedPalette.HUD_CYAN && prefs.uiStyle == UiStyle.HUD,
                                    onClick = { onApplyUiPreset(ThemeMode.DARK, SeedPalette.HUD_CYAN, UiStyle.HUD, false, false, true) },
                                    label = { Text("Tactical HUD") },
                                )
                                FilterChip(
                                    selected = prefs.palette == SeedPalette.SYNTHWAVE && prefs.uiStyle == UiStyle.CYBER,
                                    onClick = { onApplyUiPreset(ThemeMode.DARK, SeedPalette.SYNTHWAVE, UiStyle.CYBER, true, false, true) },
                                    label = { Text("Synthwave") },
                                )
                            }
                        }

                        ExpressiveSegmentedControl(
                            options = ThemeMode.entries.map { it to it.label },
                            selected = prefs.theme,
                            onSelect = onThemeModeChange,
                        )

                        // Interface Style Skin
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Rounded.Terminal, contentDescription = null, tint = cs.onSurfaceVariant, modifier = Modifier.size(16.dp))
                                Text("Interface style", style = MaterialTheme.typography.labelLarge, color = cs.onSurfaceVariant)
                            }
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                for (style in UiStyle.entries) {
                                    val sel = prefs.uiStyle == style
                                    Surface(
                                        shape = MaterialTheme.shapes.medium,
                                        color = if (sel) cs.primaryContainer else cs.surfaceContainerLow,
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .border(if (sel) 2.dp else 1.dp, if (sel) cs.primary else cs.outlineVariant.copy(alpha = 0.5f), MaterialTheme.shapes.medium)
                                            .clickable { onUiStyleChange(style) },
                                    ) {
                                        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)) {
                                            Text(style.label, style = MaterialTheme.typography.labelLarge, color = if (sel) cs.onPrimaryContainer else cs.onSurface)
                                            Text(style.subtitle, style = MaterialTheme.typography.bodySmall, color = if (sel) cs.onPrimaryContainer.copy(alpha = 0.8f) else cs.onSurfaceVariant, maxLines = 1)
                                        }
                                    }
                                }
                            }
                        }

                        // Layout density (Roomy vs Compact)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            VibrantIconTile(Icons.Rounded.ViewAgenda, extras.brandToneStart, extras.brandToneEnd, size = 38.dp, corner = 12.dp)
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Layout density", style = MaterialTheme.typography.titleMedium)
                                Text("Adjust spacing for comfort or more items per screen.", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                            }
                        }
                        ExpressiveSegmentedControl(
                            options = UiDensity.entries.map { it to it.label },
                            selected = prefs.uiDensity,
                            onSelect = onUiDensityChange,
                        )

                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                            Row(
                                modifier = Modifier.fillMaxWidth().clickable { onDynamicColorChange(!prefs.dynamicColor) },
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                VibrantIconTile(Icons.Rounded.AutoAwesome, extras.accentStart, extras.brandEnd, size = 38.dp, corner = 12.dp)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Dynamic wallpaper color", style = MaterialTheme.typography.titleMedium)
                                    Text("Blend buttons and surfaces with your wallpaper.", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                                }
                                ExpressiveSwitch(prefs.dynamicColor, onDynamicColorChange)
                            }
                        }
                        AnimatedVisibility(visible = !prefs.dynamicColor || Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Icon(Icons.Rounded.Palette, contentDescription = null, tint = cs.onSurfaceVariant, modifier = Modifier.size(16.dp))
                                    Text("Color palette (9 themes)", style = MaterialTheme.typography.labelLarge, color = cs.onSurfaceVariant)
                                }
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    for (pal in SeedPalette.entries) {
                                        val selected = prefs.palette == pal
                                        val dotColor = Color(if (extras.isDark) pal.darkHex else pal.lightHex)
                                        Row(
                                            modifier = Modifier
                                                .heightIn(min = 48.dp)
                                                .clip(CircleShape)
                                                .background(if (selected) cs.primaryContainer else cs.surfaceContainerLow)
                                                .border(if (selected) 2.dp else 1.dp, if (selected) cs.primary else cs.outlineVariant.copy(alpha = 0.5f), CircleShape)
                                                .clickable { onPaletteChange(pal) }
                                                .padding(start = 10.dp, end = 14.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            Box(modifier = Modifier.size(22.dp).clip(CircleShape).background(dotColor), contentAlignment = Alignment.Center) {
                                                if (selected) Icon(Icons.Rounded.Check, contentDescription = null, tint = if (extras.isDark) Color.Black else Color.White, modifier = Modifier.size(14.dp))
                                            }
                                            Text(pal.label, style = MaterialTheme.typography.labelLarge, color = if (selected) cs.onPrimaryContainer else cs.onSurface)
                                        }
                                    }
                                }
                            }
                        }

                        // Retro CRT & HUD Effects
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text("Retro & CRT effects", style = MaterialTheme.typography.labelLarge, color = cs.onSurfaceVariant)
                            Row(
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable { onToggleCrtMode(!prefs.crtMode) },
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                VibrantIconTile(Icons.Rounded.Tv, extras.brandStart, extras.accentEnd, size = 38.dp, corner = 12.dp)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("CRT TV scanlines & glass", style = MaterialTheme.typography.titleMedium)
                                    Text("Subtle scanlines, rolling beam, RGB edge fringe & corner vignette.", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                                }
                                ExpressiveSwitch(prefs.crtMode, onToggleCrtMode)
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable { onToggleCrtBootAnim(!prefs.crtBootAnim) },
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    VibrantIconTile(Icons.Rounded.PlayArrow, extras.brandToneStart, extras.brandEnd, size = 38.dp, corner = 12.dp)
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("CRT power-on animation", style = MaterialTheme.typography.titleMedium)
                                        Text("Retro horizontal beam snap when unlocking or launching.", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                                    }
                                    ExpressiveSwitch(prefs.crtBootAnim, onToggleCrtBootAnim)
                                }
                                FilledTonalButton(
                                    onClick = onPreviewCrtBoot,
                                    shape = CircleShape,
                                    modifier = Modifier.heightIn(min = 44.dp),
                                ) {
                                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Text("  Preview CRT boot", fontWeight = FontWeight.SemiBold)
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable { onToggleTelemetryStrip(!prefs.showTelemetryStrip) },
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                VibrantIconTile(Icons.Rounded.Terminal, extras.brandToneStart, extras.brandToneEnd, size = 38.dp, corner = 12.dp)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Telemetry status strip", style = MaterialTheme.typography.titleMedium)
                                    Text("Live monospace HUD readout & blinking cursor under top bar.", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                                }
                                ExpressiveSwitch(prefs.showTelemetryStrip, onToggleTelemetryStrip)
                            }
                        }
                    }
                }
            }
        }

        // Collapsible Advanced & Device Check + Danger Zone
        item {
            Surface(shape = RoundedCornerShape(22.dp), color = extras.cardSurface, modifier = Modifier.fillMaxWidth()) {
                Column {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { advancedExpanded = !advancedExpanded }
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        VibrantIconTile(Icons.Rounded.Shield, extras.brandToneStart, extras.brandToneEnd, size = 38.dp, corner = 12.dp)
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Advanced & device check", style = MaterialTheme.typography.titleMedium)
                            Text("Phone security status, auto-erase & reset vault", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                        }
                        Icon(if (advancedExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore, contentDescription = null, tint = cs.onSurfaceVariant)
                    }
                    AnimatedVisibility(visible = advancedExpanded) {
                        Column(
                            modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Surface(shape = RoundedCornerShape(16.dp), color = cs.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    StatusLine(posture.deviceLockEnabled, if (posture.deviceLockEnabled) "Phone screen lock is active" else "No phone screen lock detected")
                                    StatusLine(posture.biometricReady, if (posture.biometricReady) "Strong biometrics are ready" else "No strong biometric enrolled")
                                    if (biometricEnrolled) {
                                        StatusLine(posture.keyLevel.name != "SOFTWARE", posture.keyLevel.description)
                                    }
                                    StatusLine(!posture.rootOrDebugAdvisory, if (posture.rootOrDebugAdvisory) "Debug build or root signal detected" else "No root signals detected")
                                    StatusLine(true, "Offline only — zero internet permission & backups off")
                                }
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(cs.surfaceContainerLow)
                                    .clickable {
                                        if (prefs.wipeOnMaxFailures) onToggleWipeOnFailure(false) else showAutoWipeDialog = true
                                    }
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                VibrantIconTile(Icons.Rounded.DeleteSweep, extras.exportDanger, extras.exportDanger, size = 34.dp, corner = 10.dp)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Auto-erase after 10 wrong tries", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    Text("Erases vault if main password fails 10 times.", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                                }
                                ExpressiveSwitch(
                                    checked = prefs.wipeOnMaxFailures,
                                    onCheckedChange = { want ->
                                        if (want) showAutoWipeDialog = true else onToggleWipeOnFailure(false)
                                    },
                                )
                            }
                            OutlinedButton(
                                onClick = { showWipeConfirmDialog = true },
                                shape = CircleShape,
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                            ) {
                                Text("Reset & erase vault", color = cs.error, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }

        // About & Legal
        item {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                GroupLabel("ABOUT & LEGAL")
                Spacer(Modifier.height(4.dp))
                Surface(shape = segmentedRowShape(0, 2), color = extras.cardSurface, modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        VibrantIconTile(Icons.Rounded.Info, extras.brandStart, extras.brandEnd, size = 38.dp, corner = 12.dp)
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text("Vellum v4.6.0", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Encrypted on-device with Argon2id + AES-256-GCM. No internet access, accounts, ads, or trackers.",
                                style = MaterialTheme.typography.bodySmall,
                                color = cs.onSurfaceVariant,
                            )
                            Text(
                                "Vellum is independent and not affiliated with any bank, card issuer, browser, or password manager.",
                                style = MaterialTheme.typography.labelSmall,
                                color = cs.onSurfaceVariant.copy(alpha = 0.85f),
                            )
                        }
                    }
                }
                Surface(shape = segmentedRowShape(1, 2), color = extras.cardSurface, modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showLicensesDialog = true }
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        VibrantIconTile(Icons.Rounded.Gavel, extras.brandToneStart, extras.brandToneEnd, size = 38.dp, corner = 12.dp)
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Open-source licenses", style = MaterialTheme.typography.titleMedium)
                            Text("Apache 2.0, BSD, Bouncy Castle, ZXing & ML Kit notices", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                        }
                        Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = cs.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

@Composable
private fun OpenSourceLicensesDialog(
    blockScreenshots: Boolean,
    loadNotices: suspend () -> String,
    loadFullMlKitLicenses: suspend () -> List<String>,
    onDismiss: () -> Unit,
) {
    var notices by remember { mutableStateOf<List<String>?>(null) }
    var showFullMlKit by remember { mutableStateOf(false) }
    var mlKitChunks by remember { mutableStateOf<List<String>?>(null) }
    var loadingMlKit by remember { mutableStateOf(false) }

    fun chunkLines(lines: List<String>, linesPerChunk: Int = 60): List<String> =
        lines.chunked(linesPerChunk).map { it.joinToString("\n") }

    LaunchedEffect(Unit) {
        notices = withContext(Dispatchers.IO) { chunkLines(loadNotices().lines(), 80) }
    }
    LaunchedEffect(showFullMlKit) {
        if (showFullMlKit && mlKitChunks == null) {
            loadingMlKit = true
            mlKitChunks = withContext(Dispatchers.IO) { chunkLines(loadFullMlKitLicenses(), 60) }
            loadingMlKit = false
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(securePolicy = if (blockScreenshots) SecureFlagPolicy.SecureOn else SecureFlagPolicy.Inherit),
        title = {
            SecureDialogWindow(blockScreenshots)
            Text(if (showFullMlKit) "ML Kit Third-Party Licenses" else "Open-Source Licenses", fontWeight = FontWeight.Bold)
        },
        text = {
            val activeChunks = if (showFullMlKit) mlKitChunks else notices
            if (activeChunks == null || (showFullMlKit && loadingMlKit)) {
                Box(modifier = Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(modifier = Modifier.size(28.dp), strokeWidth = 2.5.dp)
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 420.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(activeChunks.size) { idx ->
                        Text(
                            text = activeChunks[idx],
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace, fontSize = 11.sp, lineHeight = 15.sp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = onDismiss, shape = CircleShape) { Text("Close") }
        },
        dismissButton = {
            TextButton(onClick = { showFullMlKit = !showFullMlKit }) {
                Text(if (showFullMlKit) "Summary notices" else "Full ML Kit notices")
            }
        },
    )
}

@Composable
private fun GroupLabel(text: String) {
    Text(text, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 8.dp))
}

@Composable
private fun GroupedSwitchItem(
    shape: androidx.compose.ui.graphics.Shape,
    icon: ImageVector,
    iconStart: Color,
    iconEnd: Color,
    title: String,
    desc: String,
    checked: Boolean,
    enabled: Boolean = true,
    onCheckedChange: (Boolean) -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val extras = LocalVaultExtraColors.current
    Surface(shape = shape, color = extras.cardSurface, modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(enabled = enabled) { onCheckedChange(!checked) }
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            VibrantIconTile(icon = icon, startColor = iconStart, endColor = iconEnd, size = 38.dp, corner = 12.dp)
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, color = cs.onSurface)
                Text(desc, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
            }
            ExpressiveSwitch(checked, onCheckedChange, enabled)
        }
    }
}

@Composable
private fun ExpressiveSwitch(checked: Boolean, onCheckedChange: (Boolean) -> Unit, enabled: Boolean = true) {
    Switch(
        checked = checked,
        onCheckedChange = onCheckedChange,
        enabled = enabled,
        thumbContent = {
            Icon(
                imageVector = if (checked) Icons.Rounded.Check else Icons.Rounded.Close,
                contentDescription = null,
                modifier = Modifier.size(SwitchDefaults.IconSize),
            )
        },
    )
}

@Composable
private fun AuditFindingRow(text: String, ok: Boolean, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val extras = LocalVaultExtraColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(cs.surfaceContainerLow)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(if (ok) Icons.Rounded.CheckCircle else Icons.Rounded.Warning, contentDescription = null, tint = if (ok) extras.success else extras.warning, modifier = Modifier.size(18.dp))
        Text(text, style = MaterialTheme.typography.bodySmall, color = cs.onSurface, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
        Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = cs.onSurfaceVariant, modifier = Modifier.size(18.dp))
    }
}

@Composable
private fun StatusLine(ok: Boolean, text: String) {
    val extras = LocalVaultExtraColors.current
    Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Icon(if (ok) Icons.Rounded.CheckCircle else Icons.Rounded.Warning, contentDescription = null, tint = if (ok) extras.success else extras.warning, modifier = Modifier.padding(top = 1.dp).size(18.dp))
        Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
    }
}
