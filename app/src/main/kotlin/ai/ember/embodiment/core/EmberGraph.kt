package ai.ember.embodiment.core

import ai.ember.embodiment.bridge.ActionLog
import ai.ember.embodiment.bridge.KillSwitch
import ai.ember.embodiment.bridge.PrefsConsentGate
import ai.ember.embodiment.bridge.SensorActivity
import ai.ember.embodiment.bridge.CommandBridge
import ai.ember.embodiment.core.contracts.EmberState
import kotlinx.coroutines.flow.MutableStateFlow
import android.app.Application
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonObject
import java.io.File
import java.util.UUID

/** Tiny service locator. Everything lives in app-private storage; nothing here touches the network. */
class EmberGraph(val app: Application) {
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    val settings = SettingsStore(app)
    val emberState = MutableStateFlow(EmberState.Idle)
    val sensors = SensorActivity()
    val killSwitch = KillSwitch()
    val consent = PrefsConsentGate(app)
    val actionLog = ActionLog(File(app.filesDir, "action-log/actions.jsonl"))
    val models = ModelStore(app, appScope)
    val adultGate = AdultModeGate(settings, appScope)
    val privatePack = PrivatePackStore(app, appScope)
    /** Command dispatcher + capability registry (Integrator-owned). Register capabilities with bridge.register(...). */
    val bridge = CommandBridge(actionLog, killSwitch, emberState)
    val listening = ListeningController(app, sensors, emberState) { action, ok -> logEvent("app", action, ok) }

    init {
        // One tap stops the mic session. Capabilities and the bridge register their own stop hooks on killSwitch.
        killSwitch.register {
            listening.stop()
            emberState.value = EmberState.Idle
            adultGate.lock() // kill switch exits private mode immediately
        }
        // TODO(Capability Integrator): register Capability implementations with [bridge]; wire the brain and localhost server.
    }

    /** Writes a system/UI event to the reviewable action log (no params, no sensor data). */
    fun logEvent(source: String, action: String, ok: Boolean = true, error: String? = null) {
        appScope.launch(Dispatchers.IO) {
            runCatching { actionLog.append(source, UUID.randomUUID().toString(), action, JsonObject(emptyMap()), ok, error, 0) }
        }
    }

    fun kill(reason: String) {
        killSwitch.engage(reason)
        logEvent("kill-switch", "kill_switch.engage", true, reason)
    }

    fun resumeAfterKill() {
        killSwitch.reset()
        logEvent("user", "kill_switch.reset")
    }
}
