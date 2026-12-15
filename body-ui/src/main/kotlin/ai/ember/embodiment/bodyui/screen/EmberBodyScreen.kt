package ai.ember.embodiment.bodyui.screen

import ai.ember.embodiment.bodyui.avatar.EmberAnchors
import ai.ember.embodiment.bodyui.avatar.EmberAvatar
import ai.ember.embodiment.bodyui.avatar.label
import ai.ember.embodiment.bodyui.model.BodyUiState
import ai.ember.embodiment.bodyui.model.MicStatus
import ai.ember.embodiment.bodyui.theme.EmberColors
import ai.ember.embodiment.bodyui.theme.EmberDims
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/**
 * Ember's main screen. Stateless: feed it [BodyUiState] and callbacks.
 *
 * Layout (top to bottom), designed for 720x1604 px (360x802 dp):
 *  1. PINNED HEADER, never scrolls, never covered: mic banner (MIC LIVE / PAUSED / MIC OFF) with the controls
 *     cluster on the same row [quick exit][pause][kill-switch slot], then the on-device model status pill.
 *  2. The body (portrait + live overlays), with camera/location chips and an optional mode badge slot
 *     stacked on its left edge.
 *  3. Bottom overlay: state label, transcript, chat input.
 *
 * @param killSwitch slot for :app's real kill switch (e.g. KillButton). Defaults to a placeholder.
 * @param modeBadge optional small badge shown under the sensor chips (e.g. which mode Ember is in).
 * @param onQuickExit when non-null a quick-exit hex button appears next to the pause button.
 */
@Composable
fun EmberBodyScreen(
    ui: BodyUiState,
    onTogglePause: () -> Unit,
    onSendText: (String) -> Unit,
    onTalk: () -> Unit,
    modifier: Modifier = Modifier,
    onImportModel: (() -> Unit)? = null,
    onQuickExit: (() -> Unit)? = null,
    modeBadge: (@Composable () -> Unit)? = null,
    killSwitch: @Composable () -> Unit = { KillSwitchSlotPlaceholder() },
) {
    Column(
        modifier
            .fillMaxSize()
            .background(EmberColors.Void)
            .statusBarsPadding(),
    ) {
        // 1. Pinned header. Fixed-size, outside every scroll container, laid out before the body.
        Column(Modifier.padding(horizontal = EmberDims.ScreenPadding).padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            ListeningBanner(ui.mic) {
                Row(horizontalArrangement = Arrangement.spacedBy(EmberDims.ControlGap), verticalAlignment = Alignment.CenterVertically) {
                    if (onQuickExit != null) QuickExitButton(onQuickExit)
                    PauseListeningButton(ui.mic, onTogglePause)
                    killSwitch()
                }
            }
            ModelStatusPill(ui.model, onClick = onImportModel)
        }
        // 2 + 3. Body with overlays.
        Box(Modifier.weight(1f).fillMaxWidth().clipToBounds()) {
            EmberAvatar(
                state = ui.state, amplitude = ui.amplitude, reduceMotion = ui.reduceMotion, outfit = ui.outfit,
                modifier = Modifier.fillMaxWidth().aspectRatio(EmberAnchors.ImageAspect).align(Alignment.TopCenter),
            )
            // fade the lower body into the chat area
            Box(
                Modifier.fillMaxSize().background(
                    Brush.verticalGradient(0.50f to Color.Transparent, 0.80f to EmberColors.Void.copy(alpha = 0.78f), 1f to EmberColors.Void),
                ),
            )
            Column(Modifier.align(Alignment.TopStart).padding(start = EmberDims.ScreenPadding, top = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (ui.cameraActive) SensorChip(SensorKind.Camera)
                if (ui.locationActive) SensorChip(SensorKind.Location)
                modeBadge?.invoke()
            }
            Column(
                Modifier.align(Alignment.BottomCenter).fillMaxWidth().imePadding().navigationBarsPadding().padding(horizontal = EmberDims.ScreenPadding).padding(bottom = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                StateLabel(ui)
                if (ui.transcript.isNotEmpty()) TranscriptList(ui.transcript, Modifier.fillMaxWidth().heightIn(max = 190.dp))
                ChatInputBar(onSendText, onTalk)
            }
        }
    }
}

@Composable
private fun StateLabel(ui: BodyUiState) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.SpaceBetween) {
        Text("EMBER", style = MaterialTheme.typography.displaySmall, color = EmberColors.Champagne)
        Text(
            ui.state.label().uppercase(),
            style = MaterialTheme.typography.labelLarge,
            color = if (ui.mic == MicStatus.Listening && ui.state == ai.ember.embodiment.core.contracts.EmberState.Listening) EmberColors.Amber else EmberColors.TextDim,
            modifier = Modifier.padding(bottom = 6.dp),
        )
    }
}
