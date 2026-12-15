# Personal Ember — Permissions, Consent and Bystander Handling

## 1. Android permission model

| Permission / access | Used by | How granted | Notes |
|---|---|---|---|
| RECORD_AUDIO | Audio capture | Runtime prompt | While-in-use permission; continuous capture only via the mic foreground service [S17]. |
| FOREGROUND_SERVICE + FOREGROUND_SERVICE_MICROPHONE | ListeningService | Manifest (normal) + service type microphone | Persistent notification is mandatory. Cannot start from background or BOOT_COMPLETED [S18]. |
| POST_NOTIFICATIONS | Mic notification, reminders | Runtime prompt (Android 13+) | Required so the persistent indicator is visible. |
| Notification listener | Activity log, reading messages | Settings → Notification access [S21] | Owner picks which apps. OTP/banking excluded by default. |
| AccessibilityService | Screen reading + UI actions | Settings → Accessibility, plus in-app disclosure | Play-restricted [S16]: sideload/Device Owner build only for LLM-planned actions. |
| PACKAGE_USAGE_STATS | Usage/activity, battery policy | Settings → Usage access [S20] | Stays on device. |
| REQUEST_IGNORE_BATTERY_OPTIMIZATIONS | Keep listening service reliable | System dialog | Owner choice; governor still applies. |
| Device Owner (DPC) | Optional: keep services alive, exempt from restrictions, lock settings | Provisioned on owner's own phone | Personal single-device provisioning needs a Phase 0 spike; the DPC guide targets enterprise [S23]. Never used to hide Ember, block its uninstall, or manage any other device. Includes an owner-authenticated "release Device Owner" path. |
| READ_PHONE_STATE (possibly) | Call auto-pause (telephony call state) | Runtime prompt, only if needed | Whether the call-state callback needs it on the target Android version is **unverified**. Audio-mode detection needs no permission. |
| Biometric / device credential | Unlock memory viewer, panic delete | BiometricPrompt | — |

## 2. Setup and consent flow

Plain, neutral system-style screens, one capability per screen, equal-weight "Allow" and "Not now". Order:

1. **Welcome + ownership**: this Ember belongs to this phone's owner; data stays on device.
2. **Notifications** (needed for the mic indicator).
3. **Microphone** → choose listening mode (M1 default; M2/M3/M4 each need an extra explicit confirmation that explains continuous listening and the persistent notification).
4. **Voice enrollment** (required before M3/M4): owner reads prompts; voiceprint stored encrypted; explains that other voices are dropped by default.
5. **Bystander notice**: explains California all-party consent and the per-conversation record toggle (§5). Also explains that passive and lifelog listening pause automatically during phone and VoIP calls (§5).
6. **Optional modules**, each separately: notification access, usage access, accessibility, battery-optimization exemption, Device Owner.
7. **Cloud Gate**: shown as off; enabling is a separate settings action, never part of onboarding.

Each grant writes a ConsentRecord (capability, version of the explanation shown, timestamp) and an audit entry. The Consent Manager re-checks Android grants at every service start and disables a module whose grant was revoked.

## 3. Revocation

- In-app per module toggle → stops the module immediately, logs it, and deep-links to the Android setting to revoke the OS grant too.
- Revoking in Android Settings is detected on next check and the module shuts down.
- Uninstall is always possible (no Device Owner uninstall block).

## 4. Visible mic indicator, persistent notification, kill switch

- Android shows its own privacy indicator when the mic is in use, and the mic foreground service requires a persistent notification. Ember never tries to hide or minimize either.
- Notification text states the current mode ("Ember: passive listening — owner voice only"), or "Ember: paused (call in progress)" while auto-paused for a call, and includes **Stop listening** and **Record this conversation** actions.
- In-app: a fixed, labeled listening badge on every screen.
- **Kill switch** at three entry points: Quick Settings tile, notification action, in-app button. Behavior in ARCHITECTURE.md §8. Works offline and without unlocking.
- There is **no covert or hidden mode**, and no option to suppress the notification.

## 5. Bystander handling (other people's voices)

James is in California, where recording a confidential communication requires the consent of all parties (Penal Code 632) [S19]. These defaults protect **the owner** from legal exposure; they do not limit what Ember keeps about the owner himself.

Default in passive and lifelog modes:

1. **Retain only the owner's speech**, as determined by speaker verification.
2. **Other voices are processed transiently in RAM only** (VAD and the speaker check), then dropped: no audio, no transcript, no voice embedding stored.
3. Overlapped or uncertain segments are treated as non-owner (thresholds favor false rejects).
4. **Per-conversation "Record this conversation" toggle** (notification action, tile long-press or in-app): shows a prompt that the owner confirms the other participants agreed (optionally plays a short spoken notice), then retains all speakers until the conversation ends or the owner stops it. A consent record goes to the audit log. Recording auto-ends after a silence gap or a time limit the owner sets.
5. Ember does not build profiles of other people from their voices.
6. **Auto-pause during calls**: passive, lifelog and wake-word listening pause automatically for the duration of any phone or VoIP call. The mic is released, the ring buffer is zeroed, and nothing from the call is transcribed or stored. California Penal Code §632.7 covers recording cellular or cordless calls without all parties' consent, so this protects the owner. Detection APIs and fallback are in [ARCHITECTURE.md §6.1](ARCHITECTURE.md#61-auto-pause-during-calls). The record-this-conversation toggle does not override a call pause. This is an engineering design, not legal advice.

Open legal question for counsel: whether transient in-RAM processing of others' speech, and speaker-verification error rates, are acceptable under the statute. This is an engineering design, not legal advice.

## 6. What Ember will not do

- No hidden operation, no notification suppression.
- No monitoring of other people's devices, accounts or messages beyond what arrives on the owner's own phone.
- No installation on, or remote management of, any other device.

---
Source tags like [S7] refer to the list in [ARCHITECTURE.md §10](ARCHITECTURE.md#10-sources).
