---
title: ACE Music ZeroGPU Benchmark
emoji: ⏱️
colorFrom: purple
colorTo: gray
sdk: gradio
sdk_version: 6.33.0
python_version: "3.12"
app_file: app.py
pinned: false
short_description: Phase 1 benchmark for ACE Music V1 Flash on ZeroGPU
---

# ACE Music V1 Flash — Phase 1 ZeroGPU Benchmark

Private independent benchmark Space measuring real initialization, CPU, GPU allocation,
GPU compute, wall-clock duration, peak VRAM, and peak system RAM for:

1. **Full PyTorch GPU** (`lm-int4` via `nanovllm` + PyTorch DiT + PyTorch decoder, `ACEMUSIC_COMPILE=0`, `size="large"` 1× quota).
2. **CPU LM + GPU DiT/Decoder** (`lm_transformers` on CPU outside `@spaces.GPU`, PyTorch DiT + decoder inside `@spaces.GPU`).
3. **15 s** and **180 s (3 min)** generation lengths.
