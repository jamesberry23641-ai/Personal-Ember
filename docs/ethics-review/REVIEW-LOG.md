# Review log

## 2026-12-14: Initial review

**Repo state (checked 11:55 PM PT, 2026-12-14):** branch `main` only, no open or closed PRs, and only `README.md` in the tree. **No architecture or design docs exist yet**, on any branch or PR. Personal Ember Architect's docs haven't been pushed. The design review will happen when they appear.

### Findings
1. **Suggestion: the repo is public.** Everything committed here is world-readable and stays in git history even after it's deleted. Never commit voice samples, voiceprints or speaker embeddings, transcripts, memory or log exports, API keys or tokens, keystores, `google-services.json` with secrets, or personal data. Recommended:
   - Consider making the repo private (this is B6, user-owned, in practice).
   - Add a `.gitignore` covering `*.wav`, `*.mp3`, `*.m4a`, `*.ogg`, `*.pcm`, `recordings/`, `transcripts/`, `voiceprints/`, `*.gguf` / `*.tflite` model weights, `local.properties`, `*.jks` / `*.keystore`, `.env*`, `secrets.*`.
   - Keep secrets in local env or Android Keystore. Turn on GitHub secret scanning and push protection.
   - Use only synthetic or test audio in fixtures.
2. **Legal risk (info for James): bystander audio.** Always-listening (B1) will capture other people. California Penal Code §632 needs every party's consent to record a confidential conversation. James's own consent (B2) covers only James. See LEGAL-NOTES §1 for ways to lower the risk. For James to decide.
