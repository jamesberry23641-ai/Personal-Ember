package ai.ember.embodiment.bodyui.screen

import androidx.compose.animation.core.withInfiniteAnimationFrameNanos
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.produceState
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlin.math.PI
import kotlin.math.sin

/**
 * 0..1 sine pulse with the given period. Runs only while the host is STARTED, at ~30 fps, and is meant
 * to be read inside draw / graphicsLayer lambdas so it never triggers recomposition.
 */
@Composable
internal fun rememberPulse(periodMillis: Int): State<Float> {
    val inspection = LocalInspectionMode.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    return produceState(initialValue = 0.7f, periodMillis, lifecycle) {
        if (inspection) return@produceState
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            var last = 0L
            while (true) {
                val now = withInfiniteAnimationFrameNanos { it }
                if (now - last < 31_000_000L) continue
                last = now
                val ph = ((now / 1_000_000L) % periodMillis).toFloat() / periodMillis
                value = 0.5f + 0.5f * sin(2f * PI.toFloat() * ph)
            }
        }
    }
}
