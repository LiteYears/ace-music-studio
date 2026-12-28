# Phase 2.2 — Production Hugging Face ZeroGPU Worker Integration Report

> **Status:** Local implementation & tests complete — **STOPPED before Phase 3 or any deployment**
>
> **Scope Confirmation:**
> - **Everything kept local** (no `wrangler deploy`, no HF Space push, no Cloudflare API calls)
> - **No paid services & no payment card**
> - **No Cloudflare R2** (no R2 bindings; pluggable cardless adapter stays `"unconfigured"` until Phase 5)
> - **No Android changes** (`android/` untouched; v2.0.1 APK preserved)
> - **No tokens stored or used** (secret scan verified zero leaked credentials in repo files; **do not** use the pasted Cloudflare API token — rotate/revoke both pasted HF and CF tokens)

---

## 1. Architecture Summary

Phase 2.2 prepares the end-to-end integration between the Cloudflare Worker control plane and a production Hugging Face ZeroGPU worker Space built strictly around the **Phase 1 proven recipe** (`lm-int4` via `nanovllm` + PyTorch DiT + PyTorch FP16 audio decoder, `size="large"` 1× quota, `streaming=False`, `ACEMUSIC_COMPILE=0`).

```mermaid
flowchart LR
  Android["Android App v2.0.1 (unchanged)"] -->|"Legacy /api/sessions* or /api/jobs*"| CF["Cloudflare Worker (local)"]
  CF --> Compat["src/compat.js (Android contract)"]
  Compat --> Val["src/validation.js (full ACE parity)"]
  Val --> Life["src/lifecycle.js (D1 authoritative)"]
  Life --> Q["Queues: ace-music-jobs"]
  Q --> Disp["src/providers/hf_zerogpu.js"]
  Disp -->|"quota 1.5x preflight + Gradio 6 dispatch"| HF["hf-zerogpu-worker/app.py (local only)"]
  HF --> Core["worker_core.py (auth, options, callbacks, errors)"]
  Core --> Run["runner.py (lm-int4 nanovllm + DiT + FP16 decoder)"]
  Core -->|"X-Worker-Token heartbeat/complete/fail"| CF
  Core --> Store["UnconfiguredStore (cardless, NO R2)"]
```

---

## 2. Files Added & Updated

### New Production ZeroGPU Worker Package ([`hf-zerogpu-worker/`](file:///home/antigravity/ace-music-studio/hf-zerogpu-worker))
- [`README.md`](file:///home/antigravity/ace-music-studio/hf-zerogpu-worker/README.md) — Private Gradio `6.33.0` ZeroGPU Space metadata (`zero-a10g`, Python `3.12`) and required secret names (**not deployed**).
- [`requirements.txt`](file:///home/antigravity/ace-music-studio/hf-zerogpu-worker/requirements.txt) — Exact Phase 1 verified pins (`torch==2.13.0`, `transformers==5.20.2`, `safetensors==0.8.0`, `flash-linear-attention==0.6.0`, `compressed-tensors==0.17.0`).
- [`packages.txt`](file:///home/antigravity/ace-music-studio/hf-zerogpu-worker/packages.txt) — Declares `ffmpeg` for M4A/AAC export parity alongside MP3/WAV/FLAC/OGG/OPUS.
- [`runner.py`](file:///home/antigravity/ace-music-studio/hf-zerogpu-worker/runner.py) — Full-PyTorch GPU + `lm-int4` (`nanovllm`) in-process runner with `serialize_autotuning()`, `ThreadWorker`, and `InProcessPipeline`. **Explicitly rejects non-`nanovllm` backends** (excludes the Phase 1-failed hybrid CPU-LM path) and refuses non-CUDA execution.
- [`worker_core.py`](file:///home/antigravity/ace-music-studio/hf-zerogpu-worker/worker_core.py) — GPU-independent stdlib-only core:
  - Constant-time fail-closed `verify_dispatch_token()` (`hmac.compare_digest`).
  - Phase 1-anchored `estimate_zerogpu_duration()` (`size="large"`, `45..240 s`) and `estimate_quota_check_seconds()` (`1.5×`).
  - Full `build_ace_options()` preserving all ACE/Android fields (`caption`/`prompt`, `lyrics`, `duration`/`duration_sec`, `max_duration`, `seed`, `abc`, `music`, `score`, `score_octaves`, `score_semitones`, `bpm`, `keyscale`, `timesignature`, `language`, `plan_caption`, `plan_caption_prompt`, `sampler`, `steps`, `cfg_scale`, `redo`, `hissyfilter`, `sampling`, `output_format`/`format`), enforcing `streaming=False` for ZeroGPU whole-song efficiency and combined `caption + lyrics <= 4096`.
  - Structured `classify_error()` mapping quota exhaustion, CUDA OOM, timeout, missing FFmpeg/encoder, GPU unavailable, and invalid input into `{ error_code, error_message, retryable, quota_exhausted }`.
  - `ControlPlaneClient` (stdlib `urllib.request`) for `/internal/workers/:id/{heartbeat,complete,fail}` with cooperative cancellation on `409 JOB_TERMINAL` / `LEASE_MISMATCH` and honest `percent=None` heartbeats.
  - Pluggable cardless `AudioArtifactStore` (`UnconfiguredStore` default + `LocalTempStore` for offline tests).
  - `execute_generation_job()` managing lifecycle transitions, periodic lease keepalive, non-empty audio + SHA-256 verification, and guaranteed temp-dir cleanup in `finally`.
- [`app.py`](file:///home/antigravity/ace-music-studio/hf-zerogpu-worker/app.py) — Gradio `6.33.0` + `@spaces.GPU(size="large", duration=_gpu_duration)` entrypoint importing `spaces` before `torch`, forcing `ACEMUSIC_COMPILE=0`, downloading `lm-int4` + `dit` + `decoder` once outside GPU, exposing authenticated `run_job` and secret-free `status`.
- [`tests/test_worker_core.py`](file:///home/antigravity/ace-music-studio/hf-zerogpu-worker/tests/test_worker_core.py) — 9 zero-GPU local unit & lifecycle tests.

### Cloudflare Worker Integration ([`cloudflare-worker/`](file:///home/antigravity/ace-music-studio/cloudflare-worker))
- [`src/providers/hf_zerogpu.js`](file:///home/antigravity/ace-music-studio/cloudflare-worker/src/providers/hf_zerogpu.js) — ZeroGPU dispatcher adapter implementing `providerId: "hf_zerogpu"`, `canAcceptZeroGpuJob()` (`enabled`, `available`, `cooldown_until`, `max_duration_sec`, `1.5×` quota preflight), `buildDispatchPayload()` (full option forwarding), Gradio 6 `/gradio_api/call/run_job` call with optional server-side `HF_TOKEN` for private Spaces, and automatic `provider_state` cooldown on `429`/quota exhaustion without losing the queued job in D1. Returns `null` when secrets are unset (safe local mode).
- [`src/compat.js`](file:///home/antigravity/ace-music-studio/cloudflare-worker/src/compat.js) — Preserves the existing Android `AceMusicApi.kt` contract on top of D1:
  - `GET /api/identity`, `GET /api/info` (honest `readiness`, `running[]`, `queued[]`, `lm-int4 (nanovllm)`), `GET /api/export/formats` (all 6 formats).
  - `POST /api/sessions` (maps full `CreateSongRequest` incl. `batch` 1..4 into D1 jobs + queue).
  - `GET /api/sessions` (owner-scoped paginated library), `GET /api/sessions/:id` (`SongDetail`), `GET /api/sessions/:id/events?since=N&progress=1` (honest `EventsPage` from `job_events`), `POST /api/sessions/:id/stop` (cancel job), `GET /api/sessions/:id/:format` (cardless pluggable storage).
  - Returns honest `501` with flat `{"error": "..."}` string (matching `AceMusicApi.parseErrorMessage()`) for stateful local-disk endpoints (`pause`, `resume`, `retake`, `score`, `song`, `library`, `library/upload`, `logs`, `model/wake`) which remain available on direct Kaggle/self-hosted mode.
- [`src/validation.js`](file:///home/antigravity/ace-music-studio/cloudflare-worker/src/validation.js) — Upgraded additively to full `acemusic/options.py` and `acemusic/audio_output.py` parity: samplers (`euler`, `euler50`, `euler16`, `ab3`, `midpoint`), formats (`mp3`, `wav`, `flac`, `ogg`, `opus`, `m4a`), `steps: 1..100`, `bpm: 0.08..300`, `cfg_scale: 1..20`, `redo: 12|16|32`, `hissyfilter: 0..1`, `max_duration`, `score` + `score_octaves`/`score_semitones`, `plan_caption` + `plan_caption_prompt`, `sampling`, `workspace`, `title`, combined `prompt + lyrics <= 4096`, and model-marker rejection.
- [`src/handlers.js`](file:///home/antigravity/ace-music-studio/cloudflare-worker/src/handlers.js) — Mounts `handleCompatRequest()` cleanly alongside `/api/jobs*` and `/internal/workers/*`.
- [`src/index.js`](file:///home/antigravity/ace-music-studio/cloudflare-worker/src/index.js) — Auto-creates the HF ZeroGPU dispatcher only when `HF_SPACE_URL` and `HF_WORKER_DISPATCH_TOKEN` are set; persists `provider_job_id`; retries backed-off dispatches with `msg.retry({ delaySeconds })`.
- [`wrangler.toml`](file:///home/antigravity/ace-music-studio/cloudflare-worker/wrangler.toml) & [`package.json`](file:///home/antigravity/ace-music-studio/cloudflare-worker/package.json) — Updated comments (still **no R2**, **no secrets**, **no deploy**) and syntax-check script.
- [`test/hf_zerogpu.test.mjs`](file:///home/antigravity/ace-music-studio/cloudflare-worker/test/hf_zerogpu.test.mjs) — 5 new integration tests; updated 2 fixtures in [`test/worker.test.mjs`](file:///home/antigravity/ace-music-studio/cloudflare-worker/test/worker.test.mjs) (`steps: 100 → 101`, `output_format: "ogg" → "wma"`) because ACE natively supports both `100` steps and `ogg`.

---

## 3. Verification Results (All Local, Zero Network/GPU/Cost)

| Check | Command | Result |
| --- | --- | --- |
| Python syntax | `python3 -m py_compile hf-zerogpu-worker/{runner,worker_core,app}.py` | **Exit 0** |
| Python tests | `python3 -m unittest discover -s hf-zerogpu-worker/tests -v` | **9/9 passed** (`0.013 s`) |
| JS syntax | `npm run check` (8 modules incl. `compat.js` & `providers/hf_zerogpu.js`) | **Exit 0** |
| JS integration tests | `npm test` (`node --test test/*.test.mjs`, exact `0001_init.sql`) | **17/17 passed** (`421.62 ms`) |
| Secret leak scan | `rg` across `cloudflare-worker/`, `hf-zerogpu-worker/`, `hf-zerogpu-bench/`, `docs/` | **CLEAN: no leaked tokens found** |

### Key Scenarios Verified
- Fail-closed `WORKER_DISPATCH_TOKEN` verification & constant-time checks.
- Phase 1-anchored ZeroGPU duration estimator (`15 s → 45 s`, `180 s → 80 s`, `360 s midpoint + abc → 240 s cap`, `size="large"` `1×` quota).
- Full Android `CreateSongRequest` & ACE option parity (incl. `euler50`, `m4a`, `redo=32`, `hissyfilter`, `plan_caption_prompt`, ABC cover `score` + shifts, `sampling.music`, `batch=2`, `max_duration` clamping, `streaming=false`).
- Mocked end-to-end flow: `POST /api/sessions` → D1 → Queue → `hf_zerogpu` dispatcher → `provider_job_id` persisted → worker `heartbeat` + `complete` → `GET /api/sessions/:id` / `/events` / `/mp3` (`501` unconfigured, no R2).
- `429` / ZeroGPU quota exhaustion keeps the job safely in D1 `QUEUED`, records `provider_state` cooldown, retries with `delaySeconds`, and surfaces `readiness: "warming"` on `/api/info`.
- Cooperative cancellation & structured non-retryable vs retryable error classification.
- All 12 Phase 2.1 control-plane tests continue passing unchanged (except the 2 fixture corrections for real ACE `steps=100` & `ogg` support).

---

## 4. Security & Next-Step Reminders

1. **Rotate/revoke pasted tokens:** Please revoke and regenerate **both** the Hugging Face token and the Cloudflare API token (`cfut_...`) that were pasted in chat. Neither token was saved to any file, logged, or used to call external APIs in Phase 2.2. When deploying later, configure secrets strictly via `wrangler secret put` and HF Space Secrets.
2. **Cardless storage decision (Phase 5):** Pick the cardless audio storage backend (e.g., private Hugging Face Dataset/Bucket, Backblaze B2, or Supabase Storage Free) before enabling live audio downloads.
3. **Stopped before Phase 3 or any deployment:** Awaiting your review and approval before pushing/creating the production HF worker Space or deploying the Cloudflare Worker.
