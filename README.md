# Embodiment (Android)

Android app that is Ember's body: an on-device, privacy-first interface with consent-gated access to camera, mic,
location, sensors, and a command bridge Ember can drive. Package ai.ember.embodiment, minSdk 26, targetSdk/compileSdk 35
(target phone: moto g 2025, 4 GB RAM, Android 15). Team plan and ownership: docs/COORDINATION.md. Design: docs/ARCHITECTURE.md.

## Build (Linux)
~~~
export JAVA_HOME=/path/to/jdk17 ANDROID_HOME=/path/to/android-sdk   # platform android-35, build-tools 35.0.0
echo "sdk.dir=$ANDROID_HOME" > local.properties                      # git-ignored
./gradlew assembleDebug          # app/build/outputs/apk/debug/app-debug.apk (debug-signed)
./gradlew testDebugUnitTest
~~~
Android Studio: open this folder (Ladybug or newer) and run the app configuration.

## Install on the phone
Enable USB debugging, then `adb install -r app/build/outputs/apk/debug/app-debug.apk`, or copy the APK to the phone and open it (allow "install unknown apps" for the file manager).

## Privacy rules built in
- No INTERNET permission (stripped with tools:node="remove"). Verify: `aapt2 dump permissions app-debug.apk | grep -i internet` prints nothing.
- Brain is on-device. Import a Gemma model file from the in-app Model screen (system file picker, copied to app-private storage).
- Every permission is asked one at a time with a plain explanation. Always-listening is a separate opt-in, off by default.
- Always-visible status bar with one-tap KILL; persistent notification with Pause / Stop.
- Never commit keystores, models, logs, recordings or local.properties (see .gitignore). The target repo is public.

## Emulator
Not tested on an emulator (the build box has no KVM/GUI). To make one later: Android Studio > Device Manager > Create device >
Pixel 6 profile, system image "Android 15 (API 35)" x86_64 or arm64, then Advanced settings: RAM 4096 MB, internal storage 8 GB.
