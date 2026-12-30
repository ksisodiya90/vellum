package dev.localvault.secure.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Pin
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.localvault.secure.clipboard.ClipboardBannerState
import dev.localvault.secure.clipboard.ToastState
import dev.localvault.secure.crypto.PasswordStrength
import dev.localvault.secure.crypto.TotpGenerator
import dev.localvault.secure.model.CardHelpers
import dev.localvault.secure.model.ItemGradient
import dev.localvault.secure.model.ItemType
import dev.localvault.secure.model.ShapePreset
import dev.localvault.secure.model.UiStyle
import dev.localvault.secure.ui.theme.ExpressiveMotion
import dev.localvault.secure.ui.theme.LocalVaultExtraColors
import dev.localvault.secure.ui.theme.LocalVaultShapes
import dev.localvault.secure.ui.theme.specularBorder
import dev.localvault.secure.ui.theme.swatch
import dev.localvault.secure.ui.theme.themedSwatch
import dev.localvault.secure.ui.theme.tintedElevation
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

fun itemTypeIcon(type: ItemType): ImageVector = when (type) {
    ItemType.CARD -> Icons.Rounded.CreditCard
    ItemType.LOGIN -> Icons.Rounded.Person
    ItemType.PIN -> Icons.Rounded.Pin
    ItemType.KEY -> Icons.Rounded.Key
    ItemType.NOTE -> Icons.Rounded.Description
}

/** Style-aware segmented list row corners (20/4dp rounded in M3 Pill, chamfer/tactical/0dp square otherwise). */
@Composable
fun segmentedRowShape(index: Int, count: Int): Shape =
    LocalVaultShapes.current.groupedRow(index, count)

@Composable
fun TypeBadge(type: ItemType, network: String = "") {
    val cs = MaterialTheme.colorScheme
    val extras = LocalVaultExtraColors.current
    val shapes = LocalVaultShapes.current
    val (shape, bg, fg) = when (type) {
        ItemType.CARD -> Triple(shapes.tileSmall, cs.primaryContainer, cs.onPrimaryContainer)
        ItemType.LOGIN -> Triple(shapes.tile, cs.secondaryContainer, cs.onSecondaryContainer)
        ItemType.PIN -> Triple(shapes.tile, extras.brandToneStart, Color.White)
        ItemType.KEY -> Triple(shapes.tileSmall, cs.tertiaryContainer, cs.onTertiaryContainer)
        ItemType.NOTE -> Triple(shapes.iconButton, extras.noteContainer, extras.onNoteContainer)
    }

    Box(
        modifier = Modifier.size(44.dp).clip(shape).background(bg).specularBorder(shape, isOnGradient = false, isDark = extras.isDark, accent = fg),
        contentAlignment = Alignment.Center,
    ) {
        if (type == ItemType.CARD) {
            Text(
                text = CardHelpers.networkBadgeText(network),
                color = fg,
                fontSize = 11.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 0.2.sp,
                maxLines = 1,
                softWrap = false,
            )
        } else {
            Icon(itemTypeIcon(type), contentDescription = null, tint = fg, modifier = Modifier.size(20.dp))
        }
    }
}

/** 48dp accessible tactile copy button with debounced checkmark morph & style-aware shape. */
@Composable
fun MorphCopyIconButton(
    contentDescription: String,
    onCopy: () -> Unit,
    modifier: Modifier = Modifier,
    onGradient: Boolean = false,
) {
    val cs = MaterialTheme.colorScheme
    val extras = LocalVaultExtraColors.current
    val shapes = LocalVaultShapes.current
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    var copied by remember { mutableStateOf(false) }
    var resetJob by remember { mutableStateOf<Job?>(null) }

    val corner by animateDpAsState(if (pressed) 12.dp else 24.dp, ExpressiveMotion.fastSpatial(), label = "mcC")
    val btnShape = if (shapes.isCircular) RoundedCornerShape(corner) else shapes.morphShape(pressed)
    val scale by animateFloatAsState(
        when {
            pressed -> 0.88f
            copied -> 1.08f
            else -> 1f
        },
        ExpressiveMotion.fastSpatial(),
        label = "mcS",
    )
    val bg by animateColorAsState(
        when {
            copied && onGradient -> extras.revealContainer
            copied -> extras.successContainer
            onGradient -> Color.White.copy(alpha = 0.22f)
            else -> cs.primaryContainer
        },
        ExpressiveMotion.fastEffects(),
        label = "mcB",
    )
    val fg by animateColorAsState(
        when {
            copied && onGradient -> extras.onRevealContainer
            copied -> extras.onSuccessContainer
            onGradient -> Color.White
            else -> cs.onPrimaryContainer
        },
        ExpressiveMotion.fastEffects(),
        label = "mcF",
    )

    Box(
        modifier = modifier
            .size(48.dp)
            .padding(4.dp)
            .scale(scale)
            .clip(btnShape)
            .background(bg)
            .then(
                if (!shapes.isCircular) Modifier.border(0.9.dp, if (onGradient) Color.White.copy(alpha = 0.35f) else cs.primary.copy(alpha = 0.35f), btnShape)
                else Modifier,
            )
            .clickable(
                interactionSource = interaction,
                indication = ripple(color = if (onGradient) Color.White else cs.primary),
                role = Role.Button,
            ) {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onCopy()
                copied = true
                resetJob?.cancel()
                resetJob = scope.launch { delay(1400); copied = false }
            },
        contentAlignment = Alignment.Center,
    ) {
        AnimatedContent(
            targetState = copied,
            transitionSpec = { (scaleIn(ExpressiveMotion.fastSpatial()) + fadeIn()) togetherWith (scaleOut() + fadeOut()) },
            label = "copyIconMorph",
        ) { isDone ->
            Icon(
                imageVector = if (isDone) Icons.Rounded.Check else Icons.Rounded.ContentCopy,
                contentDescription = contentDescription,
                tint = fg,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

/** Tactile inline copy chip with theme-aware shape, codeFont, ripple, and debounced reset. */
@Composable
fun InlineCopyChip(
    display: String,
    onCopy: () -> Unit,
    keyHint: String? = null,
    monospace: Boolean = false,
    onGradient: Boolean = false,
) {
    val cs = MaterialTheme.colorScheme
    val extras = LocalVaultExtraColors.current
    val shapes = LocalVaultShapes.current
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    var copied by remember { mutableStateOf(false) }
    var resetJob by remember { mutableStateOf<Job?>(null) }

    val corner by animateDpAsState(if (copied || pressed) 18.dp else 10.dp, ExpressiveMotion.fastSpatial(), label = "icC")
    val chipShape = if (shapes.isCircular) RoundedCornerShape(corner) else shapes.morphShape(copied || pressed)
    val scale by animateFloatAsState(if (pressed) 0.92f else if (copied) 1.04f else 1f, ExpressiveMotion.fastSpatial(), label = "icS")
    val bg by animateColorAsState(
        when {
            copied && onGradient -> extras.revealContainer
            copied -> extras.successContainer
            onGradient -> Color.White.copy(alpha = 0.20f)
            else -> cs.surfaceContainerHigh
        },
        ExpressiveMotion.fastEffects(),
        label = "icB",
    )
    val fg by animateColorAsState(
        when {
            copied && onGradient -> extras.onRevealContainer
            copied -> extras.onSuccessContainer
            onGradient -> Color.White
            else -> cs.onSurface
        },
        ExpressiveMotion.fastEffects(),
        label = "icF",
    )

    Row(
        modifier = Modifier
            .heightIn(min = 40.dp)
            .scale(scale)
            .clip(chipShape)
            .background(bg)
            .then(
                if (!shapes.isCircular) Modifier.border(0.8.dp, if (onGradient) Color.White.copy(alpha = 0.28f) else cs.outlineVariant.copy(alpha = 0.55f), chipShape)
                else Modifier,
            )
            .clickable(
                interactionSource = interaction,
                indication = ripple(color = if (onGradient) Color.White else cs.primary),
                role = Role.Button,
            ) {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onCopy()
                copied = true
                resetJob?.cancel()
                resetJob = scope.launch { delay(1400); copied = false }
            }
            .padding(horizontal = 11.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Icon(
            imageVector = if (copied) Icons.Rounded.Check else Icons.Rounded.ContentCopy,
            contentDescription = null,
            tint = fg,
            modifier = Modifier.size(13.dp),
        )
        if (!keyHint.isNullOrEmpty()) {
            Text(
                if (extras.uppercaseLabels) keyHint.uppercase() else keyHint,
                color = if (copied) fg else if (onGradient) Color.White.copy(alpha = 0.80f) else cs.onSurfaceVariant,
                style = MaterialTheme.typography.labelSmall,
                maxLines = 1,
            )
        }
        Text(
            display,
            color = fg,
            style = if (monospace) {
                MaterialTheme.typography.labelMedium.copy(fontFamily = extras.codeFont, fontWeight = FontWeight.SemiBold, fontFeatureSettings = "tnum")
            } else {
                MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold)
            },
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * Style-aware progress ring/gauge:
 * - Material 3 Pill: circular arc with rounded caps
 * - Cyber Chamfer / HUD Tactical / Console Square: clockwise perimeter frame around a square/cut-corner gauge!
 */
@Composable
fun VaultProgressRing(
    fraction: Float,
    activeColor: Color,
    trackColor: Color,
    strokeWidth: Dp = 2.6.dp,
    modifier: Modifier = Modifier,
    brush: Brush? = null,
) {
    val shapes = LocalVaultShapes.current
    Canvas(modifier = modifier) {
        val sw = strokeWidth.toPx()
        val inset = sw * 0.5f
        val frac = fraction.coerceIn(0f, 1f)
        if (shapes.isCircular) {
            if (brush != null) {
                drawArc(trackColor, 0f, 360f, false, style = Stroke(sw))
                drawArc(brush, -90f, 360f * frac, false, style = Stroke(sw, cap = StrokeCap.Round))
            } else {
                drawArc(trackColor, 0f, 360f, false, style = Stroke(sw))
                drawArc(activeColor, -90f, 360f * frac, false, style = Stroke(sw, cap = StrokeCap.Round))
            }
        } else {
            val l = inset
            val t = inset
            val r = size.width - inset
            val b = size.height - inset
            val cut = if (shapes.preset == ShapePreset.CHAMFER) (size.minDimension * 0.16f) else 0f
            val fullPath = Path().apply {
                moveTo(size.width * 0.5f, t)
                lineTo(r - cut, t)
                if (cut > 0f) lineTo(r, t + cut)
                lineTo(r, b - cut)
                if (cut > 0f) lineTo(r - cut, b)
                lineTo(l + cut, b)
                if (cut > 0f) lineTo(l, b - cut)
                lineTo(l, t + cut)
                if (cut > 0f) lineTo(l + cut, t)
                close()
            }
            drawPath(fullPath, color = trackColor, style = Stroke(width = sw, cap = StrokeCap.Square))
            if (frac > 0.005f) {
                val pm = PathMeasure()
                pm.setPath(fullPath, false)
                val seg = Path()
                pm.getSegment(0f, pm.length * frac, seg, true)
                if (brush != null) {
                    drawPath(seg, brush = brush, style = Stroke(width = sw, cap = StrokeCap.Square))
                } else {
                    drawPath(seg, color = activeColor, style = Stroke(width = sw, cap = StrokeCap.Square))
                }
            }
        }
    }
}

/** Live RFC 6238 TOTP authenticator chip with shrinking countdown gauge & theme-matched shape. */
@Composable
fun TotpLiveChip(secret: String, onGradient: Boolean = false, onCopyCode: (String) -> Unit) {
    val cs = MaterialTheme.colorScheme
    val extras = LocalVaultExtraColors.current
    val shapes = LocalVaultShapes.current
    val config = remember(secret) { TotpGenerator.parse(secret) } ?: return
    var tick by remember { mutableStateOf(System.currentTimeMillis() / 1000L) }

    LaunchedEffect(secret) {
        while (true) {
            tick = System.currentTimeMillis() / 1000L
            delay(500L)
        }
    }

    val totp = remember(config, tick) { TotpGenerator.generateForConfig(config, tick) } ?: return
    val fraction = (totp.remainingSec.toFloat() / totp.periodSec.toFloat()).coerceIn(0f, 1f)
    val urgent = totp.remainingSec <= 5
    val chipBg = when {
        urgent && onGradient -> Color(0xFFFFDAD6)
        urgent -> cs.errorContainer
        onGradient -> Color.White.copy(alpha = 0.25f)
        else -> cs.primaryContainer
    }
    val chipFg = when {
        urgent && onGradient -> Color(0xFF690005)
        urgent -> cs.onErrorContainer
        onGradient -> Color.White
        else -> cs.onPrimaryContainer
    }
    val ringColor by animateColorAsState(
        when {
            urgent && onGradient -> Color(0xFFB3261E)
            urgent -> cs.error
            onGradient -> Color.White
            else -> cs.primary
        },
        ExpressiveMotion.fastEffects(),
        label = "totpC",
    )

    Row(
        modifier = Modifier
            .heightIn(min = 40.dp)
            .clip(shapes.chip)
            .background(chipBg)
            .then(
                if (!shapes.isCircular) Modifier.border(0.8.dp, ringColor.copy(alpha = 0.45f), shapes.chip)
                else Modifier,
            )
            .clickable(role = Role.Button) { onCopyCode(totp.code) }
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        VaultProgressRing(
            fraction = fraction,
            activeColor = ringColor,
            trackColor = ringColor.copy(alpha = 0.28f),
            strokeWidth = 2.4.dp,
            modifier = Modifier.size(16.dp),
        )
        val formattedTotp = rememberScrambleText(
            target = TotpGenerator.formatCode(totp.code),
            revealed = true,
            maskedText = "",
            charset = ScrambleCharset.DIGITS,
            durationMs = 340,
            triggerKey = totp.code,
            scrambleOnFirstMount = false,
        )
        Text(
            text = formattedTotp,
            fontFamily = extras.codeFont,
            fontWeight = FontWeight.ExtraBold,
            fontSize = 12.5.sp,
            color = chipFg,
        )
        Text(
            text = "${totp.remainingSec}s",
            fontFamily = extras.codeFont,
            fontSize = 11.sp,
            color = chipFg.copy(alpha = 0.85f),
        )
    }
}

/** Connected segmented button group honoring VaultShapes (round pills in M3, chamfered/tactical/0dp square otherwise). */
@Composable
fun <T> ExpressiveSegmentedControl(
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    val extras = LocalVaultExtraColors.current
    val shapes = LocalVaultShapes.current
    Row(
        modifier = modifier.fillMaxWidth().selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(if (shapes.preset == ShapePreset.SQUARE) 0.dp else 2.dp),
    ) {
        options.forEachIndexed { index, (value, label) ->
            val isSelected = value == selected
            val interaction = remember { MutableInteractionSource() }
            val pressed by interaction.collectIsPressedAsState()
            val segShape = shapes.segmentedOption(index, options.lastIndex, isSelected, pressed)
            val bg by animateColorAsState(if (isSelected) cs.primary else cs.surfaceContainerHigh, ExpressiveMotion.fastEffects(), label = "sgB")
            val fg by animateColorAsState(if (isSelected) cs.onPrimary else cs.onSurfaceVariant, ExpressiveMotion.fastEffects(), label = "sgF")

            Box(
                modifier = Modifier
                    .weight(if (isSelected) 1.08f else 1f)
                    .height(48.dp)
                    .clip(segShape)
                    .background(bg)
                    .then(
                        if (!shapes.isCircular) {
                            Modifier.border(
                                width = if (isSelected) 1.2.dp else 0.75.dp,
                                color = if (isSelected) cs.primary else cs.outlineVariant.copy(alpha = 0.55f),
                                shape = segShape,
                            )
                        } else Modifier,
                    )
                    .selectable(
                        selected = isSelected,
                        onClick = { onSelect(value) },
                        interactionSource = interaction,
                        indication = ripple(),
                        role = Role.RadioButton,
                    )
                    .padding(horizontal = if (options.size >= 5) 3.dp else 6.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    if (extras.uppercaseLabels && options.size <= 3) label.uppercase() else label,
                    color = fg,
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontSize = if (options.size >= 5) 11.5.sp else 12.5.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/**
 * Style-aware toggle switch:
 * - Material 3 Pill: native Material 3 circular pill Switch
 * - Cyber Chamfer / HUD Tactical / Console Square: crisp hardware square/chamfered switch (zero circles!)
 */
@Composable
fun VaultSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    enabled: Boolean = true,
) {
    val cs = MaterialTheme.colorScheme
    val extras = LocalVaultExtraColors.current
    val shapes = LocalVaultShapes.current
    if (shapes.isCircular) {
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
        return
    }
    val thumbOffset by animateDpAsState(if (checked) 24.dp else 3.dp, ExpressiveMotion.fastSpatial(), label = "vsX")
    val trackBg by animateColorAsState(
        when {
            !enabled -> cs.surfaceContainerHighest.copy(alpha = 0.5f)
            checked -> cs.primary.copy(alpha = if (extras.isDark) 0.28f else 0.18f)
            else -> cs.surfaceContainerHigh
        },
        ExpressiveMotion.fastEffects(),
        label = "vsBg",
    )
    val trackBorder by animateColorAsState(
        when {
            !enabled -> cs.outlineVariant.copy(alpha = 0.4f)
            checked -> cs.primary
            else -> cs.outlineVariant
        },
        ExpressiveMotion.fastEffects(),
        label = "vsBd",
    )
    val thumbBg by animateColorAsState(
        when {
            !enabled -> cs.onSurface.copy(alpha = 0.35f)
            checked -> cs.primary
            else -> cs.onSurfaceVariant
        },
        ExpressiveMotion.fastEffects(),
        label = "vsTh",
    )
    val trackShape = shapes.badge
    val thumbShape = shapes.indicator

    Box(
        modifier = Modifier
            .size(width = 50.dp, height = 48.dp)
            .clickable(
                enabled = enabled,
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Switch,
            ) { onCheckedChange(!checked) }
            .semantics { contentDescription = if (checked) "On" else "Off" },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(width = 48.dp, height = 26.dp)
                .clip(trackShape)
                .background(trackBg)
                .border(1.25.dp, trackBorder, trackShape),
            contentAlignment = Alignment.CenterStart,
        ) {
            Box(
                modifier = Modifier
                    .padding(start = thumbOffset)
                    .size(width = 20.dp, height = 20.dp)
                    .clip(thumbShape)
                    .background(thumbBg),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (checked) Icons.Rounded.Check else Icons.Rounded.Close,
                    contentDescription = null,
                    tint = if (checked) cs.onPrimary else cs.surface,
                    modifier = Modifier.size(13.dp),
                )
            }
        }
    }
}

/** Style-aware selectable chip replacing raw rounded M3 FilterChip. */
@Composable
fun VaultFilterPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    val extras = LocalVaultExtraColors.current
    val shapes = LocalVaultShapes.current
    val bg by animateColorAsState(if (selected) cs.primaryContainer else cs.surfaceContainerLow, ExpressiveMotion.fastEffects(), label = "vfpB")
    val fg by animateColorAsState(if (selected) cs.onPrimaryContainer else cs.onSurfaceVariant, ExpressiveMotion.fastEffects(), label = "vfpF")
    val borderCol = if (selected) cs.primary else cs.outlineVariant.copy(alpha = 0.55f)
    Row(
        modifier = modifier
            .heightIn(min = 38.dp)
            .clip(shapes.chip)
            .background(bg)
            .border(if (selected) 1.4.dp else 0.9.dp, borderCol, shapes.chip)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        if (selected) {
            Icon(Icons.Rounded.Check, contentDescription = null, tint = fg, modifier = Modifier.size(14.dp))
        }
        Text(
            text = if (extras.uppercaseLabels) label.uppercase() else label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = fg,
            maxLines = 1,
        )
    }
}

/** Fixed 4-bar strength meter mapping score 0..3 -> 1..4 bars cleanly using VaultShapes.indicator. */
@Composable
fun StrengthMeterBar(strength: PasswordStrength) {
    val cs = MaterialTheme.colorScheme
    val extras = LocalVaultExtraColors.current
    val shapes = LocalVaultShapes.current
    val activeColor = when (strength.score) {
        0 -> cs.error
        1 -> extras.warning
        2 -> cs.primary
        else -> extras.success
    }
    val filledCount = if (strength.entropyBits <= 0) 0 else (strength.score + 1).coerceIn(1, 4)

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            repeat(4) { idx ->
                val barColor by animateColorAsState(
                    if (idx < filledCount) activeColor else cs.surfaceContainerHighest,
                    ExpressiveMotion.fastEffects(),
                    label = "sm$idx",
                )
                Box(modifier = Modifier.weight(1f).height(if (shapes.isCircular) 6.dp else 7.dp).clip(shapes.indicator).background(barColor))
            }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(
                text = if (strength.entropyBits == 0) "Enter passphrase" else strength.label,
                style = MaterialTheme.typography.labelMedium,
                color = if (strength.entropyBits == 0) cs.onSurfaceVariant else activeColor,
            )
            if (strength.entropyBits > 0) {
                Text(
                    text = "~${strength.entropyBits} bits",
                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = extras.codeFont, fontFeatureSettings = "tnum"),
                    color = cs.onSurfaceVariant,
                )
            }
        }
    }
}

/** Live visual card mini-preview honoring VaultShapes, themedSwatch, CardSurfacePattern, and codeFont. */
@Composable
fun CardMiniPreview(
    nickname: String,
    network: String,
    number: String,
    expiry: String,
    holderName: String,
    revealed: Boolean,
    gradient: ItemGradient? = null,
    bankKey: String = "",
    cardTier: String = "",
    onToggleReveal: () -> Unit,
) {
    val issuerLabel = remember(bankKey) {
        dev.localvault.secure.model.CardBranding.displayIssuerName(bankKey)
    }
    val extras = LocalVaultExtraColors.current
    val shapes = LocalVaultShapes.current
    val (rawC1, rawC2) = if (gradient != null) {
        val sw = gradient.themedSwatch()
        sw.start to sw.end
    } else {
        when (network.lowercase(java.util.Locale.ROOT)) {
            "credit" -> extras.brandStart to extras.brandEnd
            "debit" -> extras.brandToneStart to extras.brandEnd
            "prepaid" -> extras.accentStart to extras.accentEnd
            "virtual" -> extras.brandStart to extras.brandToneEnd
            else -> extras.brandToneStart to extras.brandToneEnd
        }
    }
    val c1 by animateColorAsState(rawC1, ExpressiveMotion.defaultEffects(), label = "cmpC1")
    val c2 by animateColorAsState(rawC2, ExpressiveMotion.defaultEffects(), label = "cmpC2")

    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.97f else 1f, ExpressiveMotion.fastSpatial(), label = "cmpS")

    val digits = CardHelpers.digitsOnly(number)
    val displayNumber = when {
        digits.isEmpty() -> "••••  ••••  ••••  ••••"
        revealed -> CardHelpers.formatCardFours(digits)
        digits.length > 4 -> "••••  ••••  ••••  ${digits.takeLast(4)}"
        else -> digits
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .scale(scale)
            .aspectRatio(1.64f)
            .clip(shapes.card)
            .background(Brush.linearGradient(listOf(c1, c2)))
            .specularBorder(shapes.card, isOnGradient = true)
            .clickable(interactionSource = interaction, indication = ripple(color = Color.White), onClick = onToggleReveal),
    ) {
        CardSurfacePattern(modifier = Modifier.matchParentSize())
        Column(modifier = Modifier.fillMaxSize().padding(18.dp), verticalArrangement = Arrangement.SpaceBetween) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Top) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (issuerLabel.isNotBlank()) {
                        IssuerMonogramBadge(issuer = issuerLabel, size = 36.dp, corner = 10.dp)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = nickname.ifBlank { issuerLabel.ifBlank { "New card" } },
                            color = Color.White,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (issuerLabel.isNotBlank()) {
                            Text(
                                text = issuerLabel,
                                color = Color.White.copy(alpha = 0.80f),
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
                Spacer(Modifier.width(8.dp))
                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    CardTypeBadge(cardType = network, digits = digits, compact = false)
                    CardTierPill(tierKey = cardTier)
                }
            }

            // EMV chip accent with crisp contact lines
            Box(
                modifier = Modifier
                    .size(width = 40.dp, height = 28.dp)
                    .clip(shapes.tileSmall)
                    .background(Brush.linearGradient(listOf(Color(0xFFFAD97B), Color(0xFFD9A33A)))),
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val lineCol = Color(0xFF9C6D16).copy(alpha = 0.45f)
                    drawLine(lineCol, Offset(0f, size.height * 0.36f), Offset(size.width, size.height * 0.36f), strokeWidth = 1.dp.toPx())
                    drawLine(lineCol, Offset(0f, size.height * 0.64f), Offset(size.width, size.height * 0.64f), strokeWidth = 1.dp.toPx())
                    drawLine(lineCol, Offset(size.width * 0.34f, 0f), Offset(size.width * 0.34f, size.height), strokeWidth = 1.dp.toPx())
                    drawLine(lineCol, Offset(size.width * 0.66f, 0f), Offset(size.width * 0.66f, size.height), strokeWidth = 1.dp.toPx())
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = displayNumber,
                    color = Color.White,
                    fontFamily = extras.codeFont,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                    letterSpacing = 1.sp,
                    maxLines = 1,
                )
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Bottom) {
                    Text(
                        text = holderName.ifBlank { "CARDHOLDER" }.uppercase(),
                        color = Color.White.copy(alpha = 0.88f),
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(12.dp))
                    Text(
                        text = CardHelpers.normalizeExpiry(expiry).ifBlank { expiry.ifBlank { "MM/YY" } },
                        color = Color.White,
                        fontFamily = extras.codeFont,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                    )
                }
            }
        }
    }
}

@Composable
fun ClipboardCountdownPill(state: ClipboardBannerState, onClearNow: () -> Unit) {
    val extras = LocalVaultExtraColors.current
    val shapes = LocalVaultShapes.current
    Surface(
        shape = shapes.panel,
        color = extras.successContainer,
        contentColor = extras.onSuccessContainer,
        modifier = Modifier
            .fillMaxWidth()
            .tintedElevation(if (extras.isDark) 0.dp else 4.dp, shapes.panel, extras.success, ambientAlpha = 0.14f, spotAlpha = 0.20f)
            .specularBorder(shapes.panel, isOnGradient = false, isDark = extras.isDark, accent = extras.success),
    ) {
        Row(
            modifier = Modifier.padding(start = 16.dp, end = 8.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.Schedule, contentDescription = null, modifier = Modifier.size(16.dp))
                Text(
                    "Clipboard clears in ${state.remainingSec}s",
                    style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                )
            }
            TextButton(
                onClick = onClearNow,
                shape = shapes.button,
                contentPadding = PaddingValues(horizontal = 12.dp),
                colors = ButtonDefaults.textButtonColors(contentColor = extras.onSuccessContainer),
            ) { Text("Clear", fontWeight = FontWeight.Bold) }
        }
    }
}

@Composable
fun VaultSnackbarBanner(toast: ToastState, modifier: Modifier = Modifier) {
    val cs = MaterialTheme.colorScheme
    val shapes = LocalVaultShapes.current
    val extras = LocalVaultExtraColors.current
    val progress = remember(toast.id) { Animatable(1f) }
    LaunchedEffect(toast.id, toast.progressDurationMs) {
        if (toast.progressDurationMs > 0L) {
            progress.snapTo(1f)
            progress.animateTo(0f, tween(toast.progressDurationMs.toInt(), easing = LinearEasing))
        }
    }

    val titleLower = toast.title.lowercase()
    val (statusIcon, statusTint) = when {
        listOf("copied", "saved", "exported", "added", "imported", "merged", "updated", "restored", "cleared").any { it in titleLower } ->
            Icons.Rounded.CheckCircle to if (extras.useThemeSyncedCards) cs.primary else Color(0xFF7DE8A8)
        listOf("lock", "biometric", "pin", "verified", "encrypt").any { it in titleLower } ->
            Icons.Rounded.Lock to cs.inversePrimary
        listOf("error", "fail", "invalid", "unavailable", "no 2fa", "denied", "blocked", "warning").any { it in titleLower } ->
            Icons.Rounded.Warning to if (extras.useThemeSyncedCards) cs.tertiary else Color(0xFFFFCF70)
        else -> Icons.Rounded.Info to cs.inversePrimary
    }

    val shape = shapes.cardCompact
    Surface(
        shape = shape,
        color = cs.inverseSurface,
        contentColor = cs.inverseOnSurface,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .tintedElevation(10.dp, shape, cs.primary, ambientAlpha = 0.22f, spotAlpha = 0.30f)
            .specularBorder(shape, isOnGradient = true),
    ) {
        Column {
            Row(
                modifier = Modifier.fillMaxWidth().padding(start = 12.dp, end = 8.dp, top = 12.dp, bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(shapes.iconButton)
                        .background(statusTint.copy(alpha = 0.18f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(statusIcon, contentDescription = null, tint = statusTint, modifier = Modifier.size(18.dp))
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(toast.title, style = MaterialTheme.typography.labelLarge, color = cs.inverseOnSurface)
                    if (toast.subtitle.isNotEmpty()) {
                        Spacer(Modifier.height(2.dp))
                        Text(
                            toast.subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = cs.inverseOnSurface.copy(alpha = 0.85f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                if (toast.actionLabel != null && toast.onAction != null) {
                    TextButton(
                        onClick = toast.onAction,
                        shape = shapes.button,
                        colors = ButtonDefaults.textButtonColors(contentColor = cs.inversePrimary),
                    ) { Text(toast.actionLabel, fontWeight = FontWeight.Bold) }
                }
            }
            if (toast.progressDurationMs > 0L) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .graphicsLayer {
                            scaleX = progress.value
                            transformOrigin = TransformOrigin(0f, 0.5f)
                        }
                        .background(statusTint),
                )
            }
        }
    }
}

/** Applies FLAG_SECURE (when enabled or forced), setHideOverlayWindows (API 31+), autofill exclusion, and tapjacking protection to dialog/sheet windows. */
@Composable
fun SecureDialogWindow(blockScreenshots: Boolean, forceSecure: Boolean = false) {
    val view = androidx.compose.ui.platform.LocalView.current
    androidx.compose.runtime.SideEffect {
        val root = view.rootView
        root.filterTouchesWhenObscured = true
        root.importantForAutofill = android.view.View.IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS
        val window = (view.parent as? androidx.compose.ui.window.DialogWindowProvider)?.window
        if (window != null) {
            window.decorView.filterTouchesWhenObscured = true
            window.decorView.importantForAutofill = android.view.View.IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
                runCatching { window.setHideOverlayWindows(true) }
            }
            if (blockScreenshots || forceSecure) {
                window.addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE)
            } else {
                window.clearFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE)
            }
        }
    }
}

/** Theme-aware gradient icon tile used across headers, settings, and backup cards. */
@Composable
fun VibrantIconTile(
    icon: ImageVector,
    startColor: Color,
    endColor: Color,
    size: Dp = 40.dp,
    corner: Dp = 13.dp,
    modifier: Modifier = Modifier,
) {
    val shapes = LocalVaultShapes.current
    val tileShape = if (shapes.isCircular) RoundedCornerShape(corner) else shapes.tile
    Box(
        modifier = modifier
            .size(size)
            .clip(tileShape)
            .background(Brush.linearGradient(listOf(startColor, endColor)))
            .specularBorder(tileShape, isOnGradient = true),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(size * 0.52f),
        )
    }
}

/** Interactive gradient swatch picker honoring VaultShapes and themedSwatch. */
@Composable
fun GradientSwatchPicker(
    selectedKey: String,
    resolvedAuto: ItemGradient,
    onSelectKey: (String) -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val extras = LocalVaultExtraColors.current
    val shapes = LocalVaultShapes.current
    val swShape = shapes.iconButton
    val haptics = LocalHapticFeedback.current
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Card color", style = MaterialTheme.typography.labelLarge, color = cs.onSurface)
            Text(
                text = if (extras.useThemeSyncedCards) "Theme-synced" else (ItemGradient.fromKey(selectedKey)?.label ?: "Auto (${resolvedAuto.label})"),
                style = MaterialTheme.typography.labelMedium,
                color = cs.primary,
            )
        }
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(vertical = 2.dp),
        ) {
            item(key = "auto") {
                val isAuto = selectedKey.isBlank()
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(swShape)
                        .background(
                            if (extras.useThemeSyncedCards) {
                                Brush.linearGradient(listOf(extras.brandStart, extras.brandToneEnd, extras.accentStart))
                            } else {
                                Brush.sweepGradient(
                                    listOf(Color(0xFF0E88A8), Color(0xFF6B5CE0), Color(0xFFC23676), Color(0xFFC96F0A), Color(0xFF13866B), Color(0xFF0E88A8)),
                                )
                            },
                        )
                        .border(if (isAuto) 3.dp else 0.dp, if (isAuto) cs.onSurface else Color.Transparent, swShape)
                        .clickable {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSelectKey("")
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier = Modifier.size(30.dp).clip(swShape).background(Color.Black.copy(alpha = 0.28f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = "Auto color", tint = Color.White, modifier = Modifier.size(16.dp))
                    }
                }
            }
            items(ItemGradient.entries, key = { it.key }) { preset ->
                val isSelected = selectedKey.equals(preset.key, ignoreCase = true)
                val sw = preset.themedSwatch()
                val scale by animateFloatAsState(if (isSelected) 1.08f else 1f, ExpressiveMotion.fastSpatial(), label = "sw_${preset.key}")
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .scale(scale)
                        .clip(swShape)
                        .background(Brush.linearGradient(listOf(sw.start, sw.end)))
                        .border(if (isSelected) 3.dp else 0.dp, if (isSelected) cs.onSurface else Color.Transparent, swShape)
                        .clickable {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSelectKey(preset.key)
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    if (isSelected) {
                        Icon(Icons.Rounded.Check, contentDescription = preset.label, tint = Color.White, modifier = Modifier.size(20.dp))
                    }
                }
            }
        }
    }
}

/** Compact live gradient preview strip used inside EditorSheet for Logins, Keys, and Notes. */
@Composable
fun ItemGradientPreviewBanner(
    title: String,
    subtitle: String,
    icon: ImageVector,
    gradient: ItemGradient,
) {
    val shapes = LocalVaultShapes.current
    val sw = gradient.themedSwatch()
    val c1 by animateColorAsState(sw.start, ExpressiveMotion.defaultEffects(), label = "pb1")
    val c2 by animateColorAsState(sw.end, ExpressiveMotion.defaultEffects(), label = "pb2")
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shapes.cardCompact)
            .background(Brush.linearGradient(listOf(c1, c2)))
            .specularBorder(shapes.cardCompact, isOnGradient = true),
    ) {
        CardSurfacePattern(modifier = Modifier.matchParentSize(), doubleCorner = false)
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier.size(42.dp).clip(shapes.iconButton).background(Color.White.copy(alpha = 0.24f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(22.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(title, color = Color.White, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (subtitle.isNotBlank()) {
                    Text(subtitle, color = Color.White.copy(alpha = 0.86f), style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

/** In-app Vellum icon adapting shape and frame palette to the active theme with playful spring bounce. */
@Composable
fun VellumAppIcon(
    size: Dp = 44.dp,
    cornerRadius: Dp = 14.dp,
    contentDescription: String? = "Vellum",
    interactiveBounce: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val extras = LocalVaultExtraColors.current
    val shapes = LocalVaultShapes.current
    val iconShape = if (shapes.isCircular) RoundedCornerShape(cornerRadius) else shapes.tile
    val frameColors = if (extras.uiStyle == UiStyle.EXPRESSIVE && !extras.useThemeSyncedCards) {
        listOf(Color(0xFF1A4D5A), Color(0xFF0E2F39))
    } else {
        listOf(extras.brandStart, extras.brandEnd)
    }
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val bounce = remember { Animatable(1f) }
    val tilt = remember { Animatable(0f) }

    Box(
        modifier = modifier
            .size(size)
            .graphicsLayer {
                scaleX = bounce.value
                scaleY = bounce.value
                rotationZ = tilt.value
            }
            .clip(iconShape)
            .background(Brush.verticalGradient(frameColors))
            .specularBorder(iconShape, isOnGradient = true)
            .then(
                if (interactiveBounce) {
                    Modifier.clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                    ) {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        scope.launch {
                            launch {
                                bounce.snapTo(0.86f)
                                bounce.animateTo(1f, ExpressiveMotion.fastSpatial())
                            }
                            tilt.animateTo(-7f, tween(70))
                            tilt.animateTo(6f, tween(80))
                            tilt.animateTo(0f, ExpressiveMotion.fastSpatial())
                        }
                    }
                } else Modifier,
            ),
        contentAlignment = Alignment.Center,
    ) {
        androidx.compose.foundation.Image(
            painter = androidx.compose.ui.res.painterResource(id = dev.localvault.secure.R.drawable.ic_vellum_mark),
            contentDescription = contentDescription,
            modifier = Modifier.size(size * 0.78f),
        )
    }
}
