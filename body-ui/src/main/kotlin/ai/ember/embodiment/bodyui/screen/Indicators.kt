package ai.ember.embodiment.bodyui.screen

import ai.ember.embodiment.bodyui.model.MicStatus
import ai.ember.embodiment.bodyui.screen.Glyphs.camera
import ai.ember.embodiment.bodyui.screen.Glyphs.mic
import ai.ember.embodiment.bodyui.screen.Glyphs.pause
import ai.ember.embodiment.bodyui.screen.Glyphs.pin
import ai.ember.embodiment.bodyui.theme.EmberColors
import ai.ember.embodiment.bodyui.theme.EmberDims
import ai.ember.embodiment.bodyui.theme.EmberMotion
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

internal fun MicStatus.a11y(): String = when (this) {
    MicStatus.Listening -> "Microphone is on. Ember is listening."
    MicStatus.Paused -> "Listening is paused. Microphone is off."
    MicStatus.Off -> "Microphone is off."
}

/**
 * The mic indicator. Pulsing amber disc with a glowing halo while the mic is live; hollow + pause glyph when
 * paused; dim when off. Used pinned in the header banner and on the floating bubble. It is never part of a
 * scrolling container and callers must draw it last (top z-order) so nothing can cover it.
 */
@Composable
fun ListeningBadge(status: MicStatus, modifier: Modifier = Modifier, size: Dp = 36.dp) {
    val pulse = rememberPulse(EmberMotion.BadgePulseMillis)
    Canvas(
        modifier
            .size(size)
            .semantics { contentDescription = status.a11y(); liveRegion = LiveRegionMode.Polite },
    ) {
        val c = Offset(this.size.width / 2f, this.size.height / 2f)
        val r = this.size.minDimension / 2f
        val p = pulse.value
        when (status) {
            MicStatus.Listening -> {
                drawCircle(
                    Brush.radialGradient(
                        0f to EmberColors.Amber.copy(alpha = 0.35f + 0.30f * p), 0.55f to EmberColors.Amber.copy(alpha = 0.12f + 0.10f * p), 1f to Color.Transparent,
                        center = c, radius = r * 1.0f,
                    ), radius = r, center = c,
                )
                drawCircle(EmberColors.Amber, r * (0.58f + 0.04f * p), c)
                drawCircle(EmberColors.HotWhite.copy(alpha = 0.55f), r * 0.58f, c, style = Stroke(r * 0.06f))
                mic(c, r * 1.0f, EmberColors.Void)
            }
            MicStatus.Paused -> {
                drawCircle(EmberColors.Amber.copy(alpha = 0.6f), r * 0.58f, c, style = Stroke(r * 0.09f))
                pause(c, r * 1.0f, EmberColors.Amber)
            }
            MicStatus.Off -> {
                drawCircle(EmberColors.TextDim.copy(alpha = 0.5f), r * 0.58f, c, style = Stroke(r * 0.07f))
                mic(c, r * 1.0f, EmberColors.TextDim.copy(alpha = 0.7f))
            }
        }
    }
}

/**
 * Header banner for the mic. Always laid out (fixed height, outside any scroll) so it cannot be collapsed or
 * scrolled away: live = amber glow + "MIC LIVE", paused = "PAUSED", off = "MIC OFF".
 * [trailing] hosts the controls (quick exit, pause, kill-switch slot) so they sit on the same row.
 */
@Composable
fun ListeningBanner(
    status: MicStatus,
    modifier: Modifier = Modifier,
    trailing: @Composable () -> Unit = {},
) {
    val live = status == MicStatus.Listening
    val border = if (live) EmberColors.Amber else EmberColors.Outline
    val title = when (status) { MicStatus.Listening -> "MIC LIVE"; MicStatus.Paused -> "PAUSED"; MicStatus.Off -> "MIC OFF" }
    val sub = when (status) { MicStatus.Listening -> "Listening on this phone"; MicStatus.Paused -> "Tap play to resume"; MicStatus.Off -> "Not listening" }
    Row(
        modifier
            .fillMaxWidth()
            .height(60.dp)
            .clip(RoundedCornerShape(EmberDims.CornerLarge))
            .background(if (live) Brush.horizontalGradient(listOf(EmberColors.Amber.copy(alpha = 0.22f), EmberColors.Scrim, EmberColors.Scrim)) else Brush.horizontalGradient(listOf(EmberColors.Scrim, EmberColors.Scrim)))
            .border(EmberDims.StrokeHair * if (live) 1.5f else 1f, border.copy(alpha = if (live) 0.9f else 0.6f), RoundedCornerShape(EmberDims.CornerLarge))
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ListeningBadge(status, size = 40.dp)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.labelLarge, color = if (live) EmberColors.Amber else EmberColors.TextDim)
            Text(sub, style = MaterialTheme.typography.labelSmall, color = EmberColors.TextDim, maxLines = 1)
        }
        trailing()
    }
}

enum class SensorKind { Camera, Location }

/** Small lit chip for camera / location while they are active. Show only when active. */
@Composable
fun SensorChip(kind: SensorKind, modifier: Modifier = Modifier) {
    val label = if (kind == SensorKind.Camera) "CAM" else "LOC"
    val desc = if (kind == SensorKind.Camera) "Camera is on" else "Location is on"
    val pulse = rememberPulse(1400)
    Row(
        modifier
            .height(EmberDims.ChipHeight)
            .clip(RoundedCornerShape(50))
            .background(EmberColors.Scrim)
            .border(EmberDims.StrokeHair, EmberColors.Amber.copy(alpha = 0.85f), RoundedCornerShape(50))
            .padding(horizontal = 10.dp)
            .semantics { contentDescription = desc; liveRegion = LiveRegionMode.Polite },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Canvas(Modifier.size(18.dp)) {
            val c = Offset(size.width / 2f, size.height / 2f)
            val col = EmberColors.Amber.copy(alpha = 0.7f + 0.3f * pulse.value)
            if (kind == SensorKind.Camera) camera(c, size.minDimension, col) else pin(c, size.minDimension, col)
        }
        Text(label, style = MaterialTheme.typography.labelSmall, color = EmberColors.Amber)
    }
}
