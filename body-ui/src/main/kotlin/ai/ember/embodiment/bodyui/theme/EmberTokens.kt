package ai.ember.embodiment.bodyui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Ember design tokens: every color, duration and dimension used by :body-ui lives here.
 * Palette is lifted from James's reference portrait: deep black/charcoal with amber-gold glow.
 */
object EmberColors {
    // Surfaces (near-black, warm)
    val Void = Color(0xFF0B0907)
    val Charcoal = Color(0xFF14100C)
    val Surface = Color(0xFF1A1510)
    val SurfaceHigh = Color(0xFF241C13)
    val Outline = Color(0xFF4A3516)
    val Scrim = Color(0xCC0B0907)

    // Glow ramp (low -> high heat)
    val AmberDeep = Color(0xFFFF8F00)
    val Amber = Color(0xFFFFB300)
    val Gold = Color(0xFFFFC94D)
    val Champagne = Color(0xFFFFE4A4)
    val HotWhite = Color(0xFFFFF3D6)
    val Flare = Color(0xFFFF7E16)

    // Text
    val TextPrimary = Color(0xFFF6E7C8)
    val TextDim = Color(0xFFAE9568)

    // Semantic
    val Danger = Color(0xFFFF5A36)
    val DangerSoft = Color(0x33FF5A36)
}

object EmberMotion {
    /** Cross-fade between two state styles. */
    const val StateTransitionSeconds = 0.55f
    /** One full inhale+exhale of the idle breath. */
    const val BreathPeriodSeconds = 4.4f
    /** Orb vertical float period. */
    const val OrbBobPeriodSeconds = 3.2f
    /** Listening badge pulse (ms). */
    const val BadgePulseMillis = 1100
    /** Amplitude smoothing: fast attack, slow release (per 60 fps frame). */
    const val AmpAttack = 0.45f
    const val AmpRelease = 0.12f
    /** Cubic ease-out used for every style transition: 1 - (1 - t)^3. */
    fun settle(t: Float): Float { val k = 1f - t; return 1f - k * k * k }
}

object EmberDims {
    val ScreenPadding = 16.dp
    val ChipHeight = 32.dp
    val ControlSize = 48.dp          // pause + kill switch slot (min touch target)
    val ControlGap = 10.dp
    val BubbleSize = 96.dp
    val CornerLarge = 20.dp
    val StrokeHair = 1.dp
    val LabelTracking = 2.2f         // sp, wide-tracked caps labels (poster mood)
    val TitleTracking = 9f
    val LabelSize = 11.sp
    val BodySize = 15.sp
    val TitleSize = 26.sp
}
