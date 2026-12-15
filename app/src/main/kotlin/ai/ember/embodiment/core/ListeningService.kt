package ai.ember.embodiment.core

import ai.ember.embodiment.graph
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.IBinder
import androidx.core.app.ServiceCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

/**
 * Foreground service (type microphone) that keeps Ember's mic session alive and visible. It starts only when
 * the user turns listening on from the app, shows a persistent notification with Pause / Stop, and stops
 * itself when [ListeningController] goes Off (user stop or kill switch). Not sticky: after a process kill it
 * stays off until the user starts it again (Android 14 forbids restarting a mic service from the background).
 */
class ListeningService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var collecting = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val controller = graph.listening
        val status = controller.status.value
        // Must call startForeground promptly after startForegroundService, even if we are about to stop.
        try {
            ServiceCompat.startForeground(
                this, Notifications.NOTIFICATION_ID,
                Notifications.listening(this, if (status == ListeningStatus.Off) ListeningStatus.Paused else status, graph.adultGate.unlocked.value),
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE,
            )
        } catch (e: Exception) {
            controller.stop()
            stopSelf()
            return START_NOT_STICKY
        }
        if (!collecting) {
            collecting = true
            scope.launch {
                combine(controller.status, graph.adultGate.unlocked) { s, priv -> s to priv }.collect { (s, priv) ->
                    if (s == ListeningStatus.Off) {
                        ServiceCompat.stopForeground(this@ListeningService, ServiceCompat.STOP_FOREGROUND_REMOVE)
                        stopSelf()
                    } else {
                        getSystemService(NotificationManager::class.java)
                            .notify(Notifications.NOTIFICATION_ID, Notifications.listening(this@ListeningService, s, priv))
                    }
                }
            }
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        scope.cancel()
        // If the system destroys us, make sure the mic indicator does not lie.
        graph.listening.stop()
        super.onDestroy()
    }
}
