package ai.ember.embodiment.bodyui

import ai.ember.embodiment.bodyui.avatar.EmberAvatar
import ai.ember.embodiment.bodyui.avatar.EmberAnchors
import ai.ember.embodiment.core.contracts.EmberState
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/**
 * Kept so :app's HomeScreen keeps compiling: this used to be the Architect's colored-circle placeholder and now
 * renders the real Ember body. Prefer ai.ember.embodiment.bodyui.screen.EmberBodyScreen for the full main screen.
 */
@Composable
fun EmberBodyPlaceholder(state: EmberState, modifier: Modifier = Modifier) {
    EmberAvatar(state = state, amplitude = 0f, modifier = modifier.aspectRatio(EmberAnchors.ImageAspect))
}
