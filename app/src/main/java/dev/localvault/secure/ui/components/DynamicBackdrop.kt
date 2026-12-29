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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import dev.localvault.secure.ui.theme.ExpressiveMotion
import dev.localvault.secure.ui.theme.LocalVaultExtraColors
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

private fun moodPalette(mood: AuroraMood): AuroraPalette = when (mood) {
    AuroraMood.AUTH -> AuroraPalette(Color(0xFF19A7CE), Color(0xFF6B5CE0), Color(0xFFF4845F), Color(0xFF2CB58B))
    AuroraMood.VAULT -> AuroraPalette(Color(0xFF19A7CE), Color(0xFF6B5CE0), Color(0xFFF4845F), Color(0xFF2CB58B))
    AuroraMood.CARDS -> AuroraPalette(Color(0xFF2567D1), Color(0xFF19A7CE), Color(0xFF5CE1E6), Color(0xFF3E4EB0))
    AuroraMood.PINS -> AuroraPalette(Color(0xFF3E4EB0), Color(0xFF0E88A8), Color(0xFF6B5CE0), Color(0xFF5CE1E6))
    AuroraMood.LOGINS -> AuroraPalette(Color(0xFF6B5CE0), Color(0xFFC23676), Color(0xFF8F3BAD), Color(0xFF19A7CE))
    AuroraMood.TWO_FA -> AuroraPalette(Color(0xFF0A8767), Color(0xFF19A7CE), Color(0xFF2CB58B), Color(0xFF3E4EB0))
    AuroraMood.MORE -> AuroraPalette(Color(0xFFD96B16), Color(0xFF6B5CE0), Color(0xFF2CB58B), Color(0xFFF2992E))
    AuroraMood.KEYS -> AuroraPalette(Color(0xFFD96B16), Color(0xFFF2992E), Color(0xFFC95134), Color(0xFFF7BC65))
    AuroraMood.NOTES -> AuroraPalette(Color(0xFF13866B), Color(0xFF2E8540), Color(0xFF2CB58B), Color(0xFF19A7CE))
    AuroraMood.PINNED -> AuroraPalette(Color(0xFFD95843), Color(0xFFC23676), Color(0xFFF2992E), Color(0xFF6B5CE0))
    AuroraMood.GENERATOR -> AuroraPalette(Color(0xFF5B4BDB), Color(0xFFC23676), Color(0xFF19A7CE), Color(0xFF8F3BAD))
    AuroraMood.SECURITY -> AuroraPalette(Color(0xFF13866B), Color(0xFF0E88A8), Color(0xFF2CB58B), Color(0xFF3E4EB0))
    AuroraMood.BACKUP -> AuroraPalette(Color(0xFF0E88A8), Color(0xFF4536B8), Color(0xFF2CB58B), Color(0xFFC23676))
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
 * Silky-smooth GPU draw-phase animated aurora backdrop:
 * - Soft radial gradient orbs drift continuously along organic Lissajous paths.
 * - Cross-fades mood colors smoothly when navigating tabs or sections.
 * - Reads animation phases strictly inside Canvas draw lambda (zero per-frame recomposition).
 * - Automatically falls back to a calm static aurora when Android Reduced Motion is enabled.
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

    val target = moodPalette(mood)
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

    // 60/30/10 calm balance: subtle ambient depth so elevated cards & gradient focal tiles lead hierarchy.
    val baseAlpha = if (extras.isDark) 0.17f else 0.11f
    val bokehAlpha = if (extras.isDark) 0.06f else 0.05f

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .background(cs.background),
    ) {
        val t1 = phaseSlow?.value ?: 0.5f
        val t2 = phaseDrift?.value ?: 1.2f
        val w = size.width
        val h = size.height

        fun drawSoftOrb(color: Color, center: Offset, radius: Float, alpha: Float) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(color.copy(alpha = alpha), color.copy(alpha = alpha * 0.35f), Color.Transparent),
                    center = center,
                    radius = radius,
                ),
                radius = radius,
                center = center,
            )
        }

        // 4 organic drifting radial aurora blobs
        drawSoftOrb(
            color = cA,
            center = Offset(
                x = w * (0.14f + 0.16f * sin(t1)),
                y = h * (0.12f + 0.08f * cos(t2)),
            ),
            radius = w * 0.72f,
            alpha = baseAlpha,
        )
        drawSoftOrb(
            color = cB,
            center = Offset(
                x = w * (0.88f - 0.15f * cos(t1 * 1.0f + 0.8f)),
                y = h * (0.20f + 0.12f * sin(t2 * 1.0f + 1.1f)),
            ),
            radius = w * 0.68f,
            alpha = baseAlpha * 0.95f,
        )
        drawSoftOrb(
            color = cC,
            center = Offset(
                x = w * (0.76f + 0.14f * sin(t2 + 2.2f)),
                y = h * (0.82f - 0.10f * cos(t1 + 0.5f)),
            ),
            radius = w * 0.62f,
            alpha = baseAlpha * 0.78f,
        )
        drawSoftOrb(
            color = cD,
            center = Offset(
                x = w * (0.18f + 0.12f * cos(t2 + 1.9f)),
                y = h * (0.76f + 0.09f * sin(t1 + 1.4f)),
            ),
            radius = w * 0.58f,
            alpha = baseAlpha * 0.75f,
        )

        // Subtle floating bokeh accents for gentle spatial depth
        BOKEH_SEEDS.forEachIndexed { idx, s ->
            val driftX = sin(t2 + s[3]) * 26.dp.toPx()
            val driftY = cos(t1 + s[3]) * 22.dp.toPx()
            val col = when (idx % 3) {
                0 -> cA
                1 -> cB
                else -> cD
            }
            drawCircle(
                color = col.copy(alpha = bokehAlpha),
                radius = s[2].dp.toPx(),
                center = Offset(w * s[0] + driftX, h * s[1] + driftY),
            )
        }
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

/** Subtle animated breathing glow halo behind the Vellum shield icon on Unlock/Onboarding. */
@Composable
fun BreathingIconHalo(
    colorStart: Color = Color(0xFF19A7CE),
    colorEnd: Color = Color(0xFF6B5CE0),
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val reducedMotion = remember(context) { ExpressiveMotion.isReducedMotion(context) }
    val pulse = if (!reducedMotion) {
        val transition = rememberInfiniteTransition(label = "iconHalo")
        transition.animateFloat(
            initialValue = 0.86f,
            targetValue = 1.16f,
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
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(colorStart.copy(alpha = 0.34f), colorEnd.copy(alpha = 0.16f), Color.Transparent),
                center = center,
                radius = r,
            ),
            radius = r,
            center = center,
        )
    }
}
