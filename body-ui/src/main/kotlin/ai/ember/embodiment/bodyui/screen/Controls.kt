package ai.ember.embodiment.bodyui.screen

import ai.ember.embodiment.bodyui.model.MicStatus
import ai.ember.embodiment.bodyui.screen.Glyphs.exit
import ai.ember.embodiment.bodyui.screen.Glyphs.pause
import ai.ember.embodiment.bodyui.screen.Glyphs.play
import ai.ember.embodiment.bodyui.screen.Glyphs.stop
import ai.ember.embodiment.bodyui.theme.EmberColors
import ai.ember.embodiment.bodyui.theme.EmberDims
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp

/** 48dp hexagonal button: the shape language of the controls cluster. [glyph] draws centered in [size] px. */
@Composable
fun HexButton(
    description: String,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
    outline: Color = EmberColors.Amber,
    fill: Color = EmberColors.Scrim,
    size: Dp = EmberDims.ControlSize,
    glyph: DrawScope.(center: Offset, side: Float) -> Unit,
) {
    val enabled = onClick != null
    Canvas(
        modifier
            .size(size)
            .semantics { contentDescription = description; if (!enabled) disabled() }
            .let { if (onClick != null) it.clickable(role = Role.Button, onClick = onClick) else it },
    ) {
        val p = hexPath(this.size, this.size.minDimension * 0.04f)
        val a = if (enabled) 1f else 0.4f
        drawPath(p, fill, style = Fill)
        drawPath(p, outline.copy(alpha = outline.alpha * a), style = Stroke(this.size.minDimension * 0.045f))
        glyph(Offset(this.size.width / 2f, this.size.height / 2f), this.size.minDimension * 0.52f)
    }
}

/** One-tap pause/resume of always-on listening. Place it directly beside the kill-switch slot. */
@Composable
fun PauseListeningButton(mic: MicStatus, onToggle: () -> Unit, modifier: Modifier = Modifier) {
    val paused = mic == MicStatus.Paused
    HexButton(
        description = if (paused) "Resume listening" else "Pause listening",
        onClick = if (mic == MicStatus.Off) null else onToggle,
        modifier = modifier,
        outline = EmberColors.Amber,
    ) { c, s ->
        if (paused) play(c, s, EmberColors.Amber) else pause(c, s, EmberColors.Amber)
    }
}

/** Optional quick-exit (leave the app / lock screen). Sits next to the pause button and kill switch. */
@Composable
fun QuickExitButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    HexButton("Quick exit", onClick, modifier, outline = EmberColors.Champagne.copy(alpha = 0.8f)) { c, s -> exit(c, s, EmberColors.Champagne) }
}

/**
 * Reserved spot for the real kill switch (owned by :app, see KillButton). Until the host passes its own
 * composable, this placeholder draws a red hex "stop" and calls [onClick] if given.
 */
@Composable
fun KillSwitchSlotPlaceholder(modifier: Modifier = Modifier, onClick: (() -> Unit)? = null) {
    HexButton("Kill switch. Stops Ember and releases all sensors", onClick, modifier, outline = EmberColors.Danger, fill = EmberColors.DangerSoft) { c, s ->
        stop(c, s, EmberColors.Danger)
    }
}
