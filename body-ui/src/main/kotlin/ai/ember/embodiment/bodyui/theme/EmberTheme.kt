package ai.ember.embodiment.bodyui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

private val EmberColorScheme = darkColorScheme(
    primary = EmberColors.Amber,
    onPrimary = EmberColors.Void,
    primaryContainer = EmberColors.SurfaceHigh,
    onPrimaryContainer = EmberColors.Champagne,
    secondary = EmberColors.Gold,
    onSecondary = EmberColors.Void,
    tertiary = EmberColors.Flare,
    background = EmberColors.Void,
    onBackground = EmberColors.TextPrimary,
    surface = EmberColors.Surface,
    onSurface = EmberColors.TextPrimary,
    surfaceVariant = EmberColors.SurfaceHigh,
    onSurfaceVariant = EmberColors.TextDim,
    outline = EmberColors.Outline,
    error = EmberColors.Danger,
    onError = EmberColors.Void,
)

/** Platform sans only (no font downloads). Elegance comes from light weights + wide tracking. */
private val EmberTypography = Typography(
    displaySmall = TextStyle(
        fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Thin,
        fontSize = EmberDims.TitleSize, letterSpacing = EmberDims.TitleTracking.sp,
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Normal,
        fontSize = EmberDims.BodySize, lineHeight = 21.sp, letterSpacing = 0.2.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Light,
        fontSize = 14.sp, lineHeight = 20.sp, letterSpacing = 0.2.sp,
    ),
    labelLarge = TextStyle(
        fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Medium,
        fontSize = EmberDims.LabelSize, letterSpacing = EmberDims.LabelTracking.sp,
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Medium,
        fontSize = 10.sp, letterSpacing = 1.8.sp,
    ),
)

/** Ember is always dark: black + amber/gold regardless of the system setting. */
@Composable
fun EmberTheme(content: @Composable () -> Unit) {
    @Suppress("UNUSED_VARIABLE") val systemDark = isSystemInDarkTheme()
    MaterialTheme(colorScheme = EmberColorScheme, typography = EmberTypography, content = content)
}
