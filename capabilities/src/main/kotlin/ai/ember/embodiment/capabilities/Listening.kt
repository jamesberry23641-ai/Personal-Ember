package ai.ember.embodiment.capabilities

import ai.ember.embodiment.bridge.ActionSpec
import ai.ember.embodiment.core.contracts.EmberState
import ai.ember.embodiment.core.contracts.Result
import android.Manifest
import android.content.pm.PackageManager
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonObject

/** What the UI indicator and the foreground-service notification render. [enabled] is the user's opt-in; [active] means the mic is open. */
data class PipelineStatus(
    val enabled: Boolean = false,
    val active: Boolean = false,
    val speechDetected: Boolean = false,
    val engine: String? = null,
    /** Why it is not active: user_paused, kill_switch, not_opted_in, consent_denied, permission_missing, stt_unavailable, mic_busy, permission_revoked */
    val reason: String? = "user_paused",
)
data class Transcript(val text: String, val atMs: Long)

/**
 * Always-listening pipeline (opt-in, PAUSED by default). AudioRecord -> RAM ring buffer -> energy VAD gate -> on-device
 * [SttEngine] -> [transcripts]. Only speech segments ever reach STT; silence is dropped immediately (B5 battery).
 * Audio lives in RAM only and is discarded after transcription unless the user enabled "save audio" ([AudioSettings.saveAudio]).
 * Transcripts are NOT persisted or logged here; the owner of the Brain decides what memory to keep.
 * [pause] and the kill switch release the AudioRecord synchronously (closing it unblocks the read) and cancel the coroutines.
 * The host app must run this inside its microphone foreground service (persistent notification) and show the indicator.
 */
class ListeningPipeline(
    private val deps: CapabilityDeps,
    private val stt: SttEngine,
    private val scope: CoroutineScope,
) {
    private val _status = MutableStateFlow(PipelineStatus(enabled = deps.audioPolicy.listeningOptIn))
    val status: StateFlow<PipelineStatus> = _status.asStateFlow()
    private val _transcripts = MutableSharedFlow<Transcript>(extraBufferCapacity = 8, onBufferOverflow = BufferOverflow.DROP_OLDEST)
    val transcripts: SharedFlow<Transcript> = _transcripts.asSharedFlow()
    private var job: Job? = null

    init { deps.killSwitch.register { pause("kill_switch") } }

    /** Returns null when listening started (or is already running), else the reason code. User-initiated (UI toggle); not exposed to the AI. */
    @Synchronized fun start(): String? {
        if (job?.isActive == true) return null
        val why = when {
            deps.killSwitch.isEngaged -> "kill_switch"
            !deps.audioPolicy.listeningOptIn -> "not_opted_in"
            !deps.consent.isEnabled("mic") -> "consent_denied"
            deps.context.checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED -> "permission_missing"
            else -> null
        }
        if (why != null) { _status.value = PipelineStatus(deps.audioPolicy.listeningOptIn, false, false, stt.id, why); return why }
        job = scope.launch(Dispatchers.IO) { pipeline() }
        return null
    }

    /** Stops the mic NOW. Safe from any thread, idempotent. */
    @Synchronized fun pause(reason: String = "user_paused") {
        job?.cancel(); job = null
        deps.mic.stopAll() // closes AudioRecord: unblocks and releases the mic immediately
        _status.value = PipelineStatus(deps.audioPolicy.listeningOptIn, false, false, stt.id, reason)
    }

    private suspend fun pipeline() {
        if (!stt.isAvailable()) { _status.value = PipelineStatus(true, false, false, stt.id, "stt_unavailable"); return }
        val session = deps.mic.open() ?: run { _status.value = PipelineStatus(true, false, false, stt.id, "mic_busy"); return }
        val indicator = deps.sensors.acquire("mic")
        _status.value = PipelineStatus(true, true, false, stt.id, null)
        val segments = Channel<ShortArray>(2, BufferOverflow.DROP_OLDEST)
        try {
            coroutineScope {
                launch(Dispatchers.Default) { for (seg in segments) transcribe(seg, session.sampleRate) }
                capture(session, segments)
            }
        } finally {
            session.close(); indicator.close(); segments.close()
            if (_status.value.active) _status.value = PipelineStatus(deps.audioPolicy.listeningOptIn, false, false, stt.id, if (deps.killSwitch.isEngaged) "kill_switch" else "user_paused")
        }
    }

    private suspend fun capture(s: MicSession, out: Channel<ShortArray>) {
        val frame = ShortArray(s.sampleRate / 50)           // 20 ms
        val preroll = ArrayDeque<ShortArray>()               // 300 ms of context before speech onset
        val seg = ShortArray(s.sampleRate * MAX_SEGMENT_S)
        var segLen = 0; var inSpeech = false; var loud = 0; var quiet = 0
        var floorDb = -60.0
        while (true) {
            currentCoroutineContext().ensureActive()
            val n = s.read(frame)
            if (n < 0) { if (!deps.killSwitch.isEngaged && _status.value.active) _status.value = _status.value.copy(active = false, speechDetected = false, reason = "permission_revoked"); return }
            if (deps.speaking.value) { inSpeech = false; segLen = 0; loud = 0; quiet = 0; preroll.clear(); continue } // never transcribe Ember's own voice
            val db = Pcm.dbfs(frame, n).first
            val threshold = maxOf(floorDb + 12.0, -45.0)
            if (db > threshold) { loud++; quiet = 0 } else { quiet++; loud = 0; if (!inSpeech) floorDb = 0.95 * floorDb + 0.05 * db }
            if (!inSpeech) {
                preroll.addLast(frame.copyOf(n)); if (preroll.size > 15) preroll.removeFirst()
                if (loud >= 3) {
                    inSpeech = true; segLen = 0
                    for (p in preroll) { System.arraycopy(p, 0, seg, segLen, p.size); segLen += p.size }
                    preroll.clear(); _status.value = _status.value.copy(speechDetected = true)
                }
            } else {
                if (segLen + n <= seg.size) { System.arraycopy(frame, 0, seg, segLen, n); segLen += n }
                if (quiet >= 35 || segLen + n > seg.size) {
                    if (segLen >= s.sampleRate * 2 / 5) out.trySend(seg.copyOf(segLen))
                    inSpeech = false; segLen = 0; loud = 0; quiet = 0
                    _status.value = _status.value.copy(speechDetected = false)
                }
            }
        }
    }

    private suspend fun transcribe(pcm: ShortArray, rate: Int) {
        if (deps.killSwitch.isEngaged) return
        val text = runCatching { stt.transcribe(pcm, pcm.size, rate, null) }.getOrNull()
        if (deps.audioPolicy.saveAudio) runCatching { // only when the user enabled saving; app-private dir
            val f = File(File(deps.storageRoot, "recordings").apply { mkdirs() }, "listen_" + System.currentTimeMillis() + ".wav")
            val raf = Pcm.startWav(f, rate); raf.write(Pcm.toBytes(pcm, pcm.size)); Pcm.finish(raf, rate, pcm.size * 2L)
        }
        if (!text.isNullOrBlank() && !deps.killSwitch.isEngaged && _status.value.active) _transcripts.tryEmit(Transcript(text.trim(), System.currentTimeMillis()))
    }

    companion object { private const val MAX_SEGMENT_S = 15 }
}

/** AI-visible side of listening: it can read the status and PAUSE listening, but only the user can start/resume it. */
class ListeningCapability(deps: CapabilityDeps, private val controller: ListeningPipeline) : BaseCapability(deps) {
    override val name = "listen"
    override val requiredPermissions: List<String> = emptyList()
    override val actions = listOf(
        ActionSpec("listen.status", "Whether always-listening is enabled by the user, active, or paused, and why.", state = null),
        ActionSpec("listen.pause", "Pause always-listening now (releases the microphone). Only the user can resume it.", state = null),
    )
    override fun needsConsent(action: String) = false
    override fun stopAll() { /* the controller registers its own kill hook */ }
    override suspend fun run(action: String, params: JsonObject): Result {
        if (action == "listen.pause") { controller.pause("paused_by_ember"); return ok() }
        val s = controller.status.value
        return ok("enabled" to s.enabled, "active" to s.active, "speechDetected" to s.speechDetected, "engine" to s.engine, "reason" to s.reason)
    }
}
