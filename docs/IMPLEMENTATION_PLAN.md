# Personal Ember — Implementation Plan

Kotlin, Jetpack Compose, minSdk to be fixed after the target phone is chosen. Durations are estimates, not commitments.

## Phases and milestones

### Phase 0 — Spikes (≈2–3 weeks)
- [ ] Pick target phone; record SoC, RAM, Android version.
- [ ] LiteRT-LM + Gemma 4 E2B/E4B running offline; benchmarks from BATTERY.md §6.
- [ ] llama.cpp fallback running one GGUF.
- [ ] Choose VAD, speaker-embedding and keyword-spotter candidates; check licenses; measure FAR/FRR.
- [ ] whisper.cpp tiny/base/small benchmarks.
- [ ] Mic FGS behavior: background-start limits, reboot resume via notification, OEM battery killers.
- [ ] Device Owner provisioning on a personal phone (and release path).
- [ ] Check whether a low-power audio path is usable.
- **Exit**: measured budgets; go/no-go for M3 and M4 on the target phone.

### Phase 1 — MVP: push-to-talk companion
- [ ] App shell, Compose UI (chat, settings, listening badge).
- [ ] InferenceEngine interface + LiteRT-LM adapter + llama.cpp adapter + router.
- [ ] Model Manager (hash-verified import, license register).
- [ ] Encrypted store (Room + SQLCipher + Keystore), memory viewer.
- [ ] Consent Manager, hash-chained audit log + viewer.
- [ ] M1 push-to-talk, ASR, TTS.
- [ ] Kill switch (QS tile, in-app); export/delete.
- **Exit**: daily-usable voice/text companion, nothing leaves the phone.

### Phase 2 — Passive always-listening
- [ ] ListeningService (FGS microphone) + ring buffer + notification with Stop / Record actions.
- [ ] VAD gate, voice enrollment, speaker check.
- [ ] Relevance detector (rules → classifier) and passive response policy (speak vs notify).
- [ ] M2 and M3; per-conversation record toggle with consent record.
- [ ] Battery/thermal governor.
- **Exit**: full-day M3 run within the Phase 0 budget; zero non-owner transcripts stored in tests.

### Phase 3 — Device control (sideload / Device Owner build)
- [ ] Notification listener + usage stats (read-only) → activity log.
- [ ] Intent automation with allow-list and confirmations.
- [ ] Accessibility: deterministic owner scripts first, then LLM-planned actions behind confirmations.
- [ ] Optional Device Owner mode.

### Phase 4 — Lifelog (M4) and memory depth
- [ ] Persistent owner transcripts, summaries, embeddings retrieval (indexed while charging).
- [ ] Retention tiers, memory editing UI.

### Phase 5 — Optional
- [ ] Cloud Gate (classification, redaction, preview, audit) + one cloud engine adapter — only if the owner wants cloud.
- [ ] Reduced Play-compatible variant, if ever wanted.

## Gradle module layout

~~~
:app                         Compose UI, navigation, DI wiring
:core:model                  shared data types (DataClass, ConsentRecord, events)
:core:common                 coroutines, logging (no network)
:core:security               Keystore, key hierarchy, SQLCipher factory
:data:memory                 Room DB, DAOs, retention, export/delete
:data:audit                  hash-chained audit log
:feature:consent             consent manager + setup screens
:feature:kill-switch         QS tile, notification action, panic delete
:audio:capture               ListeningService, ring buffer
:audio:vad                   VAD gate (interface + impl)
:audio:speaker               enrollment + verification
:audio:asr                   ASR interface; :audio:asr-whisper impl
:audio:tts                   TTS wrapper
:brain:relevance             respond/remember/ignore
:brain:inference-api         InferenceEngine interface, router
:brain:engine-litert         LiteRT-LM adapter
:brain:engine-llamacpp       llama.cpp JNI adapter
:brain:engine-aicore         optional, foreground-only
:brain:model-manager         downloads/import, hash + license register
:control:notifications       notification listener
:control:usage               usage stats
:control:intents             intent automation
:control:accessibility       accessibility service (sideload flavor only)
:control:device-owner        DPC (sideload flavor only)
:power:governor              battery/thermal policy
:cloud:gate                  optional; excluded from default flavor
~~~

Product flavors: **full** (sideload/Device Owner, all modules) and **lite** (future Play-compatible: no accessibility planning, no device owner, no passive mode). A lint/dependency rule forbids any module except :cloud:gate and :brain:model-manager from depending on a network library.

## Test strategy

- **Unit**: router data-class enforcement, consent gating, governor tier logic, retention, audit hash chain.
- **Pipeline replay tests**: audio fixtures (owner, other voices, overlaps, TV/noise) run through VAD → speaker → ASR → relevance; assert no non-owner transcript or audio is persisted unless the record toggle is on.
- **Privacy tests**: network egress test that runs the full flavor with cloud off and asserts zero sockets opened (except owner-started model download); DB-at-rest test that the file is unreadable without the key.
- **Instrumented**: FGS lifecycle, reboot resume, kill switch from all three entry points, permission revocation, call auto-pause and resume for cellular and VoIP calls on the target phone.
- **Performance**: macrobenchmark + batterystats scripts reproducing Phase 0 runs per release.
- **Engine conformance suite**: same prompts and expectations run against every InferenceEngine adapter.

### Public-repo data rule

The repository is public, so everything committed is world-readable and stays in git history even if deleted later. Therefore:

- **Never commit** voice samples or recordings, transcripts, voiceprints or speaker embeddings, memory or log exports, keys, keystores or signing files, API keys or tokens, personal data, or model weights.
- **Test audio is synthetic only**: generated by TTS or synthesized signals. No real recordings of the owner or anyone else go into the repo. Real-voice evaluation happens on the device, and any resulting files stay on the device.
- The root `.gitignore` excludes audio (`*.wav`, `*.pcm`, etc.), `recordings/`, `transcripts/`, `voiceprints/`, model weights (`*.gguf`, `*.tflite`, `*.litertlm`, `models/`), keystores (`*.jks`, `*.keystore`) and secret files.
- CI should fail if any ignored pattern or secret-looking file is committed (e.g. a check of tracked files against the ignore list).


1. **Target phone** (model, RAM, Android version)?
2. **Raw audio vs transcripts** for your own speech? (Recommendation in DECISIONS.md: transcripts only by default.)
3. **Which control modules first**? (Suggested: notifications + usage stats, then intents, then accessibility.)
4. **Cloud at all?** If yes, which tasks and which provider.
5. **Distribution**: sideload only, or Device Owner too?
6. **Passive replies**: spoken by default, or silent notification by default?
7. **Counsel review** of bystander handling before relying on M3/M4 around other people?
