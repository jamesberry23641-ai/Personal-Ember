package ai.ember.embodiment.ui

import ai.ember.embodiment.core.EmberGraph
import ai.ember.embodiment.core.ImportState
import ai.ember.embodiment.core.ModelSlot
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

private fun mb(bytes: Long) = (bytes / (1024 * 1024)).toString() + " MB"

/**
 * Model import. Two slots: Gemma 4 E2B (primary) and a smaller fallback. Uses the system document picker
 * (no storage permission) and streams the file into filesDir/models/<slot>/. James picks the slot, then the file.
 */
@Composable
fun ModelImportScreen(graph: EmberGraph, onBack: () -> Unit) {
    val state by graph.models.importState.collectAsState()
    val installed by graph.models.installed.collectAsState()
    val settings by graph.settings.settings.collectAsState()
    val active = ModelSlot.fromId(settings.activeSlot)
    var target by remember { mutableStateOf<ModelSlot?>(null) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        val slot = target
        if (uri != null && slot != null) {
            graph.models.import(slot, uri) {
                // First model imported becomes the active one if the active slot is empty.
                if (graph.models.fileFor(active) == null) graph.settings.update { it.copy(activeSlot = slot.id) }
                graph.logEvent("user", "model.imported." + slot.id)
            }
        }
        target = null
    }

    Column(
        Modifier.verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("On-device model", style = MaterialTheme.typography.headlineMedium)
        Text(
            "Ember's brain runs on this phone. Pick a slot, then choose a model file (.task, .litertlm or .gguf) from your " +
                "storage. It is copied into the app's private storage and never leaves the phone. Nothing is downloaded.",
            style = MaterialTheme.typography.bodyMedium,
        )
        Text("In use: " + active.label, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)

        ModelSlot.entries.forEach { slot ->
            val file = installed[slot]
            val isActive = slot == active
            HorizontalDivider()
            Text(slot.label + (if (isActive) "  (active)" else ""), style = MaterialTheme.typography.titleMedium)
            if (file == null) {
                Text("Empty", color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                Text(file.name + "  " + mb(file.length()), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = { graph.models.clearState(); target = slot; picker.launch(arrayOf("*/*")) },
                    enabled = state !is ImportState.Copying,
                ) { Text(if (file == null) "Choose file" else "Replace") }
                if (file != null && !isActive) OutlinedButton(onClick = {
                    graph.settings.update { it.copy(activeSlot = slot.id) }
                    graph.logEvent("user", "model.active." + slot.id)
                }) { Text("Use this") }
                if (file != null) OutlinedButton(
                    onClick = { graph.models.delete(slot); graph.logEvent("user", "model.deleted." + slot.id) },
                    enabled = state !is ImportState.Copying,
                ) { Text("Delete") }
            }
        }
        HorizontalDivider()

        when (val s = state) {
            is ImportState.Copying -> {
                Text("Copying " + s.name + (if (s.total > 0) " (" + mb(s.copied) + " of " + mb(s.total) + ")" else " (" + mb(s.copied) + ")"))
                if (s.total > 0) LinearProgressIndicator(progress = { (s.copied.toFloat() / s.total).coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth())
                else LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                OutlinedButton(onClick = { graph.models.cancelImport() }) { Text("Cancel") }
            }
            is ImportState.Done -> Text("Imported " + s.name + ".", color = MaterialTheme.colorScheme.primary)
            is ImportState.Failed -> Text(s.message, color = MaterialTheme.colorScheme.error)
            ImportState.Idle -> {}
        }
        OutlinedButton(onClick = onBack, modifier = Modifier.fillMaxWidth()) { Text("Back") }
        Text(
            "The model is not run yet: the LiteRT-LM / llama.cpp engine is a later milestone. Large models need free storage and RAM; this phone has 4 GB.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
