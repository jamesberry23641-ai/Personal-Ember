package ai.ember.embodiment.core

import ai.ember.embodiment.core.contracts.EmberState
import ai.ember.embodiment.bridge.SensorActivity
import kotlinx.coroutines.flow.MutableStateFlow
import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class ListeningStatus { Off, Listening, Paused }

/**
 * Owns the always-listening state. The mic foreground service only hosts the notification; this class is
 * the source of truth. While [ListeningStatus.Listening] the "mic" sensor is marked active so the UI
 * indicator and notification are on.
 *
 * STUB: the speech pipeline (VAD -> STT -> on-device assistant) is not wired yet and no AudioRecord is
 * opened, so no audio is captured or stored in this build. The indicator deliberately over-reports.
 */
class ListeningController(
    private val context: Context,
    private val sensors: SensorActivity,
    private val emberState: MutableStateFlow<EmberState>,
    private val log: (action: String, ok: Boolean) -> Unit,
) {
    private val mutable = MutableStateFlow(ListeningStatus.Off)
    val status: StateFlow<ListeningStatus> = mutable.asStateFlow()
    private var micHandle: AutoCloseable? = null

    fun hasMicPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

    /** Must be called from a user action while the app is visible (Android 14 blocks background mic services). */
    @Synchronized
    fun start(): Boolean {
        if (mutable.value != ListeningStatus.Off) return true
        if (!hasMicPermission()) { log("listening.start_denied_no_permission", false); return false }
        mutable.value = ListeningStatus.Listening
        micHandle = sensors.acquire("mic")
        emberState.value = EmberState.Listening
        return try {
            ContextCompat.startForegroundService(context, Intent(context, ListeningService::class.java))
            log("listening.start", true)
            true
        } catch (e: Exception) {
            releaseMic(); mutable.value = ListeningStatus.Off; emberState.value = EmberState.Idle
            log("listening.start_failed", false)
            false
        }
    }

    @Synchronized
    fun pause() {
        if (mutable.value != ListeningStatus.Listening) return
        releaseMic()
        mutable.value = ListeningStatus.Paused
        emberState.value = EmberState.Idle
        log("listening.pause", true)
    }

    @Synchronized
    fun resume() {
        if (mutable.value != ListeningStatus.Paused) return
        micHandle = sensors.acquire("mic")
        mutable.value = ListeningStatus.Listening
        emberState.value = EmberState.Listening
        log("listening.resume", true)
    }

    @Synchronized
    fun stop() {
        if (mutable.value == ListeningStatus.Off) return
        releaseMic()
        mutable.value = ListeningStatus.Off
        emberState.value = EmberState.Idle
        runCatching { context.stopService(Intent(context, ListeningService::class.java)) }
        log("listening.stop", true)
    }

    private fun releaseMic() { runCatching { micHandle?.close() }; micHandle = null }
}
