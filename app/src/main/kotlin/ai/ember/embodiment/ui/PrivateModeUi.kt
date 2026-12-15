package ai.ember.embodiment.ui

import ai.ember.embodiment.core.EmberGraph
import ai.ember.embodiment.core.ImportState
import ai.ember.embodiment.core.PrivateAuth
import ai.ember.embodiment.core.PrivateModeState
import ai.ember.embodiment.core.findFragmentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

private fun mb(bytes: Long) = (bytes / (1024 * 1024)).toString() + " MB"

/** Settings block for the generic private-mode gate. Neutral wording; no content of any kind. */
@Composable
fun PrivateModeSection(graph: EmberGraph, onPrivateFiles: () -> Unit) {
    val context = LocalContext.current
    val state by graph.adultGate.state.collectAsState()
    val settings by graph.settings.settings.collectAsState()
    var confirming by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Private mode", style = MaterialTheme.typography.titleMedium)
        Text(
            "An extra lock for private features. Off by default. When unlocked, screenshots and the recent-apps preview are blocked. " +
                "It locks when you leave the app, after being idle, or when you press KILL.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        when (state) {
            PrivateModeState.Disabled -> Button(onClick = { confirming = true }, modifier = Modifier.fillMaxWidth()) { Text("Set up private mode") }
            PrivateModeState.Locked -> {
                Button(
                    onClick = {
                        val activity = context.findFragmentActivity()
                        if (activity == null || !PrivateAuth.available(context)) {
                            message = "Set a screen lock (PIN, pattern or fingerprint) in Android settings first."
                        } else {
                            message = null
                            PrivateAuth.prompt(activity, onSuccess = { graph.adultGate.unlock() }, onFailure = { message = it })
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("Unlock") }
                OutlinedButton(onClick = { graph.adultGate.disable() }, modifier = Modifier.fillMaxWidth()) { Text("Turn off private mode") }
            }
            PrivateModeState.Unlocked -> {
                Text("Unlocked", color = MaterialTheme.colorScheme.primary)
                OutlinedButton(onClick = onPrivateFiles, modifier = Modifier.fillMaxWidth()) { Text("Private files") }
                OutlinedButton(onClick = { graph.adultGate.lock() }, modifier = Modifier.fillMaxWidth()) { Text("Lock now") }
            }
        }
        if (state != PrivateModeState.Disabled) {
            Text("Auto-lock after being idle", style = MaterialTheme.typography.bodyMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(2, 5, 10, 30).forEach { m ->
                    val sel = settings.pmIdleMinutes == m
                    if (sel) Button(onClick = {}, contentPadding = androidx.compose.foundation.layout.PaddingValues(8.dp)) { Text(m.toString() + " min") }
                    else OutlinedButton(onClick = { graph.adultGate.setIdleMinutes(m) }, contentPadding = androidx.compose.foundation.layout.PaddingValues(8.dp)) { Text(m.toString() + " min") }
                }
            }
        }
        message?.let { Text(it, color = MaterialTheme.colorScheme.error) }
    }

    if (confirming) {
        AlertDialog(
            onDismissRequest = { confirming = false },
            title = { Text("Confirm") },
            text = { Text("I am 18 or older, and I'm turning this on for my own private use on this phone. I'll need to verify it's me each time I unlock it.") },
            confirmButton = { TextButton(onClick = { confirming = false; graph.adultGate.enable() }) { Text("I confirm") } },
            dismissButton = { TextButton(onClick = { confirming = false }) { Text("Cancel") } },
        )
    }
}

/** Private asset-pack importer. Reachable only while unlocked; closes itself the moment the gate locks. */
@Composable
fun PrivatePackScreen(graph: EmberGraph, onBack: () -> Unit) {
    val unlocked by graph.adultGate.unlocked.collectAsState()
    LaunchedEffect(unlocked) { if (!unlocked) onBack() }
    if (!unlocked) return

    val state by graph.privatePack.importState.collectAsState()
    val info by graph.privatePack.info.collectAsState()
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) graph.privatePack.import(uri)
    }

    Column(
        Modifier.verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Private files", style = MaterialTheme.typography.headlineMedium)
        Text(
            "Import an asset pack (.zip) from your storage. It is copied into this app's private storage and never leaves the phone. Nothing is downloaded or uploaded.",
            style = MaterialTheme.typography.bodyMedium,
        )
        Text(
            if (info == null) "No pack imported." else "Pack: " + mb(info!!.sizeBytes) + ", " + info!!.entries + " files",
            style = MaterialTheme.typography.titleMedium,
        )
        when (val s = state) {
            is ImportState.Copying -> {
                if (s.total > 0) LinearProgressIndicator(progress = { (s.copied.toFloat() / s.total).coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth())
                else LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                Text(mb(s.copied) + (if (s.total > 0) " of " + mb(s.total) else ""))
                OutlinedButton(onClick = { graph.privatePack.cancel() }) { Text("Cancel") }
            }
            is ImportState.Done -> Text("Imported.", color = MaterialTheme.colorScheme.primary)
            is ImportState.Failed -> Text(s.message, color = MaterialTheme.colorScheme.error)
            ImportState.Idle -> {}
        }
        Button(
            onClick = { graph.privatePack.clearState(); picker.launch(arrayOf("application/zip", "application/x-zip-compressed", "application/octet-stream")) },
            enabled = state !is ImportState.Copying,
            modifier = Modifier.fillMaxWidth(),
        ) { Text(if (info == null) "Choose .zip" else "Replace pack") }
        if (info != null) OutlinedButton(
            onClick = { graph.privatePack.delete() },
            enabled = state !is ImportState.Copying,
            modifier = Modifier.fillMaxWidth(),
        ) { Text("Delete pack") }
        OutlinedButton(onClick = onBack, modifier = Modifier.fillMaxWidth()) { Text("Back") }
    }
}
