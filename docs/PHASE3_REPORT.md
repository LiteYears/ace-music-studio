# Phase 3 — Production Hugging Face ZeroGPU Worker Deployment Report

> **Status:** Private ZeroGPU Space deployed and verified live (`RUNNING`, **0 GPU quota consumed during verification**).
>
> **Scope Confirmation:**
> - **Free tier only:** Private Gradio ZeroGPU Space (`zero-a10g`, `size="large"` 1× quota). Account has 2/2 free Gradio ZeroGPU Spaces (`ace-music-zerogpu-bench` + `ace-music-zerogpu-worker`).
> - **No paid services, no payment card, no Cloudflare R2.**
> - **Cloudflare Worker NOT deployed yet** (`control_plane_configured: false`).
> - **Android app v2.0.1 untouched.**
> - **No tokens committed or written to disk.**

---

## 1. Deployed Infrastructure

| Field | Value |
| --- | --- |
| **Space Repo** | `https://huggingface.co/spaces/Guesmia/ace-music-zerogpu-worker` (private) |
| **Direct API Host** | `https://guesmia-ace-music-zerogpu-worker.hf.space` |
| **Deploy Commit** | `f6159da876e77b193ce75f23eba6a23f8559e914` |
| **SDK / Runtime** | Gradio `6.33.0`, Python `3.12`, `hardware: zero-a10g` |
| **Recipe** | `lm-int4` (`nanovllm`) + PyTorch DiT + PyTorch FP16 audio decoder, `size="large"` (47.38 GB VRAM, 1× quota), `streaming=False`, `ACEMUSIC_COMPILE=0` |
| **Space Variables** | `ACEMUSIC_COMPILE=0`, `ACEMUSIC_LM=lm-int4` |
| **Space Secrets Set** | `WORKER_DISPATCH_TOKEN` (fresh random 256-bit URL-safe secret, value not printed or stored) |
| **Pending Secrets (next phase)** | `CONTROL_PLANE_URL`, `WORKER_TOKEN` (set once Cloudflare Worker is deployed) |
| **Storage Backend** | `unconfigured` (pluggable cardless adapter; **no R2**) |

---

## 2. Deployment Fixes Applied

1. **Bundled `acemusic/` package:** Copied `acemusic/` (`2.9 MB`, `__pycache__` stripped) into [`hf-zerogpu-worker/acemusic/`](file:///home/antigravity/ace-music-studio/hf-zerogpu-worker/acemusic) so the deployed Space is completely self-contained (`3.0 MB` total).
2. **Cross-checked option compatibility:** Verified [`build_ace_options()`](file:///home/antigravity/ace-music-studio/hf-zerogpu-worker/worker_core.py) directly against the real bundled `acemusic.options.validate_options` with all advanced Android fields (`euler50`, `max_duration` clamping, `plan_caption_prompt`, `cfg_scale`, `redo`, `hissyfilter`, `sampling`, `language`, `keyscale`, `bpm`, `timesignature`, `streaming=False`).
3. **README YAML validation:** Shortened `short_description` in [`hf-zerogpu-worker/README.md`](file:///home/antigravity/ace-music-studio/hf-zerogpu-worker/README.md) to 57 characters (HF requires `<= 60`).
4. **Excluded local dev files on upload:** Ignored `tests/*`, `**/__pycache__/**`, and `*.pyc`.

---

## 3. Live Verification Results (0 GPU Quota Consumed)

- **Build & Startup:** `BUILDING → APP_STARTING → RUNNING` on `zero-a10g` in **~30 s**.
- **`GET /status` (via `gradio_client`):**
  ```json
  {
    "service": "ace-music-hf-zerogpu-worker",
    "phase": "2.2",
    "on_space": true,
    "repository": "ACE-Music/ACE-Music-V1-Flash",
    "lm_folder": "lm-int4",
    "gpu_size": "large",
    "acemusic_compile": "0",
    "free_daily_quota_sec": 300.0,
    "quota_preflight_multiplier": 1.5,
    "download_seconds": 11.151,
    "storage_backend": "unconfigured",
    "error": null,
    "rss_mb": 1718.6,
    "dispatch_auth_configured": true,
    "control_plane_configured": false
  }
  ```
- **Unauthenticated `run_job` (via `gradio_client`):** Passed — failed closed with `{"ok": false, "status": "FAILED", "error_code": "UNAUTHORIZED_DISPATCH"}` and allocated zero GPU time.
- **Raw Gradio 6 HTTP Dispatch (`POST /gradio_api/call/run_job`):** Passed — returned HTTP `200` with `{"event_id": "39260e9cb3ef485fbf4117b143f8239c"}`, confirming byte-for-byte protocol compatibility with [`hf_zerogpu.js`](file:///home/antigravity/ace-music-studio/cloudflare-worker/src/providers/hf_zerogpu.js).
- **Local Python tests:** **9/9 passed** (`0.011 s`) after bundling `acemusic/`.

---

## 4. Next Steps & Wiring Checklist

1. **Before wiring Cloudflare Worker (`Phase 4 / Control-Plane Deploy`):**
   - Replace `WORKER_DISPATCH_TOKEN` on `Guesmia/ace-music-zerogpu-worker` with the exact same secret you configure via `wrangler secret put HF_WORKER_DISPATCH_TOKEN` on Cloudflare.
   - Set `HF_SPACE_URL = "https://guesmia-ace-music-zerogpu-worker.hf.space"` in Cloudflare Worker vars.
   - Set `CONTROL_PLANE_URL` and `WORKER_TOKEN` on the HF Space once Cloudflare Worker is live.
2. **Cardless Phase 5 audio storage decision:** Choose the storage backend (e.g., private HF Dataset/Bucket, Backblaze B2, or Supabase Storage Free) before enabling live downloads.
3. **Optional cleanup:** Note that `Guesmia` is now at **2/2** free Gradio ZeroGPU Spaces (`ace-music-zerogpu-bench` + `ace-music-zerogpu-worker`). The benchmark Space can be deleted later if you want a spare slot.
4. **Security reminder:** Rotate/revoke the Hugging Face and Cloudflare tokens pasted in chat once migration setup is complete.
