package ai.ember.embodiment.bodyui.screen

import ai.ember.embodiment.bodyui.model.ModelStatus
import ai.ember.embodiment.bodyui.theme.EmberColors
import ai.ember.embodiment.bodyui.theme.EmberDims
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

/**
 * On-device brain status: NO MODEL (hollow hex, tap to import) / LOADING (progress bar or shimmer) /
 * READY (solid gold hex + model name).
 */
@Composable
fun ModelStatusPill(status: ModelStatus, modifier: Modifier = Modifier, onClick: (() -> Unit)? = null) {
    val pulse = rememberPulse(1200)
    val (label, desc) = when (status) {
        ModelStatus.NoModel -> "NO MODEL" to "No on-device model imported"
        is ModelStatus.Loading -> {
            val pct = status.progress?.let { " " + (it * 100).toInt() + "%" } ?: ""
            ("LOADING" + (status.name?.let { " " + it.uppercase() } ?: " MODEL") + pct) to "Loading on-device model" + (status.progress?.let { ", " + (it * 100).toInt() + " percent" } ?: "")
        }
        is ModelStatus.Ready -> ((status.name?.uppercase() ?: "MODEL") + " \u00B7 READY") to "On-device model ready"
    }
    val sub = when (status) {
        ModelStatus.NoModel -> "Import one to wake Ember's brain"
        is ModelStatus.Loading -> "Brain is waking up on this phone"
        is ModelStatus.Ready -> "Thinking stays on this phone"
    }
    val borderColor = when (status) {
        ModelStatus.NoModel -> EmberColors.Outline
        is ModelStatus.Loading -> EmberColors.Amber.copy(alpha = 0.6f)
        is ModelStatus.Ready -> EmberColors.Gold.copy(alpha = 0.8f)
    }
    val shape = RoundedCornerShape(14.dp)
    Column(
        modifier
            .fillMaxWidth()
            .clip(shape)
            .background(EmberColors.Scrim)
            .border(EmberDims.StrokeHair, borderColor, shape)
            .let { if (onClick != null) it.clickable(role = Role.Button, onClick = onClick) else it }
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .semantics(mergeDescendants = true) { contentDescription = desc },
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Canvas(Modifier.size(16.dp)) {
                val p = hexPath(size, size.minDimension * 0.08f)
                when (status) {
                    ModelStatus.NoModel -> drawPath(p, EmberColors.TextDim, style = Stroke(size.minDimension * 0.10f))
                    is ModelStatus.Loading -> {
                        drawPath(p, EmberColors.Amber.copy(alpha = 0.25f + 0.5f * pulse.value), style = Fill)
                        drawPath(p, EmberColors.Amber, style = Stroke(size.minDimension * 0.10f))
                    }
                    is ModelStatus.Ready -> {
                        drawPath(p, EmberColors.Gold, style = Fill)
                        drawCircle(EmberColors.HotWhite.copy(alpha = 0.8f), size.minDimension * 0.16f, Offset(size.width / 2f, size.height / 2f))
                    }
                }
            }
            Text(label, style = MaterialTheme.typography.labelLarge, color = if (status is ModelStatus.NoModel) EmberColors.TextDim else EmberColors.Amber, maxLines = 1)
        }
        when (status) {
            is ModelStatus.Loading -> LoadBar(status.progress, pulse.value)
            else -> Text(sub, style = MaterialTheme.typography.labelSmall, color = EmberColors.TextDim, maxLines = 1)
        }
    }
}

@Composable
private fun LoadBar(progress: Float?, pulse: Float) {
    Canvas(Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(50))) {
        drawRect(EmberColors.SurfaceHigh)
        val w = size.width
        if (progress != null) {
            drawRect(Brush.horizontalGradient(listOf(EmberColors.AmberDeep, EmberColors.Gold)), size = Size(w * progress.coerceIn(0f, 1f), size.height))
        } else {
            val x = (w * 0.7f) * pulse
            drawRect(Brush.horizontalGradient(listOf(Color.Transparent, EmberColors.Gold, Color.Transparent), startX = x, endX = x + w * 0.3f), Offset(x, 0f), Size(w * 0.3f, size.height))
        }
    }
}
