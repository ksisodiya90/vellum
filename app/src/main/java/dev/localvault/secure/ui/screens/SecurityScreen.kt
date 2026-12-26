package dev.localvault.secure.ui.screens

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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Pin
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import android.os.Build
import dev.localvault.secure.clipboard.ClipboardBannerState
import dev.localvault.secure.crypto.DevicePosture
import dev.localvault.secure.crypto.VaultAuditReport
import dev.localvault.secure.model.AppPrefs
import dev.localvault.secure.model.AutoLockOption
import dev.localvault.secure.model.ClipboardTimeoutOption
import dev.localvault.secure.model.SeedPalette
import dev.localvault.secure.model.ThemeMode
import dev.localvault.secure.ui.components.ExpressiveSegmentedControl
import dev.localvault.secure.ui.components.VibrantIconTile
import dev.localvault.secure.ui.components.segmentedRowShape
import dev.localvault.secure.ui.theme.ExpressiveMotion
import dev.localvault.secure.ui.theme.LocalVaultExtraColors
import dev.localvault.secure.ui.theme.PlayfulColors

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
    onResetVault: () -> Unit,
    autofillEnabled: Boolean = false,
    onOpenAutofillSettings: () -> Unit = {},
    onToggleAutofillSavePrompt: (Boolean) -> Unit = {},
    onToggleAutofillStepUpCvv: (Boolean) -> Unit = {},
    onToggleAutofillCopyTotp: (Boolean) -> Unit = {},
) {
    val cs = MaterialTheme.colorScheme
    val extras = LocalVaultExtraColors.current
    var showWipeConfirmDialog by remember { mutableStateOf(false) }
    var showAutoWipeDialog by remember { mutableStateOf(false) }
    val scoreSweep by animateFloatAsState((audit.healthScore / 100f * 360f).coerceIn(0f, 360f), ExpressiveMotion.slowSpatial(), label = "scoreArc")
    val scoreColor = when {
        audit.healthScore >= 85 -> extras.success
        audit.healthScore >= 60 -> extras.warning
        else -> cs.error
    }

    if (showAutoWipeDialog) {
        AlertDialog(
            onDismissRequest = { showAutoWipeDialog = false },
            properties = androidx.compose.ui.window.DialogProperties(
                securePolicy = androidx.compose.ui.window.SecureFlagPolicy.SecureOn,
            ),
            title = {
                dev.localvault.secure.ui.components.SecureDialogWindow(prefs.blockScreenshots, forceSecure = true)
                Text("Enable auto-wipe?")
            },
            text = { Text("After 10 wrong master passphrase attempts, this vault and its biometric key are permanently wiped. Keep an encrypted backup first.") },
            confirmButton = {
                Button(onClick = { showAutoWipeDialog = false; onToggleWipeOnFailure(true) }, shape = CircleShape) { Text("Enable") }
            },
            dismissButton = {
                TextButton(onClick = { showAutoWipeDialog = false }) { Text("Cancel") }
            },
        )
    }

    if (showWipeConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showWipeConfirmDialog = false },
            properties = androidx.compose.ui.window.DialogProperties(
                securePolicy = androidx.compose.ui.window.SecureFlagPolicy.SecureOn,
            ),
            title = {
                dev.localvault.secure.ui.components.SecureDialogWindow(prefs.blockScreenshots, forceSecure = true)
                Text("Wipe vault permanently?")
            },
            text = { Text("Overwrites and deletes vault.enc.json and removes all Android Keystore biometric keys. This cannot be undone.") },
            confirmButton = {
                Button(
                    onClick = { showWipeConfirmDialog = false; onResetVault() },
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(containerColor = extras.exportDanger, contentColor = Color.White),
                ) { Text("Wipe forever") }
            },
            dismissButton = {
                TextButton(onClick = { showWipeConfirmDialog = false }) { Text("Cancel") }
            },
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 148.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                VibrantIconTile(
                    icon = Icons.Rounded.VerifiedUser,
                    startColor = Color(0xFF0A6048),
                    endColor = Color(0xFF0E88A8),
                    size = 46.dp,
                    corner = 15.dp,
                )
                Column {
                    Text("Security", style = MaterialTheme.typography.displaySmall, color = cs.onSurface)
                    Text("Health audit, biometrics & protection", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                }
            }
        }

        // Animated Multi-Color Sweep-Gradient Health Score Ring + Tappable Findings
        item {
            Surface(shape = RoundedCornerShape(28.dp), color = extras.cardSurface, modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        Box(modifier = Modifier.size(72.dp), contentAlignment = Alignment.Center) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                drawArc(cs.surfaceContainerHighest, 0f, 360f, false, style = Stroke(8.dp.toPx()))
                                drawArc(
                                    brush = Brush.sweepGradient(PlayfulColors.securityRing),
                                    startAngle = -90f,
                                    sweepAngle = scoreSweep,
                                    useCenter = false,
                                    style = Stroke(8.dp.toPx(), cap = StrokeCap.Round),
                                )
                            }
                            Text(
                                audit.healthScore.toString(),
                                style = MaterialTheme.typography.titleLarge.copy(fontFamily = FontFamily.Monospace, fontFeatureSettings = "tnum"),
                                color = scoreColor,
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(if (audit.issueCount == 0) "Vault looks super healthy" else "${audit.issueCount} check(s) need attention", style = MaterialTheme.typography.titleLarge)
                            Text("Computed offline in memory · Tap a finding to view items.", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                        }
                    }

                    if (audit.weakPasswordItemIds.isNotEmpty()) {
                        AuditFindingRow("${audit.weakPasswordItemIds.size} weak password(s)", false) {
                            onJumpToAuditItems(audit.weakPasswordItemIds.toSet())
                        }
                    }
                    if (audit.emptyPasswordItemIds.isNotEmpty()) {
                        AuditFindingRow("${audit.emptyPasswordItemIds.size} login(s) missing password", false) {
                            onJumpToAuditItems(audit.emptyPasswordItemIds.toSet())
                        }
                    }
                    if (audit.reusedPasswordGroups.isNotEmpty()) {
                        val allIds = audit.reusedPasswordGroups.flatten().toSet()
                        AuditFindingRow("${audit.reusedLoginCount} logins share ${audit.reusedPasswordGroups.size} reused password(s)", false) {
                            onJumpToAuditItems(allIds)
                        }
                    }
                    if (audit.weakPinItemIds.isNotEmpty()) {
                        AuditFindingRow("${audit.weakPinItemIds.size} weak or predictable PIN(s)", false) {
                            onJumpToAuditItems(audit.weakPinItemIds.toSet())
                        }
                    }
                    if (audit.reusedPinGroups.isNotEmpty()) {
                        val allPinIds = audit.reusedPinGroups.flatten().toSet()
                        AuditFindingRow("${audit.reusedPinCount} items share ${audit.reusedPinGroups.size} reused PIN(s)", false) {
                            onJumpToAuditItems(allPinIds)
                        }
                    }
                    if (audit.insecureHttpLoginIds.isNotEmpty()) {
                        AuditFindingRow("${audit.insecureHttpLoginIds.size} login(s) use insecure http:// URL", false) {
                            onJumpToAuditItems(audit.insecureHttpLoginIds.toSet())
                        }
                    }
                    if (audit.expiredCardIds.isNotEmpty()) {
                        AuditFindingRow("${audit.expiredCardIds.size} expired card(s)", false) {
                            onJumpToAuditItems(audit.expiredCardIds.toSet())
                        }
                    }
                    if (audit.expiringSoonCardIds.isNotEmpty()) {
                        AuditFindingRow("${audit.expiringSoonCardIds.size} card(s) expiring within 2 months", false) {
                            onJumpToAuditItems(audit.expiringSoonCardIds.toSet())
                        }
                    }
                    if (audit.issueCount == 0) {
                        StatusLine(true, "No weak, reused, empty, insecure, or expiring items.")
                    }
                }
            }
        }

        // Segmented Group: Authentication
        item {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                GroupLabel("AUTHENTICATION")
                Spacer(Modifier.height(4.dp))
                GroupedSwitchItem(
                    shape = segmentedRowShape(0, 3),
                    icon = Icons.Rounded.Fingerprint,
                    iconStart = Color(0xFF4536B8),
                    iconEnd = Color(0xFF8F3BAD),
                    title = "Biometric unlock",
                    desc = "Class 3 fingerprint or face bound to Keystore key.",
                    checked = biometricEnrolled,
                    enabled = posture.biometricReady || biometricEnrolled,
                    onCheckedChange = onToggleBiometric,
                )
                Surface(shape = segmentedRowShape(1, 3), color = extras.cardSurface, modifier = Modifier.fillMaxWidth()) {
                    Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        VibrantIconTile(Icons.Rounded.Key, Color(0xFF005F78), Color(0xFF0E88A8), size = 38.dp, corner = 12.dp)
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Master passphrase", style = MaterialTheme.typography.titleMedium)
                            Text("Rotates DEK and salt on change.", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                        }
                        FilledTonalButton(onClick = onChangePassphraseClick, shape = CircleShape) { Text("Change") }
                    }
                }
                Surface(shape = segmentedRowShape(2, 3), color = extras.cardSurface, modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            VibrantIconTile(Icons.Rounded.Schedule, Color(0xFFA84705), Color(0xFFC96F0A), size = 38.dp, corner = 12.dp)
                            Text("Auto-lock after background", style = MaterialTheme.typography.titleMedium)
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

        // Segmented Group: Step-Up Reveal Lock for CVV & PINs
        item {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                GroupLabel("REVEAL LOCK (CVV & PINS)")
                Spacer(Modifier.height(4.dp))
                Surface(shape = segmentedRowShape(0, 2), color = extras.cardSurface, modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        VibrantIconTile(Icons.Rounded.Lock, Color(0xFF212D7D), Color(0xFF0E88A8), size = 38.dp, corner = 12.dp)
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Step-up re-authentication", style = MaterialTheme.typography.titleMedium)
                            Text("Always required to reveal or copy CVVs, card PINs & standalone PINs. Auto-hides after 20s.", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                        }
                    }
                }
                Surface(shape = segmentedRowShape(1, 2), color = extras.cardSurface, modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            VibrantIconTile(Icons.Rounded.Pin, Color(0xFF4536B8), Color(0xFF0E88A8), size = 38.dp, corner = 12.dp)
                            Column(modifier = Modifier.weight(1f)) {
                                Text("6-digit security PIN", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    if (hasStepUpPin) "Configured · Argon2id hash inside encrypted vault."
                                    else "Not set · Optional fallback alongside biometrics & passphrase.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = cs.onSurfaceVariant,
                                )
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilledTonalButton(onClick = onSetOrChangeStepUpPin, shape = CircleShape) {
                                Text(if (hasStepUpPin) "Change PIN" else "Set 6-digit PIN")
                            }
                            if (hasStepUpPin) {
                                OutlinedButton(onClick = onRemoveStepUpPin, shape = CircleShape) {
                                    Text("Remove", color = cs.error)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Segmented Group: System Autofill (Passwords & Cards)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                GroupLabel("AUTOFILL (PASSWORDS & CARDS)")
                Spacer(Modifier.height(4.dp))
                Surface(shape = segmentedRowShape(0, 4), color = extras.cardSurface, modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            VibrantIconTile(Icons.Rounded.VerifiedUser, Color(0xFF005F78), Color(0xFF0E88A8), size = 38.dp, corner = 12.dp)
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Android Autofill Service", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    if (autofillEnabled) "Vellum is active for passwords & cards."
                                    else "Not selected yet · enable to see Vellum suggestions in apps & browsers.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (autofillEnabled) extras.success else cs.onSurfaceVariant,
                                )
                            }
                        }
                        StatusLine(
                            autofillEnabled,
                            if (autofillEnabled) "Active · Chrome also needs: Settings → Autofill services → Autofill using another service."
                            else "Tip: In Chrome, switch Settings → Autofill services → Autofill using another service.",
                        )
                        FilledTonalButton(onClick = onOpenAutofillSettings, shape = CircleShape) {
                            Text(if (autofillEnabled) "Change Autofill Service" else "Enable Vellum Autofill")
                        }
                    }
                }
                GroupedSwitchItem(
                    shape = segmentedRowShape(1, 4),
                    icon = Icons.Rounded.Lock,
                    iconStart = Color(0xFF212D7D),
                    iconEnd = Color(0xFF4536B8),
                    title = "Verify before filling CVV",
                    desc = "Requires fresh step-up auth before filling card CVV.",
                    checked = prefs.autofillRequireStepUpForCvv,
                    onCheckedChange = onToggleAutofillStepUpCvv,
                )
                GroupedSwitchItem(
                    shape = segmentedRowShape(2, 4),
                    icon = Icons.Rounded.Key,
                    iconStart = Color(0xFF0A6048),
                    iconEnd = Color(0xFF13866B),
                    title = "Auto-copy 2FA code on fill",
                    desc = "Copies live TOTP code to sensitive clipboard when filling a login.",
                    checked = prefs.autofillCopyTotp,
                    onCheckedChange = onToggleAutofillCopyTotp,
                )
                GroupedSwitchItem(
                    shape = segmentedRowShape(3, 4),
                    icon = Icons.Rounded.ContentPaste,
                    iconStart = Color(0xFFA84705),
                    iconEnd = Color(0xFFC96F0A),
                    title = "Prompt to save new items",
                    desc = "Offers to save submitted logins and cards encrypted in memory.",
                    checked = prefs.autofillSavePrompt,
                    onCheckedChange = onToggleAutofillSavePrompt,
                )
            }
        }

        // Segmented Group: Privacy & Clipboard
        item {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                GroupLabel("PRIVACY & HARDENING")
                Spacer(Modifier.height(4.dp))
                GroupedSwitchItem(
                    shape = segmentedRowShape(0, 3),
                    icon = Icons.Rounded.VisibilityOff,
                    iconStart = Color(0xFF961D59),
                    iconEnd = Color(0xFFC23676),
                    title = "Block screenshots & recents",
                    desc = "Applies FLAG_SECURE across app & dialogs.",
                    checked = prefs.blockScreenshots,
                    onCheckedChange = onToggleBlockScreenshots,
                )
                Surface(shape = segmentedRowShape(1, 3), color = extras.cardSurface, modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth().clickable { onToggleClipboardClear(!prefs.clipboardClear) },
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            VibrantIconTile(Icons.Rounded.ContentPaste, Color(0xFF0A6048), Color(0xFF13866B), size = 38.dp, corner = 12.dp)
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Auto-clear clipboard", style = MaterialTheme.typography.titleMedium)
                                Text("Clears on timer & background. Sensitive preview masked on Android 13+.", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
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
                                    Text(if (clipboardBanner.active) "Clear clipboard now (${clipboardBanner.remainingSec}s)" else "Clear clipboard now")
                                }
                            }
                        }
                    }
                }
                GroupedSwitchItem(
                    shape = segmentedRowShape(2, 3),
                    icon = Icons.Rounded.DeleteSweep,
                    iconStart = Color(0xFFB52F45),
                    iconEnd = Color(0xFFD95843),
                    title = "Wipe after 10 failed unlocks",
                    desc = "Destroys vault if wrong passphrase entered 10 times.",
                    checked = prefs.wipeOnMaxFailures,
                    onCheckedChange = { wantEnable ->
                        if (wantEnable) showAutoWipeDialog = true else onToggleWipeOnFailure(false)
                    },
                )
            }
        }

        // Device Posture Summary
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                GroupLabel("DEVICE POSTURE")
                Surface(shape = RoundedCornerShape(20.dp), color = extras.cardSurface, modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        StatusLine(posture.deviceLockEnabled, if (posture.deviceLockEnabled) "Device screen lock active" else "No device screen lock configured")
                        StatusLine(posture.biometricReady, if (posture.biometricReady) "Class 3 biometric hardware ready" else "No strong biometric enrolled")
                        if (biometricEnrolled) {
                            StatusLine(posture.keyLevel.name != "SOFTWARE", posture.keyLevel.description)
                        }
                        StatusLine(!posture.rootOrDebugAdvisory, if (posture.rootOrDebugAdvisory) "Advisory: debuggable build or root indicator detected" else "No root indicators detected")
                        StatusLine(true, "Zero INTERNET permission · Cloud backups disabled")
                    }
                }
            }
        }

        // Appearance
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                GroupLabel("APPEARANCE")
                Surface(shape = RoundedCornerShape(20.dp), color = extras.cardSurface, modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        ExpressiveSegmentedControl(
                            options = ThemeMode.entries.map { it to it.label },
                            selected = prefs.theme,
                            onSelect = onThemeModeChange,
                        )
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                            Row(
                                modifier = Modifier.fillMaxWidth().clickable { onDynamicColorChange(!prefs.dynamicColor) },
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                VibrantIconTile(Icons.Rounded.Palette, Color(0xFF632180), Color(0xFFC23676), size = 38.dp, corner = 12.dp)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Material You dynamic color", style = MaterialTheme.typography.titleMedium)
                                    Text("Match wallpaper colors on Android 12+.", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                                }
                                ExpressiveSwitch(prefs.dynamicColor, onDynamicColorChange)
                            }
                        }
                        AnimatedVisibility(visible = !prefs.dynamicColor || Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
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
                                            .padding(start = 10.dp, end = 16.dp),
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
                }
            }
        }

        // Danger Zone: Standalone row opening AlertDialog
        item {
            Surface(shape = RoundedCornerShape(20.dp), color = extras.cardSurface, modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth().clickable { showWipeConfirmDialog = true }.padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    VibrantIconTile(Icons.Rounded.Shield, Color(0xFFB3261E), Color(0xFFD95843), size = 38.dp, corner = 12.dp)
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Reset & wipe vault", style = MaterialTheme.typography.titleMedium, color = cs.error)
                        Text("Deletes encrypted vault and biometric key.", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                    }
                    Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = cs.error)
                }
            }
        }
    }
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
