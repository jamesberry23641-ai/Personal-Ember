# Personal Ember — Battery and Thermal Design

No battery figures are given here because none were published for these components on target phones. Every budget below is set from **Phase 0 measurements**.

## 1. Staged gating (cheapest first)

~~~
 always on in M2-M4   →  low-power VAD gate           (tiny, runs continuously)
 on speech only       →  speaker check                (small embedding model, per segment)
 on owner speech only →  ASR                          (whisper.cpp tiny/base/small, chunked)
 on transcript        →  relevance detector           (rules + small classifier)
 on RESPOND only      →  LLM (Gemma 4 E2B by default) (largest cost, rarely invoked)
~~~

Design rule: each stage must reject most of its input so the next, more expensive stage runs rarely.

## 2. Duty cycling

- Audio read in fixed frames (e.g. 20–30 ms) into the ring buffer; the CPU wakes per batch of frames, not per sample. Batch size tuned in Phase 0.
- ASR runs on whole VAD segments, not streaming, when latency allows (passive mode tolerates a short delay).
- LLM is loaded lazily and released after an idle timeout; keep-warm only while charging or during an active conversation.
- Embedding indexing, summarization, retention purges: WorkManager with requiresCharging + requiresDeviceIdle.

## 3. DSP / low-power VAD

Some SoCs expose low-power audio paths (hotword DSP / always-on audio hardware). Whether a third-party sideloaded app can use them is **unverified** and device-specific; Phase 0 checks the target phone. Fallback: software VAD on the CPU at the smallest frame cost.

## 4. Model sizing

| Component | Small option | Larger option | Pick by |
|---|---|---|---|
| LLM | Gemma 4 E2B (2583 MB file) [S7] | Gemma 4 E4B (3654 MB file) [S7] | RAM, measured energy/token, thermals |
| ASR | whisper tiny (75 MiB) [S13] | whisper base (142 MiB) / small (466 MiB) [S13] | WER on owner's voice vs real-time factor |
| LLM fallback | llama.cpp with a small quantized GGUF | — | low-RAM phones |

Prefer GPU/NPU backends for the LLM where the device supports them (LiteRT-LM lists CPU, GPU, NPU on Android [S7]).

## 5. Governor and thermal steps

Inputs: battery %, charging state, PowerManager thermal status, battery saver, owner policy.

| Tier | Trigger (thresholds set in Phase 0; owner-adjustable) | Allowed |
|---|---|---|
| T0 Charging | plugged in, thermal OK | Owner's chosen mode; background summarization/indexing |
| T1 Normal | battery above high threshold | Owner's chosen mode; no heavy background jobs |
| T2 Saver | battery below mid threshold or battery saver on | Max M3; smaller ASR model; LLM replies shortened |
| T3 Low | battery below low threshold or thermal MODERATE | Max M2 (wake word) |
| T4 Critical | thermal SEVERE or battery critical | M1 only; LLM unloaded |

Step-downs are announced in the notification and audit-logged; step-ups never exceed the owner's chosen mode.

## 6. Phase 0 benchmarks to measure (on the target phone)

1. Idle baseline drain, screen off, Ember off.
2. Drain with mic FGS + VAD only (M2 without keyword), per hour.
3. Speaker check cost per segment; false accept / false reject on owner vs other voices.
4. whisper.cpp tiny/base/small: real-time factor, WER on owner speech, energy per minute of audio.
5. LiteRT-LM Gemma 4 E2B and E4B: time-to-first-token, decode tok/s, energy per 100 tokens, peak RAM, CPU vs GPU vs NPU.
6. llama.cpp with a candidate GGUF: same metrics.
7. Thermal: sustained 10-minute conversation, skin temperature / thermal status transitions.
8. Full-day realistic M3 run: % battery per hour, LLM invocations per hour, relevance false positives.
9. Mic FGS survival: Doze, app standby, OEM battery killers, with/without battery-optimization exemption and Device Owner.

Tools: Android battery historian / dumpsys batterystats, Perfetto power rails where the device exposes them, an external USB power meter for wall-clock validation.

---
Source tags like [S7] refer to the list in [ARCHITECTURE.md §10](ARCHITECTURE.md#10-sources).
