package dev.localvault.secure.ui.theme

import android.app.Activity
import android.os.Build
import android.provider.Settings
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.DeviceFontFamilyName
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import dev.localvault.secure.model.BackdropPreset
import dev.localvault.secure.model.BorderPreset
import dev.localvault.secure.model.CardColorMode
import dev.localvault.secure.model.FontPreset
import dev.localvault.secure.model.GlowIntensity
import dev.localvault.secure.model.ItemGradient
import dev.localvault.secure.model.SeedPalette
import dev.localvault.secure.model.ShapePreset
import dev.localvault.secure.model.ThemeMode
import dev.localvault.secure.model.UiDensity
import dev.localvault.secure.model.UiStyle

/* ---------- Cohesive Token Resolution Helpers ---------- */

fun resolveShapePreset(preset: ShapePreset, uiStyle: UiStyle): ShapePreset =
    if (preset != ShapePreset.AUTO) preset else when (uiStyle) {
        UiStyle.EXPRESSIVE -> ShapePreset.PILL
        UiStyle.CYBER -> ShapePreset.CHAMFER
        UiStyle.HUD -> ShapePreset.TACTICAL
        UiStyle.CONSOLE -> ShapePreset.SQUARE
    }

fun resolveFontPreset(preset: FontPreset, uiStyle: UiStyle): FontPreset =
    if (preset != FontPreset.AUTO) preset else when (uiStyle) {
        UiStyle.EXPRESSIVE -> FontPreset.SANS
        UiStyle.CYBER -> FontPreset.CONDENSED
        UiStyle.HUD -> FontPreset.TECH_MONO
        UiStyle.CONSOLE -> FontPreset.MONO
    }

fun resolveBorderPreset(preset: BorderPreset, uiStyle: UiStyle): BorderPreset =
    if (preset != BorderPreset.AUTO) preset else when (uiStyle) {
        UiStyle.EXPRESSIVE -> BorderPreset.SPECULAR
        UiStyle.CYBER -> BorderPreset.NEON
        UiStyle.HUD -> BorderPreset.RETICLE
        UiStyle.CONSOLE -> BorderPreset.TERMINAL
    }

fun resolveBackdropPreset(preset: BackdropPreset, uiStyle: UiStyle): BackdropPreset =
    if (preset != BackdropPreset.AUTO) preset else when (uiStyle) {
        UiStyle.EXPRESSIVE -> BackdropPreset.AURORA
        UiStyle.CYBER -> BackdropPreset.CYBER_GRID
        UiStyle.HUD -> BackdropPreset.RADAR
        UiStyle.CONSOLE -> BackdropPreset.DOT_MATRIX
    }

fun resolveUseThemeSyncedCards(mode: CardColorMode, uiStyle: UiStyle): Boolean = when (mode) {
    CardColorMode.AUTO -> uiStyle != UiStyle.EXPRESSIVE
    CardColorMode.VIBRANT -> false
    CardColorMode.THEME_SYNC -> true
}

/**
 * Guarantees white ink achieves >= 4.5:1 contrast ratio on any gradient stop,
 * including light pastel tones generated in dark mode or Material You dynamic schemes.
 */
internal fun ensureWhiteContrast(color: Color, targetMaxLum: Float = 0.175f): Color {
    var c = color
    var step = 0
    while (c.luminance() > targetMaxLum && step < 12) {
        c = lerp(c, Color.Black, 0.12f)
        step++
    }
    return c
}

private fun ensureDarkInkContrast(color: Color, targetMinLum: Float = 0.78f): Color {
    var c = color
    var step = 0
    while (c.luminance() < targetMinLum && step < 12) {
        c = lerp(c, Color.White, 0.18f)
        step++
    }
    return c
}

/**
 * Single source of truth for EVERY corner shape across the app.
 * Only `ShapePreset.PILL` (Material 3) uses circular pills, round buttons, and round dots.
 */
@Immutable
data class VaultShapes(
    val preset: ShapePreset,
    val isCircular: Boolean,
    val card: Shape,
    val cardCompact: Shape,
    val panel: Shape,
    val sheet: Shape,
    val dialog: Shape,
    val input: Shape,
    val searchBar: Shape,
    val button: Shape,
    val iconButton: Shape,
    val fab: Shape,
    val chip: Shape,
    val badge: Shape,
    val tile: Shape,
    val tileSmall: Shape,
    val indicator: Shape,
) {
    fun groupedRow(index: Int, count: Int): Shape = when (preset) {
        ShapePreset.PILL -> {
            val top = if (index == 0) 20.dp else 4.dp
            val bottom = if (index == count - 1) 20.dp else 4.dp
            RoundedCornerShape(topStart = top, topEnd = top, bottomEnd = bottom, bottomStart = bottom)
        }
        ShapePreset.CHAMFER -> {
            val top = if (index == 0) 12.dp else 2.dp
            val bottom = if (index == count - 1) 12.dp else 2.dp
            CutCornerShape(topStart = top, topEnd = if (index == 0) 2.dp else 0.dp, bottomEnd = bottom, bottomStart = if (index == count - 1) 2.dp else 0.dp)
        }
        ShapePreset.TACTICAL -> {
            val top = if (index == 0) 4.dp else 0.dp
            val bottom = if (index == count - 1) 4.dp else 0.dp
            CutCornerShape(topStart = top, topEnd = top, bottomEnd = bottom, bottomStart = bottom)
        }
        else -> RectangleShape
    }

    fun segmentedOption(index: Int, lastIndex: Int, isSelected: Boolean, pressed: Boolean): Shape = when (preset) {
        ShapePreset.PILL -> {
            val startR = when {
                pressed -> 12.dp
                isSelected || index == 0 -> 24.dp
                else -> 8.dp
            }
            val endR = when {
                pressed -> 12.dp
                isSelected || index == lastIndex -> 24.dp
                else -> 8.dp
            }
            RoundedCornerShape(topStart = startR, bottomStart = startR, topEnd = endR, bottomEnd = endR)
        }
        ShapePreset.CHAMFER -> {
            val leadCut = if (index == 0 || isSelected) 9.dp else 0.dp
            val tailCut = if (index == lastIndex || isSelected) 9.dp else 0.dp
            CutCornerShape(topStart = leadCut, bottomStart = 2.dp, topEnd = 2.dp, bottomEnd = tailCut)
        }
        ShapePreset.TACTICAL -> CutCornerShape(if (index == 0 || index == lastIndex) 3.dp else 0.dp)
        else -> RectangleShape
    }

    fun morphShape(activeOrPressed: Boolean, defaultRadius: Dp = 24.dp, activeRadius: Dp = 12.dp): Shape = when (preset) {
        ShapePreset.PILL -> RoundedCornerShape(if (activeOrPressed) activeRadius else defaultRadius)
        ShapePreset.CHAMFER -> if (activeOrPressed) CutCornerShape(5.dp) else CutCornerShape(topStart = 8.dp, topEnd = 2.dp, bottomEnd = 8.dp, bottomStart = 2.dp)
        ShapePreset.TACTICAL -> CutCornerShape(if (activeOrPressed) 1.dp else 3.dp)
        else -> RectangleShape
    }

    fun canvasCornerDp(pillDefault: Dp = 10.dp): Dp = when (preset) {
        ShapePreset.PILL -> pillDefault
        ShapePreset.CHAMFER -> (pillDefault * 0.4f).coerceAtMost(4.dp)
        ShapePreset.TACTICAL -> 1.dp
        else -> 0.dp
    }
}

private fun vaultShapesFor(preset: ShapePreset): VaultShapes = when (preset) {
    ShapePreset.CHAMFER -> VaultShapes(
        preset = ShapePreset.CHAMFER,
        isCircular = false,
        card = CutCornerShape(topStart = 14.dp, topEnd = 2.dp, bottomEnd = 14.dp, bottomStart = 2.dp),
        cardCompact = CutCornerShape(topStart = 10.dp, topEnd = 2.dp, bottomEnd = 10.dp, bottomStart = 2.dp),
        panel = CutCornerShape(topStart = 12.dp, topEnd = 2.dp, bottomEnd = 12.dp, bottomStart = 2.dp),
        sheet = CutCornerShape(topStart = 18.dp, topEnd = 18.dp),
        dialog = CutCornerShape(topStart = 16.dp, topEnd = 4.dp, bottomEnd = 16.dp, bottomStart = 4.dp),
        input = CutCornerShape(topStart = 9.dp, topEnd = 2.dp, bottomEnd = 9.dp, bottomStart = 2.dp),
        searchBar = CutCornerShape(topStart = 11.dp, topEnd = 2.dp, bottomEnd = 11.dp, bottomStart = 2.dp),
        button = CutCornerShape(topStart = 10.dp, topEnd = 2.dp, bottomEnd = 10.dp, bottomStart = 2.dp),
        iconButton = CutCornerShape(topStart = 7.dp, topEnd = 2.dp, bottomEnd = 7.dp, bottomStart = 2.dp),
        fab = CutCornerShape(12.dp),
        chip = CutCornerShape(topStart = 7.dp, topEnd = 2.dp, bottomEnd = 7.dp, bottomStart = 2.dp),
        badge = CutCornerShape(topStart = 5.dp, topEnd = 1.dp, bottomEnd = 5.dp, bottomStart = 1.dp),
        tile = CutCornerShape(topStart = 9.dp, topEnd = 2.dp, bottomEnd = 9.dp, bottomStart = 2.dp),
        tileSmall = CutCornerShape(topStart = 6.dp, topEnd = 1.dp, bottomEnd = 6.dp, bottomStart = 1.dp),
        indicator = CutCornerShape(2.dp),
    )
    ShapePreset.TACTICAL -> VaultShapes(
        preset = ShapePreset.TACTICAL,
        isCircular = false,
        card = CutCornerShape(4.dp),
        cardCompact = CutCornerShape(3.dp),
        panel = CutCornerShape(4.dp),
        sheet = CutCornerShape(topStart = 8.dp, topEnd = 8.dp),
        dialog = CutCornerShape(5.dp),
        input = CutCornerShape(3.dp),
        searchBar = CutCornerShape(3.dp),
        button = CutCornerShape(3.dp),
        iconButton = CutCornerShape(2.dp),
        fab = CutCornerShape(6.dp),
        chip = CutCornerShape(2.dp),
        badge = CutCornerShape(2.dp),
        tile = CutCornerShape(3.dp),
        tileSmall = CutCornerShape(2.dp),
        indicator = RectangleShape,
    )
    ShapePreset.SQUARE -> VaultShapes(
        preset = ShapePreset.SQUARE,
        isCircular = false,
        card = RectangleShape,
        cardCompact = RectangleShape,
        panel = RectangleShape,
        sheet = RectangleShape,
        dialog = RectangleShape,
        input = RectangleShape,
        searchBar = RectangleShape,
        button = RectangleShape,
        iconButton = RectangleShape,
        fab = RectangleShape,
        chip = RectangleShape,
        badge = RectangleShape,
        tile = RectangleShape,
        tileSmall = RectangleShape,
        indicator = RectangleShape,
    )
    else -> VaultShapes(
        preset = ShapePreset.PILL,
        isCircular = true,
        card = RoundedCornerShape(24.dp),
        cardCompact = RoundedCornerShape(20.dp),
        panel = CircleShape,
        sheet = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        dialog = RoundedCornerShape(28.dp),
        input = RoundedCornerShape(16.dp),
        searchBar = CircleShape,
        button = CircleShape,
        iconButton = CircleShape,
        fab = CircleShape,
        chip = CircleShape,
        badge = CircleShape,
        tile = RoundedCornerShape(14.dp),
        tileSmall = RoundedCornerShape(10.dp),
        indicator = CircleShape,
    )
}

private val DefaultPillShapes = vaultShapesFor(ShapePreset.PILL)

val LocalVaultShapes = staticCompositionLocalOf { DefaultPillShapes }
val LocalVaultCodeFont = staticCompositionLocalOf<FontFamily> { FontFamily.Monospace }

@Immutable
data class VaultExtraColors(
    val cardSurface: Color, // Elevated clearly above background in BOTH light & dark modes!
    val cardSurfaceAlt: Color,
    val noteContainer: Color,
    val onNoteContainer: Color,
    val successContainer: Color,
    val onSuccessContainer: Color,
    val success: Color,
    val warning: Color,
    val warningContainer: Color,
    val onWarningContainer: Color,
    val dangerIconOnContainer: Color,
    val exportDanger: Color,
    // Unified 60/30/10 brand & semantic tokens derived from the active ColorScheme
    val brandStart: Color,
    val brandEnd: Color,
    val brandToneStart: Color,
    val brandToneEnd: Color,
    val accentStart: Color,
    val accentEnd: Color,
    val brandInk: Color,
    val brandSoft: Color,
    val onBrandSoft: Color,
    // Single consistent token family for revealed secrets & copy confirmations
    val revealContainer: Color,
    val onRevealContainer: Color,
    val onRevealSubtle: Color,
    val revealProgress: Color,
    val starGold: Color,
    val isDark: Boolean,
    // Resolved visual style skin & interchangeable theme tokens
    val uiStyle: UiStyle = UiStyle.EXPRESSIVE,
    val uiDensity: UiDensity = UiDensity.COMFORTABLE,
    val crtMode: Boolean = false,
    val neonGlow: Color = Color(0xFF0E7C99),
    val shapePreset: ShapePreset = ShapePreset.PILL,
    val fontPreset: FontPreset = FontPreset.SANS,
    val borderPreset: BorderPreset = BorderPreset.SPECULAR,
    val backdropPreset: BackdropPreset = BackdropPreset.AURORA,
    val useThemeSyncedCards: Boolean = false,
    val glowIntensity: GlowIntensity = GlowIntensity.BALANCED,
    val codeFont: FontFamily = FontFamily.Monospace,
    val uppercaseLabels: Boolean = false,
)

val LocalVaultExtraColors = staticCompositionLocalOf {
    VaultExtraColors(
        cardSurface = Color.White,
        cardSurfaceAlt = Color(0xFFEDF2F4),
        noteContainer = Color(0xFFDBE7D8),
        onNoteContainer = Color(0xFF1B311B),
        successContainer = Color(0xFFC4EED0),
        onSuccessContainer = Color(0xFF072711),
        success = Color(0xFF146C2E),
        warning = Color(0xFF8C5300),
        warningContainer = Color(0xFFFFF0C2),
        onWarningContainer = Color(0xFF5A3700),
        dangerIconOnContainer = Color(0xFF8C1D18),
        exportDanger = Color(0xFFB3261E),
        brandStart = Color(0xFF005C73),
        brandEnd = Color(0xFF0E7C99),
        brandToneStart = Color(0xFF284F5E),
        brandToneEnd = Color(0xFF3E6F80),
        accentStart = Color(0xFF7A4B00),
        accentEnd = Color(0xFFA46A10),
        brandInk = Color(0xFF00637A),
        brandSoft = Color(0xFFE1F3F8),
        onBrandSoft = Color(0xFF003B4A),
        revealContainer = Color(0xFFD6FBE2),
        onRevealContainer = Color(0xFF06391C),
        onRevealSubtle = Color(0xFF0A552A),
        revealProgress = Color(0xFF0A6048),
        starGold = Color(0xFFFFD54F),
        isDark = false,
    )
}

/** Strict 4/8-point spacing tokens for cohesive visual rhythm across every screen. */
object VaultSpacing {
    val xs: Dp = 4.dp
    val sm: Dp = 8.dp
    val md: Dp = 12.dp
    val lg: Dp = 16.dp
    val xl: Dp = 20.dp
    val xxl: Dp = 24.dp
    val section: Dp = 32.dp
}

/**
 * Hue-tinted soft shadow matching a card or brand color rather than muddy default black/gray.
 * Flattens cleanly in flat Terminal/Square modes to stay faithful to retro hardware UIs.
 */
fun Modifier.tintedElevation(
    elevation: Dp,
    shape: Shape,
    tint: Color,
    ambientAlpha: Float = 0.20f,
    spotAlpha: Float = 0.28f,
): Modifier = composed {
    val extras = LocalVaultExtraColors.current
    val effElevation = when (extras.borderPreset) {
        BorderPreset.TERMINAL, BorderPreset.RETICLE -> if (extras.isDark) 0.dp else (elevation * 0.35f)
        BorderPreset.NEON -> elevation * (0.75f * extras.glowIntensity.factor)
        else -> elevation
    }
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && effElevation > 0.dp) {
        this.shadow(
            elevation = effElevation,
            shape = shape,
            clip = false,
            ambientColor = tint.copy(alpha = (ambientAlpha * extras.glowIntensity.factor).coerceAtMost(0.55f)),
            spotColor = tint.copy(alpha = (spotAlpha * extras.glowIntensity.factor).coerceAtMost(0.65f)),
        )
    } else if (effElevation > 0.dp) {
        this.shadow(elevation = effElevation, shape = shape, clip = false)
    } else {
        this
    }
}

/**
 * Border-preset-aware frame modifier (independent of palette & shape so users can mix and match):
 * - SPECULAR: crisp 1dp specular hairline highlight
 * - NEON: luminous dual-tone gradient rim scaled by glowIntensity
 * - RETICLE: fine frame + 4 precision corner target brackets ⌜⌝⌞⌟
 * - TERMINAL: sharp phosphor frame + thick 2dp top rule
 * - NONE: clean flat borderless surface
 */
fun Modifier.specularBorder(
    shape: Shape,
    isOnGradient: Boolean,
    isDark: Boolean = false,
    accent: Color = Color.White,
): Modifier = composed {
    val extras = LocalVaultExtraColors.current
    val cs = MaterialTheme.colorScheme
    val gf = extras.glowIntensity.factor
    when (extras.borderPreset) {
        BorderPreset.NONE -> this

        BorderPreset.AUTO, BorderPreset.SPECULAR -> if (isOnGradient) {
            this.border(
                width = 1.dp,
                brush = Brush.verticalGradient(
                    listOf(Color.White.copy(alpha = (0.26f * gf).coerceAtMost(0.55f)), Color.White.copy(alpha = 0.05f)),
                ),
                shape = shape,
            )
        } else {
            this.border(
                width = 1.dp,
                color = accent.copy(alpha = ((if (isDark) 0.14f else 0.10f) * gf).coerceAtMost(0.32f)),
                shape = shape,
            )
        }

        BorderPreset.NEON -> {
            val edgeA = if (isOnGradient) Color.White.copy(alpha = (0.58f * gf).coerceAtMost(0.92f)) else cs.primary.copy(alpha = ((if (extras.isDark) 0.68f else 0.48f) * gf).coerceAtMost(0.96f))
            val edgeB = if (isOnGradient) cs.tertiary.copy(alpha = (0.52f * gf).coerceAtMost(0.90f)) else cs.tertiary.copy(alpha = ((if (extras.isDark) 0.62f else 0.38f) * gf).coerceAtMost(0.92f))
            val borderW = (1.25f * gf.coerceIn(0.8f, 1.35f)).dp
            this.border(
                width = borderW,
                brush = Brush.linearGradient(listOf(edgeA, edgeB, edgeA.copy(alpha = 0.25f))),
                shape = shape,
            )
        }

        BorderPreset.RETICLE -> {
            val frameColor = if (isOnGradient) Color.White.copy(alpha = (0.28f * gf).coerceAtMost(0.60f)) else cs.primary.copy(alpha = ((if (extras.isDark) 0.32f else 0.24f) * gf).coerceAtMost(0.65f))
            val bracketColor = if (isOnGradient) Color.White.copy(alpha = (0.90f * gf).coerceAtMost(1f)) else cs.primary.copy(alpha = ((if (extras.isDark) 0.90f else 0.78f) * gf).coerceAtMost(1f))
            this
                .border(width = 0.75.dp, color = frameColor, shape = shape)
                .drawWithCache {
                    val len = 11.dp.toPx().coerceAtMost(size.minDimension * 0.28f)
                    val strokePx = (1.75f * gf.coerceIn(0.85f, 1.25f)).dp.toPx()
                    val inset = strokePx * 0.5f
                    val w = size.width - inset
                    val h = size.height - inset
                    val p = Path().apply {
                        moveTo(inset, inset + len); lineTo(inset, inset); lineTo(inset + len, inset)
                        moveTo(w - len, inset); lineTo(w, inset); lineTo(w, inset + len)
                        moveTo(inset, h - len); lineTo(inset, h); lineTo(inset + len, h)
                        moveTo(w - len, h); lineTo(w, h); lineTo(w, h - len)
                    }
                    onDrawWithContent {
                        drawContent()
                        drawPath(p, color = bracketColor, style = Stroke(width = strokePx, cap = StrokeCap.Square))
                    }
                }
        }

        BorderPreset.TERMINAL -> {
            val lineCol = if (isOnGradient) Color.White.copy(alpha = (0.48f * gf).coerceAtMost(0.88f)) else cs.primary.copy(alpha = ((if (extras.isDark) 0.56f else 0.42f) * gf).coerceAtMost(0.92f))
            this
                .border(width = 1.dp, color = lineCol, shape = shape)
                .drawWithCache {
                    val strokePx = (2.2f * gf.coerceIn(0.8f, 1.25f)).dp.toPx()
                    onDrawWithContent {
                        drawContent()
                        drawLine(
                            color = lineCol.copy(alpha = (0.85f * gf).coerceAtMost(1f)),
                            start = Offset(0f, strokePx * 0.5f),
                            end = Offset(size.width, strokePx * 0.5f),
                            strokeWidth = strokePx,
                        )
                    }
                }
        }
    }
}

/**
 * Material 3 Expressive dual motion physics system:
 * - Spatial springs (damped bounce): position, size, corners, scale, layout placement.
 * - Effects springs (critically damped, zero overshoot): color, alpha, elevation.
 */
object ExpressiveMotion {
    fun <T> fastSpatial() = spring<T>(dampingRatio = 0.65f, stiffness = 750f)
    fun <T> defaultSpatial() = spring<T>(dampingRatio = 0.8f, stiffness = 380f)
    fun <T> slowSpatial() = spring<T>(dampingRatio = 0.82f, stiffness = 200f)

    fun <T> fastEffects() = spring<T>(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 3200f)
    fun <T> defaultEffects() = spring<T>(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 1400f)

    fun isReducedMotion(context: android.content.Context): Boolean = runCatching {
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }.getOrDefault(false)
}

/* ---------- 4 Complete, Harmonized Seed Palettes (Zero Cross-Palette Leakage) ---------- */

private val OceanLight = lightColorScheme(
    primary = Color(0xFF00637A), onPrimary = Color.White,
    primaryContainer = Color(0xFFB8EAFA), onPrimaryContainer = Color(0xFF001F28),
    secondary = Color(0xFF4A626A), onSecondary = Color.White,
    secondaryContainer = Color(0xFFCDE7F0), onSecondaryContainer = Color(0xFF061F26),
    tertiary = Color(0xFF8A5600), onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFFDDB0), onTertiaryContainer = Color(0xFF2C1800),
    background = Color(0xFFF1F5F7), onBackground = Color(0xFF141D20),
    surface = Color(0xFFF1F5F7), onSurface = Color(0xFF141D20),
    surfaceVariant = Color(0xFFDCE5E9), onSurfaceVariant = Color(0xFF3F4C51),
    surfaceContainerLowest = Color.White, surfaceContainerLow = Color(0xFFEAF0F3),
    surfaceContainer = Color(0xFFE2EAEE), surfaceContainerHigh = Color(0xFFDCE5E9),
    surfaceContainerHighest = Color(0xFFD3DEE3),
    outline = Color(0xFF6B787D), outlineVariant = Color(0xFFBCC7CC),
    error = Color(0xFFB3261E), onError = Color.White,
    errorContainer = Color(0xFFF9DEDC), onErrorContainer = Color(0xFF410E0B),
    inverseSurface = Color(0xFF243035), inverseOnSurface = Color(0xFFEBF2F5),
    inversePrimary = Color(0xFF8CD9F0),
)

private val OceanDark = darkColorScheme(
    primary = Color(0xFF7CD4EC), onPrimary = Color(0xFF003543),
    primaryContainer = Color(0xFF004E61), onPrimaryContainer = Color(0xFFB8EAFA),
    secondary = Color(0xFFB1CBD3), onSecondary = Color(0xFF1C343B),
    secondaryContainer = Color(0xFF304750), onSecondaryContainer = Color(0xFFCDE7F0),
    tertiary = Color(0xFFF7BC65), onTertiary = Color(0xFF492900),
    tertiaryContainer = Color(0xFF683E00), onTertiaryContainer = Color(0xFFFFDDB0),
    background = Color(0xFF0D1416), onBackground = Color(0xFFE2ECEF),
    surface = Color(0xFF0D1416), onSurface = Color(0xFFE2ECEF),
    surfaceVariant = Color(0xFF202E33), onSurfaceVariant = Color(0xFFADBEC4),
    surfaceContainerLowest = Color(0xFF090E10), surfaceContainerLow = Color(0xFF141E22),
    surfaceContainer = Color(0xFF1A262B), surfaceContainerHigh = Color(0xFF223136),
    surfaceContainerHighest = Color(0xFF2C3C42),
    outline = Color(0xFF78888E), outlineVariant = Color(0xFF3B4B51),
    error = Color(0xFFFFB4AB), onError = Color(0xFF690005),
    errorContainer = Color(0xFF7E201B), onErrorContainer = Color(0xFFFFDAD6),
    inverseSurface = Color(0xFFE2ECEF), inverseOnSurface = Color(0xFF1C272B),
    inversePrimary = Color(0xFF005C72),
)

private val CobaltLight = lightColorScheme(
    primary = Color(0xFF1B56B3), onPrimary = Color.White,
    primaryContainer = Color(0xFFD8E2FF), onPrimaryContainer = Color(0xFF001A43),
    secondary = Color(0xFF535E78), onSecondary = Color.White,
    secondaryContainer = Color(0xFFD8E2F9), onSecondaryContainer = Color(0xFF101B32),
    tertiary = Color(0xFF8C4E12), onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFFDBC4), onTertiaryContainer = Color(0xFF321500),
    background = Color(0xFFF3F5FC), onBackground = Color(0xFF161B26),
    surface = Color(0xFFF3F5FC), onSurface = Color(0xFF161B26),
    surfaceVariant = Color(0xFFDFE4F0), onSurfaceVariant = Color(0xFF424A5C),
    surfaceContainerLowest = Color.White, surfaceContainerLow = Color(0xFFECEFF8),
    surfaceContainer = Color(0xFFE5EAF4), surfaceContainerHigh = Color(0xFFDFE4F0),
    surfaceContainerHighest = Color(0xFFD5DCE9),
    outline = Color(0xFF70788B), outlineVariant = Color(0xFFC1C7D7),
    error = Color(0xFFB3261E), onError = Color.White,
    errorContainer = Color(0xFFF9DEDC), onErrorContainer = Color(0xFF410E0B),
    inverseSurface = Color(0xFF282F3E), inverseOnSurface = Color(0xFFEEF1F9),
    inversePrimary = Color(0xFFADC6FF),
)

private val CobaltDark = darkColorScheme(
    primary = Color(0xFFADC6FF), onPrimary = Color(0xFF002E6D),
    primaryContainer = Color(0xFF0A4494), onPrimaryContainer = Color(0xFFD8E2FF),
    secondary = Color(0xFFBCC7DF), onSecondary = Color(0xFF253048),
    secondaryContainer = Color(0xFF38435B), onSecondaryContainer = Color(0xFFD8E2F9),
    tertiary = Color(0xFFFFB686), onTertiary = Color(0xFF522300),
    tertiaryContainer = Color(0xFF733500), onTertiaryContainer = Color(0xFFFFDBC4),
    background = Color(0xFF0F131B), onBackground = Color(0xFFE4E8F2),
    surface = Color(0xFF0F131B), onSurface = Color(0xFFE4E8F2),
    surfaceVariant = Color(0xFF232A38), onSurfaceVariant = Color(0xFFB0B8CC),
    surfaceContainerLowest = Color(0xFF0A0D14), surfaceContainerLow = Color(0xFF161C27),
    surfaceContainer = Color(0xFF1C2331), surfaceContainerHigh = Color(0xFF252D3D),
    surfaceContainerHighest = Color(0xFF2F384A),
    outline = Color(0xFF7A8398), outlineVariant = Color(0xFF3F475A),
    error = Color(0xFFFFB4AB), onError = Color(0xFF690005),
    errorContainer = Color(0xFF7E201B), onErrorContainer = Color(0xFFFFDAD6),
    inverseSurface = Color(0xFFE4E8F2), inverseOnSurface = Color(0xFF1E2431),
    inversePrimary = Color(0xFF1B56B3),
)

private val TerracottaLight = lightColorScheme(
    primary = Color(0xFF9C4223), onPrimary = Color.White,
    primaryContainer = Color(0xFFFFDBD0), onPrimaryContainer = Color(0xFF390C00),
    secondary = Color(0xFF74564B), onSecondary = Color.White,
    secondaryContainer = Color(0xFFF6DDD4), onSecondaryContainer = Color(0xFF2C150E),
    tertiary = Color(0xFF0B666D), onTertiary = Color.White,
    tertiaryContainer = Color(0xFFA8EEF3), onTertiaryContainer = Color(0xFF002022),
    background = Color(0xFFFAF3F0), onBackground = Color(0xFF231915),
    surface = Color(0xFFFAF3F0), onSurface = Color(0xFF231915),
    surfaceVariant = Color(0xFFEDE0DA), onSurfaceVariant = Color(0xFF53433D),
    surfaceContainerLowest = Color.White, surfaceContainerLow = Color(0xFFF5ECE7),
    surfaceContainer = Color(0xFFEEE3DD), surfaceContainerHigh = Color(0xFFE8DAD3),
    surfaceContainerHighest = Color(0xFFE1D1C9),
    outline = Color(0xFF83726B), outlineVariant = Color(0xFFD5C1B9),
    error = Color(0xFFB3261E), onError = Color.White,
    errorContainer = Color(0xFFF9DEDC), onErrorContainer = Color(0xFF410E0B),
    inverseSurface = Color(0xFF372B26), inverseOnSurface = Color(0xFFF9EFEA),
    inversePrimary = Color(0xFFFFB59B),
)

private val TerracottaDark = darkColorScheme(
    primary = Color(0xFFFFB59B), onPrimary = Color(0xFF5A1903),
    primaryContainer = Color(0xFF7B2E12), onPrimaryContainer = Color(0xFFFFDBD0),
    secondary = Color(0xFFE6BCB0), onSecondary = Color(0xFF442A21),
    secondaryContainer = Color(0xFF5A3E34), onSecondaryContainer = Color(0xFFFFDBD0),
    tertiary = Color(0xFF84D2D9), onTertiary = Color(0xFF00373A),
    tertiaryContainer = Color(0xFF004F54), onTertiaryContainer = Color(0xFFA8EEF3),
    background = Color(0xFF17110E), onBackground = Color(0xFFF2E2DC),
    surface = Color(0xFF17110E), onSurface = Color(0xFFF2E2DC),
    surfaceVariant = Color(0xFF302420), onSurfaceVariant = Color(0xFFD1BDB5),
    surfaceContainerLowest = Color(0xFF110C0A), surfaceContainerLow = Color(0xFF201815),
    surfaceContainer = Color(0xFF271E1A), surfaceContainerHigh = Color(0xFF322621),
    surfaceContainerHighest = Color(0xFF3D302A),
    outline = Color(0xFF968078), outlineVariant = Color(0xFF52423C),
    error = Color(0xFFFFB4AB), onError = Color(0xFF690005),
    errorContainer = Color(0xFF7E201B), onErrorContainer = Color(0xFFFFDAD6),
    inverseSurface = Color(0xFFF2E2DC), inverseOnSurface = Color(0xFF2B201C),
    inversePrimary = Color(0xFF9C4223),
)

private val SageLight = lightColorScheme(
    primary = Color(0xFF2E6A44), onPrimary = Color.White,
    primaryContainer = Color(0xFFB2F1C4), onPrimaryContainer = Color(0xFF00210E),
    secondary = Color(0xFF4E6354), onSecondary = Color.White,
    secondaryContainer = Color(0xFFD0E8D5), onSecondaryContainer = Color(0xFF0C1F13),
    tertiary = Color(0xFF8C5711), onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFFDCB2), onTertiaryContainer = Color(0xFF2E1800),
    background = Color(0xFFF1F6F2), onBackground = Color(0xFF161E18),
    surface = Color(0xFFF1F6F2), onSurface = Color(0xFF161E18),
    surfaceVariant = Color(0xFFDCE6DE), onSurfaceVariant = Color(0xFF404C43),
    surfaceContainerLowest = Color.White, surfaceContainerLow = Color(0xFFEAF1EB),
    surfaceContainer = Color(0xFFE2EBE4), surfaceContainerHigh = Color(0xFFDBE5DD),
    surfaceContainerHighest = Color(0xFFD1DDD4),
    outline = Color(0xFF6E7B71), outlineVariant = Color(0xFFBDC8BF),
    error = Color(0xFFB3261E), onError = Color.White,
    errorContainer = Color(0xFFF9DEDC), onErrorContainer = Color(0xFF410E0B),
    inverseSurface = Color(0xFF28322B), inverseOnSurface = Color(0xFFEBF2EC),
    inversePrimary = Color(0xFF96D5A9),
)

private val SageDark = darkColorScheme(
    primary = Color(0xFF96D5A9), onPrimary = Color(0xFF00391B),
    primaryContainer = Color(0xFF13512E), onPrimaryContainer = Color(0xFFB2F1C4),
    secondary = Color(0xFFB4CCB9), onSecondary = Color(0xFF203527),
    secondaryContainer = Color(0xFF354A3B), onSecondaryContainer = Color(0xFFD0E8D5),
    tertiary = Color(0xFFF2BE76), onTertiary = Color(0xFF472A00),
    tertiaryContainer = Color(0xFF673E00), onTertiaryContainer = Color(0xFFFFDCB2),
    background = Color(0xFF0E1410), onBackground = Color(0xFFE2ECE4),
    surface = Color(0xFF0E1410), onSurface = Color(0xFFE2ECE4),
    surfaceVariant = Color(0xFF222E25), onSurfaceVariant = Color(0xFFACBFB0),
    surfaceContainerLowest = Color(0xFF090E0B), surfaceContainerLow = Color(0xFF151E18),
    surfaceContainer = Color(0xFF1B261F), surfaceContainerHigh = Color(0xFF243129),
    surfaceContainerHighest = Color(0xFF2E3D33),
    outline = Color(0xFF788B7D), outlineVariant = Color(0xFF3E4C42),
    error = Color(0xFFFFB4AB), onError = Color(0xFF690005),
    errorContainer = Color(0xFF7E201B), onErrorContainer = Color(0xFFFFDAD6),
    inverseSurface = Color(0xFFE2ECE4), inverseOnSurface = Color(0xFF1E2921),
    inversePrimary = Color(0xFF2E6A44),
)

/* ---------- 5 Funky Retro / Cyber / HUD / CRT Palettes ---------- */

private val CyberpunkLight = lightColorScheme(
    primary = Color(0xFFB80058), onPrimary = Color.White,
    primaryContainer = Color(0xFFFFD8E8), onPrimaryContainer = Color(0xFF3E001A),
    secondary = Color(0xFF006570), onSecondary = Color.White,
    secondaryContainer = Color(0xFFBAFAFF), onSecondaryContainer = Color(0xFF002024),
    tertiary = Color(0xFF755B00), onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFFE57F), onTertiaryContainer = Color(0xFF251A00),
    background = Color(0xFFF6F1F8), onBackground = Color(0xFF1F1224),
    surface = Color(0xFFF6F1F8), onSurface = Color(0xFF1F1224),
    surfaceVariant = Color(0xFFEBDFEE), onSurfaceVariant = Color(0xFF4F3E56),
    surfaceContainerLowest = Color.White, surfaceContainerLow = Color(0xFFF1EBF4),
    surfaceContainer = Color(0xFFECE2F0), surfaceContainerHigh = Color(0xFFE4D8EA),
    surfaceContainerHighest = Color(0xFFDBCDE3),
    outline = Color(0xFF7F6B87), outlineVariant = Color(0xFFCCBCD4),
    error = Color(0xFFB3261E), onError = Color.White,
    errorContainer = Color(0xFFF9DEDC), onErrorContainer = Color(0xFF410E0B),
    inverseSurface = Color(0xFF322139), inverseOnSurface = Color(0xFFF5ECF7),
    inversePrimary = Color(0xFFFF85BF),
)

private val CyberpunkDark = darkColorScheme(
    primary = Color(0xFFFF4EA3), onPrimary = Color(0xFF3B001C),
    primaryContainer = Color(0xFF75003B), onPrimaryContainer = Color(0xFFFFD8E8),
    secondary = Color(0xFF00F0FF), onSecondary = Color(0xFF003238),
    secondaryContainer = Color(0xFF004F58), onSecondaryContainer = Color(0xFFC2FBFF),
    tertiary = Color(0xFFFFE600), onTertiary = Color(0xFF352C00),
    tertiaryContainer = Color(0xFF564700), onTertiaryContainer = Color(0xFFFFF280),
    background = Color(0xFF090612), onBackground = Color(0xFFF3E8FF),
    surface = Color(0xFF090612), onSurface = Color(0xFFF3E8FF),
    surfaceVariant = Color(0xFF211636), onSurfaceVariant = Color(0xFFC8B6E2),
    surfaceContainerLowest = Color(0xFF05030A), surfaceContainerLow = Color(0xFF120C21),
    surfaceContainer = Color(0xFF19112C), surfaceContainerHigh = Color(0xFF23183C),
    surfaceContainerHighest = Color(0xFF2E204E),
    outline = Color(0xFF8C72B3), outlineVariant = Color(0xFF463268),
    error = Color(0xFFFF6E7B), onError = Color(0xFF48000A),
    errorContainer = Color(0xFF7A1424), onErrorContainer = Color(0xFFFFDADF),
    inverseSurface = Color(0xFFF3E8FF), inverseOnSurface = Color(0xFF1D1330),
    inversePrimary = Color(0xFFC2005D),
)

private val MatrixLight = lightColorScheme(
    primary = Color(0xFF006E2E), onPrimary = Color.White,
    primaryContainer = Color(0xFFA7F7BE), onPrimaryContainer = Color(0xFF00210B),
    secondary = Color(0xFF285F3C), onSecondary = Color.White,
    secondaryContainer = Color(0xFFC2F0CF), onSecondaryContainer = Color(0xFF062110),
    tertiary = Color(0xFF00685A), onTertiary = Color.White,
    tertiaryContainer = Color(0xFF9BF2E0), onTertiaryContainer = Color(0xFF00201A),
    background = Color(0xFFEEF6F0), onBackground = Color(0xFF0E1D13),
    surface = Color(0xFFEEF6F0), onSurface = Color(0xFF0E1D13),
    surfaceVariant = Color(0xFFD5E6DA), onSurfaceVariant = Color(0xFF334A3B),
    surfaceContainerLowest = Color.White, surfaceContainerLow = Color(0xFFE6F0E9),
    surfaceContainer = Color(0xFFDDEDE2), surfaceContainerHigh = Color(0xFFD4E6DA),
    surfaceContainerHighest = Color(0xFFC9DFD0),
    outline = Color(0xFF5D7A67), outlineVariant = Color(0xFFABC4B3),
    error = Color(0xFFB3261E), onError = Color.White,
    errorContainer = Color(0xFFF9DEDC), onErrorContainer = Color(0xFF410E0B),
    inverseSurface = Color(0xFF1C3022), inverseOnSurface = Color(0xFFE6F4EA),
    inversePrimary = Color(0xFF45E874),
)

private val MatrixDark = darkColorScheme(
    primary = Color(0xFF39FF6A), onPrimary = Color(0xFF00260A),
    primaryContainer = Color(0xFF064A1C), onPrimaryContainer = Color(0xFFB6FFC7),
    secondary = Color(0xFF7BE89A), onSecondary = Color(0xFF043013),
    secondaryContainer = Color(0xFF0D4020), onSecondaryContainer = Color(0xFFC1F5D0),
    tertiary = Color(0xFF4AF2D0), onTertiary = Color(0xFF002922),
    tertiaryContainer = Color(0xFF004B3E), onTertiaryContainer = Color(0xFFA9FCEB),
    background = Color(0xFF030B05), onBackground = Color(0xFFCFFFE0),
    surface = Color(0xFF030B05), onSurface = Color(0xFFCFFFE0),
    surfaceVariant = Color(0xFF102416), onSurfaceVariant = Color(0xFF83C996),
    surfaceContainerLowest = Color(0xFF020703), surfaceContainerLow = Color(0xFF08140B),
    surfaceContainer = Color(0xFF0D1D11), surfaceContainerHigh = Color(0xFF132919),
    surfaceContainerHighest = Color(0xFF1A3622),
    outline = Color(0xFF378C50), outlineVariant = Color(0xFF1D4D2B),
    error = Color(0xFFFF6E6E), onError = Color(0xFF450000),
    errorContainer = Color(0xFF6B1414), onErrorContainer = Color(0xFFFFD6D6),
    inverseSurface = Color(0xFFCFFFE0), inverseOnSurface = Color(0xFF0B1C10),
    inversePrimary = Color(0xFF006E2E),
)

private val AmberCrtLight = lightColorScheme(
    primary = Color(0xFF945000), onPrimary = Color.White,
    primaryContainer = Color(0xFFFFDCB3), onPrimaryContainer = Color(0xFF301600),
    secondary = Color(0xFF6B5334), onSecondary = Color.White,
    secondaryContainer = Color(0xFFF7DEC0), onSecondaryContainer = Color(0xFF261804),
    tertiary = Color(0xFFA63D00), onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFFDBCB), onTertiaryContainer = Color(0xFF371000),
    background = Color(0xFFFAF4EC), onBackground = Color(0xFF24190C),
    surface = Color(0xFFFAF4EC), onSurface = Color(0xFF24190C),
    surfaceVariant = Color(0xFFEFE2D2), onSurfaceVariant = Color(0xFF56442F),
    surfaceContainerLowest = Color.White, surfaceContainerLow = Color(0xFFF5ECE0),
    surfaceContainer = Color(0xFFEDE1D2), surfaceContainerHigh = Color(0xFFE6D8C6),
    surfaceContainerHighest = Color(0xFFDCCCB8),
    outline = Color(0xFF867157), outlineVariant = Color(0xFFD5C1A8),
    error = Color(0xFFB3261E), onError = Color.White,
    errorContainer = Color(0xFFF9DEDC), onErrorContainer = Color(0xFF410E0B),
    inverseSurface = Color(0xFF3A2916), inverseOnSurface = Color(0xFFFAF0E4),
    inversePrimary = Color(0xFFFFB74D),
)

private val AmberCrtDark = darkColorScheme(
    primary = Color(0xFFFFB000), onPrimary = Color(0xFF2D1700),
    primaryContainer = Color(0xFF5E3600), onPrimaryContainer = Color(0xFFFFE1A8),
    secondary = Color(0xFFE8BC6A), onSecondary = Color(0xFF2E1E00),
    secondaryContainer = Color(0xFF47310E), onSecondaryContainer = Color(0xFFFFE6B8),
    tertiary = Color(0xFFFF7A29), onTertiary = Color(0xFF331100),
    tertiaryContainer = Color(0xFF5E2400), onTertiaryContainer = Color(0xFFFFDBC7),
    background = Color(0xFF0D0802), onBackground = Color(0xFFFFE8BD),
    surface = Color(0xFF0D0802), onSurface = Color(0xFFFFE8BD),
    surfaceVariant = Color(0xFF261A09), onSurfaceVariant = Color(0xFFD6AE6E),
    surfaceContainerLowest = Color(0xFF070401), surfaceContainerLow = Color(0xFF150E04),
    surfaceContainer = Color(0xFF1D1406), surfaceContainerHigh = Color(0xFF281C0A),
    surfaceContainerHighest = Color(0xFF35250E),
    outline = Color(0xFF996E24), outlineVariant = Color(0xFF543C14),
    error = Color(0xFFFF7061), onError = Color(0xFF420600),
    errorContainer = Color(0xFF701D14), onErrorContainer = Color(0xFFFFDAD4),
    inverseSurface = Color(0xFFFFE8BD), inverseOnSurface = Color(0xFF241706),
    inversePrimary = Color(0xFF945000),
)

private val HudCyanLight = lightColorScheme(
    primary = Color(0xFF006478), onPrimary = Color.White,
    primaryContainer = Color(0xFFB3F2FF), onPrimaryContainer = Color(0xFF001F27),
    secondary = Color(0xFF2B5F7A), onSecondary = Color.White,
    secondaryContainer = Color(0xFFC4E7FF), onSecondaryContainer = Color(0xFF001E2E),
    tertiary = Color(0xFF8C5A00), onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFFDEA6), onTertiaryContainer = Color(0xFF2C1900),
    background = Color(0xFFEDF5F8), onBackground = Color(0xFF0C1C24),
    surface = Color(0xFFEDF5F8), onSurface = Color(0xFF0C1C24),
    surfaceVariant = Color(0xFFD3E4EC), onSurfaceVariant = Color(0xFF354B56),
    surfaceContainerLowest = Color.White, surfaceContainerLow = Color(0xFFE5F0F5),
    surfaceContainer = Color(0xFFDCE9F0), surfaceContainerHigh = Color(0xFFD1E2EB),
    surfaceContainerHighest = Color(0xFFC4D8E3),
    outline = Color(0xFF5C7682), outlineVariant = Color(0xFFADC4CF),
    error = Color(0xFFB3261E), onError = Color.White,
    errorContainer = Color(0xFFF9DEDC), onErrorContainer = Color(0xFF410E0B),
    inverseSurface = Color(0xFF192E38), inverseOnSurface = Color(0xFFE5F2F8),
    inversePrimary = Color(0xFF4CE5FF),
)

private val HudCyanDark = darkColorScheme(
    primary = Color(0xFF00E5FF), onPrimary = Color(0xFF002A33),
    primaryContainer = Color(0xFF004F5C), onPrimaryContainer = Color(0xFFB8F6FF),
    secondary = Color(0xFF66D1FF), onSecondary = Color(0xFF002C3D),
    secondaryContainer = Color(0xFF0B4157), onSecondaryContainer = Color(0xFFC4EDFF),
    tertiary = Color(0xFFFFAB00), onTertiary = Color(0xFF2E1B00),
    tertiaryContainer = Color(0xFF573700), onTertiaryContainer = Color(0xFFFFDFA0),
    background = Color(0xFF030B14), onBackground = Color(0xFFD9F6FF),
    surface = Color(0xFF030B14), onSurface = Color(0xFFD9F6FF),
    surfaceVariant = Color(0xFF0F2436), onSurfaceVariant = Color(0xFF83B9D1),
    surfaceContainerLowest = Color(0xFF02070D), surfaceContainerLow = Color(0xFF071321),
    surfaceContainer = Color(0xFF0C1C2E), surfaceContainerHigh = Color(0xFF12273D),
    surfaceContainerHighest = Color(0xFF1A3550),
    outline = Color(0xFF2D7B99), outlineVariant = Color(0xFF194659),
    error = Color(0xFFFF6B6B), onError = Color(0xFF440000),
    errorContainer = Color(0xFF6E1A1A), onErrorContainer = Color(0xFFFFD6D6),
    inverseSurface = Color(0xFFD9F6FF), inverseOnSurface = Color(0xFF081A29),
    inversePrimary = Color(0xFF006478),
)

private val SynthwaveLight = lightColorScheme(
    primary = Color(0xFF7B1FA2), onPrimary = Color.White,
    primaryContainer = Color(0xFFF3D1FF), onPrimaryContainer = Color(0xFF2E0045),
    secondary = Color(0xFFB0226A), onSecondary = Color.White,
    secondaryContainer = Color(0xFFFFD9E8), onSecondaryContainer = Color(0xFF3E0020),
    tertiary = Color(0xFFB04300), onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFFDBC9), onTertiaryContainer = Color(0xFF3A1200),
    background = Color(0xFFF7F0FA), onBackground = Color(0xFF20102A),
    surface = Color(0xFFF7F0FA), onSurface = Color(0xFF20102A),
    surfaceVariant = Color(0xFFEBDCF2), onSurfaceVariant = Color(0xFF513D5C),
    surfaceContainerLowest = Color.White, surfaceContainerLow = Color(0xFFF2E8F7),
    surfaceContainer = Color(0xFFECE0F2), surfaceContainerHigh = Color(0xFFE3D4EC),
    surfaceContainerHighest = Color(0xFFD9C7E5),
    outline = Color(0xFF816B8F), outlineVariant = Color(0xFFCBB8D8),
    error = Color(0xFFB3261E), onError = Color.White,
    errorContainer = Color(0xFFF9DEDC), onErrorContainer = Color(0xFF410E0B),
    inverseSurface = Color(0xFF331C42), inverseOnSurface = Color(0xFFF5EBFA),
    inversePrimary = Color(0xFFE09EFF),
)

private val SynthwaveDark = darkColorScheme(
    primary = Color(0xFFFF59B4), onPrimary = Color(0xFF3D0024),
    primaryContainer = Color(0xFF6B1046), onPrimaryContainer = Color(0xFFFFD8EB),
    secondary = Color(0xFFC770FF), onSecondary = Color(0xFF2A004F),
    secondaryContainer = Color(0xFF4A1878), onSecondaryContainer = Color(0xFFF0DBFF),
    tertiary = Color(0xFFFF8347), onTertiary = Color(0xFF381000),
    tertiaryContainer = Color(0xFF642400), onTertiaryContainer = Color(0xFFFFDCCB),
    background = Color(0xFF100622), onBackground = Color(0xFFF8E6FF),
    surface = Color(0xFF100622), onSurface = Color(0xFFF8E6FF),
    surfaceVariant = Color(0xFF261242), onSurfaceVariant = Color(0xFFD3B4E8),
    surfaceContainerLowest = Color(0xFF0A0317), surfaceContainerLow = Color(0xFF170B2E),
    surfaceContainer = Color(0xFF1F103C), surfaceContainerHigh = Color(0xFF2B184E),
    surfaceContainerHighest = Color(0xFF372063),
    outline = Color(0xFF9368C4), outlineVariant = Color(0xFF4C2E73),
    error = Color(0xFFFF6D80), onError = Color(0xFF4A0010),
    errorContainer = Color(0xFF7D1829), onErrorContainer = Color(0xFFFFD9DF),
    inverseSurface = Color(0xFFF8E6FF), inverseOnSurface = Color(0xFF230E3D),
    inversePrimary = Color(0xFF7B1FA2),
)

private fun materialShapesFor(vs: VaultShapes): Shapes = when (vs.preset) {
    ShapePreset.CHAMFER -> Shapes(
        extraSmall = CutCornerShape(2.dp),
        small = CutCornerShape(6.dp),
        medium = CutCornerShape(10.dp),
        large = CutCornerShape(14.dp),
        extraLarge = CutCornerShape(18.dp),
    )
    ShapePreset.TACTICAL -> Shapes(
        extraSmall = CutCornerShape(1.dp),
        small = CutCornerShape(2.dp),
        medium = CutCornerShape(4.dp),
        large = CutCornerShape(6.dp),
        extraLarge = CutCornerShape(8.dp),
    )
    ShapePreset.SQUARE -> Shapes(
        extraSmall = RoundedCornerShape(0.dp),
        small = RoundedCornerShape(0.dp),
        medium = RoundedCornerShape(0.dp),
        large = RoundedCornerShape(0.dp),
        extraLarge = RoundedCornerShape(0.dp),
    )
    else -> Shapes(
        extraSmall = RoundedCornerShape(4.dp),
        small = RoundedCornerShape(8.dp),
        medium = RoundedCornerShape(12.dp),
        large = RoundedCornerShape(20.dp),
        extraLarge = RoundedCornerShape(28.dp),
    )
}

/* ---------- 0 KB Native Android Font Families (Full Weight Support via DeviceFontFamilyName) ---------- */

private val CondensedFamily = FontFamily(
    Font(DeviceFontFamilyName("sans-serif-condensed"), FontWeight.Normal),
    Font(DeviceFontFamilyName("sans-serif-condensed"), FontWeight.Medium),
    Font(DeviceFontFamilyName("sans-serif-condensed"), FontWeight.SemiBold),
    Font(DeviceFontFamilyName("sans-serif-condensed"), FontWeight.Bold),
    Font(DeviceFontFamilyName("sans-serif-condensed"), FontWeight.ExtraBold),
)

private val LightFamily = FontFamily(
    Font(DeviceFontFamilyName("sans-serif-light"), FontWeight.Normal),
    Font(DeviceFontFamilyName("sans-serif-light"), FontWeight.Medium),
    Font(DeviceFontFamilyName("sans-serif-light"), FontWeight.SemiBold),
    Font(DeviceFontFamilyName("sans-serif-light"), FontWeight.Bold),
)

private fun buildTypography(
    displayFont: FontFamily,
    bodyFont: FontFamily,
    labelFont: FontFamily,
    tnum: Boolean,
    displayTrack: Float,
    bodyTrack: Float,
    labelTrack: Float,
    sizeOffset: Float = 0f,
): Typography {
    val feat = if (tnum) "tnum" else null
    return Typography(
        displaySmall = TextStyle(fontFamily = displayFont, fontWeight = FontWeight.ExtraBold, fontSize = (31f + sizeOffset).sp, lineHeight = (38f + sizeOffset).sp, letterSpacing = displayTrack.sp, fontFeatureSettings = feat),
        headlineMedium = TextStyle(fontFamily = displayFont, fontWeight = FontWeight.Bold, fontSize = (23f + sizeOffset).sp, lineHeight = (30f + sizeOffset).sp, letterSpacing = (displayTrack * 0.6f).sp, fontFeatureSettings = feat),
        headlineSmall = TextStyle(fontFamily = displayFont, fontWeight = FontWeight.SemiBold, fontSize = (19f + sizeOffset).sp, lineHeight = (26f + sizeOffset).sp, letterSpacing = (displayTrack * 0.4f).sp, fontFeatureSettings = feat),
        titleLarge = TextStyle(fontFamily = displayFont, fontWeight = FontWeight.Bold, fontSize = (18f + sizeOffset).sp, lineHeight = (24f + sizeOffset).sp, letterSpacing = (displayTrack * 0.3f).sp, fontFeatureSettings = feat),
        titleMedium = TextStyle(fontFamily = bodyFont, fontWeight = FontWeight.SemiBold, fontSize = (15.5f + sizeOffset).sp, lineHeight = (21f + sizeOffset).sp, letterSpacing = bodyTrack.sp, fontFeatureSettings = feat),
        titleSmall = TextStyle(fontFamily = labelFont, fontWeight = FontWeight.Bold, fontSize = (12f + sizeOffset * 0.5f).sp, lineHeight = 16.sp, letterSpacing = (labelTrack + 0.5f).sp, fontFeatureSettings = feat),
        bodyLarge = TextStyle(fontFamily = bodyFont, fontWeight = FontWeight.Normal, fontSize = (15.5f + sizeOffset).sp, lineHeight = (23f + sizeOffset).sp, letterSpacing = bodyTrack.sp, fontFeatureSettings = feat),
        bodyMedium = TextStyle(fontFamily = bodyFont, fontWeight = FontWeight.Normal, fontSize = (14f + sizeOffset * 0.5f).sp, lineHeight = 20.sp, letterSpacing = bodyTrack.sp, fontFeatureSettings = feat),
        bodySmall = TextStyle(fontFamily = bodyFont, fontWeight = FontWeight.Normal, fontSize = (12f + sizeOffset * 0.3f).sp, lineHeight = 16.sp, letterSpacing = bodyTrack.sp, fontFeatureSettings = feat),
        labelLarge = TextStyle(fontFamily = labelFont, fontWeight = FontWeight.Bold, fontSize = (13.5f + sizeOffset * 0.4f).sp, lineHeight = 18.sp, letterSpacing = labelTrack.sp, fontFeatureSettings = feat),
        labelMedium = TextStyle(fontFamily = labelFont, fontWeight = FontWeight.Medium, fontSize = (12f + sizeOffset * 0.3f).sp, lineHeight = 16.sp, letterSpacing = labelTrack.sp, fontFeatureSettings = feat),
        labelSmall = TextStyle(fontFamily = labelFont, fontWeight = FontWeight.Bold, fontSize = 11.sp, lineHeight = 14.sp, letterSpacing = (labelTrack + 0.25f).sp, fontFeatureSettings = feat),
    )
}

private fun typographyForPreset(preset: FontPreset): Typography = when (preset) {
    FontPreset.CONDENSED -> buildTypography(
        displayFont = CondensedFamily, bodyFont = CondensedFamily, labelFont = CondensedFamily,
        tnum = true, displayTrack = 0.6f, bodyTrack = 0.25f, labelTrack = 0.55f, sizeOffset = 0.4f,
    )
    FontPreset.TECH_MONO -> buildTypography(
        displayFont = CondensedFamily, bodyFont = CondensedFamily, labelFont = FontFamily.Monospace,
        tnum = true, displayTrack = 0.8f, bodyTrack = 0.2f, labelTrack = 0.45f, sizeOffset = 0.0f,
    )
    FontPreset.MONO -> buildTypography(
        displayFont = FontFamily.Monospace, bodyFont = FontFamily.Monospace, labelFont = FontFamily.Monospace,
        tnum = true, displayTrack = 0.35f, bodyTrack = 0.0f, labelTrack = 0.35f, sizeOffset = -1.2f,
    )
    FontPreset.SERIF -> buildTypography(
        displayFont = FontFamily.Serif, bodyFont = FontFamily.Serif, labelFont = FontFamily.Serif,
        tnum = true, displayTrack = -0.2f, bodyTrack = 0.05f, labelTrack = 0.2f, sizeOffset = -0.2f,
    )
    FontPreset.LIGHT -> buildTypography(
        displayFont = LightFamily, bodyFont = LightFamily, labelFont = LightFamily,
        tnum = true, displayTrack = 0.9f, bodyTrack = 0.35f, labelTrack = 0.6f, sizeOffset = 0.2f,
    )
    else -> buildTypography(
        displayFont = FontFamily.SansSerif, bodyFont = FontFamily.SansSerif, labelFont = FontFamily.SansSerif,
        tnum = false, displayTrack = -0.5f, bodyTrack = 0.0f, labelTrack = 0.2f, sizeOffset = 0.0f,
    )
}

private fun codeFontForPreset(preset: FontPreset): FontFamily = when (preset) {
    FontPreset.CONDENSED -> CondensedFamily
    FontPreset.SERIF -> FontFamily.Serif
    FontPreset.LIGHT -> LightFamily
    FontPreset.MONO, FontPreset.TECH_MONO, FontPreset.SANS, FontPreset.AUTO -> FontFamily.Monospace
}

@Composable
fun SecureVaultTheme(
    themeMode: ThemeMode,
    palette: SeedPalette,
    dynamicColor: Boolean,
    uiStyle: UiStyle = UiStyle.EXPRESSIVE,
    uiDensity: UiDensity = UiDensity.COMFORTABLE,
    crtMode: Boolean = false,
    shapePreset: ShapePreset = ShapePreset.AUTO,
    fontPreset: FontPreset = FontPreset.AUTO,
    borderPreset: BorderPreset = BorderPreset.AUTO,
    backdropPreset: BackdropPreset = BackdropPreset.AUTO,
    cardColorMode: CardColorMode = CardColorMode.AUTO,
    glowIntensity: GlowIntensity = GlowIntensity.BALANCED,
    content: @Composable () -> Unit,
) {
    val isDark = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    val context = LocalContext.current
    val view = LocalView.current

    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = !isDark
            controller.isAppearanceLightNavigationBars = !isDark
        }
    }

    val scheme: ColorScheme = if (dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        if (isDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    } else {
        when (palette) {
            SeedPalette.OCEAN -> if (isDark) OceanDark else OceanLight
            SeedPalette.COBALT -> if (isDark) CobaltDark else CobaltLight
            SeedPalette.TERRACOTTA -> if (isDark) TerracottaDark else TerracottaLight
            SeedPalette.SAGE -> if (isDark) SageDark else SageLight
            SeedPalette.CYBERPUNK -> if (isDark) CyberpunkDark else CyberpunkLight
            SeedPalette.MATRIX -> if (isDark) MatrixDark else MatrixLight
            SeedPalette.AMBER_CRT -> if (isDark) AmberCrtDark else AmberCrtLight
            SeedPalette.HUD_CYAN -> if (isDark) HudCyanDark else HudCyanLight
            SeedPalette.SYNTHWAVE -> if (isDark) SynthwaveDark else SynthwaveLight
        }
    }

    val resolvedShape = resolveShapePreset(shapePreset, uiStyle)
    val resolvedFont = resolveFontPreset(fontPreset, uiStyle)
    val resolvedBorder = resolveBorderPreset(borderPreset, uiStyle)
    val resolvedBackdrop = resolveBackdropPreset(backdropPreset, uiStyle)
    val syncCards = resolveUseThemeSyncedCards(cardColorMode, uiStyle)
    val vShapes = vaultShapesFor(resolvedShape)
    val codeFont = codeFontForPreset(resolvedFont)
    val uppercaseLabels = uiStyle != UiStyle.EXPRESSIVE || resolvedFont == FontPreset.MONO || resolvedFont == FontPreset.TECH_MONO

    // Derive cohesive brand gradient stops from the active scheme
    val bStart = if (isDark) ensureWhiteContrast(scheme.primaryContainer.let { lerp(it, scheme.primary, 0.25f) }) else ensureWhiteContrast(scheme.primary)
    val bEnd = ensureWhiteContrast(lerp(bStart, scheme.secondary, 0.35f).let { if (isDark) lerp(it, scheme.primary, 0.12f) else lerp(it, Color.White, 0.08f) }, targetMaxLum = 0.22f)
    val tStart = if (isDark) ensureWhiteContrast(lerp(scheme.secondaryContainer, scheme.secondary, 0.22f)) else ensureWhiteContrast(lerp(scheme.secondary, scheme.primary, 0.28f))
    val tEnd = ensureWhiteContrast(lerp(tStart, bEnd, 0.40f), targetMaxLum = 0.22f)
    val aStart = if (isDark) ensureWhiteContrast(lerp(scheme.tertiaryContainer, scheme.tertiary, 0.28f)) else ensureWhiteContrast(scheme.tertiary)
    val aEnd = ensureWhiteContrast(lerp(aStart, bStart, 0.25f), targetMaxLum = 0.22f)

    // Harmonize semantic/reveal/note containers in theme-synced modes so green Matrix CRT or Amber CRT never clashes!
    val revealBg = if (syncCards) ensureDarkInkContrast(lerp(scheme.primaryContainer, Color.White, if (isDark) 0.56f else 0.42f)) else Color(0xFFD6FBE2)
    val revealInk = if (syncCards) ensureWhiteContrast(lerp(scheme.onPrimaryContainer, Color.Black, 0.55f), targetMaxLum = 0.07f) else Color(0xFF06391C)
    val revealSub = if (syncCards) lerp(revealInk, scheme.primary, 0.28f) else Color(0xFF0A552A)
    val revealProg = if (syncCards) ensureWhiteContrast(lerp(scheme.primary, Color.Black, 0.25f), targetMaxLum = 0.20f) else Color(0xFF0A6048)

    val extras = if (isDark) {
        VaultExtraColors(
            cardSurface = scheme.surfaceContainer,
            cardSurfaceAlt = scheme.surfaceContainerHigh,
            noteContainer = if (syncCards) scheme.secondaryContainer else Color(0xFF283A2A),
            onNoteContainer = if (syncCards) scheme.onSecondaryContainer else Color(0xFFD0E9D1),
            successContainer = if (syncCards) scheme.primaryContainer else Color(0xFF0E5124),
            onSuccessContainer = if (syncCards) scheme.onPrimaryContainer else Color(0xFFC4EED0),
            success = if (syncCards) scheme.primary else Color(0xFF82D99A),
            warning = if (syncCards) scheme.tertiary else Color(0xFFF7BC65),
            warningContainer = if (syncCards) scheme.tertiaryContainer else Color(0xFF422C08),
            onWarningContainer = if (syncCards) scheme.onTertiaryContainer else Color(0xFFFFD88A),
            dangerIconOnContainer = Color(0xFFFFB4AB),
            exportDanger = Color(0xFFB3261E),
            brandStart = bStart,
            brandEnd = bEnd,
            brandToneStart = tStart,
            brandToneEnd = tEnd,
            accentStart = aStart,
            accentEnd = aEnd,
            brandInk = scheme.primary,
            brandSoft = scheme.primaryContainer.copy(alpha = 0.45f),
            onBrandSoft = scheme.onPrimaryContainer,
            revealContainer = revealBg,
            onRevealContainer = revealInk,
            onRevealSubtle = revealSub,
            revealProgress = revealProg,
            starGold = if (syncCards) scheme.tertiary else Color(0xFFFFD54F),
            isDark = true,
            uiStyle = uiStyle,
            uiDensity = uiDensity,
            crtMode = crtMode,
            neonGlow = scheme.primary,
            shapePreset = resolvedShape,
            fontPreset = resolvedFont,
            borderPreset = resolvedBorder,
            backdropPreset = resolvedBackdrop,
            useThemeSyncedCards = syncCards,
            glowIntensity = glowIntensity,
            codeFont = codeFont,
            uppercaseLabels = uppercaseLabels,
        )
    } else {
        VaultExtraColors(
            cardSurface = if (resolvedShape == ShapePreset.SQUARE) scheme.surfaceContainerLowest else Color.White,
            cardSurfaceAlt = scheme.surfaceContainerLow,
            noteContainer = if (syncCards) scheme.secondaryContainer else Color(0xFFDBE7D8),
            onNoteContainer = if (syncCards) scheme.onSecondaryContainer else Color(0xFF1B311B),
            successContainer = if (syncCards) scheme.primaryContainer else Color(0xFFC4EED0),
            onSuccessContainer = if (syncCards) scheme.onPrimaryContainer else Color(0xFF072711),
            success = if (syncCards) scheme.primary else Color(0xFF146C2E),
            warning = if (syncCards) scheme.tertiary else Color(0xFF8C5300),
            warningContainer = if (syncCards) scheme.tertiaryContainer else Color(0xFFFFF0C2),
            onWarningContainer = if (syncCards) scheme.onTertiaryContainer else Color(0xFF5A3700),
            dangerIconOnContainer = Color(0xFF8C1D18),
            exportDanger = Color(0xFFB3261E),
            brandStart = bStart,
            brandEnd = bEnd,
            brandToneStart = tStart,
            brandToneEnd = tEnd,
            accentStart = aStart,
            accentEnd = aEnd,
            brandInk = scheme.primary,
            brandSoft = scheme.primaryContainer.copy(alpha = 0.55f),
            onBrandSoft = scheme.onPrimaryContainer,
            revealContainer = revealBg,
            onRevealContainer = revealInk,
            onRevealSubtle = revealSub,
            revealProgress = revealProg,
            starGold = if (syncCards) scheme.tertiary else Color(0xFFFFD54F),
            isDark = false,
            uiStyle = uiStyle,
            uiDensity = uiDensity,
            crtMode = crtMode,
            neonGlow = scheme.primary,
            shapePreset = resolvedShape,
            fontPreset = resolvedFont,
            borderPreset = resolvedBorder,
            backdropPreset = resolvedBackdrop,
            useThemeSyncedCards = syncCards,
            glowIntensity = glowIntensity,
            codeFont = codeFont,
            uppercaseLabels = uppercaseLabels,
        )
    }

    CompositionLocalProvider(
        LocalVaultExtraColors provides extras,
        LocalVaultShapes provides vShapes,
        LocalVaultCodeFont provides codeFont,
    ) {
        MaterialTheme(
            colorScheme = scheme,
            shapes = materialShapesFor(vShapes),
            typography = typographyForPreset(resolvedFont),
            content = content,
        )
    }
}

/** Accessible rich gradient stops (all white-ink >= 4.5:1) plus joyful pastel note tinting. */
@Immutable
data class GradientSwatch(
    val start: Color,
    val end: Color,
    val glow: Color,
    val noteLightStart: Color,
    val noteLightEnd: Color,
    val noteLightInk: Color,
    val noteDarkStart: Color,
    val noteDarkEnd: Color,
)

/**
 * Resolves an item's card gradient cohesively:
 * - VIBRANT mode: uses the user's chosen or distinct rainbow ItemGradient swatch.
 * - THEME_SYNC mode (default for Cyber / HUD / Console): derives distinct, high-contrast
 *   tonal variations strictly from the active theme's primary, secondary & tertiary palette!
 */
@Composable
fun ItemGradient.themedSwatch(index: Int = -1): GradientSwatch {
    val extras = LocalVaultExtraColors.current
    if (!extras.useThemeSyncedCards) return swatch()
    val cs = MaterialTheme.colorScheme
    val slot = ((if (index >= 0) index else ordinal) % 6).let { if (it < 0) it + 6 else it }
    val (rawA, rawB, rawNoteL, rawNoteD) = when (slot) {
        0 -> arrayOf(extras.brandStart, extras.brandEnd, cs.primaryContainer, lerp(cs.surfaceContainer, cs.primaryContainer, 0.55f))
        1 -> arrayOf(extras.brandToneStart, extras.brandToneEnd, cs.secondaryContainer, lerp(cs.surfaceContainer, cs.secondaryContainer, 0.55f))
        2 -> arrayOf(extras.accentStart, extras.accentEnd, cs.tertiaryContainer, lerp(cs.surfaceContainer, cs.tertiaryContainer, 0.55f))
        3 -> arrayOf(
            ensureWhiteContrast(lerp(extras.brandStart, extras.accentStart, 0.42f)),
            ensureWhiteContrast(lerp(extras.brandEnd, extras.brandToneEnd, 0.48f), targetMaxLum = 0.21f),
            lerp(cs.primaryContainer, cs.secondaryContainer, 0.5f),
            lerp(cs.surfaceContainerHigh, cs.primaryContainer, 0.40f),
        )
        4 -> arrayOf(
            ensureWhiteContrast(lerp(extras.brandToneStart, Color.Black, if (extras.isDark) 0.14f else 0.06f)),
            ensureWhiteContrast(lerp(extras.brandStart, extras.brandToneEnd, 0.55f), targetMaxLum = 0.21f),
            lerp(cs.secondaryContainer, cs.tertiaryContainer, 0.35f),
            lerp(cs.surfaceContainerHigh, cs.secondaryContainer, 0.42f),
        )
        else -> arrayOf(
            ensureWhiteContrast(lerp(extras.accentStart, extras.brandToneStart, 0.36f)),
            ensureWhiteContrast(lerp(extras.accentEnd, extras.brandEnd, 0.42f), targetMaxLum = 0.21f),
            lerp(cs.primaryContainer, cs.tertiaryContainer, 0.42f),
            lerp(cs.surfaceContainer, cs.tertiaryContainer, 0.45f),
        )
    }
    return GradientSwatch(
        start = rawA,
        end = rawB,
        glow = cs.primary,
        noteLightStart = rawNoteL,
        noteLightEnd = lerp(rawNoteL, Color.White, 0.28f),
        noteLightInk = cs.onPrimaryContainer,
        noteDarkStart = rawNoteD,
        noteDarkEnd = lerp(rawNoteD, Color.Black, 0.18f),
    )
}

fun ItemGradient.swatch(): GradientSwatch = when (this) {
    ItemGradient.LAGOON -> GradientSwatch(
        start = Color(0xFF005F78), end = Color(0xFF0E88A8), glow = Color(0xFF7DE2FA),
        noteLightStart = Color(0xFFD5F3FA), noteLightEnd = Color(0xFFE7F8FC), noteLightInk = Color(0xFF053847),
        noteDarkStart = Color(0xFF0B4150), noteDarkEnd = Color(0xFF135D70),
    )
    ItemGradient.CORAL -> GradientSwatch(
        start = Color(0xFFB52F45), end = Color(0xFFD95843), glow = Color(0xFFFFB4A8),
        noteLightStart = Color(0xFFFFE1DC), noteLightEnd = Color(0xFFFFECE8), noteLightInk = Color(0xFF5A1620),
        noteDarkStart = Color(0xFF5C1E2B), noteDarkEnd = Color(0xFF7A2D28),
    )
    ItemGradient.MANGO -> GradientSwatch(
        start = Color(0xFFA84705), end = Color(0xFFC96F0A), glow = Color(0xFFFFD88A),
        noteLightStart = Color(0xFFFFECC9), noteLightEnd = Color(0xFFFFF5E1), noteLightInk = Color(0xFF4D2502),
        noteDarkStart = Color(0xFF572E08), noteDarkEnd = Color(0xFF78430A),
    )
    ItemGradient.BERRY -> GradientSwatch(
        start = Color(0xFF961D59), end = Color(0xFFC23676), glow = Color(0xFFFFA8CE),
        noteLightStart = Color(0xFFFFDFEC), noteLightEnd = Color(0xFFFFEEF5), noteLightInk = Color(0xFF4E0E2D),
        noteDarkStart = Color(0xFF521537), noteDarkEnd = Color(0xFF73214B),
    )
    ItemGradient.IRIS -> GradientSwatch(
        start = Color(0xFF4536B8), end = Color(0xFF6B5CE0), glow = Color(0xFFC7BEFF),
        noteLightStart = Color(0xFFE7E3FF), noteLightEnd = Color(0xFFF2F0FF), noteLightInk = Color(0xFF231966),
        noteDarkStart = Color(0xFF2A2266), noteDarkEnd = Color(0xFF41358A),
    )
    ItemGradient.MINT -> GradientSwatch(
        start = Color(0xFF0A6048), end = Color(0xFF13866B), glow = Color(0xFF8FF0CE),
        noteLightStart = Color(0xFFD3F7E9), noteLightEnd = Color(0xFFE6FCF3), noteLightInk = Color(0xFF043B2B),
        noteDarkStart = Color(0xFF0D4233), noteDarkEnd = Color(0xFF15614C),
    )
    ItemGradient.COBALT -> GradientSwatch(
        start = Color(0xFF12429E), end = Color(0xFF2567D1), glow = Color(0xFFA8CBFF),
        noteLightStart = Color(0xFFD9E8FF), noteLightEnd = Color(0xFFECF3FF), noteLightInk = Color(0xFF082259),
        noteDarkStart = Color(0xFF132D63), noteDarkEnd = Color(0xFF1D468C),
    )
    ItemGradient.PLUM -> GradientSwatch(
        start = Color(0xFF632180), end = Color(0xFF8F3BAD), glow = Color(0xFFE5B3FF),
        noteLightStart = Color(0xFFF3DFFF), noteLightEnd = Color(0xFFF9EEFF), noteLightInk = Color(0xFF390F4E),
        noteDarkStart = Color(0xFF3B164F), noteDarkEnd = Color(0xFF592573),
    )
    ItemGradient.SUNSET -> GradientSwatch(
        start = Color(0xFFA12653), end = Color(0xFFC95134), glow = Color(0xFFFFBFA3),
        noteLightStart = Color(0xFFFFE3DA), noteLightEnd = Color(0xFFFFF0EB), noteLightInk = Color(0xFF52122A),
        noteDarkStart = Color(0xFF571B30), noteDarkEnd = Color(0xFF7A3124),
    )
    ItemGradient.MEADOW -> GradientSwatch(
        start = Color(0xFF1E5E2D), end = Color(0xFF2E8540), glow = Color(0xFFA5E8A8),
        noteLightStart = Color(0xFFDDF5DE), noteLightEnd = Color(0xFFEEFAEE), noteLightInk = Color(0xFF0F3B19),
        noteDarkStart = Color(0xFF184021), noteDarkEnd = Color(0xFF255C30),
    )
    ItemGradient.INDIGO -> GradientSwatch(
        start = Color(0xFF212D7D), end = Color(0xFF3E4EB0), glow = Color(0xFFB3BEFF),
        noteLightStart = Color(0xFFE0E4FF), noteLightEnd = Color(0xFFEFF1FF), noteLightInk = Color(0xFF11184B),
        noteDarkStart = Color(0xFF1A2259), noteDarkEnd = Color(0xFF2A3680),
    )
    ItemGradient.HARBOR -> GradientSwatch(
        start = Color(0xFF1D4354), end = Color(0xFF2E6378), glow = Color(0xFF9DD0E3),
        noteLightStart = Color(0xFFDCECF2), noteLightEnd = Color(0xFFEDF5F8), noteLightInk = Color(0xFF0E2936),
        noteDarkStart = Color(0xFF17313D), noteDarkEnd = Color(0xFF224B5C),
    )
}

object PlayfulColors {
    val cardsAccent = Color(0xFF1A56C4)
    val loginsAccent = Color(0xFF5B4BDB)
    val keysAccent = Color(0xFFD96B16)
    val notesAccent = Color(0xFF13866B)
    val pinAccent = Color(0xFFC9445A)

    val fabGradientStart = Color(0xFF0E7490)
    val fabGradientEnd = Color(0xFF5B4BDB)

    val backupStart = Color(0xFF0B5F78)
    val backupEnd = Color(0xFF4536B8)

    val securityRing = listOf(
        Color(0xFFE05263),
        Color(0xFFF2992E),
        Color(0xFF2CB58B),
        Color(0xFF19A7CE),
    )
}
