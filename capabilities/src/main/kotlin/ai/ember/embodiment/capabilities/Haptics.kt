package ai.ember.embodiment.capabilities

import ai.ember.embodiment.bridge.ActionSpec
import ai.ember.embodiment.bridge.ParamSpec
import ai.ember.embodiment.bridge.arr
import ai.ember.embodiment.bridge.int
import ai.ember.embodiment.bridge.str
import ai.ember.embodiment.core.contracts.Result
import android.Manifest
import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.longOrNull

/** haptics.vibrate / pattern / effect via the system Vibrator. */
class HapticsCapability(deps: CapabilityDeps) : BaseCapability(deps) {
    override val name = "haptics"
    override val requiredPermissions = listOf(Manifest.permission.VIBRATE)
    override val actions = listOf(
        ActionSpec("haptics.vibrate", "Vibrate once.", listOf(ParamSpec("durationMs", "integer", "1-2000, default 100.", true), ParamSpec("amplitude", "integer", "1-255 (device permitting), default system."))),
        ActionSpec("haptics.pattern", "Vibrate a pattern of alternating off/on durations in ms (max 20 entries, each <= 1000).", listOf(ParamSpec("timings", "array", "e.g. [0,100,50,100].", true))),
        ActionSpec("haptics.effect", "Play a predefined haptic effect.", listOf(ParamSpec("effect", "string", "Effect name.", true, listOf("click", "double_click", "tick", "heavy_click")))),
    )
    private val vib: Vibrator get() = if (Build.VERSION.SDK_INT >= 31)
        (ctx.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager).defaultVibrator
        else @Suppress("DEPRECATION") (ctx.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator)

    override fun stopAll() { runCatching { vib.cancel() } }

    override suspend fun run(action: String, params: JsonObject): Result {
        if (!vib.hasVibrator()) return err("unavailable:no_vibrator")
        when (action) {
            "haptics.vibrate" -> {
                val d = (params.int("durationMs") ?: 100).coerceIn(1, 2000).toLong()
                val amp = params.int("amplitude")?.coerceIn(1, 255) ?: VibrationEffect.DEFAULT_AMPLITUDE
                vib.vibrate(VibrationEffect.createOneShot(d, if (vib.hasAmplitudeControl()) amp else VibrationEffect.DEFAULT_AMPLITUDE))
            }
            "haptics.pattern" -> {
                val t = params.arr("timings")?.mapNotNull { (it as? JsonPrimitive)?.longOrNull?.coerceIn(0, 1000) }?.take(20)?.toLongArray()
                if (t == null || t.isEmpty()) return err("bad_params:timings")
                vib.vibrate(VibrationEffect.createWaveform(t, -1))
            }
            "haptics.effect" -> {
                val id = when (params.str("effect")) {
                    "click" -> VibrationEffect.EFFECT_CLICK; "double_click" -> VibrationEffect.EFFECT_DOUBLE_CLICK
                    "tick" -> VibrationEffect.EFFECT_TICK; "heavy_click" -> VibrationEffect.EFFECT_HEAVY_CLICK
                    else -> return err("bad_params:effect")
                }
                vib.vibrate(VibrationEffect.createPredefined(id))
            }
        }
        return ok()
    }
}
