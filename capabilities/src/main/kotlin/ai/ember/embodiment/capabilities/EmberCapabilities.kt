package ai.ember.embodiment.capabilities

import ai.ember.embodiment.bridge.CommandBridge
import kotlinx.coroutines.CoroutineScope

/** The assembled capability layer. */
class EmberCapabilitySet(
    val capabilities: List<BaseCapability>,
    val listening: ListeningPipeline,
    val sensors: SensorsCapability,
)

object EmberCapabilities {
    /**
     * Builds every capability, registers them with [bridge], and returns the set. Call once from Application.onCreate().
     * [scope] must outlive the always-listening pipeline (e.g. an application-level scope).
     * [stt] defaults to the Android on-device recogniser; pass a different [SttEngine] (e.g. a local Whisper/Vosk) to swap it.
     */
    fun install(bridge: CommandBridge, deps: CapabilityDeps, scope: CoroutineScope, stt: SttEngine = AndroidOnDeviceStt(deps.context.applicationContext)): EmberCapabilitySet {
        val listening = ListeningPipeline(deps, stt, scope)
        val sensors = SensorsCapability(deps)
        val all = listOf(
            CameraCapability(deps), MicCapability(deps), SttCapability(deps), TtsCapability(deps), ListeningCapability(deps, listening),
            LocationCapability(deps), sensors, StorageCapability(deps), HapticsCapability(deps),
            NotificationsCapability(deps), ClipboardCapability(deps), DeviceCapability(deps), NfcCapability(deps),
        )
        all.forEach { bridge.register(it) }
        return EmberCapabilitySet(all, listening, sensors)
    }
}
