---
title: ACE Music ZeroGPU Worker
emoji: 🎵
colorFrom: indigo
colorTo: gray
sdk: gradio
sdk_version: 6.33.0
python_version: "3.12"
app_file: app.py
pinned: false
short_description: ACE Music V1 Flash ZeroGPU worker (lm-int4 + PyTorch GPU)
---

# ACE Music V1 Flash — Production Hugging Face ZeroGPU Worker (Phase 2.2, Local Only)

> **NOT DEPLOYED.** Prepared locally for Phase 2.2 review. No paid services, no payment card, and no Cloudflare R2.

## Proven Runtime Recipe (from Phase 1 Benchmark)
- **Hardware target:** `zero-a10g` with `@spaces.GPU(size="large")` (**47.38 GB VRAM**, **1× daily quota cost**).
- **Backend:** Full PyTorch GPU (`lm-int4` via `nanovllm` + PyTorch DiT + PyTorch FP16 audio decoder), whole-song (`streaming=False`), `ACEMUSIC_COMPILE=0`.
- **Measured peak VRAM (3-min song):** `8.995 GB` allocated / `9.859 GB` reserved (`>37 GB` headroom on `size="large"`).
- **Measured 3-min latency:** `37.922 s` generation (`RTF 0.211`), `62.432 s` cold total incl. init.
- **Note:** Hybrid CPU-LM (`transformers`) is intentionally excluded because `flash-linear-attention` invokes a CUDA Triton kernel outside `@spaces.GPU`.

## Required Space Secrets (configure ONLY during future approved deployment — NEVER commit)
- `WORKER_DISPATCH_TOKEN`: Shared secret verified by `app.py` before accepting job dispatches.
- `CONTROL_PLANE_URL`: Base URL of the Cloudflare Worker control plane (e.g., `https://<worker>.workers.dev`).
- `WORKER_TOKEN`: Shared secret sent in `X-Worker-Token` to `/internal/workers/:id/{heartbeat,complete,fail}`.
- Optional: `ACEMUSIC_REPOSITORY` (defaults to `ACE-Music/ACE-Music-V1-Flash`), `ACEMUSIC_LM` (defaults to `lm-int4`).
