package ai.ember.embodiment.core

import ai.ember.embodiment.core.permissions.EmberPermission

/** Bridge capability names (see bridge ConsentGate) switched on when the matching Android permission is allowed. */
fun capabilityNamesFor(p: EmberPermission): List<String> = when (p) {
    EmberPermission.CAMERA -> listOf("camera")
    EmberPermission.MICROPHONE -> listOf("mic", "stt")
    EmberPermission.LOCATION -> listOf("location")
    EmberPermission.NOTIFICATIONS -> listOf("notify")
    EmberPermission.ACTIVITY, EmberPermission.BODY_SENSORS -> listOf("sensors")
    EmberPermission.MEDIA -> emptyList() // media access is for files James shares; no bridge capability yet
}

/** Capabilities that need no Android permission but still default OFF until James flips them in Settings. */
val SettingsOnlyCapabilities = listOf("tts", "storage", "haptics", "clipboard", "device")
