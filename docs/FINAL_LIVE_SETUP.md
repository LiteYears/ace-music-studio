# ACE Music Studio — Live Free Cloud Architecture & End-to-End Verification

> **Status:** LIVE and verified end-to-end (**100% free tier, zero credit card, zero Cloudflare R2, zero paid services**).

---

## 1. Live Architecture

```mermaid
flowchart LR
  Android["Android App v2.1.0 (R8 APK)"] -->|"Bearer client token"| CF["Cloudflare Worker<br/>ace-music-control-plane.acemusic-guesmia.workers.dev"]
  CF --> D1[("D1 SQLite: ace-music-db<br/>73a78d16-3cad-4579-bc25-7251e87154ea")]
  CF --> Q["Queues: ace-music-jobs<br/>(+ ace-music-jobs-dlq)"]
  Cron["Cron */5 * * * *"] --> CF
  Q -->|"1.5x quota preflight + Gradio 6 dispatch"| HF["Private HF ZeroGPU Space<br/>Guesmia/ace-music-zerogpu-worker<br/>(zero-a10g, size=large, lm-int4)"]
  HF -->|"X-Worker-Token heartbeat/complete/fail"| CF
  HF -->|"upload MP3/WAV/FLAC/OGG/OPUS/M4A"| DS[("Private HF Dataset<br/>Guesmia/ace-music-audio-store")]
  CF -->|"Range-aware streaming proxy (server-side HF_TOKEN)"| DS
```

---

## 2. Live Infrastructure Inventory

| Component | Identifier / URL | Tier / Cost |
| --- | --- | --- |
| **Cloudflare Worker** | `https://ace-music-control-plane.acemusic-guesmia.workers.dev` | Workers Free ($0, no card) |
| **Cloudflare D1** | `ace-music-db` (`73a78d16-3cad-4579-bc25-7251e87154ea`) — 5 tables migrated | D1 Free ($0, no card) |
| **Cloudflare Queues** | `ace-music-jobs` (`2ed5618412da4c9b9a0396d3ea2ec3ae`) + DLQ `ace-music-jobs-dlq` (`d4eab00a226b48bbbea1c4ad23c36ddb`) | Queues Free ($0, no card) |
| **Cloudflare Cron** | `*/5 * * * *` (stale-lease recovery, 20 h re-enqueue for 24 h retention, rate-limit pruning) | Workers Free ($0) |
| **HF ZeroGPU Worker Space** | `https://huggingface.co/spaces/Guesmia/ace-music-zerogpu-worker` (private, `RUNNING`, `zero-a10g`) | Free ZeroGPU (`size="large"`, 1× quota) |
| **HF Audio Storage** | `Guesmia/ace-music-audio-store` (private dataset repo, streamed via Worker with `Range` support) | Free ($0, no card, **no R2**) |
| **Android App** | `ACE-Music-Studio-v2.1.0-release.apk` (`versionCode = 4`, R8 + resource shrinking, pre-filled API URL, queued-job resume, one-tap token paste) | Free |

---

## 3. Secrets Configured (Server-Side Only — Never in Git or APK)

- **Cloudflare Worker secrets:** `CLIENT_TOKENS_JSON`, `WORKER_TOKEN`, `SIGNING_SECRET`, `HF_WORKER_DISPATCH_TOKEN`, `HF_TOKEN`.
- **HF Space secrets:** `WORKER_DISPATCH_TOKEN` (matches Worker `HF_WORKER_DISPATCH_TOKEN`), `CONTROL_PLANE_URL`, `WORKER_TOKEN` (matches Worker `WORKER_TOKEN`), `HF_TOKEN`.
- **HF Space variables:** `HF_AUDIO_REPO=Guesmia/ace-music-audio-store`, `ACEMUSIC_COMPILE=0`, `ACEMUSIC_LM=lm-int4`.

---

## 4. Real Live End-to-End Test Results

Executed live against `https://ace-music-control-plane.acemusic-guesmia.workers.dev` (job `954332e5-0185-411d-981c-8805dede12ad`):

| Step | Result |
| --- | --- |
| `GET /health` | `200 OK` (`storage_backend: "hf_dataset"`) |
| `GET /api/info` (no auth) | `401 Unauthorized` (fail-closed) |
| `GET /api/identity`, `/api/info`, `/api/export/formats`, `/api/library`, `/api/examples`, `/api/prompts` | All `200 OK` (all 6 formats `available: true`) |
| `POST /api/sessions` (15 s song, `ab3`, 15 steps) | `202 Accepted` (`status: "queued"`) |
| Queue → HF ZeroGPU claim | Claimed in **5 s** (`stage: "initializing"`) |
| Cold ZeroGPU init + generation + MP3 encode + HF Dataset upload + completion callback | **`complete` in 62 s total** (`audio_bytes: 601920`, `duration_sec: 15`, `sha256: 38f584cb131613c850e6b6006cba6f52cbb4f4734171951e33f2475e38eeb6d4`) |
| `GET /api/sessions/:id/mp3` (Bearer) | `200 OK`, `audio/mpeg`, `601,920` bytes |
| `Range: bytes=0-1023` (ExoPlayer seek) | `206 Partial Content`, `bytes 0-1023/601920`, `1,024` bytes |
| Unauthenticated audio request | `401 Unauthorized` |
| HMAC-signed `audio_url` (no Bearer) | `200 OK`, `601,920` bytes |
| `GET /api/sessions` | Returns the completed track in Library |

---

## 5. Free-Tier Limits & Security Notes

- **ZeroGPU free quota:** `300 s/day` per HF account (`size="large"` = 1× quota, checked at `1.5×` requested duration) — roughly **~4 full 3-minute songs/day** or **~6–10 shorter songs/day**. Jobs submitted while quota is exhausted remain safely in D1 `QUEUED` and resume automatically after reset.
- **HF Spaces slot:** `Guesmia` uses `2/2` free Gradio ZeroGPU Spaces (`ace-music-zerogpu-bench` + `ace-music-zerogpu-worker`). The benchmark Space can be deleted anytime if you want a spare slot.
- **Rotate pasted tokens:** Please rotate/revoke the Cloudflare API token and Hugging Face token pasted in chat once you finish verifying on your phone, and update `HF_TOKEN` on both Cloudflare Worker and the HF Space.
- **Android setup:** Install `ACE-Music-Studio-v2.1.0-release.apk`, open the **Connect** tab — the permanent API URL is already filled in — paste your personal Android Bearer token (provided in chat once, never stored in git/APK), and tap **Save & Connect**.
