# Personal Ember — Architecture v1

Personal Ember ("Ember") is James Berry's private, primary AI companion for Android. One owner, one phone, owner-held data. This document covers goals, components, modules, listening modes, the kill switch and the audit log. Related docs: [DATA_FLOW](DATA_FLOW.md), [PERMISSIONS](PERMISSIONS.md), [BATTERY](BATTERY.md), [IMPLEMENTATION_PLAN](IMPLEMENTATION_PLAN.md), [DECISIONS](DECISIONS.md).

Status: design draft. Anything marked **(unverified)** or **(measure in Phase 0)** has not been confirmed on real hardware. No battery or latency figures in these docs are invented; the only numbers quoted come from the cited vendor pages.

## 1. Goals

1. **Primary Android AI** for the owner: chat, voice, memory, device actions.
2. **Always-listening passive answering**: after explicit setup and consent, Ember can listen continuously and answer when the owner's speech is relevant to her, without a wake word.
3. **On-device by default**: audio, transcripts, memory, activity and control data are processed and stored on the phone.
4. **Modular**: every capability (listening mode, ASR, inference engine, control module, cloud) is a separate module that can be swapped, disabled or removed.
5. **Battery-efficient**: a staged pipeline where cheap stages gate expensive ones, plus a battery/thermal governor.
6. **Fully user-owned**: encrypted at rest, owner-only access, export and delete at any time, no accounts, no telemetry by Ember.

## 2. Non-goals

- No shared backend, no pooled/federated learning, no training on owner data off-device.
- No covert or hidden mode. The mic state is always visible (Android also enforces this).
- No feature for monitoring other people's phones or accounts. Ember manages only the phone it is installed on, for its owner.
- No storage of other people's voices or transcripts unless the owner turns on per-conversation recording (see PERMISSIONS.md, bystander handling).
- No automatic cloud fallback. Cloud is a separate, off-by-default engine.
- Not a Google Play product in its full form (Play policy bars it; see §7).

## 3. Component diagram

~~~
+--------------------------------------------------------------------------------+
|                               Ember app (owner's phone)                         |
|                                                                                |
|  UI (Compose)  ── chat · voice · memory viewer · audit log viewer · settings    |
|      │            Kill switch: QS tile · notification action · in-app button    |
|      ▼                                                                         |
|  Orchestrator  (session state, listening mode, tool routing)                    |
|      │                                                                         |
|  ┌───┴──────────────── Audio pipeline (ListeningService, FGS type=microphone) ─┐ |
|  │ Mic → RingBuffer(RAM) → [1] Low-power VAD gate → [2] Speaker check (owner?)│ |
|  │      → [3] ASR → [4] Relevance detector ("should I respond?") → [5] LLM    │ |
|  └──────────────────────────────────────────────────────────────┬─────────────┘ |
|                                                                 ▼              |
|  LLM core: InferenceRouter → InferenceEngine (LiteRT-LM | llama.cpp |          |
|            AICore-foreground | Cloud-optional[off])                            |
|      │                │                    │                                   |
|      ▼                ▼                    ▼                                   |
|  TTS / response    Memory store         Device-control modules                 |
|                    (Room+SQLCipher,      (notifications, usage stats, intents, |
|                     Keystore key)         accessibility, Device Owner)         |
|                                                                                |
|  Cross-cutting: Consent & Permission Manager · Battery/Thermal Governor ·       |
|                 Audit Log (hash-chained) · Model Manager · Cloud Gate (off)     |
+--------------------------------------------------------------------------------+
            ▲ nothing crosses this line unless the owner enables the Cloud Gate
~~~

~~~mermaid
flowchart LR
  MIC[Mic] --> RB[RAM ring buffer]
  RB --> VAD[1 Low-power VAD gate]
  VAD -->|speech| SPK[2 Speaker check]
  VAD -->|silence: discard| X1((drop))
  SPK -->|owner| ASR[3 ASR]
  SPK -->|non-owner, no record toggle| X2((drop from RAM))
  ASR --> REL[4 Relevance detector]
  REL -->|respond| LLM[5 LLM core]
  REL -->|no| MEM[(Memory store)]
  LLM --> TTS[TTS / notification / UI]
  LLM --> CTRL[Control modules]
  LLM --> MEM
  CTRL --> AUD[(Audit log)]
  KILL[Kill switch] -.stops.-> MIC
  GOV[Battery governor] -.sets mode.-> VAD
  CALL[Call detector: phone + VoIP] -.auto-pauses M2-M4.-> MIC
  CG[Cloud gate - OFF by default] -.-> LLM
~~~

## 4. Module breakdown

| Module | Responsibility | Default implementation | Notes |
|---|---|---|---|
| **Audio capture service** (ListeningService) | Owns the mic. Foreground service, type microphone, persistent notification. Writes 16 kHz mono PCM into a fixed-size RAM ring buffer. | AudioRecord + FGS | Cannot be started from background or on boot (§7). Ring buffer is never written to disk. |
| **Call detector / auto-pause** | Detects phone and VoIP calls and pauses continuous listening (M2–M4) for the duration of the call. | AudioManager audio-mode listener + telephony call state + active-recording check (§6.1) | Needs no audio content. Pause and resume are audit-logged. |
| **VAD (stage 1)** | Cheap speech/no-speech gate. Everything downstream sleeps until VAD fires. | Small on-device VAD model or energy+spectral heuristic **(candidate not yet chosen; Phase 0)** | Hardware/DSP low-power paths depend on the device and are **unverified**. |
| **Speaker verification (stage 2)** | Compares a speech segment's voice embedding to the owner's enrolled voiceprint. | On-device speaker-embedding model **(not yet chosen; Phase 0)** | Threshold tuned to favor false rejects. Overlapped speech is treated as non-owner. |
| **ASR (stage 3)** | Speech to text, only for owner segments (or consented recordings). | whisper.cpp (MIT) behind VAD; baseline comparison: ML Kit speech (beta) / platform on-device recognizer | Gemma 4 E2B/E4B native audio input is announced; Android runtime support in LiteRT-LM **unverified** → Phase 2+ experiment. |
| **Relevance detector (stage 4)** | Decides "should Ember respond?" for passive mode: direct address, a question Ember can answer, a reminder/task phrase, or owner-defined triggers. | Rules + small classifier first; LLM only for ambiguous cases | Outputs RESPOND / REMEMBER / IGNORE. Keeps the LLM asleep most of the time. |
| **LLM core (stage 5)** | Reasoning, answers, tool calls, summaries. | InferenceRouter over the **InferenceEngine** interface; default LiteRT-LM + Gemma 4 E2B (E4B on high-RAM phones); fallback llama.cpp (GGUF) | See §5. |
| **TTS / response** | Speak, notify, or show a card. Passive answers default to a short spoken reply or a silent notification (owner setting). | Android TextToSpeech with an offline voice; ML Kit GenAI TTS as option | Offline voice availability per device **unverified**. |
| **Memory store** | Transcripts, facts, summaries, embeddings, activity events. | Room on SQLCipher, key wrapped by Android Keystore | Owner-set retention per category; export/delete. See DATA_FLOW.md. |
| **Device-control modules** | Read notifications, usage stats, fire intents, accessibility actions, optional Device Owner. | One Gradle module per capability, each off until enabled | Every action audit-logged; confirmations for send/buy/delete. |
| **Consent & Permission Manager** | Tracks what the owner enabled, when, and the matching Android grants; blocks any module whose consent or grant is missing. | ConsentRecord table + runtime checks | Revocation takes effect immediately. |
| **Battery/Thermal Governor** | Picks the highest allowed listening mode given battery %, charging, thermal status, and owner policy. | Listens to BatteryManager + PowerManager thermal status | See BATTERY.md. |
| **Audit log** | Append-only, hash-chained record of mode changes, consents, control actions, cloud requests, exports, deletes. | SQLCipher table, each row includes hash of previous row | Viewable and exportable by the owner. |
| **Model Manager** | Download/import models by content hash, signature check, per-model license register. | — | Refuses to load a model with no recorded license. Supports offline file import. |
| **Cloud Gate (optional, OFF)** | Only path off the device. Classifies a request as non-sensitive, redacts, shows a preview, then sends. | Disabled build flag + runtime toggle | Never receives audio, transcripts of conversations, memory, control or activity data. |

## 5. InferenceEngine (swappable)

~~~kotlin
interface InferenceEngine {
    val id: EngineId                     // LITERT_LM, LLAMA_CPP, AICORE, CLOUD_OPTIONAL
    val privacy: EnginePrivacyProfile    // declared, audited, enforced by the router
    suspend fun capabilities(): EngineCapabilities
    suspend fun prepare(model: ModelRef, budget: ResourceBudget): PrepareResult
    fun generate(request: GenerateRequest): Flow<Token>   // streaming, cancellable
    suspend fun embed(texts: List<String>): List<FloatArray>?  // null if unsupported
    suspend fun release()
}

data class EnginePrivacyProfile(
    val egress: Egress,          // NONE | METRICS_TO_VENDOR | CLOUD
    val retainsInputs: Boolean,
    val maxDataClass: DataClass  // highest data class this engine may receive
)

data class EngineCapabilities(
    val backends: Set<Backend>,  // CPU, GPU, NPU
    val runsInBackground: Boolean,
    val audioInput: Boolean, val toolCalling: Boolean,
    val maxContextTokens: Int, val peakMemoryMb: Int?
)
~~~

The **InferenceRouter** picks an engine per request using: data class of the request, engine privacy profile, background vs foreground, governor tier, and owner preference. A request whose data class exceeds an engine's maxDataClass is never routed there.

| Engine | Role | Verified facts (source) | Caveats |
|---|---|---|---|
| LiteRT-LM + Gemma 4 E2B / E4B | **Default** | Gemma 4 announced under Apache 2.0 [S6]. E2B file 2583 MB, E4B 3654 MB; E2B peak memory on Galaxy S26 Ultra 1733 MB CPU / 676 MB GPU; CPU, GPU, NPU on Android [S7]. | Energy per token not published → Phase 0. Confirm LiteRT-LM repo license and the license file shipped with the weights. |
| llama.cpp (GGUF) | **Fallback** (older / low-RAM phones, model choice) | Engine MIT [S10]; Android build auto-detects Arm CPU features [S11]. | Per-model GGUF licenses vary. GPU/NPU on Android unverified; CPU-heavy. |
| Gemini Nano via ML Kit GenAI / AICore | **Optional, foreground only** | Device allow-list; background GenAI calls can be blocked (BACKGROUND_USE_BLOCKED); per-app battery quota [S1]. Inference local, AICore keeps no input/output [S2][S3]. ML Kit sends usage metrics and per-install identifiers to Google [S4][S5]. | Profile egress = METRICS_TO_VENDOR; never receives lifelog-class data by default. |
| Cloud (any provider) | **Optional, OFF by default** | — | Only via Cloud Gate, non-sensitive tasks only. |

## 6. Listening modes

| Mode | What happens | Mic service | Pipeline stages active |
|---|---|---|---|
| **M0 Off** | Mic closed. Default state. | none | none |
| **M1 Push-to-talk** | Mic opens only while the owner holds the button, tile or headset key. | session-scoped | ASR → LLM (no speaker check needed) |
| **M2 Wake word** | Keyword spotter runs after VAD; audio discarded unless the wake word fires. | continuous FGS | VAD → keyword → (speaker check) → ASR → LLM |
| **M3 Passive always-listening** | Ember listens continuously and answers when relevant, with no wake word. | continuous FGS | **VAD → speaker check → ASR → relevance → LLM** |
| **M4 Lifelog** | M3 plus persistent owner transcripts, activity events (apps, notifications, usage stats; location if enabled) and periodic summaries into long-term memory. | continuous FGS | M3 + background summarization while charging/idle |

Modes are owner-selected; the governor may step down (M4 → M3 → M2 → M1) but never up beyond the owner's choice. Each step-down is shown in the notification and logged.

### 6.1 Auto-pause during calls

Passive and lifelog listening (and wake-word mode) **pause automatically while the owner's phone is on a call**, whether a cellular/phone call or a VoIP call (e.g. an internet calling app). This protects the owner: California Penal Code §632.7 covers recording cellular or cordless phone calls without all parties' consent (see docs/ethics-review/LEGAL-NOTES.md §1 on main), and VoIP calls carry the other party into the mic, especially on speakerphone.

Behavior:
1. **Call detected** → stop feeding audio into the pipeline, stop and release AudioRecord, zero the RAM ring buffer, and drop any segment still being processed. Nothing from the call is transcribed or stored.
2. **While paused** → the persistent notification reads "Ember: paused (call in progress)". The in-app badge shows the same. The pause is audit-logged (start time only, no call content or number).
3. **Call ended** → resume the owner's chosen mode automatically after a short grace period (a few seconds, tunable), and log the resume. The owner can instead require a manual resume in settings.
4. The per-conversation "Record this conversation" toggle does **not** override a call pause.

Detection signals (combined, any one pauses):

| Signal | API | Status |
|---|---|---|
| Audio mode | `AudioManager.getMode()` / `AudioManager.OnModeChangedListener` (API 31+): MODE_IN_CALL (phone call) or MODE_IN_COMMUNICATION (typically VoIP) | APIs exist; whether every VoIP app sets MODE_IN_COMMUNICATION is **unverified**, test per app in Phase 0 |
| Telephony call state | `TelephonyManager.registerTelephonyCallback` with `TelephonyCallback.CallStateListener` (API 31+): RINGING / OFFHOOK / IDLE | API exists; may require READ_PHONE_STATE **(unverified; check for the target Android version)**. Cellular only. |
| Mic use by another app | `AudioManager.getActiveRecordingConfigurations()` / `AudioRecordingCallback`: another app recording with a voice-communication audio source | Whether Ember can see other apps' configurations in all cases is **unverified** |

VoIP apps that set none of these signals would not be detected **(coverage unverified)**, so the owner can also pause manually at any time with the kill switch, and a "pause listening" action is available on the notification. Phase 0 must test detection on the target phone with the owner's actual calling apps.

## 7. Platform and policy constraints (verified)

- A microphone foreground service must declare type microphone and FOREGROUND_SERVICE_MICROPHONE; RECORD_AUDIO is a while-in-use permission [S17].
- A microphone FGS **cannot be started from the background or from a BOOT_COMPLETED receiver**, with limited exceptions [S18]. After reboot Ember posts a "Tap to resume listening" notification instead of starting silently.
- Google Play says assistants, automation and monitoring apps are not accessibility tools, and prohibits accessibility use that lets an app autonomously initiate, plan and execute actions [S16].
- Therefore the full build is distributed by **sideload** and/or provisioned as **Device Owner** on the owner's phone. A reduced Play-compatible variant is possible later. See DECISIONS.md.

## 8. Kill switch

Three always-available entry points, all doing the same thing:

1. **Quick Settings tile** "Ember mic" (works from the lock screen shade).
2. **Notification action** "Stop listening" on the persistent mic notification.
3. **In-app button** on every screen (top bar, next to the listening indicator).

Effect, in order: stop AudioRecord → zero and free the RAM ring buffer → stop the FGS → cancel in-flight ASR/LLM jobs → pause all control modules → write an audit entry. Optional long-press "Panic delete" additionally destroys the memory encryption key after device-credential auth. The kill switch never requires the network, the LLM, or an unlock to stop listening.

## 9. Audit log

Append-only table, each row: timestamp, actor (owner/Ember/governor/system), event type, module, summary, prevHash, hash. Events logged: listening mode changes and kill-switch use, consent grants/revocations, speaker-verification enrollment, per-conversation record toggles and the consent confirmation, every control action (with target app and result), every Cloud Gate request (with the redacted payload), model loads, exports, deletes, retention purges. Viewable, searchable and exportable in the app. The log is owner data and follows the same encryption and export rules.

## 10. Sources

- [S1] ML Kit GenAI overview — https://developers.google.com/ml-kit/genai
- [S2] Gemini Nano — https://developer.android.com/ai/gemini-nano
- [S3] Privacy and safety for Gemini Nano — https://android-developers.googleblog.com/2024/10/introduction-to-privacy-and-safety-gemini-nano.html
- [S4] ML Kit terms — https://developers.google.com/ml-kit/terms
- [S5] ML Kit Android data disclosure — https://developers.google.com/ml-kit/android-data-disclosure
- [S6] Gemma 4 announcement — https://blog.google/innovation-and-ai/technology/developers-tools/gemma-4/
- [S7] LiteRT-LM overview — https://developers.google.com/edge/litert-lm/overview
- [S8] LiteRT-LM repo — https://github.com/google-ai-edge/LiteRT-LM
- [S9] Gemma Terms of Use (pre-Gemma 4) — https://ai.google.dev/gemma/terms
- [S10] llama.cpp — https://github.com/ggml-org/llama.cpp
- [S11] llama.cpp Android — https://github.com/ggml-org/llama.cpp/blob/master/docs/android.md
- [S13] whisper.cpp — https://github.com/ggml-org/whisper.cpp
- [S14] ML Kit GenAI Speech Recognition — https://developers.google.com/ml-kit/genai/speech-recognition/android
- [S16] Play policy: AccessibilityService — https://support.google.com/googleplay/android-developer/answer/10964491
- [S17] Foreground service types — https://developer.android.com/develop/background-work/services/fgs/service-types
- [S18] Background start restrictions — https://developer.android.com/develop/background-work/services/fgs/restrictions-bg-start
- [S19] California Penal Code 632 — https://leginfo.legislature.ca.gov/faces/codes_displaySection.xhtml?lawCode=PEN&sectionNum=632
- [S20] UsageStatsManager — https://developer.android.com/reference/android/app/usage/UsageStatsManager
- [S21] NotificationListenerService — https://developer.android.com/reference/android/service/notification/NotificationListenerService
- [S23] Build a device policy controller — https://developer.android.com/work/dpc/build-dpc
