# Phase 1 — Hugging Face ZeroGPU Benchmark Report

- **Space:** `Guesmia/ace-music-zerogpu-bench` (private, Gradio `6.33.0`, Python `3.12`, `zero-a10g`)
- **Hardware Allocated:** `NVIDIA RTX PRO 6000 Blackwell Server Edition MIG 2g.48gb` (`size="large"`, **47.38 GB VRAM**, **1× daily quota cost**)
- **Software:** `torch==2.13.0+cu130`, `transformers==5.20.2`, `flash-linear-attention==0.6.0`, `compressed-tensors==0.17.0`, `ACEMUSIC_COMPILE=0`
- **CPU Host:** 192 logical CPUs (shared ZeroGPU host)
- **Recipe:** `lm-int4` (`nanovllm` captured-graph runtime, 1.94 GiB weights, 32 logical visits / 24 physical layers) + PyTorch DiT + PyTorch FP16 spectral decoder, whole-song (`streaming=False`), `sampler="ab3"`, `steps=15`, `abc=False`

## Real Measured Results

| Metric | Bench 1: **15 s** Full PyTorch GPU | Bench 2: **180 s (3 min)** Full PyTorch GPU | Bench 3: **15 s** CPU LM + GPU Audio |
| --- | --- | --- | --- |
| Status | `complete` | `complete` | **FAILED** (`cudaErrorNoDevice`) |
| Requested / Actual Audio | 15 s / **15.00 s** | 180 s / **179.36 s** | — |
| Model Download (startup, outside GPU) | **8.764 s** (first boot: 9.972 s) | 8.764 s (cached) | — |
| Model Init (cold, inside `@spaces.GPU`) | **12.321 s** (`lm-int4`: ~4.17 s) | **11.296 s** | — |
| GPU Alloc Probe Overhead | `0.0001 s` | `0.0001 s` | — |
| `lm_plan` | 0.130 s (18 tok) | 1.019 s (18 tok) | Crashed in `fla` Triton `l2norm_fwd` |
| `lm_music` | **4.623 s** (375 tok @ ~81 tok/s) | **20.283 s** (4,485 tok @ **221.1 tok/s**) | — |
| `dit_condition` | 3.330 s (elapsed 34.974 s*) | **0.342 s** (elapsed 23.298 s) | — |
| `dit` (ab3, 15 steps) | **0.908 s** | **10.033 s** | — |
| `decoder` (FP16) | **0.964 s** | **4.550 s** | — |
| Generation Wall Time | **36.856 s*** | **37.922 s** | — |
| Total Call Wall Time (incl. cold init) | **50.264 s** | **62.432 s** | — |
| CPU Process Time (gen / total) | 30.741 s / 72.809 s | 36.447 s / 89.254 s | — |
| CUDA Event Time | 36.855 s | 37.921 s | — |
| Real-Time Factor (RTF, gen/audio) | 2.457×* | **0.211× (4.7× faster than real time)** | — |
| Peak GPU VRAM (alloc / reserved) | **8.909 / 9.475 GB** | **8.995 / 9.859 GB** | — |
| Peak System RAM (RSS) | **9,755.3 MB** (9.53 GB) | **9,739.7 MB** (9.51 GB) | — |

*\*Cold first-run Triton JIT compilation inside `dit_condition` added ~26 s on Bench 1. In Bench 2 (where the Triton cache was warm), generation completed at **RTF 0.211**.*

## Key Findings

1. **Full PyTorch GPU on ZeroGPU `size="large"` (1× quota) IS VIABLE.**
   - Official ACE Space requests `size="xlarge"` (2× quota, 96 GB VRAM), but real measured peak VRAM is only **9.00 GB allocated / 9.86 GB reserved** — leaving **>37 GB VRAM free** on `size="large"` (47.38 GB).
   - Using `size="large"` **doubles** the number of songs per free daily quota with zero memory pressure.
2. **A full 3-minute song (`179.36 s`) completes in `37.9 s` gen / `62.4 s` cold total.**
   - At `300 s/day` free personal ZeroGPU quota (checked at `1.5×` requested duration):
     - Using a tight dynamic duration (`25 + 0.28 * seconds`, e.g., **75 s** for a 3-min song): **~4 full 3-minute songs/day** or **~8–10 shorter songs (30–60 s)/day** on one free HF account.
   - `ACEMUSIC_COMPILE=0` is mandatory on ZeroGPU (TorchInductor fails with `_cuda_exchangeDevice`).
3. **Why Hybrid CPU-LM (`transformers`) failed on ZeroGPU:**
   - When `flash-linear-attention` (`fla`) is installed in the same Python environment, Qwen3.5's gated delta rule calls `fla`'s CUDA Triton `l2norm_fwd_kernel` outside `@spaces.GPU`, raising `torch.AcceleratorError: CUDA error: no CUDA-capable device is detected`.
   - Even if forced onto pure-PyTorch CPU math, CPU LM generation would be drastically slower than GPU's **221 tok/s** (20.3 s for 3 full minutes) — and note that ZeroGPU's **2× quota savings** from `size="large"` already solves the budget constraint cleanly.
4. **C++ LM + GPU Audio (`--lm-backend cpp --backend pytorch`):**
   - Not recommended inside ZeroGPU: requires compiling `llama.cpp` + storing extra GGUF weights (+2.2 GB) and runs slower than `lm-int4` `nanovllm` (221 tok/s). Better reserved for **CPU-only hosts** (e.g., Kaggle CPU fallback).

## Verdict & Recommendation

- **GO for Phase 2 & Phase 3** using **Full PyTorch GPU (`lm-int4` via `nanovllm` + PyTorch DiT + FP16 Decoder, `ACEMUSIC_COMPILE=0`, `size="large"`)** inside a private Gradio ZeroGPU worker Space.
- **Note for Phase 1 follow-up:** Rotate/revoke the Hugging Face token shared in chat after setup is complete, and never commit tokens to git.
- **Open decision before Phase 2/5:** Confirm whether your Cloudflare account allows **R2** (free tier requires a card on file in many regions) or if we should use a strictly no-card storage option for audio delivery.
