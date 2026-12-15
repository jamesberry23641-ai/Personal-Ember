package ai.ember.embodiment.bodyui.preview

import ai.ember.embodiment.bodyui.avatar.EmberAnchors
import ai.ember.embodiment.bodyui.avatar.EmberAvatar
import ai.ember.embodiment.bodyui.avatar.EmberBubble
import ai.ember.embodiment.bodyui.model.BodyUiState
import ai.ember.embodiment.bodyui.model.MicStatus
import ai.ember.embodiment.bodyui.model.ModelStatus
import ai.ember.embodiment.bodyui.model.TranscriptLine
import ai.ember.embodiment.bodyui.model.TranscriptRole
import ai.ember.embodiment.bodyui.screen.EmberBodyScreen
import ai.ember.embodiment.bodyui.screen.ModelStatusPill
import ai.ember.embodiment.bodyui.screen.ListeningBanner
import ai.ember.embodiment.bodyui.theme.EmberColors
import ai.ember.embodiment.bodyui.theme.EmberTheme
import ai.ember.embodiment.core.contracts.EmberState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp

// Preview device: moto g 2025, 720x1604 px @ 2x = 360x802 dp.
private const val Phone = "spec:width=360dp,height=802dp,dpi=320"

@Composable
private fun Avatar(state: EmberState, amp: Float = 0f) = EmberTheme {
    EmberAvatar(state, amp, Modifier.fillMaxWidth().aspectRatio(EmberAnchors.ImageAspect))
}

@Preview(name = "Idle", widthDp = 360, heightDp = 490) @Composable fun AvatarIdle() = Avatar(EmberState.Idle)
@Preview(name = "Listening", widthDp = 360, heightDp = 490) @Composable fun AvatarListening() = Avatar(EmberState.Listening, 0.7f)
@Preview(name = "Thinking", widthDp = 360, heightDp = 490) @Composable fun AvatarThinking() = Avatar(EmberState.Thinking)
@Preview(name = "Speaking", widthDp = 360, heightDp = 490) @Composable fun AvatarSpeaking() = Avatar(EmberState.Speaking, 0.8f)
@Preview(name = "Seeing", widthDp = 360, heightDp = 490) @Composable fun AvatarSeeing() = Avatar(EmberState.Seeing)
@Preview(name = "Acting", widthDp = 360, heightDp = 490) @Composable fun AvatarActing() = Avatar(EmberState.Acting)

@Preview(name = "Bubble", widthDp = 200, heightDp = 200, backgroundColor = 0xFF0B0907, showBackground = true)
@Composable fun BubbleListening() = EmberTheme { EmberBubble(EmberState.Listening, 0.6f, MicStatus.Listening) }

@Preview(name = "Header + model states", widthDp = 360, heightDp = 420, backgroundColor = 0xFF0B0907, showBackground = true)
@Composable fun HeaderStates() = EmberTheme {
    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        ListeningBanner(MicStatus.Listening)
        ListeningBanner(MicStatus.Paused)
        ModelStatusPill(ModelStatus.NoModel)
        ModelStatusPill(ModelStatus.Loading("Gemma 4 E2B", 0.42f))
        ModelStatusPill(ModelStatus.Ready("Gemma 4 E2B"))
    }
}

private val demoTranscript = listOf(
    TranscriptLine(1, TranscriptRole.User, "Ember, what's on my calendar?"),
    TranscriptLine(2, TranscriptRole.Ember, "Nothing until 2 pm. Want me to keep the afternoon quiet?"),
)

@Preview(name = "Screen: listening", device = Phone)
@Composable fun ScreenListening() = EmberTheme {
    EmberBodyScreen(
        BodyUiState(state = EmberState.Listening, amplitude = 0.6f, mic = MicStatus.Listening, cameraActive = true, model = ModelStatus.Ready("Gemma 4 E2B"), transcript = demoTranscript),
        onTogglePause = {}, onSendText = {}, onTalk = {},
    )
}

@Preview(name = "Screen: loading model", device = Phone)
@Composable fun ScreenLoading() = EmberTheme {
    EmberBodyScreen(
        BodyUiState(state = EmberState.Thinking, mic = MicStatus.Paused, model = ModelStatus.Loading("Gemma 4 E2B", 0.42f), transcript = demoTranscript),
        onTogglePause = {}, onSendText = {}, onTalk = {}, onQuickExit = {},
    )
}

@Preview(name = "Screen: no model", device = Phone)
@Composable fun ScreenNoModel() = EmberTheme {
    EmberBodyScreen(BodyUiState(), onTogglePause = {}, onSendText = {}, onTalk = {})
}
