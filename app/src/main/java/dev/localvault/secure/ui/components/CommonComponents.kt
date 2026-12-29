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
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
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
import dev.localvault.secure.ui.theme.ExpressiveMotion
import dev.localvault.secure.ui.theme.LocalVaultExtraColors
import dev.localvault.secure.ui.theme.specularBorder
import dev.localvault.secure.ui.theme.swatch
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

/** Strict 4dp-grid segmented list corners: 20dp outer, 4dp inner seam. */
fun segmentedRowShape(index: Int, count: Int): Shape {
    val top = if (index == 0) 20.dp else 4.dp
    val bottom = if (index == count - 1) 20.dp else 4.dp
    return RoundedCornerShape(topStart = top, topEnd = top, bottomEnd = bottom, bottomStart = bottom)
}

@Composable
fun TypeBadge(type: ItemType, network: String = "") {
    val cs = MaterialTheme.colorScheme
    val extras = LocalVaultExtraColors.current
    val (shape, bg, fg) = when (type) {
        ItemType.CARD -> Triple(RoundedCornerShape(12.dp), cs.primaryContainer, cs.onPrimaryContainer)
        ItemType.LOGIN -> Triple(RoundedCornerShape(16.dp), cs.secondaryContainer, cs.onSecondaryContainer)
        ItemType.PIN -> Triple(RoundedCornerShape(14.dp), Color(0xFF212D7D), Color.White)
        ItemType.KEY -> Triple(RoundedCornerShape(topStart = 16.dp, topEnd = 4.dp, bottomEnd = 16.dp, bottomStart = 4.dp), cs.tertiaryContainer, cs.onTertiaryContainer)
        ItemType.NOTE -> Triple(CircleShape, extras.noteContainer, extras.onNoteContainer)
    }

    Box(
        modifier = Modifier.size(44.dp).clip(shape).background(bg),
        contentAlignment = Alignment.Center,
    ) {
        if (type == ItemType.CARD) {
            Text(
                text = CardHelpers.networkBadgeText(network),
                color = fg,
                fontSize = 10.sp,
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

/** 48dp accessible tactile copy button with debounced checkmark morph & frosted gradient mode. */
@Composable
fun MorphCopyIconButton(
    contentDescription: String,
    onCopy: () -> Unit,
    modifier: Modifier = Modifier,
    onGradient: Boolean = false,
) {
    val cs = MaterialTheme.colorScheme
    val extras = LocalVaultExtraColors.current
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    var copied by remember { mutableStateOf(false) }
    var resetJob by remember { mutableStateOf<Job?>(null) }

    val corner by animateDpAsState(if (pressed) 12.dp else 24.dp, ExpressiveMotion.fastSpatial(), label = "mcC")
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
            .clip(RoundedCornerShape(corner))
            .background(bg)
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

/** Tactile inline copy chip with frosted gradient mode, ripple, semantics, and debounced reset. */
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
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    var copied by remember { mutableStateOf(false) }
    var resetJob by remember { mutableStateOf<Job?>(null) }

    val corner by animateDpAsState(if (copied || pressed) 18.dp else 10.dp, ExpressiveMotion.fastSpatial(), label = "icC")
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
            .heightIn(min = 36.dp)
            .scale(scale)
            .clip(RoundedCornerShape(corner))
            .background(bg)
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
                keyHint,
                color = if (copied) fg else if (onGradient) Color.White.copy(alpha = 0.80f) else cs.onSurfaceVariant,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
            )
        }
        Text(
            display,
            color = fg,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            fontFamily = if (monospace) FontFamily.Monospace else FontFamily.SansSerif,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** Live RFC 6238 TOTP authenticator chip with shrinking circular countdown ring & frosted gradient mode. */
@Composable
fun TotpLiveChip(secret: String, onGradient: Boolean = false, onCopyCode: (String) -> Unit) {
    val cs = MaterialTheme.colorScheme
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
            .heightIn(min = 36.dp)
            .clip(CircleShape)
            .background(chipBg)
            .clickable(role = Role.Button) { onCopyCode(totp.code) }
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(modifier = Modifier.size(16.dp), contentAlignment = Alignment.Center) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawArc(
                    color = ringColor.copy(alpha = 0.28f),
                    startAngle = 0f,
                    sweepAngle = 360f,
                    useCenter = false,
                    style = Stroke(width = 2.4.dp.toPx()),
                )
                drawArc(
                    color = ringColor,
                    startAngle = -90f,
                    sweepAngle = 360f * fraction,
                    useCenter = false,
                    style = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round),
                )
            }
        }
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
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.ExtraBold,
            fontSize = 12.5.sp,
            color = chipFg,
        )
        Text(
            text = "${totp.remainingSec}s",
            fontFamily = FontFamily.Monospace,
            fontSize = 11.sp,
            color = chipFg.copy(alpha = 0.85f),
        )
    }
}

/** Connected M3 Expressive button group (48dp height, press morph, selectableGroup semantics). */
@Composable
fun <T> ExpressiveSegmentedControl(
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    Row(
        modifier = modifier.fillMaxWidth().selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        options.forEachIndexed { index, (value, label) ->
            val isSelected = value == selected
            val interaction = remember { MutableInteractionSource() }
            val pressed by interaction.collectIsPressedAsState()
            val startR by animateDpAsState(
                when {
                    pressed -> 12.dp
                    isSelected -> 24.dp
                    index == 0 -> 24.dp
                    else -> 8.dp
                },
                ExpressiveMotion.fastSpatial(),
                label = "sgS",
            )
            val endR by animateDpAsState(
                when {
                    pressed -> 12.dp
                    isSelected -> 24.dp
                    index == options.lastIndex -> 24.dp
                    else -> 8.dp
                },
                ExpressiveMotion.fastSpatial(),
                label = "sgE",
            )
            val bg by animateColorAsState(if (isSelected) cs.primary else cs.surfaceContainerHigh, ExpressiveMotion.fastEffects(), label = "sgB")
            val fg by animateColorAsState(if (isSelected) cs.onPrimary else cs.onSurfaceVariant, ExpressiveMotion.fastEffects(), label = "sgF")

            Box(
                modifier = Modifier
                    .weight(if (isSelected) 1.08f else 1f)
                    .height(48.dp)
                    .clip(RoundedCornerShape(topStart = startR, bottomStart = startR, topEnd = endR, bottomEnd = endR))
                    .background(bg)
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
                    label,
                    color = fg,
                    fontSize = if (options.size >= 5) 11.5.sp else 13.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/** Fixed 4-bar strength meter mapping score 0..3 -> 1..4 bars cleanly. */
@Composable
fun StrengthMeterBar(strength: PasswordStrength) {
    val cs = MaterialTheme.colorScheme
    val extras = LocalVaultExtraColors.current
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
                Box(modifier = Modifier.weight(1f).height(6.dp).clip(CircleShape).background(barColor))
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
                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = FontFamily.Monospace, fontFeatureSettings = "tnum"),
                    color = cs.onSurfaceVariant,
                )
            }
        }
    }
}

/** Live visual card mini-preview with animated gradient, EMV chip detail, and playful translucent sheen. */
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
    val (rawC1, rawC2) = if (gradient != null) {
        val sw = gradient.swatch()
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
            .clip(RoundedCornerShape(24.dp))
            .background(Brush.linearGradient(listOf(c1, c2)))
            .clickable(interactionSource = interaction, indication = ripple(color = Color.White), onClick = onToggleReveal),
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            drawCircle(Color.White.copy(alpha = 0.11f), radius = size.height * 0.56f, center = Offset(size.width * 0.92f, size.height * 0.12f))
            drawCircle(Color.White.copy(alpha = 0.07f), radius = size.height * 0.42f, center = Offset(size.width * 0.12f, size.height * 0.96f))
        }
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
                    .clip(RoundedCornerShape(6.dp))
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
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                    letterSpacing = 1.sp,
                    maxLines = 1,
                )
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Bottom) {
                    Text(
                        text = holderName.ifBlank { "CARDHOLDER" }.uppercase(),
                        color = Color.White.copy(alpha = 0.88f),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(12.dp))
                    Text(
                        text = CardHelpers.normalizeExpiry(expiry).ifBlank { expiry.ifBlank { "MM/YY" } },
                        color = Color.White,
                        fontFamily = FontFamily.Monospace,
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
    Surface(
        shape = CircleShape,
        color = extras.successContainer,
        contentColor = extras.onSuccessContainer,
        modifier = Modifier
            .fillMaxWidth()
            .tintedElevation(if (extras.isDark) 0.dp else 4.dp, CircleShape, extras.success, ambientAlpha = 0.14f, spotAlpha = 0.20f)
            .specularBorder(CircleShape, isOnGradient = false, isDark = extras.isDark, accent = extras.success),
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
                contentPadding = PaddingValues(horizontal = 12.dp),
                colors = ButtonDefaults.textButtonColors(contentColor = extras.onSuccessContainer),
            ) { Text("Clear", fontWeight = FontWeight.Bold) }
        }
    }
}

@Composable
fun VaultSnackbarBanner(toast: ToastState, modifier: Modifier = Modifier) {
    val cs = MaterialTheme.colorScheme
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
            Icons.Rounded.CheckCircle to Color(0xFF7DE8A8)
        listOf("lock", "biometric", "pin", "verified", "encrypt").any { it in titleLower } ->
            Icons.Rounded.Lock to cs.inversePrimary
        listOf("error", "fail", "invalid", "unavailable", "no 2fa", "denied", "blocked", "warning").any { it in titleLower } ->
            Icons.Rounded.Warning to Color(0xFFFFCF70)
        else -> Icons.Rounded.Info to cs.inversePrimary
    }

    val shape = RoundedCornerShape(18.dp)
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
                        .clip(CircleShape)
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

/** Vibrant rounded gradient icon tile used across headers, settings, and backup cards. */
@Composable
fun VibrantIconTile(
    icon: ImageVector,
    startColor: Color,
    endColor: Color,
    size: Dp = 40.dp,
    corner: Dp = 13.dp,
    modifier: Modifier = Modifier,
) {
    val tileShape = RoundedCornerShape(corner)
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

/** Interactive playful gradient swatch picker for customizing every card, login, key, or note. */
@Composable
fun GradientSwatchPicker(
    selectedKey: String,
    resolvedAuto: ItemGradient,
    onSelectKey: (String) -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val haptics = LocalHapticFeedback.current
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Card color", style = MaterialTheme.typography.labelLarge, color = cs.onSurface)
            Text(
                text = ItemGradient.fromKey(selectedKey)?.label ?: "Auto (${resolvedAuto.label})",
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
                        .clip(CircleShape)
                        .background(
                            Brush.sweepGradient(
                                listOf(Color(0xFF0E88A8), Color(0xFF6B5CE0), Color(0xFFC23676), Color(0xFFC96F0A), Color(0xFF13866B), Color(0xFF0E88A8)),
                            ),
                        )
                        .border(if (isAuto) 3.dp else 0.dp, if (isAuto) cs.onSurface else Color.Transparent, CircleShape)
                        .clickable {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSelectKey("")
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier = Modifier.size(30.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.28f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = "Auto color", tint = Color.White, modifier = Modifier.size(16.dp))
                    }
                }
            }
            items(ItemGradient.entries, key = { it.key }) { preset ->
                val isSelected = selectedKey.equals(preset.key, ignoreCase = true)
                val sw = preset.swatch()
                val scale by animateFloatAsState(if (isSelected) 1.08f else 1f, ExpressiveMotion.fastSpatial(), label = "sw_${preset.key}")
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .scale(scale)
                        .clip(CircleShape)
                        .background(Brush.linearGradient(listOf(sw.start, sw.end)))
                        .border(if (isSelected) 3.dp else 0.dp, if (isSelected) cs.onSurface else Color.Transparent, CircleShape)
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
    val sw = gradient.swatch()
    val c1 by animateColorAsState(sw.start, ExpressiveMotion.defaultEffects(), label = "pb1")
    val c2 by animateColorAsState(sw.end, ExpressiveMotion.defaultEffects(), label = "pb2")
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(Brush.linearGradient(listOf(c1, c2))),
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            drawCircle(Color.White.copy(alpha = 0.12f), radius = size.height * 0.9f, center = Offset(size.width * 0.92f, size.height * 0.2f))
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier.size(42.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.24f)),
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

/** In-app Vellum icon with subtle playful tap-to-bounce spring wiggle. */
@Composable
fun VellumAppIcon(
    size: Dp = 44.dp,
    cornerRadius: Dp = 14.dp,
    contentDescription: String? = "Vellum",
    interactiveBounce: Boolean = true,
    modifier: Modifier = Modifier,
) {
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
            .clip(RoundedCornerShape(cornerRadius))
            .background(Brush.verticalGradient(listOf(Color(0xFF1A4D5A), Color(0xFF0E2F39))))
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
