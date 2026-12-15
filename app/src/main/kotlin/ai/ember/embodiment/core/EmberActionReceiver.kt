package ai.ember.embodiment.core

import ai.ember.embodiment.graph
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Handles the notification buttons. Not exported: only this app's own PendingIntents reach it. */
class EmberActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val g = context.graph
        when (intent.action) {
            ACTION_PAUSE -> g.listening.pause()
            ACTION_RESUME -> g.listening.resume()
            ACTION_KILL -> g.kill("notification")
        }
    }

    companion object {
        const val ACTION_PAUSE = "ai.ember.embodiment.action.PAUSE"
        const val ACTION_RESUME = "ai.ember.embodiment.action.RESUME"
        const val ACTION_KILL = "ai.ember.embodiment.action.KILL"
    }
}
