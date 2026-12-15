# Personal Ember — Open Decisions

Each decision has a recommendation and trade-offs. Status: all **open**, awaiting James.

## D1. Distribution: sideload vs Device Owner vs reduced Play build

| Option | Pros | Cons |
|---|---|---|
| Sideload (signed APK, own channel) | Full features incl. LLM-planned accessibility and passive mode; simple; no store review | Manual updates; OEM battery killers may stop the service; Play Protect warnings possible |
| Device Owner on owner's phone | Strongest service survival, can exempt Ember from restrictions | Usually requires a factory reset to provision; personal-device provisioning unverified (Phase 0); powerful — must never hide Ember or block uninstall |
| Reduced Play build | Auto-updates, store distribution | Play bars autonomous accessibility planning and assistant-type accessibility use [S16]; continuous mic heavily restricted; loses passive mode and LLM control |

**Recommendation:** sideload "full" flavor first; evaluate Device Owner in Phase 0 and adopt it only if sideload proves unreliable on the target phone. Keep the "lite" flavor buildable but unshipped.

## D2. Default inference engine

| Option | Pros | Cons |
|---|---|---|
| LiteRT-LM + Gemma 4 E2B/E4B | Apache 2.0 weights [S6]; app-controlled and offline; CPU/GPU/NPU [S7]; works in background | Large files (2583 / 3654 MB) [S7]; energy unmeasured; verify LiteRT-LM license |
| llama.cpp (GGUF) | MIT engine, any GGUF, broad device coverage [S10][S11] | CPU-heavy; per-model licenses vary; GPU/NPU on Android unverified |
| Gemini Nano (ML Kit/AICore) | No model download; OS-managed | Device allow-list; background calls can be blocked; per-app battery quota [S1]; sends usage metrics to Google [S4][S5] |

**Recommendation:** LiteRT-LM + Gemma 4 E2B as default (E4B if RAM/thermals allow), llama.cpp as fallback, Gemini Nano optional and foreground-only. All behind InferenceEngine.

## D3. Cloud: yes or no

| Option | Pros | Cons |
|---|---|---|
| No cloud | Simplest privacy story; zero egress; no accounts/keys | Weaker answers for hard general questions |
| Optional Cloud Gate (off by default) | Better quality for non-sensitive tasks | Engineering cost (classifier, redaction, preview); risk of misclassification; provider terms |

**Recommendation:** ship without cloud (module excluded from the default flavor). Revisit after Phase 2 if on-device quality is insufficient; if added, non-sensitive text only, per-request preview.

## D4. Raw audio vs transcripts (owner's own speech)

| Option | Pros | Cons |
|---|---|---|
| Transcripts only | Much smaller storage; lower theft impact; ASR errors are the only loss | Can't re-transcribe with better models; no tone/voice replay |
| Raw audio + transcripts | Re-transcription later; exact replay | Large storage (size depends on codec; to be measured); higher-value theft target; more risk of accidentally retaining others' voices in owner segments |
| Raw audio for N days, then transcript only | Middle ground | More retention logic |

**Recommendation:** transcripts only by default, with an owner toggle for "keep raw owner audio for N days" (Opus-encoded, encrypted). Raw audio of other people only exists under the per-conversation record toggle.

---
Source tags like [S7] refer to the list in [ARCHITECTURE.md §10](ARCHITECTURE.md#10-sources).
