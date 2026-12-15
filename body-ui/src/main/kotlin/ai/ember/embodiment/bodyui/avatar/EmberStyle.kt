package ai.ember.embodiment.bodyui.avatar

import ai.ember.embodiment.core.contracts.EmberState
import androidx.compose.ui.graphics.Color

/**
 * Per-state look & motion parameters. A state change cross-fades the previous blended style into the
 * target style over [ai.ember.embodiment.bodyui.theme.EmberMotion.StateTransitionSeconds], so every
 * transition is a plain lerp of these numbers (no per-state if/else in the painter).
 *
 * The same table is mirrored in preview-src/ember_renderer.mjs (STYLES) which produced the preview renders.
 */
data class EmberStyle(
    /** Breathing scale amplitude (fraction). */
    val breath: Float,
    /** Resting eye glow 0..1. */
    val eye: Float,
    /** Suit hex-line / earring / emblem glow 0..1. */
    val suit: Float,
    /** Hex lattice overlay strength near the orb + emblem. */
    val lattice: Float,
    /** Hex ripple strength (0 = off). */
    val ripple: Float,
    /** -1 ripples contract toward the orb (listening), +1 expand away (acting/speaking). */
    val rippleDir: Float,
    val orbScale: Float,
    val orbGlow: Float,
    /** Orb cluster spin, rad/s. */
    val orbSpin: Float,
    /** Speed of the chase of lit hexes inside the orb. */
    val chase: Float,
    /** Orbiting hex particle count (fractional = last one fades in). */
    val pCount: Float,
    val pSpeed: Float,
    /** Seeing: vertical amber scan sweep + lattice band. */
    val scan: Float,
    /** Seeing: corner brackets + focus hexes on the eyes. */
    val reticle: Float,
    /** Acting: energy lines extending from the orb. */
    val energy: Float,
    /** Speaking: soft mouth glow weight. */
    val voice: Float,
    /** Vignette darkness (thinking draws the world in). */
    val dim: Float,
    /** How strongly the amplitude input drives each channel. */
    val ampOrb: Float,
    val ampEye: Float,
    val ampRip: Float,
    val ampSuit: Float,
    /** Accent color 0..255 per channel. */
    val accR: Float, val accG: Float, val accB: Float,
) {
    fun lerp(to: EmberStyle, t: Float): EmberStyle = EmberStyle(
        l(breath, to.breath, t), l(eye, to.eye, t), l(suit, to.suit, t), l(lattice, to.lattice, t),
        l(ripple, to.ripple, t), l(rippleDir, to.rippleDir, t), l(orbScale, to.orbScale, t), l(orbGlow, to.orbGlow, t),
        l(orbSpin, to.orbSpin, t), l(chase, to.chase, t), l(pCount, to.pCount, t), l(pSpeed, to.pSpeed, t),
        l(scan, to.scan, t), l(reticle, to.reticle, t), l(energy, to.energy, t), l(voice, to.voice, t), l(dim, to.dim, t),
        l(ampOrb, to.ampOrb, t), l(ampEye, to.ampEye, t), l(ampRip, to.ampRip, t), l(ampSuit, to.ampSuit, t),
        l(accR, to.accR, t), l(accG, to.accG, t), l(accB, to.accB, t),
    )

    val accent: Color get() = Color(accR / 255f, accG / 255f, accB / 255f)

    private fun l(a: Float, b: Float, t: Float) = a + (b - a) * t

    companion object {
        val Idle = EmberStyle(.010f, .28f, .35f, .20f, 0f, -1f, 1.00f, .70f, .22f, .7f, 3f, .45f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 255f, 190f, 60f)
        val Listening = EmberStyle(.012f, .70f, .42f, .32f, 1f, -1f, .94f, .80f, .14f, .4f, 2f, .30f, 0f, 0f, 0f, 0f, .05f, .12f, .55f, 1f, .25f, 255f, 200f, 80f)
        val Thinking = EmberStyle(.006f, .16f, .30f, .30f, 0f, -1f, 1.08f, 1.00f, 1.70f, 3.4f, 8f, 2.2f, 0f, 0f, 0f, 0f, .30f, 0f, 0f, 0f, 0f, 255f, 168f, 38f)
        val Speaking = EmberStyle(.010f, .50f, .50f, .34f, 0f, 1f, 1.00f, .90f, .30f, 1.2f, 4f, .8f, 0f, 0f, 0f, 1f, 0f, .34f, .30f, 0f, .75f, 255f, 206f, 110f)
        val Seeing = EmberStyle(.006f, .92f, .28f, .22f, 0f, -1f, .86f, .50f, .18f, .5f, 2f, .35f, 1f, 1f, 0f, 0f, .10f, 0f, 0f, 0f, 0f, 255f, 228f, 164f)
        val Acting = EmberStyle(.008f, .62f, .85f, .50f, .7f, 1f, 1.22f, 1.30f, 2.40f, 4.5f, 6f, 3.0f, 0f, 0f, 1f, 0f, 0f, 0f, 0f, 0f, 0f, 255f, 126f, 22f)

        fun forState(s: EmberState): EmberStyle = when (s) {
            EmberState.Idle -> Idle
            EmberState.Listening -> Listening
            EmberState.Thinking -> Thinking
            EmberState.Speaking -> Speaking
            EmberState.Seeing -> Seeing
            EmberState.Acting -> Acting
        }
    }
}

/** Normalised anchors on the portrait (fractions of image width/height; image is 880x1199 source px). */
object EmberAnchors {
    const val ImageAspect = 880f / 1199f
    val EyeL = floatArrayOf(0.578f, 0.2535f)
    val EyeR = floatArrayOf(0.7795f, 0.2777f)
    val Mouth = floatArrayOf(0.656f, 0.4245f)
    val Orb = floatArrayOf(0.342f, 0.732f)
    const val OrbRadius = 0.118f           // fraction of image width
    val Emblem = floatArrayOf(0.798f, 0.739f)
    val EarL = floatArrayOf(0.402f, 0.3445f)
    val EarR = floatArrayOf(0.8432f, 0.3812f)
    /** Face reticle rect: x0, y0, x1, y1 */
    val Face = floatArrayOf(0.33f, 0.12f, 0.93f, 0.50f)
}
