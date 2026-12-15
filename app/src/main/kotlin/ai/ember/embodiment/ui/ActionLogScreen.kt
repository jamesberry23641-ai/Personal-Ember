package ai.ember.embodiment.ui

import ai.ember.embodiment.bridge.ActionLog
import ai.ember.embodiment.core.EmberGraph
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonPrimitive

/** Reviewable action log. Reads the Integrator's hash-chained log; refreshes every 2 s while open. */
@Composable
fun ActionLogScreen(graph: EmberGraph, onBack: () -> Unit) {
    var entries by remember { mutableStateOf<List<ActionLog.Entry>>(emptyList()) }
    var integrity by remember { mutableStateOf("") }
    var refresh by remember { mutableStateOf(0) }
    LaunchedEffect(refresh) {
        while (true) {
            val (e, v) = withContext(Dispatchers.IO) { graph.actionLog.recent(200).reversed() to graph.actionLog.verify() }
            entries = e
            integrity = v?.let { "Log integrity problem: " + it } ?: "Log chain verified."
            delay(2000)
        }
    }
    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Action log", style = MaterialTheme.typography.headlineMedium)
        Text(
            "What Ember did and when. Stored only on this phone. No audio, images or transcripts are kept here. " + integrity,
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = onBack) { Text("Back") }
            OutlinedButton(onClick = { graph.actionLog.clearByUser(); graph.logEvent("user", "action_log.cleared"); refresh++ }) { Text("Clear log") }
        }
        LazyColumn(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            items(entries) { e ->
                val j = e.json
                val iso = (j["iso"] as? JsonPrimitive)?.content ?: ""
                val src = (j["source"] as? JsonPrimitive)?.content ?: ""
                val err = (j["error"] as? JsonPrimitive)?.content
                Column {
                    Text(e.action + (if (e.ok) "" else "  (failed)"), style = MaterialTheme.typography.bodyMedium)
                    Text(
                        iso + "  " + src + (if (err != null && err != "null") "  " + err else ""),
                        style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}
