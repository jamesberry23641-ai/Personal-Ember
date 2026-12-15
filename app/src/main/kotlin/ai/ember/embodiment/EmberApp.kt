package ai.ember.embodiment

import ai.ember.embodiment.core.EmberGraph
import ai.ember.embodiment.core.Notifications
import android.app.Application
import android.content.Context
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ProcessLifecycleOwner

class EmberApp : Application() {
    lateinit var graph: EmberGraph
        private set

    override fun onCreate() {
        super.onCreate()
        Notifications.ensureChannel(this)
        graph = EmberGraph(this)
        // Private mode locks as soon as the whole app goes to the background.
        ProcessLifecycleOwner.get().lifecycle.addObserver(LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) graph.adultGate.lock()
        })
    }
}

val Context.graph: EmberGraph get() = (applicationContext as EmberApp).graph
