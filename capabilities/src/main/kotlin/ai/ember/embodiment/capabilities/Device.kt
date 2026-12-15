package ai.ember.embodiment.capabilities

import ai.ember.embodiment.bridge.ActionSpec
import ai.ember.embodiment.core.contracts.Result
import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Build
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.Locale
import kotlinx.serialization.json.JsonObject

/** device.info / battery / time (no network info: the app ships without network permissions). Deliberately returns NO unique identifiers (no IMEI, serial, ANDROID_ID, MAC, SSID, IP). */
class DeviceCapability(deps: CapabilityDeps) : BaseCapability(deps) {
    override val name = "device"
    override val requiredPermissions: List<String> = emptyList()
    override val actions = listOf(
        ActionSpec("device.info", "Model, Android version, locale, screen and memory size."),
        ActionSpec("device.battery", "Battery level %, charging state, temperature, power-save mode."),
        ActionSpec("device.time", "Current date/time and time zone."),
    )
    override fun stopAll() {}

    override suspend fun run(action: String, params: JsonObject): Result = when (action) {
        "device.info" -> {
            val dm = ctx.resources.displayMetrics
            val mi = ActivityManager.MemoryInfo().also { (ctx.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager).getMemoryInfo(it) }
            ok("manufacturer" to Build.MANUFACTURER, "model" to Build.MODEL, "androidRelease" to Build.VERSION.RELEASE, "sdk" to Build.VERSION.SDK_INT,
                "locale" to Locale.getDefault().toLanguageTag(), "screenPx" to listOf(dm.widthPixels, dm.heightPixels), "density" to dm.density,
                "totalMemMb" to mi.totalMem / (1024 * 1024), "availMemMb" to mi.availMem / (1024 * 1024))
        }
        "device.battery" -> {
            val i: Intent? = ctx.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            val level = i?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1; val scale = i?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
            val status = i?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
            val pm = ctx.getSystemService(Context.POWER_SERVICE) as android.os.PowerManager
            ok("levelPercent" to (if (level >= 0 && scale > 0) level * 100 / scale else null),
                "charging" to (status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL),
                "temperatureC" to (i?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, Int.MIN_VALUE)?.takeIf { it != Int.MIN_VALUE }?.div(10.0)),
                "powerSave" to pm.isPowerSaveMode)
        }
        "device.time" -> { val z = ZonedDateTime.now(); ok("iso" to z.toString(), "zone" to ZoneId.systemDefault().id, "epochMs" to System.currentTimeMillis()) }
        else -> err("unknown_action:$action")
    }
}
