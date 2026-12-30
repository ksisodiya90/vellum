package dev.localvault.secure.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.localvault.secure.model.BackdropPreset
import dev.localvault.secure.model.ShapePreset
import dev.localvault.secure.model.UiStyle
import dev.localvault.secure.ui.theme.ExpressiveMotion
import dev.localvault.secure.ui.theme.LocalVaultExtraColors
import dev.localvault.secure.ui.theme.LocalVaultShapes
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Context-aware ambient color palettes for Vellum's living aurora backdrop. */
enum class AuroraMood {
    AUTH,
    VAULT,
    CARDS,
    PINS,
    LOGINS,
    TWO_FA,
    MORE,
    KEYS,
    NOTES,
    PINNED,
    GENERATOR,
    SECURITY,
    BACKUP,
}

@Immutable
private data class AuroraPalette(
    val orbA: Color,
    val orbB: Color,
    val orbC: Color,
    val orbD: Color,
)

/**
 * Theme-harmonized mood shifts anchored strictly in the active MaterialTheme palette
 * (60/30/10 rule: zero clashing rainbow hues behind Ocean/Cobalt/Terracotta/Sage/Material You).
 */
@Composable
private fun rememberMoodPalette(mood: AuroraMood): AuroraPalette {
    val cs = MaterialTheme.colorScheme
    val extras = LocalVaultExtraColors.current
    val p = cs.primary
    val s = cs.secondary
    val t = cs.tertiary
    val b = extras.brandEnd
    return when (mood) {
        AuroraMood.AUTH, AuroraMood.VAULT -> AuroraPalette(p, s, b, t)
        AuroraMood.CARDS -> AuroraPalette(p, b, s, p)
        AuroraMood.PINS -> AuroraPalette(s, p, b, s)
        AuroraMood.LOGINS -> AuroraPalette(b, s, p, t)
        AuroraMood.TWO_FA -> AuroraPalette(extras.success, p, b, s)
        AuroraMood.MORE -> AuroraPalette(t, s, p, b)
        AuroraMood.KEYS -> AuroraPalette(t, p, s, b)
        AuroraMood.NOTES -> AuroraPalette(extras.success, s, p, b)
        AuroraMood.PINNED -> AuroraPalette(t, b, p, s)
        AuroraMood.GENERATOR -> AuroraPalette(p, t, b, s)
        AuroraMood.SECURITY -> AuroraPalette(extras.success, b, p, s)
        AuroraMood.BACKUP -> AuroraPalette(b, p, s, extras.success)
    }
}

private val BOKEH_SEEDS = arrayOf(
    floatArrayOf(0.22f, 0.34f, 22f, 1.0f),
    floatArrayOf(0.78f, 0.42f, 16f, 2.1f),
    floatArrayOf(0.46f, 0.16f, 14f, 3.2f),
    floatArrayOf(0.12f, 0.60f, 18f, 4.4f),
    floatArrayOf(0.86f, 0.68f, 20f, 5.0f),
    floatArrayOf(0.58f, 0.88f, 15f, 0.6f),
)

/**
 * Silky-smooth GPU draw-phase animated backdrop switching automatically across all 4 UI styles:
 * - EXPRESSIVE: living radial aurora orbs + floating bokeh
 * - CYBER: scrolling neon perspective horizon grid + energy beam sweep
 * - HUD: tactical radar range rings, sweeping beam arc, and coordinate crosshairs
 * - CONSOLE: phosphor dot-matrix grid + subtle vertical beam sweep
 * Always respects Android Reduced Motion and keeps animation reads strictly inside draw phase.
 */
@Composable
fun DynamicAuroraBackdrop(
    mood: AuroraMood,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    val extras = LocalVaultExtraColors.current
    val context = LocalContext.current
    val reducedMotion = remember(context) { ExpressiveMotion.isReducedMotion(context) }

    val target = rememberMoodPalette(mood)
    val cA by animateColorAsState(target.orbA, ExpressiveMotion.defaultEffects(), label = "auA")
    val cB by animateColorAsState(target.orbB, ExpressiveMotion.defaultEffects(), label = "auB")
    val cC by animateColorAsState(target.orbC, ExpressiveMotion.defaultEffects(), label = "auC")
    val cD by animateColorAsState(target.orbD, ExpressiveMotion.defaultEffects(), label = "auD")

    val transition = if (!reducedMotion) rememberInfiniteTransition(label = "auroraMotion") else null
    val phaseSlow = transition?.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 18_000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "auroraPhaseSlow",
    )
    val phaseDrift = transition?.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 26_000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "auroraPhaseDrift",
    )
    val sweepLinear = transition?.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 8_000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "backdropSweep",
    )

    val gf = extras.glowIntensity.factor
    val baseAlpha = (if (extras.isDark) 0.16f else 0.10f) * gf
    val bokehAlpha = (if (extras.isDark) 0.05f else 0.04f) * gf

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .background(cs.background),
    ) {
        val t1 = phaseSlow?.value ?: 0.5f
        val t2 = phaseDrift?.value ?: 1.2f
        val lin = sweepLinear?.value ?: 0.35f
        val w = size.width
        val h = size.height

        fun drawSoftOrb(color: Color, center: Offset, radius: Float, alpha: Float) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(color.copy(alpha = alpha.coerceAtMost(0.45f)), color.copy(alpha = (alpha * 0.35f).coerceAtMost(0.25f)), Color.Transparent),
                    center = center,
                    radius = radius,
                ),
                radius = radius,
                center = center,
            )
        }

        when (extras.backdropPreset) {
            BackdropPreset.AURORA, BackdropPreset.AUTO -> {
                drawSoftOrb(cA, Offset(w * (0.14f + 0.16f * sin(t1)), h * (0.12f + 0.08f * cos(t2))), w * 0.72f, baseAlpha)
                drawSoftOrb(cB, Offset(w * (0.88f - 0.15f * cos(t1 + 0.8f)), h * (0.20f + 0.12f * sin(t2 + 1.1f))), w * 0.68f, baseAlpha * 0.95f)
                drawSoftOrb(cC, Offset(w * (0.76f + 0.14f * sin(t2 + 2.2f)), h * (0.82f - 0.10f * cos(t1 + 0.5f))), w * 0.62f, baseAlpha * 0.78f)
                drawSoftOrb(cD, Offset(w * (0.18f + 0.12f * cos(t2 + 1.9f)), h * (0.76f + 0.09f * sin(t1 + 1.4f))), w * 0.58f, baseAlpha * 0.75f)
                BOKEH_SEEDS.forEachIndexed { idx, s ->
                    val driftX = sin(t2 + s[3]) * 26.dp.toPx()
                    val driftY = cos(t1 + s[3]) * 22.dp.toPx()
                    val col = when (idx % 3) { 0 -> cA; 1 -> cB; else -> cD }
                    if (extras.shapePreset == ShapePreset.PILL) {
                        drawCircle(color = col.copy(alpha = bokehAlpha.coerceAtMost(0.18f)), radius = s[2].dp.toPx(), center = Offset(w * s[0] + driftX, h * s[1] + driftY))
                    } else {
                        val side = s[2].dp.toPx() * 1.45f
                        drawRect(color = col.copy(alpha = bokehAlpha.coerceAtMost(0.18f)), topLeft = Offset(w * s[0] + driftX - side / 2f, h * s[1] + driftY - side / 2f), size = Size(side, side))
                    }
                }
            }

            BackdropPreset.CYBER_GRID -> {
                drawSoftOrb(cA, Offset(w * 0.15f, h * 0.14f), w * 0.78f, (if (extras.isDark) 0.22f else 0.12f) * gf)
                drawSoftOrb(cB, Offset(w * 0.86f, h * 0.76f), w * 0.82f, (if (extras.isDark) 0.20f else 0.11f) * gf)
                drawSoftOrb(cD, Offset(w * 0.50f, h * 0.52f), w * 0.55f, (if (extras.isDark) 0.09f else 0.05f) * gf)

                val gridAlpha = ((if (extras.isDark) 0.15f else 0.08f) * gf).coerceAtMost(0.32f)
                val step = 36.dp.toPx()
                val horizonY = h * 0.56f
                var x = 0f
                while (x <= w) {
                    drawLine(cB.copy(alpha = gridAlpha * 0.35f), Offset(x, 0f), Offset(x, horizonY), strokeWidth = 1f)
                    x += step * 1.5f
                }
                val vanish = Offset(w * 0.5f, horizonY)
                for (i in -6..6) {
                    val bottomX = w * 0.5f + i * (w * 0.20f)
                    drawLine(cA.copy(alpha = gridAlpha), vanish, Offset(bottomX, h), strokeWidth = 1.25f)
                }
                val rows = 10
                for (r in 0..rows) {
                    val p = ((r + lin) / rows.toFloat()).coerceIn(0f, 1f)
                    val y = horizonY + (h - horizonY) * (p * p)
                    drawLine(cB.copy(alpha = gridAlpha * (0.4f + 0.6f * p)), Offset(0f, y), Offset(w, y), strokeWidth = 1.1f)
                }
                drawRect(
                    brush = Brush.verticalGradient(
                        listOf(Color.Transparent, cA.copy(alpha = ((if (extras.isDark) 0.19f else 0.08f) * gf).coerceAtMost(0.34f)), Color.Transparent),
                        startY = horizonY - 22.dp.toPx(),
                        endY = horizonY + 22.dp.toPx(),
                    ),
                    topLeft = Offset(0f, horizonY - 22.dp.toPx()),
                    size = Size(w, 44.dp.toPx()),
                )
            }

            BackdropPreset.RADAR -> {
                val gridAlpha = ((if (extras.isDark) 0.11f else 0.07f) * gf).coerceAtMost(0.26f)
                val step = 32.dp.toPx()
                var gx = 0f
                while (gx <= w) {
                    drawLine(cA.copy(alpha = gridAlpha * 0.5f), Offset(gx, 0f), Offset(gx, h), strokeWidth = 1f)
                    gx += step
                }
                var gy = 0f
                while (gy <= h) {
                    drawLine(cA.copy(alpha = gridAlpha * 0.5f), Offset(0f, gy), Offset(w, gy), strokeWidth = 1f)
                    gy += step
                }
                val radarCenter = Offset(w * 0.5f, h * 0.44f)
                val maxR = minOf(w, h) * 0.56f
                listOf(0.28f, 0.56f, 0.84f, 1.0f).forEachIndexed { idx, frac ->
                    val r = maxR * frac
                    if (extras.shapePreset == ShapePreset.PILL) {
                        drawCircle(
                            color = cA.copy(alpha = (gridAlpha * if (idx == 3) 1.0f else 1.4f).coerceAtMost(0.35f)),
                            radius = r,
                            center = radarCenter,
                            style = Stroke(width = if (idx == 1) 1.4f else 1.0f),
                        )
                    } else {
                        // Crisp tactical octagonal range frame (zero circles in HUD/Square/Chamfer!)
                        val cut = r * if (extras.shapePreset == ShapePreset.SQUARE) 0f else 0.28f
                        val l = radarCenter.x - r
                        val t = radarCenter.y - r
                        val ri = radarCenter.x + r
                        val b = radarCenter.y + r
                        val oct = Path().apply {
                            moveTo(l + cut, t); lineTo(ri - cut, t); lineTo(ri, t + cut)
                            lineTo(ri, b - cut); lineTo(ri - cut, b); lineTo(l + cut, b)
                            lineTo(l, b - cut); lineTo(l, t + cut); close()
                        }
                        drawPath(
                            path = oct,
                            color = cA.copy(alpha = (gridAlpha * if (idx == 3) 1.0f else 1.4f).coerceAtMost(0.35f)),
                            style = Stroke(width = if (idx == 1) 1.4f else 1.0f),
                        )
                    }
                }
                drawLine(cA.copy(alpha = gridAlpha * 1.1f), Offset(radarCenter.x - maxR, radarCenter.y), Offset(radarCenter.x + maxR, radarCenter.y), strokeWidth = 1f)
                drawLine(cA.copy(alpha = gridAlpha * 1.1f), Offset(radarCenter.x, radarCenter.y - maxR), Offset(radarCenter.x, radarCenter.y + maxR), strokeWidth = 1f)
                val sweepAngle = lin * 360f
                drawArc(
                    brush = Brush.sweepGradient(
                        0f to Color.Transparent,
                        0.82f to Color.Transparent,
                        1.0f to cA.copy(alpha = ((if (extras.isDark) 0.16f else 0.08f) * gf).coerceAtMost(0.30f)),
                        center = radarCenter,
                    ),
                    startAngle = sweepAngle,
                    sweepAngle = 62f,
                    useCenter = true,
                    topLeft = Offset(radarCenter.x - maxR, radarCenter.y - maxR),
                    size = Size(maxR * 2f, maxR * 2f),
                )
            }

            BackdropPreset.DOT_MATRIX -> {
                val cellAlpha = ((if (extras.isDark) 0.11f else 0.06f) * gf).coerceAtMost(0.28f)
                drawSoftOrb(cA, Offset(w * 0.5f, h * 0.46f), w * 0.82f, ((if (extras.isDark) 0.10f else 0.05f) * gf).coerceAtMost(0.24f))
                val dotStep = 18.dp.toPx()
                val side = 2.4.dp.toPx()
                var y = dotStep * 0.5f
                while (y < h) {
                    var x = dotStep * 0.5f
                    while (x < w) {
                        drawRect(color = cA.copy(alpha = cellAlpha), topLeft = Offset(x - side / 2f, y - side / 2f), size = Size(side, side))
                        x += dotStep
                    }
                    y += dotStep
                }
                val beamY = h * lin
                val beamH = 92.dp.toPx()
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(Color.Transparent, cA.copy(alpha = ((if (extras.isDark) 0.09f else 0.05f) * gf).coerceAtMost(0.22f)), Color.Transparent),
                        startY = beamY - beamH / 2f,
                        endY = beamY + beamH / 2f,
                    ),
                    topLeft = Offset(0f, beamY - beamH / 2f),
                    size = Size(w, beamH),
                )
            }

            BackdropPreset.MINIMAL -> {
                drawSoftOrb(cA, Offset(w * 0.5f, h * 0.18f), w * 0.9f, ((if (extras.isDark) 0.06f else 0.04f) * gf).coerceAtMost(0.14f))
            }
        }
    }
}

/**
 * Lightweight, non-interactive CRT glass tube overlay drawn strictly on the GPU:
 * - Fine horizontal scanlines (~3.5dp pitch, legible low alpha)
 * - Slow rolling phosphor refresh beam
 * - Curved corner vignette + faint RGB edge chromatic fringe
 * - Gentle micro-flicker (automatically disabled under Android Reduced Motion)
 */
@Composable
fun CrtScreenOverlay(
    enabled: Boolean,
    modifier: Modifier = Modifier,
) {
    if (!enabled) return
    val extras = LocalVaultExtraColors.current
    val cs = MaterialTheme.colorScheme
    val context = LocalContext.current
    val reducedMotion = remember(context) { ExpressiveMotion.isReducedMotion(context) }

    val transition = if (!reducedMotion) rememberInfiniteTransition(label = "crtFx") else null
    val rollY = transition?.animateFloat(
        initialValue = -0.15f,
        targetValue = 1.15f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 6_400, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "crtRoll",
    )
    val flicker = transition?.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 190, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "crtFlicker",
    )

    val gf = extras.glowIntensity.factor
    val scanAlpha = ((if (extras.isDark) 0.085f else 0.042f) * gf).coerceAtMost(0.18f)
    val vignetteAlpha = ((if (extras.isDark) 0.36f else 0.14f) * gf).coerceAtMost(0.55f)
    val fringeAlpha = ((if (extras.isDark) 0.075f else 0.032f) * gf).coerceAtMost(0.16f)
    val accent = cs.primary

    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val lineStep = 3.5.dp.toPx()
        val lineStroke = 1.15.dp.toPx()
        var y = 0f
        while (y < h) {
            drawRect(
                color = Color.Black.copy(alpha = scanAlpha),
                topLeft = Offset(0f, y),
                size = Size(w, lineStroke),
            )
            y += lineStep
        }

        // Rolling CRT refresh phosphor beam
        val beamCenterY = h * (rollY?.value ?: 0.32f)
        val beamH = 72.dp.toPx()
        drawRect(
            brush = Brush.verticalGradient(
                listOf(Color.Transparent, accent.copy(alpha = if (extras.isDark) 0.065f else 0.035f), Color.Transparent),
                startY = beamCenterY - beamH / 2f,
                endY = beamCenterY + beamH / 2f,
            ),
            topLeft = Offset(0f, beamCenterY - beamH / 2f),
            size = Size(w, beamH),
        )

        // Subtle micro-flicker luminance shimmer (<= 0.015 alpha — gentle, never harsh)
        if (!reducedMotion) {
            val fl = flicker?.value ?: 0f
            drawRect(Color.White.copy(alpha = 0.014f * fl))
        }

        // Faint RGB edge chromatic fringe (classic shadow-mask tube feel)
        val fringeW = 10.dp.toPx()
        drawRect(
            brush = Brush.horizontalGradient(listOf(Color(0xFFFF2D55).copy(alpha = fringeAlpha), Color.Transparent), 0f, fringeW),
            topLeft = Offset.Zero,
            size = Size(fringeW, h),
        )
        drawRect(
            brush = Brush.horizontalGradient(listOf(Color.Transparent, Color(0xFF00F0FF).copy(alpha = fringeAlpha)), w - fringeW, w),
            topLeft = Offset(w - fringeW, 0f),
            size = Size(fringeW, h),
        )

        // Curved glass CRT corner vignette
        drawRect(
            brush = Brush.radialGradient(
                0.0f to Color.Transparent,
                0.62f to Color.Transparent,
                1.0f to Color.Black.copy(alpha = vignetteAlpha),
                center = Offset(w * 0.5f, h * 0.5f),
                radius = maxOf(w, h) * 0.72f,
            ),
        )
    }
}

/**
 * Iconic 1980s CRT TV power-on animation (`520ms`, GPU draw-phase only):
 * 1) Dark glass tube snaps a bright horizontal phosphor beam across center.
 * 2) Beam opens vertically into the full screen with a quick phosphor flash.
 * 3) Glow dissipates cleanly and overlay detaches (zero touch blocking).
 */
@Composable
fun CrtBootOverlay(
    triggerKey: Int,
    enabled: Boolean,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val reducedMotion = remember(context) { ExpressiveMotion.isReducedMotion(context) }
    val cs = MaterialTheme.colorScheme
    val progress = remember { Animatable(1f) }

    LaunchedEffect(triggerKey, enabled) {
        if (!enabled || reducedMotion || triggerKey <= 0) {
            progress.snapTo(1f)
            return@LaunchedEffect
        }
        progress.snapTo(0f)
        progress.animateTo(1f, animationSpec = tween(durationMillis = 520, easing = LinearEasing))
    }

    if (!enabled || reducedMotion || progress.value >= 1f) return

    Canvas(modifier = modifier.fillMaxSize()) {
        val t = progress.value.coerceIn(0f, 1f)
        val w = size.width
        val h = size.height
        val cy = h * 0.5f
        val beamColor = lerpColor(cs.primary, Color.White, 0.78f)

        if (t < 0.36f) {
            // Phase 1: horizontal phosphor line expanding from center dot
            val p = (t / 0.36f)
            val lineW = w * (0.06f + 0.94f * p)
            val lineH = (2.5.dp.toPx() + 2.dp.toPx() * p)
            drawRect(Color.Black)
            drawRect(
                color = cs.primary.copy(alpha = 0.55f),
                topLeft = Offset((w - lineW) / 2f, cy - lineH * 3.5f),
                size = Size(lineW, lineH * 7f),
            )
            drawRect(
                color = beamColor,
                topLeft = Offset((w - lineW) / 2f, cy - lineH / 2f),
                size = Size(lineW, lineH),
            )
        } else {
            // Phase 2 & 3: vertical shutters snap open + phosphor flash fades out
            val p = ((t - 0.36f) / 0.64f).coerceIn(0f, 1f)
            val eased = 1f - (1f - p) * (1f - p) * (1f - p)
            val openHalf = (h * 0.5f) * eased
            val topBottomH = (h * 0.5f - openHalf).coerceAtLeast(0f)
            if (topBottomH > 0f) {
                drawRect(Color.Black, Offset.Zero, Size(w, topBottomH))
                drawRect(Color.Black, Offset(0f, h - topBottomH), Size(w, topBottomH))
            }
            val flashAlpha = (1f - eased) * 0.42f
            drawRect(beamColor.copy(alpha = flashAlpha))
        }
    }
}

private fun lerpColor(a: Color, b: Color, t: Float): Color = Color(
    red = a.red + (b.red - a.red) * t,
    green = a.green + (b.green - a.green) * t,
    blue = a.blue + (b.blue - a.blue) * t,
    alpha = a.alpha + (b.alpha - a.alpha) * t,
)

/** Compact HUD / Console telemetry readout strip with blinking cursor block. */
@Composable
fun TelemetryStatusStrip(
    tabLabel: String,
    itemCount: Int,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    val extras = LocalVaultExtraColors.current
    val context = LocalContext.current
    val reducedMotion = remember(context) { ExpressiveMotion.isReducedMotion(context) }

    val cursorOn = if (!reducedMotion) {
        val tr = rememberInfiniteTransition(label = "cursorBlink")
        val v by tr.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(520, easing = LinearEasing), RepeatMode.Reverse),
            label = "blink",
        )
        v > 0.45f
    } else true

    val prefix = when (extras.uiStyle) {
        UiStyle.CONSOLE -> "> "
        UiStyle.HUD -> "// "
        UiStyle.CYBER -> "◈ "
        UiStyle.EXPRESSIVE -> "• "
    }
    val modeTag = if (extras.crtMode) "CRT:ON" else "OFFLINE"
    val lineText = "${prefix}SYS://${tabLabel.uppercase(java.util.Locale.ROOT)} · $itemCount REC · AES-256 · $modeTag · NET:0"

    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(cs.primary.copy(alpha = if (extras.isDark) 0.10f else 0.07f))
            .padding(horizontal = 16.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = lineText,
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = extras.codeFont,
                fontSize = 11.sp,
                letterSpacing = 0.5.sp,
                fontWeight = FontWeight.Bold,
            ),
            color = cs.primary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = if (cursorOn) " █" else "  ",
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = extras.codeFont,
                fontSize = 11.sp,
            ),
            color = cs.primary,
        )
    }
}

/** Lightweight staggered spring entrance driven strictly via graphicsLayer (zero layout thrash). */
fun Modifier.expressiveEntrance(index: Int, maxStagger: Int = 6): Modifier = composed {
    val context = LocalContext.current
    val reducedMotion = remember(context) { ExpressiveMotion.isReducedMotion(context) }
    val density = LocalDensity.current
    val progress = remember { Animatable(if (reducedMotion) 1f else 0f) }

    LaunchedEffect(Unit) {
        if (!reducedMotion) {
            val cappedDelay = index.coerceIn(0, maxStagger) * 34L
            if (cappedDelay > 0L) delay(cappedDelay)
            progress.animateTo(1f, ExpressiveMotion.defaultSpatial())
        }
    }

    val maxOffsetPx = with(density) { 18.dp.toPx() }
    this.graphicsLayer {
        val p = progress.value
        alpha = p.coerceIn(0f, 1f)
        translationY = (1f - p) * maxOffsetPx
        val s = 0.94f + 0.06f * p
        scaleX = s
        scaleY = s
    }
}

/** Ultra-subtle diagonal specular glass sweep across gradient hero banners (GPU draw-phase only). */
fun Modifier.heroGlassShimmer(): Modifier = composed {
    val context = LocalContext.current
    val reducedMotion = remember(context) { ExpressiveMotion.isReducedMotion(context) }
    if (reducedMotion) return@composed this

    val transition = rememberInfiniteTransition(label = "heroShimmer")
    val sweep by transition.animateFloat(
        initialValue = -0.6f,
        targetValue = 1.6f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 5_800, delayMillis = 1_400, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "shimmerX",
    )

    this.drawWithCache {
        val bandWidth = size.width * 0.42f
        onDrawWithContent {
            drawContent()
            val x = size.width * sweep
            drawRect(
                brush = Brush.linearGradient(
                    colors = listOf(Color.Transparent, Color.White.copy(alpha = 0.11f), Color.Transparent),
                    start = Offset(x - bandWidth, 0f),
                    end = Offset(x + bandWidth, size.height),
                ),
            )
        }
    }
}

/**
 * Style-aware ambient artwork overlay inside cards & hero banners (zero circles outside M3 Pill!):
 * - PILL: soft translucent Material 3 bokeh orbs
 * - CHAMFER: diagonal cyberpunk hazard/circuit stripes
 * - TACTICAL: precision HUD range ticks, corner crosshair `+`, and fine hairline frame
 * - SQUARE: retro CRT horizontal phosphor scan bands & corner pixel blocks
 */
@Composable
fun CardSurfacePattern(
    modifier: Modifier = Modifier,
    color: Color = Color.White,
    doubleCorner: Boolean = true,
) {
    val shapes = LocalVaultShapes.current
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        when (shapes.preset) {
            ShapePreset.PILL -> {
                drawCircle(color.copy(alpha = 0.11f), radius = h * 0.68f, center = Offset(w * 0.93f, h * 0.12f))
                if (doubleCorner) {
                    drawCircle(color.copy(alpha = 0.06f), radius = h * 0.44f, center = Offset(w * 0.09f, h * 0.95f))
                }
            }
            ShapePreset.CHAMFER -> {
                // Crisp diagonal cyberpunk stripes at top-right corner
                val stripeW = 8.dp.toPx()
                val gap = 14.dp.toPx()
                for (i in 0..3) {
                    val sx = w - i * gap
                    val p = Path().apply {
                        moveTo(sx - stripeW, 0f)
                        lineTo(sx, 0f)
                        lineTo(sx - h * 0.48f, h * 0.56f)
                        lineTo(sx - h * 0.48f - stripeW, h * 0.56f)
                        close()
                    }
                    drawPath(p, color = color.copy(alpha = if (i == 0) 0.13f else 0.07f))
                }
                if (doubleCorner) {
                    drawLine(color.copy(alpha = 0.24f), Offset(0f, h - 2.dp.toPx()), Offset(w * 0.36f, h - 2.dp.toPx()), strokeWidth = 2.dp.toPx())
                }
            }
            ShapePreset.TACTICAL -> {
                // Fine range ticks & crosshair reticle `+`
                val tickCol = color.copy(alpha = 0.22f)
                val xCross = w - 18.dp.toPx()
                val yCross = 16.dp.toPx()
                val arm = 6.dp.toPx()
                drawLine(tickCol, Offset(xCross - arm, yCross), Offset(xCross + arm, yCross), strokeWidth = 1.2.dp.toPx())
                drawLine(tickCol, Offset(xCross, yCross - arm), Offset(xCross, yCross + arm), strokeWidth = 1.2.dp.toPx())
                val tickStart = w * 0.58f
                for (i in 0..5) {
                    val tx = tickStart + i * 10.dp.toPx()
                    if (tx < w - 8.dp.toPx()) {
                        drawLine(color.copy(alpha = 0.14f), Offset(tx, h - 6.dp.toPx()), Offset(tx, h - if (i % 2 == 0) 13.dp.toPx() else 9.dp.toPx()), strokeWidth = 1.dp.toPx())
                    }
                }
                if (doubleCorner) {
                    drawRect(color.copy(alpha = 0.06f), topLeft = Offset(w * 0.72f, 0f), size = Size(w * 0.28f, h))
                }
            }
            else -> {
                // Retro terminal horizontal phosphor scan bands + pixel corner blocks
                val bandH = 4.dp.toPx()
                var y = 6.dp.toPx()
                while (y < h) {
                    drawRect(color.copy(alpha = 0.045f), topLeft = Offset(0f, y), size = Size(w, bandH * 0.45f))
                    y += 10.dp.toPx()
                }
                val px = 4.dp.toPx()
                drawRect(color.copy(alpha = 0.20f), topLeft = Offset(w - px * 2.5f, px * 1.2f), size = Size(px, px))
                drawRect(color.copy(alpha = 0.12f), topLeft = Offset(w - px * 4.0f, px * 1.2f), size = Size(px, px))
                if (doubleCorner) {
                    drawRect(color.copy(alpha = 0.16f), topLeft = Offset(0f, 0f), size = Size(w, 2.dp.toPx()))
                }
            }
        }
    }
}

/** Animated breathing glow halo behind the Vellum shield icon on Unlock/Onboarding (circle in M3, reticle square otherwise). */
@Composable
fun BreathingIconHalo(
    colorStart: Color = MaterialTheme.colorScheme.primary,
    colorEnd: Color = MaterialTheme.colorScheme.tertiary,
    modifier: Modifier = Modifier,
) {
    val shapes = LocalVaultShapes.current
    val context = LocalContext.current
    val reducedMotion = remember(context) { ExpressiveMotion.isReducedMotion(context) }
    val pulse = if (!reducedMotion) {
        val transition = rememberInfiniteTransition(label = "iconHalo")
        transition.animateFloat(
            initialValue = 0.88f,
            targetValue = 1.12f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 2_800, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "haloScale",
        )
    } else null

    Canvas(modifier = modifier) {
        val sc = pulse?.value ?: 1f
        val r = (size.minDimension / 2f) * sc
        if (shapes.isCircular) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(colorStart.copy(alpha = 0.34f), colorEnd.copy(alpha = 0.16f), Color.Transparent),
                    center = center,
                    radius = r,
                ),
                radius = r,
                center = center,
            )
        } else {
            val half = r * 0.78f
            val l = center.x - half
            val t = center.y - half
            val ri = center.x + half
            val b = center.y + half
            val side = half * 2f
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(colorStart.copy(alpha = 0.24f), colorEnd.copy(alpha = 0.08f), Color.Transparent),
                    center = center,
                    radius = half * 1.35f,
                ),
                topLeft = Offset(l - half * 0.2f, t - half * 0.2f),
                size = Size(side * 1.2f, side * 1.2f),
            )
            val cut = if (shapes.preset == ShapePreset.CHAMFER) 12.dp.toPx() else 0f
            val frame = Path().apply {
                moveTo(l + cut, t); lineTo(ri - cut, t); lineTo(ri, t + cut)
                lineTo(ri, b - cut); lineTo(ri - cut, b); lineTo(l + cut, b)
                lineTo(l, b - cut); lineTo(l, t + cut); close()
            }
            drawPath(frame, color = colorStart.copy(alpha = 0.48f), style = Stroke(width = 1.4.dp.toPx(), cap = StrokeCap.Square))
        }
    }
}
