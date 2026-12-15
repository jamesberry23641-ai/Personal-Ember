package ai.ember.embodiment.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/** Minimal dark/amber theme. The Body Designer owns real theming; swap this out when it lands. */
private val Scheme = darkColorScheme(
    primary = Color(0xFFFFB000),
    onPrimary = Color(0xFF0B0906),
    background = Color(0xFF0B0906),
    surface = Color(0xFF16120B),
    onBackground = Color(0xFFF3E9D2),
    onSurface = Color(0xFFF3E9D2),
    surfaceVariant = Color(0xFF241D10),
    onSurfaceVariant = Color(0xFFBFB08A),
    error = Color(0xFFFF6B5B),
)

@Composable
fun EmberTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = Scheme, content = content)
}
