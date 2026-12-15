package ai.ember.embodiment.bodyui.avatar

import ai.ember.embodiment.bodyui.R
import ai.ember.embodiment.core.contracts.EmberState
import androidx.annotation.DrawableRes
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.withInfiniteAnimationFrameNanos
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlin.math.min

/** Max animation rate while Ember is doing something. The panel is 120 Hz; we deliberately draw 60. */
internal const val ActiveFrameNanos = 15_000_000L      // ~60 fps (accepts every 2nd vsync at 120 Hz)
/** Idle is just a slow breath: 30 fps is visually identical and halves GPU wakeups. */
internal const val IdleFrameNanos = 31_000_000L

/**
 * Wardrobe. Every outfit is a clothed black-and-gold variant of the same portrait framing (same anchors,
 * so all live overlays stay registered). Only [Signature] ships art today; add more by dropping a 720px-wide
 * webp with the same crop in res/drawable-nodpi and adding an entry here.
 */
enum class EmberOutfit(@DrawableRes val drawableRes: Int) {
    Signature(R.drawable.ember_portrait),
}

/** Short human label for each state (used for accessibility and the on-screen state label). */
fun EmberState.label(): String = when (this) {
    EmberState.Idle -> "Resting"
    EmberState.Listening -> "Listening"
    EmberState.Thinking -> "Thinking"
    EmberState.Speaking -> "Speaking"
    EmberState.Seeing -> "Looking"
    EmberState.Acting -> "Acting"
}

/** A painter plus the state that invalidates the draw phase whenever a frame was stepped. */
internal class EmberClock(val painter: EmberPainter, val tick: State<Long>)

/**
 * Owns the frame loop for one [EmberPainter]:
 *  - lifecycle-aware: the loop only runs while the host is at least STARTED (zero wakeups in background);
 *  - throttled: 60 fps when active, 30 fps when idle, regardless of the panel's 120 Hz;
 *  - reduce-motion / IDE preview: no loop, a still pose of the requested state is drawn instead.
 */
@Composable
internal fun rememberEmberClock(state: EmberState, amplitude: Float, reduceMotion: Boolean): EmberClock {
    val painter = remember { EmberPainter() }
    val tick = remember { mutableLongStateOf(0L) }
    val inspection = LocalInspectionMode.current
    val stateNow = rememberUpdatedState(state)
    val ampNow = rememberUpdatedState(amplitude)

    if (inspection) {
        // Android Studio preview: no frame clock, so fast-forward 2.5 s for a lively still.
        remember(state, amplitude) { painter.fastForward(state, 2.5f, amplitude); tick.longValue++; 0 }
    } else {
        LaunchedEffect(state, reduceMotion) {
            painter.setState(state, animate = !reduceMotion)
            if (reduceMotion) { painter.step(0f, ampNow.value); tick.longValue++ }
        }
        if (!reduceMotion) {
            val lifecycle = LocalLifecycleOwner.current.lifecycle
            LaunchedEffect(lifecycle) {
                lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
                    var lastDraw = 0L
                    while (true) {
                        val now = withInfiniteAnimationFrameNanos { it }
                        val gap = if (stateNow.value == EmberState.Idle) IdleFrameNanos else ActiveFrameNanos
                        if (lastDraw != 0L && now - lastDraw < gap) continue
                        val dt = if (lastDraw == 0L) 0f else min(0.05f, (now - lastDraw) / 1_000_000_000f)
                        painter.step(dt, ampNow.value)
                        lastDraw = now
                        tick.longValue = now
                    }
                }
            }
        }
    }
    return remember(painter) { EmberClock(painter, tick) }
}

/**
 * Ember's full body: her portrait with live overlays (breathing, eye glow, suit-line pulse, the hex orb in
 * her palm, ripples, scan, energy lines) for the given [state].
 *
 * @param amplitude 0..1 level: microphone level while Listening, TTS output level while Speaking.
 * @param reduceMotion draw a still pose (honour the system "remove animations" setting).
 * Size it with e.g. Modifier.fillMaxWidth().aspectRatio(EmberAnchors.ImageAspect); the portrait is
 * cropped top-aligned to fill whatever box it gets.
 */
@Composable
fun EmberAvatar(
    state: EmberState,
    amplitude: Float,
    modifier: Modifier = Modifier,
    reduceMotion: Boolean = false,
    outfit: EmberOutfit = EmberOutfit.Signature,
) {
    // Clothed-outfit crossfade (0.6 s): the old outfit stays drawn underneath while the new one fades in.
    var current by remember { mutableStateOf(outfit) }
    var from by remember { mutableStateOf<EmberOutfit?>(null) }
    val fade = remember { Animatable(1f) }
    LaunchedEffect(outfit) {
        if (outfit != current) {
            from = current
            current = outfit
            fade.snapTo(0f)
            fade.animateTo(1f, tween(600, easing = LinearEasing))
            from = null
        }
    }
    val portrait = ImageBitmap.imageResource(current.drawableRes)
    val previous = from?.let { ImageBitmap.imageResource(it.drawableRes) }
    val clock = rememberEmberClock(state, amplitude, reduceMotion)
    Canvas(
        modifier
            .fillMaxSize()
            .semantics { contentDescription = "Ember, " + state.label().lowercase() },
    ) {
        clock.tick.value // read in the draw phase only: frames redraw without recomposing
        clock.painter.drawBody(this, portrait, previous, fade.value)
    }
}
