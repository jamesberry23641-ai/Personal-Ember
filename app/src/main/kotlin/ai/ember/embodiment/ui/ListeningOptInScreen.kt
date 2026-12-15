package ai.ember.embodiment.ui

import ai.ember.embodiment.core.EmberGraph
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/** Last consent step: always-listening is its own explicit opt-in, separate from the microphone permission. */
@Composable
fun ListeningOptInScreen(graph: EmberGraph, onDone: () -> Unit) {
    var error by remember { mutableStateOf<String?>(null) }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Always-listening (optional)", style = MaterialTheme.typography.headlineMedium)
        Text("If you turn this on, Ember keeps her microphone open so she can answer without being asked each time.")
        Text("What you should know:", style = MaterialTheme.typography.titleMedium)
        Text("\u2022 It is OFF until you tap the button below, and you can pause or stop it any time from the notification or the app.")
        Text("\u2022 A notification and an on-screen indicator are always visible while the mic is on. There is no hidden mode.")
        Text("\u2022 Audio is processed on this phone only. It is not saved unless you turn saving on in Settings. This phone has no network access.")
        Text("\u2022 Other people nearby can be picked up. In California, recording a private conversation generally needs everyone's consent, so use it with that in mind.")
        Text("\u2022 Phone calls are never recorded.")
        Text(
            "In this build the speech pipeline is a placeholder: the service, indicator and notification work, but no audio is captured yet.",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        Button(
            onClick = {
                if (!graph.listening.hasMicPermission()) {
                    error = "The microphone isn't allowed yet. Go back to the permissions step and allow it first."
                } else {
                    graph.settings.update { it.copy(listeningOptIn = true) }
                    graph.consent.setEnabled("listening", true)
                    graph.consent.setEnabled("mic", true)
                    graph.logEvent("user", "consent.always_listening.enabled")
                    if (!graph.listening.start()) error = "Couldn't start listening. You can try again from the home screen."
                    else onDone()
                }
            },
            modifier = Modifier.fillMaxWidth(),
        ) { Text("Turn on always-listening") }
        OutlinedButton(
            onClick = {
                graph.settings.update { it.copy(listeningOptIn = false) }
                graph.consent.setEnabled("listening", false)
                graph.logEvent("user", "consent.always_listening.declined")
                onDone()
            },
            modifier = Modifier.fillMaxWidth(),
        ) { Text("Keep it off") }
    }
}
