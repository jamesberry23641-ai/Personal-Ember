# Personal Ember — Data Flow

**No raw audio is retained by default.** Ember keeps transcripts of the owner's speech only; raw audio exists only in the RAM ring buffer and is freed after processing unless the owner explicitly turns on optional raw-audio retention. This matches the transcripts-only recommendation in [DECISIONS.md](DECISIONS.md) (D4).

Everything below runs on the phone. Nothing leaves the device unless the owner enables the Cloud Gate, and even then only non-sensitive text requests (never audio, conversation transcripts, memory, activity or control data).

## 1. End-to-end pipeline (passive mode, M3/M4)

~~~
 Call detector (phone + VoIP) ── call active ──► pipeline PAUSED: mic released,
                                 ring buffer zeroed, in-flight segments dropped
                                 (resumes after the call; see ARCHITECTURE.md §6.1)

 Mic (AudioRecord, 16 kHz mono PCM)
  │
  ▼
 [0] RAM ring buffer (fixed size, e.g. tens of seconds; size set in Phase 0)
  │      never written to disk; overwritten continuously; zeroed on kill switch
  ▼
 [1] LOW-POWER VAD GATE ── silence ──► discarded (overwritten in ring buffer)
  │ speech segment (start/end + short pre-roll)
  ▼
 [2] SPEAKER CHECK (owner voiceprint) ── non-owner / overlapped / unsure ──► segment dropped from RAM
  │ owner speech                          (no audio, no transcript, no embedding stored;
  │                                        only a counter "non-owner speech dropped" may be logged)
  │   ┌─ exception: owner turned on "Record this conversation" → all speakers continue (see PERMISSIONS.md)
  ▼
 [3] ASR (whisper.cpp by default) ──► owner transcript segment (text + timestamps)
  │      PCM for that segment freed after ASR unless owner enabled raw-audio retention
  ▼
 [4] RELEVANCE DETECTOR → RESPOND | REMEMBER | IGNORE
  │        │ REMEMBER/IGNORE: no LLM call
  │        └──► M4: transcript → memory store;  M3: transcript kept only in short-term context
  ▼ RESPOND
 [5] LLM CORE (InferenceRouter → LiteRT-LM Gemma 4 by default)
  │      context = recent owner transcript + retrieved memory + device state
  ▼
 Response: TTS (spoken) | notification | in-app card | tool call → control module (audit-logged)
  │
  ▼
 Memory store (Room + SQLCipher): exchange, extracted facts, reminders, summaries, embeddings
~~~

## 2. What is kept vs discarded at each stage

| Stage | Data | Default | Owner can change? |
|---|---|---|---|
| Call pause | Audio during a phone/VoIP call | Nothing captured: listening paused, buffer zeroed | Resume behavior only |
| Ring buffer | Raw PCM, all voices | RAM only, overwritten in seconds | No (by design) |
| VAD | Silence | Discarded | No |
| Speaker check | Non-owner audio | Dropped from RAM, never stored or transcribed | Only via per-conversation record toggle |
| Speaker check | Owner voiceprint (enrollment) | Stored encrypted | Re-enroll / delete |
| ASR | Owner PCM | Freed after transcription. **No raw audio retained by default.** | Yes: optional raw-audio retention, off by default (see DECISIONS.md D4) |
| ASR | Owner transcript | M3: short-term context (rolling window, owner-set, e.g. hours). M4: persisted | Yes |
| Relevance | Decision + reason | Audit/debug log (no audio) | Yes |
| LLM | Prompt + response | Persisted as an exchange in memory | Yes |
| Control | Action, target, result | Audit log | Retention only |
| Activity (M4) | App usage, notifications from owner-selected apps | Persisted; OTP/banking notifications excluded by default | Yes |

## 3. Encryption at rest

- **Database**: Room on SQLCipher (or equivalent full-DB encryption). The DB key is random 256-bit, wrapped by an AES key in **Android Keystore** (StrongBox where available).
- **Read gating**: the lifelog/memory key requires recent biometric or device-credential auth to view history in the UI; the background pipeline writes through a separate append key so listening works while the phone is locked. **(Exact Keystore key-split design to validate in Phase 1.)**
- **Files** (optional raw audio, exports, voiceprint): encrypted with per-file keys under the same Keystore hierarchy.
- **Backups**: Android auto-backup disabled for Ember data. Owner-initiated encrypted export only.
- **Theft**: auto-lock on idle, optional wipe after repeated failed unlocks, panic delete (key destruction).

## 4. Retention (owner-controlled)

Per category settings: raw audio (**not retained by default**; optional, off unless the owner enables it), owner transcripts, exchanges, facts/memories, summaries, activity events, audit log. Each has: keep forever / N days / summarize then delete raw. A nightly job (charging + idle) applies retention and logs the purge in the audit log.

## 5. Export and delete

- **Export**: one encrypted archive (JSON + optional audio files) with a passphrase the owner sets; per category or all.
- **Delete**: per item, per category, per date range, or everything. "Delete everything" destroys the Keystore-wrapped keys (crypto-erase) and then removes files.
- Both are audit-logged (the delete-all entry is the last entry before the log itself is erased).

## 6. Off-device boundary

| Path | Default | Condition |
|---|---|---|
| Cloud Gate | OFF | Owner enables per feature; request classified non-sensitive; redaction; preview; audit-logged |
| Model downloads | Owner-initiated | Fetched by content hash with no account or device ID; or offline file import |
| Gemini Nano (optional engine) | Off | Inference local, but ML Kit sends usage metrics + per-install IDs to Google; never given lifelog-class data by default |
| Telemetry / analytics by Ember | None | — |
