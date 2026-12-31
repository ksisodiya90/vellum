package dev.localvault.secure.ui.screens

import android.os.Build
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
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
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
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
import dev.localvault.secure.model.BackdropPreset
import dev.localvault.secure.model.BorderPreset
import dev.localvault.secure.model.CardColorMode
import dev.localvault.secure.model.ClipboardTimeoutOption
import dev.localvault.secure.model.FontPreset
import dev.localvault.secure.model.GlowIntensity
import dev.localvault.secure.model.SeedPalette
import dev.localvault.secure.model.ShapePreset
import dev.localvault.secure.model.ThemeMode
import dev.localvault.secure.model.UiDensity
import dev.localvault.secure.model.UiStyle
import dev.localvault.secure.ui.components.CardSurfacePattern
import dev.localvault.secure.ui.components.ExpressiveSegmentedControl
import dev.localvault.secure.ui.components.SecureDialogWindow
import dev.localvault.secure.ui.components.VaultFilterPill
import dev.localvault.secure.ui.components.VaultProgressRing
import dev.localvault.secure.ui.components.VaultSwitch
import dev.localvault.secure.ui.components.VellumAppIcon
import dev.localvault.secure.ui.components.VibrantIconTile
import dev.localvault.secure.ui.components.heroGlassShimmer
import dev.localvault.secure.ui.components.segmentedRowShape
import dev.localvault.secure.ui.theme.ExpressiveMotion
import dev.localvault.secure.ui.theme.LocalVaultExtraColors
import dev.localvault.secure.ui.theme.LocalVaultShapes
import dev.localvault.secure.ui.theme.specularBorder
import dev.localvault.secure.ui.theme.tintedElevation
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale

private enum class SettingsSection(val label: String) {
    SECURITY("Security"),
    CUSTOMIZE("Customize"),
    ABOUT("About"),
}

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
    onShapePresetChange: (ShapePreset) -> Unit = {},
    onFontPresetChange: (FontPreset) -> Unit = {},
    onBorderPresetChange: (BorderPreset) -> Unit = {},
    onBackdropPresetChange: (BackdropPreset) -> Unit = {},
    onCardColorModeChange: (CardColorMode) -> Unit = {},
    onGlowIntensityChange: (GlowIntensity) -> Unit = {},
    onToggleCrtMode: (Boolean) -> Unit = {},
    onToggleCrtBootAnim: (Boolean) -> Unit = {},
    onApplyUiPreset: (ThemeMode, SeedPalette, UiStyle, Boolean, Boolean) -> Unit = { _, _, _, _, _ -> },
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
    val shapes = LocalVaultShapes.current

    var activeSection by rememberSaveable { mutableStateOf(SettingsSection.SECURITY) }
    var showWipeConfirmDialog by remember { mutableStateOf(false) }
    var showAutoWipeDialog by remember { mutableStateOf(false) }
    var showLicensesDialog by remember { mutableStateOf(false) }
    var advancedExpanded by remember { mutableStateOf(false) }
    var healthExpanded by remember(audit.issueCount) { mutableStateOf(audit.issueCount > 0) }

    val sectionGap = if (prefs.uiDensity == UiDensity.COMPACT) 14.dp else 20.dp
    val securityListState = rememberLazyListState()
    val customizeListState = rememberLazyListState()
    val aboutListState = rememberLazyListState()

    val scoreFraction by animateFloatAsState(
        (audit.healthScore / 100f).coerceIn(0f, 1f),
        ExpressiveMotion.slowSpatial(),
        label = "scoreArc",
    )
    val scoreColor = when {
        audit.healthScore >= 85 -> extras.success
        audit.healthScore >= 60 -> extras.warning
        else -> cs.error
    }

    if (showAutoWipeDialog) {
        AlertDialog(
            onDismissRequest = { showAutoWipeDialog = false },
            shape = shapes.dialog,
            properties = DialogProperties(securePolicy = SecureFlagPolicy.SecureOn),
            title = {
                SecureDialogWindow(prefs.blockScreenshots, forceSecure = true)
                Text("Turn on auto-erase?")
            },
            text = {
                Text("If someone enters the wrong main password 10 times, Vellum will permanently erase your saved items from this phone. Keep an encrypted backup somewhere safe first.")
            },
            confirmButton = {
                Button(onClick = { showAutoWipeDialog = false; onToggleWipeOnFailure(true) }, shape = shapes.button) {
                    Text("Turn on")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAutoWipeDialog = false }) { Text("Cancel") }
            },
        )
    }

    if (showWipeConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showWipeConfirmDialog = false },
            shape = shapes.dialog,
            properties = DialogProperties(securePolicy = SecureFlagPolicy.SecureOn),
            title = {
                SecureDialogWindow(prefs.blockScreenshots, forceSecure = true)
                Text("Erase everything?")
            },
            text = {
                Text("This permanently deletes your saved cards, logins, PINs, keys, notes, and unlock keys from this phone. This cannot be undone.")
            },
            confirmButton = {
                Button(
                    onClick = { showWipeConfirmDialog = false; onResetVault() },
                    shape = shapes.button,
                    colors = ButtonDefaults.buttonColors(containerColor = extras.exportDanger, contentColor = Color.White),
                ) {
                    Text("Erase vault")
                }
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

    Column(modifier = Modifier.fillMaxSize()) {
        // Optional standalone header + sticky 3-section switcher separating Important settings, Customization & About
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, top = if (showScreenHeader) 16.dp else 8.dp, bottom = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (showScreenHeader) {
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
                        Text("Security, look & legal info", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                    }
                }
            }

            ExpressiveSegmentedControl(
                options = SettingsSection.entries.map { it to it.label },
                selected = activeSection,
                onSelect = { activeSection = it },
            )
        }

        AnimatedContent(
            targetState = activeSection,
            modifier = Modifier.weight(1f).fillMaxWidth(),
            transitionSpec = {
                val dir = if (targetState.ordinal >= initialState.ordinal) 1 else -1
                (slideInHorizontally(ExpressiveMotion.defaultSpatial()) { dir * it / 8 } +
                    fadeIn(ExpressiveMotion.fastEffects())) togetherWith
                    (slideOutHorizontally(ExpressiveMotion.defaultSpatial()) { -dir * it / 8 } +
                        fadeOut(ExpressiveMotion.fastEffects()))
            },
            label = "settingsSectionSwitch",
        ) { section ->
            when (section) {
                SettingsSection.SECURITY -> LazyColumn(
                    state = securityListState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = bottomContentPaddingDp.dp),
                    verticalArrangement = Arrangement.spacedBy(sectionGap),
                ) {
                    // 1. Vault Health Checkup Card
                    item(key = "sec_checkup") {
                        val cardShape = shapes.card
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
                                        VaultProgressRing(
                                            fraction = scoreFraction,
                                            activeColor = scoreColor,
                                            trackColor = cs.surfaceContainerHighest,
                                            strokeWidth = 7.dp,
                                            modifier = Modifier.fillMaxSize(),
                                            brush = Brush.sweepGradient(
                                                listOf(extras.brandStart, extras.brandEnd, extras.brandToneEnd, extras.success, extras.brandStart),
                                            ),
                                        )
                                        Text(
                                            audit.healthScore.toString(),
                                            style = MaterialTheme.typography.titleMedium.copy(fontFamily = extras.codeFont, fontFeatureSettings = "tnum"),
                                            fontWeight = FontWeight.ExtraBold,
                                            color = scoreColor,
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Text(
                                                if (audit.issueCount == 0) "Vault looks safe"
                                                else "${pluralize(audit.issueCount, "item")} to review",
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.weight(1f, fill = false),
                                            )
                                            SettingsBadge(
                                                text = if (audit.issueCount == 0) "All clear" else "Check",
                                                bg = if (audit.issueCount == 0) extras.successContainer else extras.warningContainer,
                                                fg = if (audit.issueCount == 0) extras.onSuccessContainer else extras.onWarningContainer,
                                            )
                                        }
                                        Text(
                                            if (audit.issueCount == 0) "No weak, reused, or expired items found offline."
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
                                            AuditFindingRow(pluralize(audit.weakPasswordItemIds.size, "weak password"), false) {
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
                                            AuditFindingRow(pluralize(audit.weakPinItemIds.size, "easy-to-guess PIN"), false) {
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
                                            AuditFindingRow(pluralize(audit.expiredCardIds.size, "expired card"), false) {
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
                            }
                        }
                    }

                    // 2. Important: Access & Locks
                    item(key = "sec_access") {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            SectionHeader(
                                icon = Icons.Rounded.Lock,
                                title = "IMPORTANT · ACCESS & LOCKS",
                                subtitle = "Passphrase, biometrics, reveal PIN & auto-lock",
                                trailing = {
                                    SettingsBadge(
                                        text = if (biometricEnrolled) "Bio on" else "Passphrase",
                                        bg = if (biometricEnrolled) extras.successContainer else cs.surfaceContainerHighest,
                                        fg = if (biometricEnrolled) extras.onSuccessContainer else cs.onSurfaceVariant,
                                    )
                                },
                            )
                            Spacer(Modifier.height(6.dp))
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
                            Surface(
                                shape = segmentedRowShape(1, 4),
                                color = extras.cardSurface,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .specularBorder(segmentedRowShape(1, 4), isOnGradient = false, isDark = extras.isDark, accent = cs.primary),
                            ) {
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
                                    FilledTonalButton(onClick = onChangePassphraseClick, shape = shapes.button) {
                                        Text("Change")
                                    }
                                }
                            }
                            Surface(
                                shape = segmentedRowShape(2, 4),
                                color = extras.cardSurface,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .specularBorder(segmentedRowShape(2, 4), isOnGradient = false, isDark = extras.isDark, accent = cs.primary),
                            ) {
                                Column(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                        VibrantIconTile(Icons.Rounded.Pin, extras.brandStart, extras.brandEnd, size = 38.dp, corner = 12.dp)
                                        Column(modifier = Modifier.weight(1f)) {
                                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                Text("6-digit security PIN", style = MaterialTheme.typography.titleMedium)
                                                if (hasStepUpPin) {
                                                    SettingsBadge("Active", extras.successContainer, extras.onSuccessContainer)
                                                }
                                            }
                                            Text(
                                                if (hasStepUpPin) "Quick backup when revealing card CVVs or PINs."
                                                else "Optional backup alongside biometrics for revealing CVVs or PINs.",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = cs.onSurfaceVariant,
                                            )
                                        }
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        FilledTonalButton(onClick = onSetOrChangeStepUpPin, shape = shapes.button) {
                                            Text(if (hasStepUpPin) "Change PIN" else "Set PIN")
                                        }
                                        if (hasStepUpPin) {
                                            OutlinedButton(onClick = onRemoveStepUpPin, shape = shapes.button) {
                                                Text("Remove", color = cs.error)
                                            }
                                        }
                                    }
                                }
                            }
                            Surface(
                                shape = segmentedRowShape(3, 4),
                                color = extras.cardSurface,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .specularBorder(segmentedRowShape(3, 4), isOnGradient = false, isDark = extras.isDark, accent = cs.primary),
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                        VibrantIconTile(Icons.Rounded.Schedule, extras.brandToneStart, extras.brandToneEnd, size = 38.dp, corner = 12.dp)
                                        Column {
                                            Text("Auto-lock", style = MaterialTheme.typography.titleMedium)
                                            Text("Lock automatically after leaving Vellum.", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                                        }
                                    }
                                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        for (opt in AutoLockOption.entries) {
                                            VaultFilterPill(label = opt.label, selected = prefs.autoLock == opt, onClick = { onAutoLockChange(opt) })
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // 3. Autofill
                    item(key = "sec_autofill") {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            SectionHeader(
                                icon = Icons.Rounded.VerifiedUser,
                                title = "AUTOFILL",
                                subtitle = "One-tap card & login filling in apps and browsers",
                                trailing = {
                                    SettingsBadge(
                                        text = if (autofillEnabled) "On" else "Off",
                                        bg = if (autofillEnabled) extras.successContainer else cs.surfaceContainerHighest,
                                        fg = if (autofillEnabled) extras.onSuccessContainer else cs.onSurfaceVariant,
                                    )
                                },
                            )
                            Spacer(Modifier.height(6.dp))
                            Surface(
                                shape = segmentedRowShape(0, 4),
                                color = extras.cardSurface,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .specularBorder(segmentedRowShape(0, 4), isOnGradient = false, isDark = extras.isDark, accent = cs.primary),
                            ) {
                                Column(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                        VibrantIconTile(Icons.Rounded.VerifiedUser, extras.brandStart, extras.brandToneEnd, size = 38.dp, corner = 12.dp)
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text("System Autofill", style = MaterialTheme.typography.titleMedium)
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
                                    FilledTonalButton(onClick = onOpenAutofillSettings, shape = shapes.button) {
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

                    // 4. Privacy & Clipboard
                    item(key = "sec_privacy") {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            SectionHeader(
                                icon = Icons.Rounded.VisibilityOff,
                                title = "PRIVACY & CLIPBOARD",
                                subtitle = "Screen capture protection & secret wipe timer",
                            )
                            Spacer(Modifier.height(6.dp))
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
                            Surface(
                                shape = segmentedRowShape(1, 2),
                                color = extras.cardSurface,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .specularBorder(segmentedRowShape(1, 2), isOnGradient = false, isDark = extras.isDark, accent = cs.primary),
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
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
                                        VaultSwitch(prefs.clipboardClear, onToggleClipboardClear)
                                    }
                                    AnimatedVisibility(visible = prefs.clipboardClear) {
                                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                            ExpressiveSegmentedControl(
                                                options = ClipboardTimeoutOption.entries.map { it.seconds to it.label },
                                                selected = prefs.clipboardTimeoutSec,
                                                onSelect = onClipboardTimeoutChange,
                                            )
                                            OutlinedButton(
                                                onClick = onClearClipboardNow,
                                                shape = shapes.button,
                                                modifier = Modifier.fillMaxWidth(),
                                            ) {
                                                Text(if (clipboardBanner.active) "Clear now (${clipboardBanner.remainingSec}s left)" else "Clear clipboard now")
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // 5. Device Check & Danger Zone
                    item(key = "sec_advanced") {
                        val accent = if (advancedExpanded) extras.exportDanger else cs.primary
                        Surface(
                            shape = shapes.card,
                            color = extras.cardSurface,
                            modifier = Modifier
                                .fillMaxWidth()
                                .specularBorder(shapes.card, isOnGradient = false, isDark = extras.isDark, accent = accent),
                        ) {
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
                                        Text("Device check & danger zone", style = MaterialTheme.typography.titleMedium)
                                        Text("Phone posture, auto-erase & full vault reset", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                                    }
                                    Icon(
                                        if (advancedExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                        contentDescription = null,
                                        tint = cs.onSurfaceVariant,
                                    )
                                }
                                AnimatedVisibility(visible = advancedExpanded) {
                                    Column(
                                        modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                                        verticalArrangement = Arrangement.spacedBy(12.dp),
                                    ) {
                                        Surface(shape = shapes.cardCompact, color = cs.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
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
                                                .clip(shapes.cardCompact)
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
                                            VaultSwitch(
                                                checked = prefs.wipeOnMaxFailures,
                                                onCheckedChange = { want ->
                                                    if (want) showAutoWipeDialog = true else onToggleWipeOnFailure(false)
                                                },
                                            )
                                        }
                                        OutlinedButton(
                                            onClick = { showWipeConfirmDialog = true },
                                            shape = shapes.button,
                                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                                        ) {
                                            Text("Reset & erase vault", color = cs.error, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                SettingsSection.CUSTOMIZE -> LazyColumn(
                    state = customizeListState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = bottomContentPaddingDp.dp),
                    verticalArrangement = Arrangement.spacedBy(sectionGap),
                ) {
                    // 1. Live Interactive Preview Card
                    item(key = "cust_preview") {
                        val miniShape = shapes.card
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .tintedElevation(if (extras.isDark) 6.dp else 10.dp, miniShape, extras.brandStart, ambientAlpha = 0.18f, spotAlpha = 0.28f)
                                    .clip(miniShape)
                                    .background(Brush.linearGradient(listOf(extras.brandStart, extras.brandEnd)))
                                    .specularBorder(miniShape, isOnGradient = true, isDark = extras.isDark)
                                    .heroGlassShimmer(),
                            ) {
                                CardSurfacePattern(modifier = Modifier.matchParentSize())
                                Column(
                                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    ) {
                                        VellumAppIcon(size = 42.dp, cornerRadius = 12.dp, contentDescription = null)
                                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            Text(
                                                "${prefs.uiStyle.label.uppercase(Locale.ROOT)} · ${prefs.palette.label.uppercase(Locale.ROOT)}",
                                                style = MaterialTheme.typography.titleMedium,
                                                color = Color.White,
                                                fontWeight = FontWeight.ExtraBold,
                                                maxLines = 1,
                                            )
                                            Text(
                                                "4242 · 10/31 · ${extras.shapePreset.label} · ${extras.fontPreset.label}",
                                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = extras.codeFont, fontFeatureSettings = "tnum"),
                                                color = Color.White.copy(alpha = 0.90f),
                                                maxLines = 1,
                                            )
                                        }
                                        Box(
                                            modifier = Modifier
                                                .size(12.dp)
                                                .clip(shapes.indicator)
                                                .background(Color.White),
                                        )
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .clip(shapes.badge)
                                                .background(Color.White.copy(alpha = 0.22f))
                                                .padding(horizontal = 9.dp, vertical = 3.dp),
                                        ) {
                                            Text(
                                                if (extras.useThemeSyncedCards) "SYNCED" else "VIBRANT",
                                                color = Color.White,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                            )
                                        }
                                        Box(
                                            modifier = Modifier
                                                .clip(shapes.badge)
                                                .background(Color.White.copy(alpha = 0.22f))
                                                .padding(horizontal = 9.dp, vertical = 3.dp),
                                        ) {
                                            Text(
                                                extras.borderPreset.label.uppercase(Locale.ROOT),
                                                color = Color.White,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                            )
                                        }
                                        Spacer(Modifier.weight(1f))
                                        Box(
                                            modifier = Modifier
                                                .clip(shapes.button)
                                                .background(Color.White)
                                                .padding(horizontal = 12.dp, vertical = 5.dp),
                                        ) {
                                            Text(
                                                if (prefs.crtMode) "CRT ON" else "SAMPLE",
                                                color = extras.brandStart,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.ExtraBold,
                                            )
                                        }
                                    }
                                }
                            }
                            Text(
                                "Live preview — every shape, font & border updates across the whole app.",
                                style = MaterialTheme.typography.labelSmall,
                                color = cs.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 4.dp),
                            )
                        }
                    }

                    // 2. Quick Presets
                    item(key = "cust_presets") {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            SectionHeader(
                                icon = Icons.Rounded.AutoAwesome,
                                title = "QUICK PRESETS",
                                subtitle = "One-tap skins (resets custom shape, font & border to preset defaults)",
                            )
                            Surface(
                                shape = shapes.card,
                                color = extras.cardSurface,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .specularBorder(shapes.card, isOnGradient = false, isDark = extras.isDark, accent = cs.primary),
                            ) {
                                FlowRow(
                                    modifier = Modifier.padding(16.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    VaultFilterPill(
                                        label = "Clean",
                                        selected = prefs.palette == SeedPalette.OCEAN && prefs.uiStyle == UiStyle.EXPRESSIVE && !prefs.crtMode,
                                        onClick = { onApplyUiPreset(ThemeMode.SYSTEM, SeedPalette.OCEAN, UiStyle.EXPRESSIVE, false, false) },
                                    )
                                    VaultFilterPill(
                                        label = "Night City",
                                        selected = prefs.palette == SeedPalette.CYBERPUNK && prefs.uiStyle == UiStyle.CYBER,
                                        onClick = { onApplyUiPreset(ThemeMode.DARK, SeedPalette.CYBERPUNK, UiStyle.CYBER, true, true) },
                                    )
                                    VaultFilterPill(
                                        label = "Matrix CRT",
                                        selected = prefs.palette == SeedPalette.MATRIX && prefs.uiStyle == UiStyle.CONSOLE,
                                        onClick = { onApplyUiPreset(ThemeMode.DARK, SeedPalette.MATRIX, UiStyle.CONSOLE, true, true) },
                                    )
                                    VaultFilterPill(
                                        label = "Retro Tube",
                                        selected = prefs.palette == SeedPalette.AMBER_CRT && prefs.uiStyle == UiStyle.CONSOLE,
                                        onClick = { onApplyUiPreset(ThemeMode.DARK, SeedPalette.AMBER_CRT, UiStyle.CONSOLE, true, true) },
                                    )
                                    VaultFilterPill(
                                        label = "Tactical HUD",
                                        selected = prefs.palette == SeedPalette.HUD_CYAN && prefs.uiStyle == UiStyle.HUD,
                                        onClick = { onApplyUiPreset(ThemeMode.DARK, SeedPalette.HUD_CYAN, UiStyle.HUD, false, false) },
                                    )
                                    VaultFilterPill(
                                        label = "Synthwave",
                                        selected = prefs.palette == SeedPalette.SYNTHWAVE && prefs.uiStyle == UiStyle.CYBER,
                                        onClick = { onApplyUiPreset(ThemeMode.DARK, SeedPalette.SYNTHWAVE, UiStyle.CYBER, true, false) },
                                    )
                                }
                            }
                        }
                    }

                    // 3. Theme, Skin & Color Palette
                    item(key = "cust_theme") {
                        val hasDynamic = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
                        val rowCount = 2 + (if (hasDynamic) 1 else 0) + (if (!prefs.dynamicColor || !hasDynamic) 1 else 0)
                        var idx = 0
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            SectionHeader(
                                icon = Icons.Rounded.Palette,
                                title = "THEME & COLOR PALETTE",
                                subtitle = "Brightness, skin identity & 9 curated palettes",
                            )
                            Spacer(Modifier.height(6.dp))

                            // Row: Light / Dark / System
                            val modeShape = segmentedRowShape(idx++, rowCount)
                            Surface(
                                shape = modeShape,
                                color = extras.cardSurface,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .specularBorder(modeShape, isOnGradient = false, isDark = extras.isDark, accent = cs.primary),
                            ) {
                                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Text("Brightness mode", style = MaterialTheme.typography.titleMedium)
                                    ExpressiveSegmentedControl(
                                        options = ThemeMode.entries.map { it to it.label },
                                        selected = prefs.theme,
                                        onSelect = onThemeModeChange,
                                    )
                                }
                            }

                            // Row: Interface style
                            val styleShape = segmentedRowShape(idx++, rowCount)
                            Surface(
                                shape = styleShape,
                                color = extras.cardSurface,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .specularBorder(styleShape, isOnGradient = false, isDark = extras.isDark, accent = cs.primary),
                            ) {
                                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Icon(Icons.Rounded.Terminal, contentDescription = null, tint = cs.primary, modifier = Modifier.size(18.dp))
                                        Text("Interface style", style = MaterialTheme.typography.titleMedium)
                                    }
                                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        for (style in UiStyle.entries) {
                                            val sel = prefs.uiStyle == style
                                            Surface(
                                                shape = shapes.cardCompact,
                                                color = if (sel) cs.primaryContainer else cs.surfaceContainerLow,
                                                modifier = Modifier
                                                    .heightIn(min = 48.dp)
                                                    .border(if (sel) 2.dp else 1.dp, if (sel) cs.primary else cs.outlineVariant.copy(alpha = 0.5f), shapes.cardCompact)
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
                            }

                            // Row: Dynamic wallpaper color (Android 12+)
                            if (hasDynamic) {
                                GroupedSwitchItem(
                                    shape = segmentedRowShape(idx++, rowCount),
                                    icon = Icons.Rounded.AutoAwesome,
                                    iconStart = extras.accentStart,
                                    iconEnd = extras.brandEnd,
                                    title = "Dynamic wallpaper color",
                                    desc = "Blend buttons and surfaces with your wallpaper.",
                                    checked = prefs.dynamicColor,
                                    onCheckedChange = onDynamicColorChange,
                                )
                            }

                            // Row: 9-theme Color Palette
                            if (!prefs.dynamicColor || !hasDynamic) {
                                val palShape = segmentedRowShape(idx, rowCount)
                                Surface(
                                    shape = palShape,
                                    color = extras.cardSurface,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .specularBorder(palShape, isOnGradient = false, isDark = extras.isDark, accent = cs.primary),
                                ) {
                                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                        Text("Color palette (9 themes)", style = MaterialTheme.typography.titleMedium)
                                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                            for (pal in SeedPalette.entries) {
                                                val selected = prefs.palette == pal
                                                val dotColor = Color(if (extras.isDark) pal.darkHex else pal.lightHex)
                                                Row(
                                                    modifier = Modifier
                                                        .heightIn(min = 44.dp)
                                                        .clip(shapes.chip)
                                                        .background(if (selected) cs.primaryContainer else cs.surfaceContainerLow)
                                                        .border(if (selected) 2.dp else 1.dp, if (selected) cs.primary else cs.outlineVariant.copy(alpha = 0.5f), shapes.chip)
                                                        .clickable { onPaletteChange(pal) }
                                                        .padding(start = 10.dp, end = 14.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                ) {
                                                    Box(
                                                        modifier = Modifier.size(20.dp).clip(shapes.indicator).background(dotColor),
                                                        contentAlignment = Alignment.Center,
                                                    ) {
                                                        if (selected) {
                                                            Icon(Icons.Rounded.Check, contentDescription = null, tint = if (extras.isDark) Color.Black else Color.White, modifier = Modifier.size(13.dp))
                                                        }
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

                    // 4. Mix & Match Studio (each option in its own crisp row)
                    item(key = "cust_studio") {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            SectionHeader(
                                icon = Icons.Rounded.Tune,
                                title = "MIX & MATCH STUDIO",
                                subtitle = "Swap shapes, fonts, colors, borders, backdrops & density",
                            )
                            Spacer(Modifier.height(6.dp))

                            GroupedStudioRow(segmentedRowShape(0, 7), "Corner shape", "Only Material 3 Pill uses circles; all others turn pills, dots & switches square.") {
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    for (sp in ShapePreset.entries) {
                                        VaultFilterPill(sp.label, prefs.shapePreset == sp, { onShapePresetChange(sp) })
                                    }
                                }
                            }

                            GroupedStudioRow(segmentedRowShape(1, 7), "Font family", "Zero-KB native Android fonts applied across every screen.") {
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    for (fp in FontPreset.entries) {
                                        VaultFilterPill(fp.label, prefs.fontPreset == fp, { onFontPresetChange(fp) })
                                    }
                                }
                            }

                            GroupedStudioRow(segmentedRowShape(2, 7), "Card colors", "Use joyful per-item gradients or lock every card to your theme.") {
                                ExpressiveSegmentedControl(
                                    options = CardColorMode.entries.map { it to it.label },
                                    selected = prefs.cardColorMode,
                                    onSelect = onCardColorModeChange,
                                )
                            }

                            GroupedStudioRow(segmentedRowShape(3, 7), "Frame border", "Surface rims, neon trims, HUD reticles & terminal rules.") {
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    for (bp in BorderPreset.entries) {
                                        VaultFilterPill(bp.label, prefs.borderPreset == bp, { onBorderPresetChange(bp) })
                                    }
                                }
                            }

                            GroupedStudioRow(segmentedRowShape(4, 7), "Backdrop pattern", "Animated background canvas matching the active look.") {
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    for (bp in BackdropPreset.entries) {
                                        VaultFilterPill(bp.label, prefs.backdropPreset == bp, { onBackdropPresetChange(bp) })
                                    }
                                }
                            }

                            GroupedStudioRow(segmentedRowShape(5, 7), "Glow & scanline intensity", "Controls rim contrast, backdrop depth & CRT scanlines.") {
                                ExpressiveSegmentedControl(
                                    options = GlowIntensity.entries.map { it to it.label },
                                    selected = prefs.glowIntensity,
                                    onSelect = onGlowIntensityChange,
                                )
                            }

                            GroupedStudioRow(segmentedRowShape(6, 7), "Layout density", "Adjust card spacing for comfort or more items per screen.") {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    VibrantIconTile(Icons.Rounded.ViewAgenda, extras.brandToneStart, extras.brandToneEnd, size = 34.dp, corner = 10.dp)
                                    ExpressiveSegmentedControl(
                                        options = UiDensity.entries.map { it to it.label },
                                        selected = prefs.uiDensity,
                                        onSelect = onUiDensityChange,
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                            }
                        }
                    }

                    // 5. Retro & CRT Effects (telemetry strip completely removed)
                    item(key = "cust_retro") {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            SectionHeader(
                                icon = Icons.Rounded.Tv,
                                title = "RETRO & CRT EFFECTS",
                                subtitle = "Optional scanline glass & power-on beam snap",
                            )
                            Spacer(Modifier.height(6.dp))
                            GroupedSwitchItem(
                                shape = segmentedRowShape(0, 2),
                                icon = Icons.Rounded.Tv,
                                iconStart = extras.brandStart,
                                iconEnd = extras.accentEnd,
                                title = "CRT TV scanlines & glass",
                                desc = "Subtle scanlines, rolling beam, RGB edge fringe & corner vignette.",
                                checked = prefs.crtMode,
                                onCheckedChange = onToggleCrtMode,
                            )
                            Surface(
                                shape = segmentedRowShape(1, 2),
                                color = extras.cardSurface,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .specularBorder(segmentedRowShape(1, 2), isOnGradient = false, isDark = extras.isDark, accent = cs.primary),
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().clickable { onToggleCrtBootAnim(!prefs.crtBootAnim) },
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    ) {
                                        VibrantIconTile(Icons.Rounded.PlayArrow, extras.brandToneStart, extras.brandEnd, size = 38.dp, corner = 12.dp)
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text("CRT power-on animation", style = MaterialTheme.typography.titleMedium)
                                            Text("Retro horizontal beam snap when unlocking or launching.", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                                        }
                                        VaultSwitch(prefs.crtBootAnim, onToggleCrtBootAnim)
                                    }
                                    FilledTonalButton(
                                        onClick = onPreviewCrtBoot,
                                        shape = shapes.button,
                                        modifier = Modifier.heightIn(min = 44.dp),
                                    ) {
                                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.size(6.dp))
                                        Text("Preview CRT boot", fontWeight = FontWeight.SemiBold)
                                    }
                                }
                            }
                        }
                    }
                }

                SettingsSection.ABOUT -> LazyColumn(
                    state = aboutListState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = bottomContentPaddingDp.dp),
                    verticalArrangement = Arrangement.spacedBy(sectionGap),
                ) {
                    // 1. Vellum Hero Card
                    item(key = "about_hero") {
                        val heroShape = shapes.card
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .tintedElevation(if (extras.isDark) 6.dp else 10.dp, heroShape, extras.brandStart, ambientAlpha = 0.18f, spotAlpha = 0.28f)
                                .clip(heroShape)
                                .background(Brush.linearGradient(listOf(extras.brandStart, extras.brandEnd)))
                                .specularBorder(heroShape, isOnGradient = true, isDark = extras.isDark),
                        ) {
                            CardSurfacePattern(modifier = Modifier.matchParentSize())
                            Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                                    VellumAppIcon(size = 52.dp, cornerRadius = 15.dp, contentDescription = "Vellum")
                                    Column {
                                        Text("Vellum v4.8.0", style = MaterialTheme.typography.headlineSmall, color = Color.White, fontWeight = FontWeight.ExtraBold)
                                        Text("Offline Encrypted Vault", style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.88f))
                                    }
                                }
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    SettingsBadge("Argon2id", Color.White.copy(alpha = 0.20f), Color.White)
                                    SettingsBadge("AES-256-GCM", Color.White.copy(alpha = 0.20f), Color.White)
                                    SettingsBadge("Zero network", Color.White.copy(alpha = 0.20f), Color.White)
                                }
                            }
                        }
                    }

                    // 2. Architecture & Privacy Info
                    item(key = "about_specs") {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            SectionHeader(
                                icon = Icons.Rounded.Shield,
                                title = "SECURITY & PRIVACY",
                                subtitle = "Everything stays encrypted locally on this phone",
                            )
                            Spacer(Modifier.height(6.dp))
                            GroupedInfoRow(
                                shape = segmentedRowShape(0, 3),
                                icon = Icons.Rounded.Lock,
                                start = extras.brandStart,
                                end = extras.brandEnd,
                                title = "On-device encryption",
                                desc = "Argon2id key derivation (46 MiB) + authenticated AES-256-GCM envelope storage.",
                            )
                            GroupedInfoRow(
                                shape = segmentedRowShape(1, 3),
                                icon = Icons.Rounded.VerifiedUser,
                                start = extras.brandToneStart,
                                end = extras.brandToneEnd,
                                title = "Zero internet & no trackers",
                                desc = "No INTERNET permission, no storage permission, no cloud accounts, ads, or analytics.",
                            )
                            GroupedInfoRow(
                                shape = segmentedRowShape(2, 3),
                                icon = Icons.Rounded.Info,
                                start = extras.brandStart,
                                end = extras.brandToneEnd,
                                title = "Independent project",
                                desc = "Vellum is independent and not affiliated with any bank, card issuer, browser, or password manager.",
                            )
                        }
                    }

                    // 3. Legal / Open-source Licenses
                    item(key = "about_legal") {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            SectionHeader(
                                icon = Icons.Rounded.Gavel,
                                title = "LEGAL",
                                subtitle = "Third-party libraries and license notices",
                            )
                            Spacer(Modifier.height(6.dp))
                            Surface(
                                shape = shapes.card,
                                color = extras.cardSurface,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .specularBorder(shapes.card, isOnGradient = false, isDark = extras.isDark, accent = cs.primary),
                            ) {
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
    val extras = LocalVaultExtraColors.current
    val shapes = LocalVaultShapes.current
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
        shape = shapes.dialog,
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
                    modifier = Modifier.fillMaxWidth().heightIn(max = 420.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(activeChunks.size) { idx ->
                        Text(
                            text = activeChunks[idx],
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = extras.codeFont, fontSize = 11.sp, lineHeight = 15.sp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = onDismiss, shape = shapes.button) { Text("Close") }
        },
        dismissButton = {
            TextButton(onClick = { showFullMlKit = !showFullMlKit }) {
                Text(if (showFullMlKit) "Summary notices" else "Full ML Kit notices")
            }
        },
    )
}

@Composable
private fun SectionHeader(
    icon: ImageVector,
    title: String,
    subtitle: String,
    trailing: (@Composable () -> Unit)? = null,
) {
    val cs = MaterialTheme.colorScheme
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(icon, contentDescription = null, tint = cs.primary, modifier = Modifier.size(16.dp))
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(
                title,
                style = MaterialTheme.typography.labelLarge,
                color = cs.primary,
                fontWeight = FontWeight.ExtraBold,
            )
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = cs.onSurfaceVariant,
            )
        }
        trailing?.invoke()
    }
}

@Composable
private fun SettingsBadge(text: String, bg: Color, fg: Color) {
    val shapes = LocalVaultShapes.current
    Box(
        modifier = Modifier
            .clip(shapes.badge)
            .background(bg)
            .padding(horizontal = 9.dp, vertical = 3.dp),
    ) {
        Text(
            text = text,
            color = fg,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
        )
    }
}

@Composable
private fun GroupedStudioRow(
    shape: androidx.compose.ui.graphics.Shape,
    title: String,
    subtitle: String,
    content: @Composable () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val extras = LocalVaultExtraColors.current
    Surface(
        shape = shape,
        color = extras.cardSurface,
        modifier = Modifier
            .fillMaxWidth()
            .specularBorder(shape, isOnGradient = false, isDark = extras.isDark, accent = cs.primary),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, style = MaterialTheme.typography.titleMedium, color = cs.onSurface)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
            }
            content()
        }
    }
}

@Composable
private fun GroupedInfoRow(
    shape: androidx.compose.ui.graphics.Shape,
    icon: ImageVector,
    start: Color,
    end: Color,
    title: String,
    desc: String,
) {
    val cs = MaterialTheme.colorScheme
    val extras = LocalVaultExtraColors.current
    Surface(
        shape = shape,
        color = extras.cardSurface,
        modifier = Modifier
            .fillMaxWidth()
            .specularBorder(shape, isOnGradient = false, isDark = extras.isDark, accent = cs.primary),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            VibrantIconTile(icon = icon, startColor = start, endColor = end, size = 38.dp, corner = 12.dp)
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, style = MaterialTheme.typography.titleMedium, color = cs.onSurface)
                Text(desc, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
            }
        }
    }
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
    Surface(
        shape = shape,
        color = extras.cardSurface,
        modifier = Modifier
            .fillMaxWidth()
            .specularBorder(shape, isOnGradient = false, isDark = extras.isDark, accent = cs.primary),
    ) {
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
            VaultSwitch(checked = checked, onCheckedChange = onCheckedChange, enabled = enabled)
        }
    }
}

@Composable
private fun AuditFindingRow(text: String, ok: Boolean, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val extras = LocalVaultExtraColors.current
    val shapes = LocalVaultShapes.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shapes.cardCompact)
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
