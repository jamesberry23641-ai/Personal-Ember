package ai.ember.embodiment.bodyui.screen

import ai.ember.embodiment.bodyui.model.TranscriptLine
import ai.ember.embodiment.bodyui.model.TranscriptRole
import ai.ember.embodiment.bodyui.screen.Glyphs.mic
import ai.ember.embodiment.bodyui.screen.Glyphs.send
import ai.ember.embodiment.bodyui.theme.EmberColors
import ai.ember.embodiment.bodyui.theme.EmberDims
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

/** Chat transcript. Lives in the lower part of the screen only; the header indicators are laid out above it. */
@Composable
fun TranscriptList(lines: List<TranscriptLine>, modifier: Modifier = Modifier) {
    val listState = rememberLazyListState()
    LaunchedEffect(lines.size) { if (lines.isNotEmpty()) listState.animateScrollToItem(lines.lastIndex) }
    LazyColumn(modifier, state = listState, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items(lines, key = { it.id }) { line ->
            val mine = line.role == TranscriptRole.User
            Row(Modifier.fillMaxWidth(), horizontalArrangement = if (mine) Arrangement.End else Arrangement.Start) {
                val shape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp, bottomStart = if (mine) 18.dp else 4.dp, bottomEnd = if (mine) 4.dp else 18.dp)
                Text(
                    line.text,
                    Modifier
                        .heightIn(min = 36.dp)
                        .clip(shape)
                        .background(if (mine) EmberColors.SurfaceHigh else EmberColors.Scrim)
                        .border(EmberDims.StrokeHair, if (mine) EmberColors.Amber.copy(alpha = 0.55f) else EmberColors.Outline, shape)
                        .padding(horizontal = 14.dp, vertical = 9.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = EmberColors.TextPrimary,
                )
            }
        }
    }
}

/** Text field + send, plus a round amber push-to-talk button. */
@Composable
fun ChatInputBar(onSend: (String) -> Unit, onTalk: () -> Unit, modifier: Modifier = Modifier) {
    var text by remember { mutableStateOf("") }
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            Modifier
                .weight(1f)
                .heightIn(min = 52.dp)
                .clip(RoundedCornerShape(26.dp))
                .background(EmberColors.Scrim)
                .border(EmberDims.StrokeHair, EmberColors.Outline, RoundedCornerShape(26.dp))
                .padding(start = 18.dp, end = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.weight(1f)) {
                if (text.isEmpty()) Text("Talk to Ember", style = MaterialTheme.typography.bodyMedium, color = EmberColors.TextDim)
                BasicTextField(
                    value = text, onValueChange = { text = it }, singleLine = true,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = EmberColors.TextPrimary),
                    cursorBrush = SolidColor(EmberColors.Amber),
                    modifier = Modifier.fillMaxWidth().semantics { contentDescription = "Message to Ember" },
                )
            }
            Canvas(
                Modifier.size(44.dp).clip(CircleShape).clickable(role = Role.Button, enabled = text.isNotBlank()) { onSend(text.trim()); text = "" }
                    .semantics { contentDescription = "Send message" },
            ) { send(Offset(size.width / 2f, size.height / 2f), size.minDimension * 0.5f, if (text.isNotBlank()) EmberColors.Amber else EmberColors.TextDim.copy(alpha = 0.5f)) }
        }
        Canvas(
            Modifier
                .size(56.dp)
                .clip(CircleShape)
                .background(Brush.linearGradient(listOf(EmberColors.Gold, EmberColors.AmberDeep)))
                .clickable(role = Role.Button, onClick = onTalk)
                .semantics { contentDescription = "Talk to Ember" },
        ) { mic(Offset(size.width / 2f, size.height / 2f), size.minDimension * 0.52f, EmberColors.Void) }
    }
}
