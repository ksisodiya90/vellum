package dev.localvault.secure.ui.screens

import android.content.ClipboardManager
import android.content.Context
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.LockClock
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.SecureFlagPolicy
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import dev.localvault.secure.clipboard.ClipboardBannerState
import dev.localvault.secure.crypto.OtpAuthParseResult
import dev.localvault.secure.crypto.TotpGenerator
import dev.localvault.secure.model.CardHelpers
import dev.localvault.secure.model.ItemGradient
import dev.localvault.secure.model.ItemType
import dev.localvault.secure.model.VaultItem
import dev.localvault.secure.ui.components.ClipboardCountdownPill
import dev.localvault.secure.ui.components.MorphCopyIconButton
import dev.localvault.secure.ui.components.ScrambleCharset
import dev.localvault.secure.ui.components.SecureDialogWindow
import dev.localvault.secure.ui.components.expressiveEntrance
import dev.localvault.secure.ui.components.heroGlassShimmer
import dev.localvault.secure.ui.components.rememberScrambleText
import dev.localvault.secure.ui.components.rememberSecretFieldTransformation
import dev.localvault.secure.ui.theme.ExpressiveMotion
import dev.localvault.secure.ui.theme.LocalVaultExtraColors
import dev.localvault.secure.ui.theme.specularBorder
import dev.localvault.secure.ui.theme.swatch
import dev.localvault.secure.ui.theme.tintedElevation
import kotlinx.coroutines.delay

/**
 * Dedicated offline RFC 6238 Two-Factor Authenticator screen.
 * Backs every 2FA entry with encrypted `ItemType.LOGIN` items holding `totpSecret`,
 * keeping backups, Autofill, and encryption 100% compatible with zero schema break.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AuthenticatorScreen(
    items: List<VaultItem>,
    searchQuery: String,
    clipboardBanner: ClipboardBannerState,
    onSearchChange: (String) -> Unit,
    onClearClipboard: () -> Unit,
    onCopy: (String, String) -> Unit,
    onEdit: (VaultItem) -> Unit,
    onAddTotpClick: () -> Unit,
    onScanQrClick: () -> Unit = onAddTotpClick,
    onPasteTotpFromClipboard: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val extras = LocalVaultExtraColors.current
    val focusManager = LocalFocusManager.current

    val totpItems = remember(items) {
        items.filter { it.type == ItemType.LOGIN && it.totpSecret.isNotBlank() }
            .sortedWith(compareByDescending<VaultItem> { it.isFavorite }.thenBy { displayTitle(it).lowercase() })
    }
    val filtered = remember(totpItems, searchQuery) {
        if (searchQuery.isBlank()) totpItems
        else totpItems.filter { item ->
            val q = searchQuery.trim().lowercase()
            displayTitle(item).lowercase().contains(q) ||
                item.username.lowercase().contains(q) ||
                CardHelpers.displayHost(item.url).lowercase().contains(q)
        }
    }
    val colorMap = remember(totpItems) { ItemGradient.assignDistinctMap(totpItems) }

    // Shared 500ms clock tick across all authenticator cards for synchronized countdown rings.
    var epochSec by remember { mutableLongStateOf(System.currentTimeMillis() / 1000L) }
    LaunchedEffect(totpItems.isNotEmpty()) {
        while (totpItems.isNotEmpty()) {
            epochSec = System.currentTimeMillis() / 1000L
            delay(500L)
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 8.dp, bottom = 148.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (clipboardBanner.active) {
            item(key = "totp_clip") {
                Box(Modifier.padding(horizontal = 16.dp)) {
                    ClipboardCountdownPill(state = clipboardBanner, onClearNow = onClearClipboard)
                }
            }
        }

        // Search Pill
        item(key = "totp_search") {
            val accent = Color(0xFF0A6048)
            Surface(
                shape = CircleShape,
                color = extras.cardSurface,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .height(52.dp)
                    .tintedElevation(if (extras.isDark) 0.dp else 4.dp, CircleShape, accent, ambientAlpha = 0.08f, spotAlpha = 0.14f)
                    .specularBorder(CircleShape, isOnGradient = false, isDark = extras.isDark, accent = accent),
            ) {
                Row(
                    modifier = Modifier.fillMaxSize().padding(start = 16.dp, end = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(Icons.Rounded.Search, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
                    Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                        if (searchQuery.isEmpty()) {
                            Text("Search 2FA accounts, issuers…", color = cs.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        BasicTextField(
                            value = searchQuery,
                            onValueChange = onSearchChange,
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyLarge.copy(color = cs.onSurface),
                            cursorBrush = SolidColor(accent),
                            keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
                            modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                        )
                    }
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { onSearchChange("") }, modifier = Modifier.size(48.dp)) {
                            Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                        }
                    } else {
                        IconButton(onClick = onScanQrClick, modifier = Modifier.size(48.dp)) {
                            Icon(Icons.Rounded.QrCodeScanner, contentDescription = "Scan 2FA QR code", tint = accent)
                        }
                    }
                }
            }
        }

        // Compact Emerald / Teal Hero Banner so live 2FA codes stay above the fold
        item(key = "totp_hero") {
            val heroShape = RoundedCornerShape(24.dp)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .tintedElevation(if (extras.isDark) 6.dp else 12.dp, heroShape, Color(0xFF0A6048), ambientAlpha = 0.20f, spotAlpha = 0.30f)
                    .clip(heroShape)
                    .background(Brush.linearGradient(listOf(Color(0xFF0A6048), Color(0xFF0E88A8))))
                    .specularBorder(heroShape, isOnGradient = true)
                    .heroGlassShimmer(),
            ) {
                Canvas(modifier = Modifier.matchParentSize()) {
                    drawCircle(Color.White.copy(alpha = 0.10f), radius = size.height * 0.72f, center = Offset(size.width * 0.92f, size.height * 0.14f))
                    drawCircle(Color.White.copy(alpha = 0.05f), radius = size.height * 0.46f, center = Offset(size.width * 0.08f, size.height * 0.96f))
                }
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color.White.copy(alpha = 0.20f))
                                .specularBorder(RoundedCornerShape(14.dp), isOnGradient = true),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Rounded.LockClock, contentDescription = null, tint = Color.White, modifier = Modifier.size(22.dp))
                        }
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text("2FA Authenticator", style = MaterialTheme.typography.titleLarge, color = Color.White, fontWeight = FontWeight.Bold)
                            Text("RFC 6238 · Offline QR & key setup", style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.86f))
                        }
                        Text(
                            totpItems.size.toString(),
                            color = Color.White,
                            style = MaterialTheme.typography.headlineMedium.copy(fontFamily = FontFamily.Monospace, fontFeatureSettings = "tnum"),
                            fontWeight = FontWeight.ExtraBold,
                        )
                    }

                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = onScanQrClick,
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color(0xFF0A6048)),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                            modifier = Modifier.heightIn(min = 40.dp),
                        ) {
                            Icon(Icons.Rounded.QrCodeScanner, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.size(8.dp))
                            Text("Scan QR", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelLarge)
                        }
                        Box(
                            modifier = Modifier
                                .heightIn(min = 40.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.18f))
                                .specularBorder(CircleShape, isOnGradient = true)
                                .clickable(onClick = onAddTotpClick)
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Icon(Icons.Rounded.Add, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                                Text("Add key", color = Color.White, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.labelLarge)
                            }
                        }
                        Box(
                            modifier = Modifier
                                .heightIn(min = 40.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.18f))
                                .specularBorder(CircleShape, isOnGradient = true)
                                .clickable(onClick = onPasteTotpFromClipboard)
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Icon(Icons.Rounded.ContentPaste, contentDescription = null, tint = Color.White, modifier = Modifier.size(15.dp))
                                Text("Paste", color = Color.White, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                }
            }
        }

        if (filtered.isEmpty()) {
            item(key = "totp_empty") {
                val emptyShape = RoundedCornerShape(24.dp)
                Surface(
                    shape = emptyShape,
                    color = extras.cardSurface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .tintedElevation(if (extras.isDark) 0.dp else 6.dp, emptyShape, cs.primary, ambientAlpha = 0.06f, spotAlpha = 0.12f)
                        .specularBorder(emptyShape, isOnGradient = false, isDark = extras.isDark, accent = cs.primary),
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(60.dp)
                                .clip(RoundedCornerShape(20.dp))
                                .background(Brush.linearGradient(listOf(Color(0xFF0A6048), Color(0xFF0E88A8))))
                                .specularBorder(RoundedCornerShape(20.dp), isOnGradient = true),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Rounded.QrCodeScanner, contentDescription = null, tint = Color.White, modifier = Modifier.size(28.dp))
                        }
                        Text(
                            if (totpItems.isEmpty()) "No 2FA codes yet" else "No matching accounts",
                            style = MaterialTheme.typography.headlineSmall,
                            color = cs.onSurface,
                        )
                        Text(
                            if (totpItems.isEmpty()) {
                                "Scan a website's otpauth:// QR code (live camera or screenshot), or enter a Base32 setup key manually."
                            } else {
                                "Try clearing your search to view all authenticator codes."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = cs.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { if (totpItems.isEmpty()) onScanQrClick() else onSearchChange("") },
                                shape = CircleShape,
                            ) {
                                if (totpItems.isEmpty()) {
                                    Icon(Icons.Rounded.QrCodeScanner, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.size(8.dp))
                                }
                                Text(if (totpItems.isEmpty()) "Scan QR code" else "Clear search", fontWeight = FontWeight.Bold)
                            }
                            if (totpItems.isEmpty()) {
                                FilledTonalButton(onClick = onAddTotpClick, shape = CircleShape) {
                                    Text("Enter key", fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }
                }
            }
        } else {
            itemsIndexed(filtered, key = { _, it -> "2fa_${it.id}" }) { idx, item ->
                val gradient = colorMap[item.id] ?: ItemGradient.pickForItem(item.colorKey, item.id, idx)
                Box(
                    modifier = Modifier
                        .padding(horizontal = 16.dp)
                        .expressiveEntrance(index = idx),
                ) {
                    TotpAuthenticatorCard(
                        item = item,
                        gradient = gradient,
                        epochSec = epochSec,
                        onCopy = { code -> onCopy(code, "${displayTitle(item)} 2FA code") },
                        onEdit = { onEdit(item) },
                    )
                }
            }
        }
    }
}

@Composable
private fun TotpAuthenticatorCard(
    item: VaultItem,
    gradient: ItemGradient,
    epochSec: Long,
    onCopy: (String) -> Unit,
    onEdit: () -> Unit,
) {
    val sw = gradient.swatch()
    val extras = LocalVaultExtraColors.current
    val haptics = LocalHapticFeedback.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.97f else 1f, ExpressiveMotion.fastSpatial(), label = "tfaS")

    val config = remember(item.totpSecret) { TotpGenerator.parse(item.totpSecret) }
    val totp = remember(config, epochSec) {
        config?.let { runCatching { TotpGenerator.generateForConfig(it, epochSec) }.getOrNull() }
    }
    val title = displayTitle(item)
    val initial = title.firstOrNull { it.isLetterOrDigit() }?.uppercase() ?: "2"
    val subtitle = item.username.ifBlank { CardHelpers.displayHost(item.url) }
    val urgent = totp != null && totp.remainingSec <= 5
    val fraction = if (totp != null) (totp.remainingSec.toFloat() / totp.periodSec.toFloat()).coerceIn(0f, 1f) else 0f
    val ringColor by animateColorAsState(
        if (urgent) Color(0xFFFFB4AB) else Color.White,
        ExpressiveMotion.fastEffects(),
        label = "tfaRing",
    )
    val cardShape = RoundedCornerShape(24.dp)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .scale(scale)
            .tintedElevation(if (extras.isDark) 6.dp else 10.dp, cardShape, sw.start, ambientAlpha = 0.18f, spotAlpha = 0.28f)
            .clip(cardShape)
            .background(Brush.linearGradient(listOf(sw.start, sw.end)))
            .specularBorder(cardShape, isOnGradient = true)
            .clickable(
                interactionSource = interaction,
                indication = ripple(color = Color.White),
                role = Role.Button,
                onClick = {
                    if (totp != null) {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onCopy(totp.code)
                    } else {
                        onEdit()
                    }
                },
            ),
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            drawCircle(Color.White.copy(alpha = 0.11f), radius = size.height * 0.78f, center = Offset(size.width * 0.94f, size.height * 0.18f))
            drawCircle(Color.White.copy(alpha = 0.06f), radius = size.height * 0.45f, center = Offset(size.width * 0.10f, size.height * 0.96f))
        }
        Column(
            modifier = Modifier.padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(15.dp))
                        .background(Color.White.copy(alpha = 0.24f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(initial, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            title,
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        if (item.isFavorite) Icon(Icons.Rounded.Star, contentDescription = "Pinned", tint = Color(0xFFFFE082), modifier = Modifier.size(15.dp))
                    }
                    if (subtitle.isNotBlank()) {
                        Text(
                            subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.86f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                IconButton(onClick = onEdit, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Rounded.Edit, contentDescription = "Edit $title", tint = Color.White.copy(alpha = 0.90f), modifier = Modifier.size(19.dp))
                }
            }

            if (totp != null && config != null) {
                val displayFormatted = rememberScrambleText(
                    target = TotpGenerator.formatCode(totp.code),
                    revealed = true,
                    maskedText = "",
                    charset = ScrambleCharset.DIGITS,
                    durationMs = 340,
                    triggerKey = totp.code,
                    scrambleOnFirstMount = false,
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(end = 8.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(if (urgent) Color(0xFF4F0E16).copy(alpha = 0.45f) else Color.White.copy(alpha = 0.18f))
                        .padding(start = 16.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = displayFormatted,
                        fontFamily = FontFamily.Monospace,
                        fontSize = if (config.digits == 8) 23.sp else 28.sp,
                        letterSpacing = 1.4.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (urgent) Color(0xFFFFDAD6) else Color.White,
                        style = TextStyle(fontFeatureSettings = "tnum"),
                        modifier = Modifier.weight(1f),
                    )
                    // Animated circular countdown ring
                    Box(modifier = Modifier.size(38.dp), contentAlignment = Alignment.Center) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            drawArc(
                                color = ringColor.copy(alpha = 0.28f),
                                startAngle = 0f,
                                sweepAngle = 360f,
                                useCenter = false,
                                style = Stroke(width = 3.dp.toPx()),
                            )
                            drawArc(
                                color = ringColor,
                                startAngle = -90f,
                                sweepAngle = 360f * fraction,
                                useCenter = false,
                                style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round),
                            )
                        }
                        Text(
                            text = totp.remainingSec.toString(),
                            color = ringColor,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            fontFamily = FontFamily.Monospace,
                            style = TextStyle(fontFeatureSettings = "tnum"),
                        )
                    }
                    MorphCopyIconButton("Copy 2FA code", onCopy = { onCopy(totp.code) }, onGradient = true)
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(end = 8.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color.White.copy(alpha = 0.20f))
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(Icons.Rounded.Warning, contentDescription = null, tint = Color(0xFFFFE082), modifier = Modifier.size(18.dp))
                    Text("Invalid 2FA key — tap to edit", color = Color.White, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

/** Secure dialog to quickly add a standalone 2FA authenticator entry (stored as an encrypted LOGIN item). */
@Composable
fun AddTotpDialog(
    initialSite: String = "",
    initialAccount: String = "",
    initialSecret: String = "",
    blockScreenshots: Boolean,
    onPeekChanged: (Boolean) -> Unit,
    onRequestScanQr: () -> Unit = {},
    onSave: (VaultItem) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    var site by remember(initialSite) { mutableStateOf(initialSite) }
    var account by remember(initialAccount) { mutableStateOf(initialAccount) }
    var secret by remember(initialSecret) { mutableStateOf(initialSecret) }
    var showSecret by remember { mutableStateOf(false) }
    var localError by remember { mutableStateOf<String?>(null) }

    val parseResult = remember(secret) { TotpGenerator.parseOtpAuthDetailed(secret) }
    val parsed = (parseResult as? OtpAuthParseResult.Valid)?.metadata
    val previewCode = remember(parsed) {
        parsed?.let { runCatching { TotpGenerator.generateForConfig(it.config) }.getOrNull() }
    }

    val lcOwner = LocalLifecycleOwner.current
    DisposableEffect(lcOwner, showSecret) {
        if (showSecret) onPeekChanged(true)
        val obs = LifecycleEventObserver { _, ev ->
            if (ev == Lifecycle.Event.ON_PAUSE) showSecret = false
        }
        lcOwner.lifecycle.addObserver(obs)
        onDispose {
            lcOwner.lifecycle.removeObserver(obs)
            if (showSecret) onPeekChanged(false)
        }
    }

    fun applySmartPaste() {
        val raw = readClipboardText(context).orEmpty().trim()
        if (raw.isEmpty()) {
            localError = "Clipboard is empty."
            return
        }
        when (val res = TotpGenerator.parseOtpAuthDetailed(raw)) {
            is OtpAuthParseResult.Valid -> {
                if (res.metadata.issuer.isNotBlank() && site.isBlank()) site = res.metadata.issuer
                if (res.metadata.account.isNotBlank() && account.isBlank()) account = res.metadata.account
                secret = raw
                localError = null
            }
            is OtpAuthParseResult.Invalid -> {
                localError = res.message
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(securePolicy = SecureFlagPolicy.SecureOn),
        icon = {
            SecureDialogWindow(blockScreenshots, forceSecure = true)
            Icon(Icons.Rounded.LockClock, contentDescription = null, modifier = Modifier.size(28.dp))
        },
        title = { Text("Add 2FA account", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    "Scan a website's QR code, paste an otpauth:// link, or type a Base32 setup key.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FilledTonalButton(
                        onClick = onRequestScanQr,
                        shape = CircleShape,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                        modifier = Modifier.weight(1f).heightIn(min = 44.dp),
                    ) {
                        Icon(Icons.Rounded.QrCodeScanner, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.size(6.dp))
                        Text("Scan QR", fontWeight = FontWeight.Bold, maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = ::applySmartPaste,
                        shape = CircleShape,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                        modifier = Modifier.weight(1f).heightIn(min = 44.dp),
                    ) {
                        Icon(Icons.Rounded.ContentPaste, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.size(6.dp))
                        Text("Paste key", fontWeight = FontWeight.Bold, maxLines = 1)
                    }
                }
                OutlinedTextField(
                    value = site,
                    onValueChange = { site = it; localError = null },
                    label = { Text("Service / issuer") },
                    placeholder = { Text("e.g. Email, Cloud, Banking") },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = account,
                    onValueChange = { account = it },
                    label = { Text("Account / email (optional)") },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = secret,
                    onValueChange = { raw ->
                        secret = raw
                        localError = null
                        val meta = TotpGenerator.parseOtpAuthMetadata(raw)
                        if (meta != null) {
                            if (site.isBlank() && meta.issuer.isNotBlank()) site = meta.issuer
                            if (account.isBlank() && meta.account.isNotBlank()) account = meta.account
                        }
                    },
                    label = { Text("Base32 key or otpauth:// URI") },
                    singleLine = true,
                    visualTransformation = rememberSecretFieldTransformation(
                        revealed = showSecret,
                        charset = ScrambleCharset.PASSWORD,
                        durationMs = 280,
                        triggerKey = showSecret,
                    ),
                    trailingIcon = {
                        IconButton(onClick = { showSecret = !showSecret }) {
                            Icon(
                                if (showSecret) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                contentDescription = if (showSecret) "Hide setup key" else "Show setup key",
                            )
                        }
                    },
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth(),
                )

                if (previewCode != null && parsed != null) {
                    val algoLabel = when (parsed.config.algorithm) {
                        "HmacSHA256" -> " · SHA-256"
                        "HmacSHA512" -> " · SHA-512"
                        else -> ""
                    }
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column {
                                Text("Live preview", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f))
                                Text(
                                    "${parsed.config.digits} digits · ${parsed.config.periodSec}s$algoLabel",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                )
                            }
                            Text(
                                TotpGenerator.formatCode(previewCode.code),
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 20.sp,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                        }
                    }
                }

                if (!localError.isNullOrBlank()) {
                    Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.errorContainer, modifier = Modifier.fillMaxWidth()) {
                        Text(localError!!, color = MaterialTheme.colorScheme.onErrorContainer, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(10.dp))
                    }
                }
            }
        },
        confirmButton = {
            Button(
                shape = CircleShape,
                onClick = {
                    val cleanSite = site.trim().ifBlank { parsed?.issuer.orEmpty() }
                    if (cleanSite.isBlank()) {
                        localError = "Enter a service or issuer name."
                        return@Button
                    }
                    if (parsed == null) {
                        localError = (parseResult as? OtpAuthParseResult.Invalid)?.message
                            ?: "Enter a valid Base32 setup key or otpauth://totp URI."
                        return@Button
                    }
                    onSave(
                        VaultItem(
                            type = ItemType.LOGIN,
                            site = cleanSite,
                            username = account.trim().ifBlank { parsed.account },
                            totpSecret = secret.trim(),
                        ),
                    )
                },
            ) {
                Text("Save 2FA", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

internal fun readClipboardText(context: Context): String? = runCatching {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return null
    val clip = cm.primaryClip ?: return null
    if (clip.itemCount <= 0) return null
    clip.getItemAt(0).coerceToText(context)?.toString()
}.getOrNull()
