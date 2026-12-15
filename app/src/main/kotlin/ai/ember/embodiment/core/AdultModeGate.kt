package ai.ember.embodiment.core

import ai.ember.embodiment.core.contracts.PrivateModeSource
import android.os.SystemClock
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

enum class PrivateModeState { Disabled, Locked, Unlocked }

/**
 * Generic gate for optional private features ("Private mode" in the UI). Off by default.
 *
 * - Setup needs a one-time adult confirmation ([enable]); every unlock needs device authentication
 *   (see PrivateAuth: BiometricPrompt, BIOMETRIC_STRONG or device credential), so [unlock] is only called from there.
 * - The unlocked state is memory-only: a fresh process always starts Locked.
 * - Locks on: app going to the background (ProcessLifecycleOwner ON_STOP, wired in EmberApp), idle timeout
 *   (default 10 min, configurable), the kill switch, and turning the mode off.
 * - Nothing in here logs or writes the state anywhere. FLAG_SECURE is applied by MainActivity while unlocked.
 * This class holds no private content; assets live in the user-imported private pack.
 */
class AdultModeGate(private val settings: SettingsStore, private val scope: CoroutineScope) : PrivateModeSource {
    private val mutableState = MutableStateFlow(if (settings.settings.value.pmEnabled) PrivateModeState.Locked else PrivateModeState.Disabled)
    val state: StateFlow<PrivateModeState> = mutableState.asStateFlow()

    private val mutableUnlocked = MutableStateFlow(false)
    override val unlocked: StateFlow<Boolean> = mutableUnlocked.asStateFlow()

    @Volatile private var lastTouch = SystemClock.elapsedRealtime()
    private var idleJob: Job? = null

    /** Call after the user ticked the adult confirmation. One time; afterwards only unlocking needs auth. */
    @Synchronized
    fun enable() {
        settings.update { it.copy(pmEnabled = true) }
        mutableState.value = PrivateModeState.Locked
    }

    /** Turns the mode off completely (also locks). Does not delete imported files; the pack screen does that. */
    @Synchronized
    fun disable() {
        lock()
        settings.update { it.copy(pmEnabled = false) }
        mutableState.value = PrivateModeState.Disabled
    }

    /** Only call after a successful device-authentication prompt. */
    @Synchronized
    fun unlock() {
        if (mutableState.value != PrivateModeState.Locked) return
        lastTouch = SystemClock.elapsedRealtime()
        mutableState.value = PrivateModeState.Unlocked
        mutableUnlocked.value = true
        idleJob?.cancel()
        idleJob = scope.launch {
            while (true) {
                val timeoutMs = settings.settings.value.pmIdleMinutes.coerceIn(1, 120) * 60_000L
                val remaining = timeoutMs - (SystemClock.elapsedRealtime() - lastTouch)
                if (remaining <= 0) { lock(); break }
                delay(remaining)
            }
        }
    }

    @Synchronized
    fun lock() {
        idleJob?.cancel(); idleJob = null
        mutableUnlocked.value = false
        if (mutableState.value == PrivateModeState.Unlocked) mutableState.value = PrivateModeState.Locked
    }

    /** User interaction resets the idle timer (MainActivity.onUserInteraction). Cheap: just a timestamp. */
    fun touch() { lastTouch = SystemClock.elapsedRealtime() }

    fun setIdleMinutes(minutes: Int) = settings.update { it.copy(pmIdleMinutes = minutes.coerceIn(1, 120)) }
}
