package ai.ember.embodiment.ui

import ai.ember.embodiment.core.EmberGraph
import ai.ember.embodiment.core.SettingsOnlyCapabilities
import ai.ember.embodiment.core.permissions.PermissionStatusSection
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

private val GatedCapabilities = listOf("camera", "mic", "stt", "location", "sensors", "notify") + SettingsOnlyCapabilities

@Composable
private fun ToggleRow(title: String, subtitle: String, checked: Boolean, enabled: Boolean = true, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onChange, enabled = enabled)
    }
}

@Composable
fun SettingsScreen(graph: EmberGraph, onBack: () -> Unit, onModels: () -> Unit, onConsent: () -> Unit, onPrivateFiles: () -> Unit) {
    val settings by graph.settings.settings.collectAsState()
    val listening by graph.listening.status.collectAsState()
    val gates = remember { mutableStateMapOf<String, Boolean>().apply { GatedCapabilities.forEach { put(it, graph.consent.isEnabled(it)) } } }

    Column(
        Modifier.verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text("Settings", style = MaterialTheme.typography.headlineMedium)

        Text("Always-listening", style = MaterialTheme.typography.titleMedium)
        ToggleRow(
            "Allow always-listening", "Turns the microphone service on or off. Off by default.",
            settings.listeningOptIn,
        ) { on ->
            graph.settings.update { it.copy(listeningOptIn = on) }
            graph.consent.setEnabled("listening", on)
            if (on) {
                graph.listening.start()
            } else {
                graph.listening.stop()
            }
            graph.logEvent("user", if (on) "settings.listening.on" else "settings.listening.off")
        }
        ToggleRow(
            "Save audio on this phone", "Off by default. Not used yet: the speech pipeline is a stub and stores nothing.",
            settings.saveAudio,
        ) { on -> graph.settings.update { it.copy(saveAudio = on) }; graph.logEvent("user", "settings.save_audio." + on) }
        Text("Status: " + listening.name, style = MaterialTheme.typography.bodySmall)

        HorizontalDivider()
        Text("What Ember may use", style = MaterialTheme.typography.titleMedium)
        Text(
            "Each switch is Ember's own permission, on top of Android's. Everything starts off.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        GatedCapabilities.forEach { cap ->
            ToggleRow(cap, "Bridge capability: " + cap, gates[cap] == true) { on ->
                graph.consent.setEnabled(cap, on); gates[cap] = on
                graph.logEvent("user", "settings.capability." + cap + (if (on) ".on" else ".off"))
            }
        }

        HorizontalDivider()
        PermissionStatusSection()
        OutlinedButton(onClick = onConsent, modifier = Modifier.fillMaxWidth()) { Text("Run the permission steps again") }

        HorizontalDivider()
        PrivateModeSection(graph, onPrivateFiles)

        HorizontalDivider()
        Text("Network", style = MaterialTheme.typography.titleMedium)
        ToggleRow(
            "Localhost server (127.0.0.1 only)", "Unavailable: this build has no network permission, by design. Off.",
            checked = false, enabled = false,
        ) {}

        HorizontalDivider()
        OutlinedButton(onClick = onModels, modifier = Modifier.fillMaxWidth()) { Text("Model (import Gemma file)") }
        OutlinedButton(onClick = onBack, modifier = Modifier.fillMaxWidth()) { Text("Back") }
        KillButton(graph, Modifier.fillMaxWidth())
    }
}
