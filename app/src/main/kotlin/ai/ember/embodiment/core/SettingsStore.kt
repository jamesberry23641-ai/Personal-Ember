package ai.ember.embodiment.core

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** All defaults are the privacy-safe ones: everything off. */
data class AppSettings(
    val consentCompleted: Boolean = false,
    /** James opted in to always-listening. Does not start anything by itself on launch. */
    val listeningOptIn: Boolean = false,
    /** Keep raw audio on this phone. OFF by default; the speech pipeline is a stub and writes nothing today. */
    val saveAudio: Boolean = false,
    /** Localhost server toggle. Off by default; the build has no INTERNET permission, so it cannot start yet. */
    val localhostServerEnabled: Boolean = false,
    /** Which model slot is in use: "primary" (Gemma 4 E2B) or "fallback" (smaller model). */
    val activeSlot: String = "primary",
    /** Private mode set up (one-time confirmation done). Neutral key names on purpose. */
    val pmEnabled: Boolean = false,
    val pmIdleMinutes: Int = 10,
)

class SettingsStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("ember_settings", Context.MODE_PRIVATE)
    private val mutable = MutableStateFlow(read())
    val settings: StateFlow<AppSettings> = mutable.asStateFlow()

    private fun read() = AppSettings(
        consentCompleted = prefs.getBoolean("consentCompleted", false),
        listeningOptIn = prefs.getBoolean("listeningOptIn", false),
        saveAudio = prefs.getBoolean("saveAudio", false),
        localhostServerEnabled = prefs.getBoolean("localhostServerEnabled", false),
        activeSlot = prefs.getString("activeSlot", "primary") ?: "primary",
        pmEnabled = prefs.getBoolean("pm_enabled", false),
        pmIdleMinutes = prefs.getInt("pm_idle_min", 10),
    )

    fun update(change: (AppSettings) -> AppSettings) {
        val next = change(mutable.value)
        prefs.edit()
            .putBoolean("consentCompleted", next.consentCompleted)
            .putBoolean("listeningOptIn", next.listeningOptIn)
            .putBoolean("saveAudio", next.saveAudio)
            .putBoolean("localhostServerEnabled", next.localhostServerEnabled)
            .putString("activeSlot", next.activeSlot)
            .putBoolean("pm_enabled", next.pmEnabled)
            .putInt("pm_idle_min", next.pmIdleMinutes)
            .apply()
        mutable.value = next
    }
}
