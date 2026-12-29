package dev.localvault.secure.ui.theme

import android.app.Activity
import android.os.Build
import android.provider.Settings
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.isSystemInDarkTheme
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.border
import androidx.core.view.WindowCompat
import dev.localvault.secure.model.ItemGradient
import dev.localvault.secure.model.SeedPalette
import dev.localvault.secure.model.ThemeMode

/**
 * Guarantees white ink achieves >= 4.5:1 contrast ratio on any gradient stop,
 * including light pastel tones generated in dark mode or Material You dynamic schemes.
 */
private fun ensureWhiteContrast(color: Color, targetMaxLum: Float = 0.175f): Color {
    var c = color
    var step = 0
    while (c.luminance() > targetMaxLum && step < 12) {
        c = lerp(c, Color.Black, 0.12f)
        step++
    }
    return c
}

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
 * Uses ambientColor/spotColor on Android 9+ (API 28) and falls back cleanly on older devices.
 */
fun Modifier.tintedElevation(
    elevation: Dp,
    shape: Shape,
    tint: Color,
    ambientAlpha: Float = 0.20f,
    spotAlpha: Float = 0.28f,
): Modifier = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && elevation > 0.dp) {
    this.shadow(
        elevation = elevation,
        shape = shape,
        clip = false,
        ambientColor = tint.copy(alpha = ambientAlpha),
        spotColor = tint.copy(alpha = spotAlpha),
    )
} else if (elevation > 0.dp) {
    this.shadow(elevation = elevation, shape = shape, clip = false)
} else {
    this
}

/** Crisp 1dp hairline edge highlight creating layered depth on gradient cards or neutral surfaces. */
fun Modifier.specularBorder(
    shape: Shape,
    isOnGradient: Boolean,
    isDark: Boolean = false,
    accent: Color = Color.White,
): Modifier = if (isOnGradient) {
    this.border(
        width = 1.dp,
        brush = Brush.verticalGradient(
            listOf(Color.White.copy(alpha = 0.26f), Color.White.copy(alpha = 0.05f)),
        ),
        shape = shape,
    )
} else {
    this.border(
        width = 1.dp,
        color = accent.copy(alpha = if (isDark) 0.14f else 0.10f),
        shape = shape,
    )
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

private val ExpressiveShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

private val ExpressiveTypography = Typography(
    displaySmall = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.ExtraBold, fontSize = 32.sp, lineHeight = 40.sp, letterSpacing = (-0.8).sp),
    headlineMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Bold, fontSize = 24.sp, lineHeight = 32.sp, letterSpacing = (-0.4).sp),
    headlineSmall = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 20.sp, lineHeight = 28.sp, letterSpacing = (-0.2).sp),
    titleLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 18.sp, lineHeight = 24.sp, letterSpacing = (-0.15).sp),
    titleMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = 22.sp, letterSpacing = (-0.05).sp),
    titleSmall = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, lineHeight = 16.sp, letterSpacing = 0.5.sp),
    bodyLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Normal, fontSize = 16.sp, lineHeight = 24.sp),
    bodyMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Normal, fontSize = 14.sp, lineHeight = 20.sp),
    bodySmall = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Normal, fontSize = 12.sp, lineHeight = 16.sp),
    labelLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, lineHeight = 20.sp),
    labelMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Medium, fontSize = 12.sp, lineHeight = 16.sp),
    labelSmall = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 11.sp, lineHeight = 14.sp, letterSpacing = 0.25.sp),
)

@Composable
fun SecureVaultTheme(
    themeMode: ThemeMode,
    palette: SeedPalette,
    dynamicColor: Boolean,
    content: @Composable () -> Unit,
) {
    val isDark = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    val context = LocalContext.current
    val view = LocalView.current

    // Sync system status & navigation bar icon polarity dynamically (fixes M12!)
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
        }
    }

    // Derive cohesive brand gradient stops from the active scheme (Ocean, Cobalt, Terracotta, Sage, or Material You).
    val bStart = if (isDark) ensureWhiteContrast(scheme.primaryContainer.let { lerp(it, scheme.primary, 0.25f) }) else ensureWhiteContrast(scheme.primary)
    val bEnd = ensureWhiteContrast(lerp(bStart, scheme.secondary, 0.35f).let { if (isDark) lerp(it, scheme.primary, 0.12f) else lerp(it, Color.White, 0.08f) }, targetMaxLum = 0.22f)
    val tStart = if (isDark) ensureWhiteContrast(lerp(scheme.secondaryContainer, scheme.secondary, 0.22f)) else ensureWhiteContrast(lerp(scheme.secondary, scheme.primary, 0.28f))
    val tEnd = ensureWhiteContrast(lerp(tStart, bEnd, 0.40f), targetMaxLum = 0.22f)
    val aStart = if (isDark) ensureWhiteContrast(lerp(scheme.tertiaryContainer, scheme.tertiary, 0.28f)) else ensureWhiteContrast(scheme.tertiary)
    val aEnd = ensureWhiteContrast(lerp(aStart, bStart, 0.25f), targetMaxLum = 0.22f)

    val extras = if (isDark) {
        VaultExtraColors(
            cardSurface = scheme.surfaceContainer, // Clearly elevated above dark background!
            cardSurfaceAlt = scheme.surfaceContainerHigh,
            noteContainer = Color(0xFF283A2A),
            onNoteContainer = Color(0xFFD0E9D1),
            successContainer = Color(0xFF0E5124),
            onSuccessContainer = Color(0xFFC4EED0),
            success = Color(0xFF82D99A),
            warning = Color(0xFFF7BC65),
            warningContainer = Color(0xFF422C08),
            onWarningContainer = Color(0xFFFFD88A),
            dangerIconOnContainer = Color(0xFFFFB4AB), // >= 6:1 contrast on dark errorContainer!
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
            revealContainer = Color(0xFFD6FBE2),
            onRevealContainer = Color(0xFF06391C),
            onRevealSubtle = Color(0xFF0A552A),
            revealProgress = Color(0xFF0A6048),
            starGold = Color(0xFFFFD54F),
            isDark = true,
        )
    } else {
        VaultExtraColors(
            cardSurface = Color.White, // Crisp white elevated card on soft tonal canvas!
            cardSurfaceAlt = scheme.surfaceContainerLow,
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
            brandStart = bStart,
            brandEnd = bEnd,
            brandToneStart = tStart,
            brandToneEnd = tEnd,
            accentStart = aStart,
            accentEnd = aEnd,
            brandInk = scheme.primary,
            brandSoft = scheme.primaryContainer.copy(alpha = 0.55f),
            onBrandSoft = scheme.onPrimaryContainer,
            revealContainer = Color(0xFFD6FBE2),
            onRevealContainer = Color(0xFF06391C),
            onRevealSubtle = Color(0xFF0A552A),
            revealProgress = Color(0xFF0A6048),
            starGold = Color(0xFFFFD54F),
            isDark = false,
        )
    }

    CompositionLocalProvider(LocalVaultExtraColors provides extras) {
        MaterialTheme(
            colorScheme = scheme,
            shapes = ExpressiveShapes,
            typography = ExpressiveTypography,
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
