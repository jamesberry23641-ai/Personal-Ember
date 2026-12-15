package ai.ember.embodiment.ui

import ai.ember.embodiment.core.EmberGraph
import ai.ember.embodiment.core.ListeningStatus
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.RowScope

private fun label(kind: String) = when (kind) {
    "mic" -> "Microphone"
    "camera" -> "Camera"
    "location" -> "Location"
    else -> kind
}

/** Always-visible indicator + kill switch. Shown above every screen. */
@Composable
fun StatusBar(graph: EmberGraph) {
    val active by graph.sensors.active.collectAsState()
    val listening by graph.listening.status.collectAsState()
    val killed by graph.killSwitch.engaged.collectAsState()
    val live = active.isNotEmpty()
    val bg = when {
        killed -> Color(0xFF3A1410)
        live -> Color(0xFF5A1F12)
        else -> MaterialTheme.colorScheme.surfaceVariant
    }
    val text = when {
        killed -> "Stopped: kill switch on. Nothing runs until you resume."
        live -> "ON NOW: " + active.sorted().joinToString(", ") { label(it) } +
            (if (listening == ListeningStatus.Listening) " (listening)" else "")
        listening == ListeningStatus.Paused -> "Listening paused"
        else -> "Nothing is listening or watching"
    }
    Row(
        Modifier.fillMaxWidth().background(bg).padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            (if (live) "\u25CF " else "") + text,
            Modifier.weight(1f),
            style = MaterialTheme.typography.labelLarge,
        )
        if (!killed) KillButton(graph)
    }
}

@Composable
fun RowScope.KillButtonSpacer() {}

@Composable
fun KillButton(graph: EmberGraph, modifier: Modifier = Modifier) {
    Button(
        onClick = { graph.kill("user") },
        modifier = modifier,
        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error, contentColor = Color.Black),
    ) { Text("KILL") }
}
