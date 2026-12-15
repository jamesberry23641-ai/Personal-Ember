package ai.ember.embodiment.core

import ai.ember.embodiment.MainActivity
import ai.ember.embodiment.R
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat

object Notifications {
    const val CHANNEL_ID = "ember_listening"
    const val NOTIFICATION_ID = 1001

    fun ensureChannel(context: Context) {
        val nm = context.getSystemService(NotificationManager::class.java)
        val channel = NotificationChannel(CHANNEL_ID, "Ember listening status", NotificationManager.IMPORTANCE_LOW).apply {
            description = "Always visible while Ember's microphone is on, with Pause and Stop controls."
            setShowBadge(false)
        }
        nm.createNotificationChannel(channel)
    }

    private fun action(context: Context, code: Int, name: String): PendingIntent =
        PendingIntent.getBroadcast(
            context, code,
            Intent(context, EmberActionReceiver::class.java).setAction(name),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

    /**
     * [privateActive]: while private mode is unlocked the lock screen shows only a generic public version, so no
     * private state is visible there. The mic stays visibly indicated (Android also shows its own mic indicator).
     */
    fun listening(context: Context, status: ListeningStatus, privateActive: Boolean = false): Notification {
        val open = PendingIntent.getActivity(
            context, 0, Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val paused = status == ListeningStatus.Paused
        val b = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_ember)
            .setContentTitle(if (paused) "Ember is paused" else "Ember is listening")
            .setContentText(if (paused) "Microphone is off. Tap Resume to listen again." else "Microphone is on. Audio stays on this phone.")
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setVisibility(if (privateActive) NotificationCompat.VISIBILITY_PRIVATE else NotificationCompat.VISIBILITY_PUBLIC)
            .setContentIntent(open)
        if (privateActive) {
            b.setPublicVersion(
                NotificationCompat.Builder(context, CHANNEL_ID)
                    .setSmallIcon(R.drawable.ic_stat_ember)
                    .setContentTitle("Ember")
                    .setContentText("Running")
                    .build(),
            )
        }
        if (paused) b.addAction(0, "Resume", action(context, 2, EmberActionReceiver.ACTION_RESUME))
        else b.addAction(0, "Pause", action(context, 1, EmberActionReceiver.ACTION_PAUSE))
        b.addAction(0, "Stop everything", action(context, 3, EmberActionReceiver.ACTION_KILL))
        return b.build()
    }
}
