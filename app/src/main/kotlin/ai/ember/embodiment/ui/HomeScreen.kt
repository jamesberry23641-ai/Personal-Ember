package ai.ember.embodiment.ui

import ai.ember.embodiment.BuildConfig
import ai.ember.embodiment.bodyui.EmberBodyPlaceholder
import ai.ember.embodiment.core.EmberGraph
import ai.ember.embodiment.core.ListeningStatus
import ai.ember.embodiment.core.contracts.EmberState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
fun HomeScreen(graph: EmberGraph, onSettings: () -> Unit, onLog: () -> Unit, onModels: () -> Unit, onConsent: () -> Unit) {
    val state by graph.emberState.collectAsState()
    val listening by graph.listening.status.collectAsState()
    val killed by graph.killSwitch.engaged.collectAsState()
    val settings by graph.settings.settings.collectAsState()
    var message by remember { mutableStateOf<String?>(null) }

    Column(
        Modifier.verticalScroll(rememberScrollState()).padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Body Designer: replace this placeholder with the real avatar.
        EmberBodyPlaceholder(state)

        if (killed) {
            Text("Kill switch is on. Everything is stopped and the bridge refuses commands.", color = MaterialTheme.colorScheme.error)
            Button(onClick = { graph.resumeAfterKill() }, modifier = Modifier.fillMaxWidth()) { Text("Resume Ember (listening stays off)") }
        }

        Text("Listening: " + listening.name, style = MaterialTheme.typography.titleMedium)
        Text(
            "The speech pipeline is a stub in this build: the indicator and service are real, but no audio is captured or saved yet.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        when (listening) {
            ListeningStatus.Off -> Button(
                onClick = {
                    if (!settings.listeningOptIn) message = "Always-listening is off. Turn it on in Settings first."
                    else if (killed) message = "Resume after the kill switch first."
                    else if (!graph.listening.start()) message = "Couldn't start. Check that the microphone is allowed."
                    else message = null
                },
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Start listening") }
            ListeningStatus.Listening -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { graph.listening.pause() }) { Text("Pause") }
                OutlinedButton(onClick = { graph.listening.stop() }) { Text("Stop") }
            }
            ListeningStatus.Paused -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { graph.listening.resume() }) { Text("Resume") }
                OutlinedButton(onClick = { graph.listening.stop() }) { Text("Stop") }
            }
        }
        message?.let { Text(it, color = MaterialTheme.colorScheme.error) }

        KillButton(graph, Modifier.fillMaxWidth())

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = onSettings) { Text("Settings") }
            OutlinedButton(onClick = onLog) { Text("Action log") }
            OutlinedButton(onClick = onModels) { Text("Model") }
        }
        OutlinedButton(onClick = onConsent, modifier = Modifier.fillMaxWidth()) { Text("Review permissions") }

        if (BuildConfig.DEBUG) {
            Text("Debug: preview body states", style = MaterialTheme.typography.labelMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                EmberState.entries.forEach { s ->
                    OutlinedButton(onClick = { graph.emberState.value = s }, contentPadding = androidx.compose.foundation.layout.PaddingValues(6.dp)) {
                        Text(s.name.take(4), style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
    }
}
