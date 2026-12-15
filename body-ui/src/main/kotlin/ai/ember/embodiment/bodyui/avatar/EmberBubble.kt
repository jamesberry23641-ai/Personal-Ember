package ai.ember.embodiment.bodyui.avatar

import ai.ember.embodiment.bodyui.R
import ai.ember.embodiment.bodyui.model.MicStatus
import ai.ember.embodiment.bodyui.screen.ListeningBadge
import ai.ember.embodiment.bodyui.theme.EmberColors
import ai.ember.embodiment.bodyui.theme.EmberDims
import ai.ember.embodiment.core.contracts.EmberState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import kotlin.math.roundToInt

/**
 * Compact form for the floating bubble / overlay: Ember's face in a state-colored ring, a mini hex orb badge
 * at the bottom-right, and the mic indicator pinned top-right. The mic badge is drawn last, outside the face
 * clip, so it is always visible and uncovered while the mic is live.
 */
@Composable
fun EmberBubble(
    state: EmberState,
    amplitude: Float,
    mic: MicStatus,
    modifier: Modifier = Modifier,
    size: Dp = EmberDims.BubbleSize,
    reduceMotion: Boolean = false,
    onClick: (() -> Unit)? = null,
) {
    val face = ImageBitmap.imageResource(R.drawable.ember_face)
    val clock = rememberEmberClock(state, amplitude, reduceMotion)
    val pad = size * 0.14f
    Box(
        modifier
            .size(size + pad * 2)
            .let { if (onClick != null) it.clickable(role = Role.Button, onClick = onClick) else it }
            .semantics { contentDescription = "Ember, " + state.label().lowercase() },
    ) {
        Canvas(Modifier.padding(pad).size(size)) {
            clock.tick.value
            val s = this.size.minDimension
            val c = Offset(s / 2f, s / 2f)
            val painter = clock.painter
            painter.drawBubbleHalo(this, c.x, c.y, s / 2f)
            val circle = Path().apply { addOval(androidx.compose.ui.geometry.Rect(c, s / 2f - s * 0.035f)) }
            clipPath(circle) {
                drawImage(face, IntOffset.Zero, IntSize(face.width, face.height), IntOffset(0, 0), IntSize(s.roundToInt(), s.roundToInt()))
                painter.drawFaceGlow(this, s)
            }
            drawCircle(painter.accent.copy(alpha = 0.85f), s / 2f - s * 0.018f, c, style = Stroke(s * 0.03f))
            painter.drawOrbOnly(this, s * 0.86f, s * 0.86f, s * 0.13f)
        }
        ListeningBadge(mic, Modifier.align(Alignment.TopEnd), size = size * 0.36f)
    }
}
