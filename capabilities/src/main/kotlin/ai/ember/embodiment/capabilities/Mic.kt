package ai.ember.embodiment.capabilities

import ai.ember.embodiment.bridge.ActionSpec
import ai.ember.embodiment.bridge.ParamSpec
import ai.ember.embodiment.bridge.int
import ai.ember.embodiment.bridge.str
import ai.ember.embodiment.core.contracts.EmberState
import ai.ember.embodiment.core.contracts.Result
import android.Manifest
import java.io.File
import java.io.RandomAccessFile
import kotlin.math.abs
import kotlin.math.log10
import kotlin.math.sqrt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonObject

internal object Pcm {
    fun dbfs(samples: ShortArray, n: Int): Pair<Double, Double> {
        if (n <= 0) return -120.0 to -120.0
        var sum = 0.0; var peak = 0
        for (i in 0 until n) { val v = samples[i].toInt(); sum += v.toDouble() * v; peak = maxOf(peak, abs(v)) }
        fun db(x: Double) = if (x <= 0.0) -120.0 else (20 * log10(x / 32768.0)).coerceAtLeast(-120.0)
        return db(sqrt(sum / n)) to db(peak.toDouble())
    }

    /** Writes a 16-bit mono PCM WAV header placeholder; call [finish] with the data length when done. */
    fun startWav(f: File, rate: Int): RandomAccessFile = RandomAccessFile(f, "rw").apply {
        setLength(0)
        write(ByteArray(44))
    }
    fun finish(raf: RandomAccessFile, rate: Int, dataBytes: Long) {
        val h = java.nio.ByteBuffer.allocate(44).order(java.nio.ByteOrder.LITTLE_ENDIAN)
        h.put("RIFF".toByteArray()); h.putInt((36 + dataBytes).toInt()); h.put("WAVE".toByteArray())
        h.put("fmt ".toByteArray()); h.putInt(16); h.putShort(1); h.putShort(1); h.putInt(rate); h.putInt(rate * 2); h.putShort(2); h.putShort(16)
        h.put("data".toByteArray()); h.putInt(dataBytes.toInt())
        raf.seek(0); raf.write(h.array()); raf.close()
    }
    fun toBytes(s: ShortArray, n: Int): ByteArray {
        val b = ByteArray(n * 2)
        for (i in 0 until n) { b[2 * i] = (s[i].toInt() and 0xff).toByte(); b[2 * i + 1] = (s[i].toInt() shr 8).toByte() }
        return b
    }
}

/** mic.level (live audio level, nothing stored) and mic.record (WAV clip, only if the user enabled "save audio"). */
class MicCapability(deps: CapabilityDeps) : BaseCapability(deps) {
    override val name = "mic"
    override val requiredPermissions = listOf(Manifest.permission.RECORD_AUDIO)
    override val actions = listOf(
        ActionSpec("mic.level", "Measure the current microphone level (dBFS RMS and peak) for a short time. Audio is analysed in memory and discarded.",
            listOf(ParamSpec("durationMs", "integer", "100-5000, default 500.")), state = EmberState.Listening, timeoutMs = 10_000),
        ActionSpec("mic.record", "Record an audio clip to app-private storage as 16 kHz mono WAV. Refused unless the user enabled 'save audio' in settings.",
            listOf(ParamSpec("seconds", "integer", "1-60, default 5.", true), ParamSpec("name", "string", "Optional file name (letters, digits, _ -).")),
            state = EmberState.Listening, timeoutMs = 75_000),
    )

    override fun stopAll() { deps.mic.stopAll() }

    override suspend fun run(action: String, params: JsonObject): Result {
        if (action == "mic.record" && !deps.audioPolicy.saveAudio) return err("audio_saving_disabled")
        val session = deps.mic.open() ?: return err("mic_busy_or_unavailable")
        val indicator = deps.sensors.acquire("mic")
        return try {
            withContext(Dispatchers.IO) {
                if (action == "mic.level") level(session, (params.int("durationMs") ?: 500).coerceIn(100, 5000))
                else record(session, (params.int("seconds") ?: 5).coerceIn(1, 60), params.str("name"))
            }
        } finally { session.close(); indicator.close() }
    }

    private suspend fun level(s: MicSession, ms: Int): Result {
        val buf = ShortArray(s.sampleRate / 50)
        val end = System.currentTimeMillis() + ms
        var sumSq = 0.0; var n = 0L; var peak = -120.0
        while (System.currentTimeMillis() < end) {
            kotlinx.coroutines.currentCoroutineContext().ensureActive()
            val r = s.read(buf); if (r < 0) return err("mic_stopped")
            val (rms, pk) = Pcm.dbfs(buf, r)
            sumSq += Math.pow(10.0, rms / 10) * r; n += r; peak = maxOf(peak, pk)
        }
        val rmsDb = if (n == 0L) -120.0 else 10 * log10(sumSq / n)
        return ok("rmsDbfs" to rmsDb, "peakDbfs" to peak, "durationMs" to ms)
    }

    private suspend fun record(s: MicSession, seconds: Int, nameIn: String?): Result {
        val dir = File(deps.storageRoot, "recordings").apply { mkdirs() }
        val base = nameIn?.replace(Regex("[^A-Za-z0-9_-]"), "_")?.take(40)?.ifBlank { null } ?: ("clip_" + System.currentTimeMillis())
        val file = File(dir, "$base.wav")
        val raf = Pcm.startWav(file, s.sampleRate)
        val total = s.sampleRate.toLong() * seconds
        var written = 0L; var peak = -120.0
        val buf = ShortArray(s.sampleRate / 10)
        try {
            while (written < total) {
                kotlinx.coroutines.currentCoroutineContext().ensureActive()
                val r = s.read(buf); if (r < 0) break
                val n = minOf(r.toLong(), total - written).toInt()
                raf.write(Pcm.toBytes(buf, n)); written += n
                peak = maxOf(peak, Pcm.dbfs(buf, n).second)
            }
        } finally { Pcm.finish(raf, s.sampleRate, written * 2) }
        return ok("path" to relPath(file), "durationMs" to written * 1000 / s.sampleRate, "bytes" to file.length(), "peakDbfs" to peak)
    }
}
