package bg.hanzi.learn.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/**
 * Curated color system for Hanzi BG ("Modern Jade & Vermilion Seal").
 *
 * Designed specifically for an online/mobile Chinese language learning app:
 * - High-clarity Jade Emerald primary for calm focus, progress, and positive momentum.
 * - Warm Cinnabar Seal secondary for cultural identity and accents.
 * - Imperial Gold tertiary for streaks, badges, and milestones.
 * - Layered neutral paper surfaces (#F6F8F7 canvas + #FFFFFF bordered cards)
 *   for WCAG AAA legibility on dense CJK characters and Cyrillic glosses.
 *
 * Dynamic Material You wallpaper colors are intentionally disabled by default
 * so semantic feedback (correct/wrong/hard/streak) and brand identity stay
 * consistent across every Android device.
 */
private val LightColors = lightColorScheme(
    primary = Color(0xFF0F8B6D),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFD4F5EA),
    onPrimaryContainer = Color(0xFF04382A),
    secondary = Color(0xFFD14334),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFFFE4E0),
    onSecondaryContainer = Color(0xFF4A100A),
    tertiary = Color(0xFFC87D00),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFFFF0C7),
    onTertiaryContainer = Color(0xFF3E2400),
    error = Color(0xFFDC2626),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFEE2E2),
    onErrorContainer = Color(0xFF7F1D1D),
    background = Color(0xFFF5F7F6),
    onBackground = Color(0xFF111A17),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF111A17),
    surfaceVariant = Color(0xFFECF1EF),
    onSurfaceVariant = Color(0xFF4E5E58),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF9FBFA),
    surfaceContainer = Color(0xFFF0F4F2),
    surfaceContainerHigh = Color(0xFFE7EEEC),
    surfaceContainerHighest = Color(0xFFDEE7E4),
    outline = Color(0xFFB8C7C1),
    outlineVariant = Color(0xFFDCE5E1),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF4DD4AC),
    onPrimary = Color(0xFF00382A),
    primaryContainer = Color(0xFF0B5744),
    onPrimaryContainer = Color(0xFFD4F5EA),
    secondary = Color(0xFFFF8A7A),
    onSecondary = Color(0xFF56130C),
    secondaryContainer = Color(0xFF7A2218),
    onSecondaryContainer = Color(0xFFFFE4E0),
    tertiary = Color(0xFFFFC247),
    onTertiary = Color(0xFF422700),
    tertiaryContainer = Color(0xFF5F3A00),
    onTertiaryContainer = Color(0xFFFFF0C7),
    error = Color(0xFFF87171),
    onError = Color(0xFF450A0A),
    errorContainer = Color(0xFF7F1D1D),
    onErrorContainer = Color(0xFFFEE2E2),
    background = Color(0xFF0E1412),
    onBackground = Color(0xFFECF2F0),
    surface = Color(0xFF161F1C),
    onSurface = Color(0xFFECF2F0),
    surfaceVariant = Color(0xFF212D29),
    onSurfaceVariant = Color(0xFFA9BAB4),
    surfaceContainerLowest = Color(0xFF0B100E),
    surfaceContainerLow = Color(0xFF161F1C),
    surfaceContainer = Color(0xFF1B2623),
    surfaceContainerHigh = Color(0xFF23302C),
    surfaceContainerHighest = Color(0xFF2C3B36),
    outline = Color(0xFF485A54),
    outlineVariant = Color(0xFF293632),
)

@Immutable
data class HanziSemanticColors(
    val success: Color,
    val onSuccess: Color,
    val successContainer: Color,
    val onSuccessContainer: Color,
    val warning: Color,
    val onWarning: Color,
    val warningContainer: Color,
    val onWarningContainer: Color,
    val info: Color,
    val onInfo: Color,
    val infoContainer: Color,
    val onInfoContainer: Color,
    val cardBorder: Color,
    val canvasPaper: Color,
    val canvasGrid: Color,
    val canvasGuide: Color,
    val canvasNextGuide: Color,
    val canvasInk: Color,
    val canvasTraced: Color,
)

private val LightSemanticColors = HanziSemanticColors(
    success = Color(0xFF16A34A),
    onSuccess = Color(0xFFFFFFFF),
    successContainer = Color(0xFFDCFCE7),
    onSuccessContainer = Color(0xFF14532D),
    warning = Color(0xFFD97706),
    onWarning = Color(0xFFFFFFFF),
    warningContainer = Color(0xFFFEF3C7),
    onWarningContainer = Color(0xFF78350F),
    info = Color(0xFF0284C7),
    onInfo = Color(0xFFFFFFFF),
    infoContainer = Color(0xFFE0F2FE),
    onInfoContainer = Color(0xFF0C4A6E),
    cardBorder = Color(0xFFDCE5E1),
    canvasPaper = Color(0xFFFFFDF9),
    canvasGrid = Color(0xFFC9D6D0),
    canvasGuide = Color(0xFFB5C4BE),
    canvasNextGuide = Color(0xFF0F8B6D),
    canvasInk = Color(0xFF111A17),
    canvasTraced = Color(0xFF0F8B6D),
)

private val DarkSemanticColors = HanziSemanticColors(
    success = Color(0xFF4ADE80),
    onSuccess = Color(0xFF052E16),
    successContainer = Color(0xFF123F24),
    onSuccessContainer = Color(0xFFDCFCE7),
    warning = Color(0xFFFBBF24),
    onWarning = Color(0xFF451A03),
    warningContainer = Color(0xFF472C06),
    onWarningContainer = Color(0xFFFEF3C7),
    info = Color(0xFF38BDF8),
    onInfo = Color(0xFF082F49),
    infoContainer = Color(0xFF0D3B56),
    onInfoContainer = Color(0xFFE0F2FE),
    cardBorder = Color(0xFF2A3833),
    canvasPaper = Color(0xFF1B2421),
    canvasGrid = Color(0xFF354540),
    canvasGuide = Color(0xFF4D6059),
    canvasNextGuide = Color(0xFF4DD4AC),
    canvasInk = Color(0xFFECF2F0),
    canvasTraced = Color(0xFF4DD4AC),
)

val LocalHanziSemanticColors = staticCompositionLocalOf { LightSemanticColors }

val HanziShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

/**
 * Standardised spacing, radius, and touch-target dimensions aligned with
 * WCAG 2.2 / Material 3 and leading language-learning apps.
 */
object HanziDimens {
    val ScreenPadding = 16.dp
    val CardPadding = 18.dp
    val CardCorner = 20.dp
    val ButtonCorner = 16.dp
    val ChipCorner = 12.dp
    val PrimaryButtonHeight = 54.dp
    val SecondaryButtonHeight = 48.dp
    val OptionMinHeight = 56.dp
    val MinTouchTarget = 48.dp
    val ProgressBarHeight = 10.dp
    val TraceCanvasMax = 264.dp
    val StrokePreviewSize = 112.dp
}

object HanziTheme {
    val semanticColors: HanziSemanticColors
        @Composable
        get() = LocalHanziSemanticColors.current
}

@Composable
fun HanziTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) DarkColors else LightColors
    val semanticColors = if (darkTheme) DarkSemanticColors else LightSemanticColors

    CompositionLocalProvider(LocalHanziSemanticColors provides semanticColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = HanziTypography,
            shapes = HanziShapes,
            content = content,
        )
    }
}
