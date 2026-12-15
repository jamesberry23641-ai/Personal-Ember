package ai.ember.embodiment.bodyui.model

import ai.ember.embodiment.core.contracts.EmberState
import ai.ember.embodiment.bodyui.avatar.EmberOutfit

/**
 * UI-side view of the mic. Mirrors :app's ListeningStatus (Off / Listening / Paused) so :body-ui does not
 * depend on :app. Map one-to-one in the host.
 */
enum class MicStatus { Off, Listening, Paused }

/**
 * Status of the on-device brain. No contract exists in :core:bridge for load progress yet; the host maps
 * its ModelStore / LazyBrain state onto this (see docs/BODY.md "Reconcile").
 */
sealed interface ModelStatus {
    /** Nothing imported yet. */
    data object NoModel : ModelStatus
    /** [progress] 0..1, or null when the runtime cannot report it (shows an indeterminate shimmer). */
    data class Loading(val name: String? = null, val progress: Float? = null) : ModelStatus
    data class Ready(val name: String? = null) : ModelStatus
}

enum class TranscriptRole { User, Ember }

data class TranscriptLine(val id: Long, val role: TranscriptRole, val text: String)

/** Everything the main screen needs to render. Hoist it in a ViewModel / collect from StateFlows in :app. */
data class BodyUiState(
    val state: EmberState = EmberState.Idle,
    /** 0..1: mic level while Listening, TTS level while Speaking. */
    val amplitude: Float = 0f,
    val mic: MicStatus = MicStatus.Off,
    val cameraActive: Boolean = false,
    val locationActive: Boolean = false,
    val model: ModelStatus = ModelStatus.NoModel,
    val transcript: List<TranscriptLine> = emptyList(),
    val outfit: EmberOutfit = EmberOutfit.Signature,
    val reduceMotion: Boolean = false,
)
