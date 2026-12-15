package ai.ember.embodiment.capabilities

import ai.ember.embodiment.bridge.ActionSpec
import ai.ember.embodiment.bridge.ParamSpec
import ai.ember.embodiment.bridge.int
import ai.ember.embodiment.bridge.str
import ai.ember.embodiment.core.contracts.EmberState
import ai.ember.embodiment.core.contracts.Result
import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.CancellationSignal
import android.os.Looper
import androidx.core.content.ContextCompat
import java.util.concurrent.atomic.AtomicReference
import kotlin.coroutines.resume
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.JsonObject

/** location.get via the framework LocationManager only (no Google Play services / no third-party SDK). */
class LocationCapability(deps: CapabilityDeps) : BaseCapability(deps) {
    override val name = "location"
    override val requiredPermissions = listOf(Manifest.permission.ACCESS_COARSE_LOCATION)
    override val actions = listOf(
        ActionSpec("location.get", "Get the device's current location once. Precision 'fine' needs the fine-location grant, otherwise coarse is used.",
            listOf(ParamSpec("precision", "string", "fine or coarse (default fine if granted).", false, listOf("fine", "coarse")),
                ParamSpec("timeoutMs", "integer", "2000-30000, default 10000.")),
            state = EmberState.Seeing, timeoutMs = 35_000),
    )
    private val cancel = AtomicReference<CancellationSignal?>(null)
    private val lm get() = ctx.getSystemService(Context.LOCATION_SERVICE) as LocationManager

    override fun stopAll() { cancel.getAndSet(null)?.cancel() }

    @android.annotation.SuppressLint("MissingPermission")
    override suspend fun run(action: String, params: JsonObject): Result {
        if (!ctx.packageManager.hasSystemFeature("android.hardware.location")) return err("unavailable:no_location_hardware")
        if (!lm.isLocationEnabled) return err("location_services_off")
        val fineGranted = ctx.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val wantFine = params.str("precision") != "coarse" && fineGranted
        val providers = (if (wantFine) listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER) else listOf(LocationManager.NETWORK_PROVIDER))
            .filter { runCatching { lm.isProviderEnabled(it) }.getOrDefault(false) }
        if (providers.isEmpty()) return err("unavailable:no_provider_enabled")
        val timeout = (params.int("timeoutMs") ?: 10_000).coerceIn(2_000, 30_000).toLong()
        val indicator = deps.sensors.acquire("location")
        try {
            var loc: Location? = null
            for (p in providers) { loc = withTimeoutOrNull(timeout / providers.size) { current(p) }; if (loc != null) break }
            val fresh = loc != null
            loc = loc ?: providers.firstNotNullOfOrNull { lm.getLastKnownLocation(it) } ?: return err("no_fix")
            return ok(
                "latitude" to loc.latitude, "longitude" to loc.longitude, "accuracyM" to (if (loc.hasAccuracy()) loc.accuracy else null),
                "altitudeM" to (if (loc.hasAltitude()) loc.altitude else null), "speedMps" to (if (loc.hasSpeed()) loc.speed else null),
                "provider" to loc.provider, "fixTimeMs" to loc.time, "ageMs" to (System.currentTimeMillis() - loc.time), "fresh" to fresh,
            )
        } finally { indicator.close() }
    }

    @android.annotation.SuppressLint("MissingPermission")
    private suspend fun current(provider: String): Location? = suspendCancellableCoroutine { c ->
        val sig = CancellationSignal().also { cancel.set(it) }
        c.invokeOnCancellation { sig.cancel() }
        if (Build.VERSION.SDK_INT >= 30) {
            lm.getCurrentLocation(provider, sig, ContextCompat.getMainExecutor(ctx)) { l -> if (c.isActive) c.resume(l) }
        } else {
            val l = object : LocationListener {
                override fun onLocationChanged(loc: Location) { lm.removeUpdates(this); if (c.isActive) c.resume(loc) }
                @Deprecated("deprecated") override fun onStatusChanged(p: String?, s: Int, e: android.os.Bundle?) {}
                override fun onProviderEnabled(p: String) {}; override fun onProviderDisabled(p: String) {}
            }
            sig.setOnCancelListener { lm.removeUpdates(l) }
            lm.requestSingleUpdate(provider, l, Looper.getMainLooper())
        }
    }
}
