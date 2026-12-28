"""Phase 1 independent benchmark Space for ACE-Music-V1-Flash on Hugging Face ZeroGPU.

Measures separately:
- model download time (outside @spaces.GPU)
- model initialization time (inside @spaces.GPU)
- GPU allocation overhead
- CPU processing time
- actual GPU computation time (CUDA events + stage timings)
- total wall-clock generation time
- peak GPU VRAM (allocated & reserved)
- peak system RAM (RSS)
"""

import json
import os
from pathlib import Path
import sys
import tempfile
import time

# MUST import spaces before torch on ZeroGPU
try:
    import spaces
except ImportError:
    spaces = None

import gradio as gr
import numpy as np
import psutil

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))

ON_SPACE = os.environ.get("SPACE_ID") is not None
if ON_SPACE:
    os.environ.setdefault("ACEMUSIC_COMPILE", "0")

REPOSITORY = os.environ.get("ACEMUSIC_REPOSITORY", "ACE-Music/ACE-Music-V1-Flash")
LM_FOLDER = os.environ.get("ACEMUSIC_LM", "lm-int4")

from acemusic.audio_output import committed_pcm, write_audio  # noqa: E402
from acemusic.host.logging_setup import configure, get_logger  # noqa: E402
from acemusic.options import validate_options  # noqa: E402
from acemusic.session import Session  # noqa: E402
from acemusic.timeline import SAMPLE_RATE  # noqa: E402

configure("bench")
log = get_logger("bench")

# Download core model weights ONCE at module import (outside @spaces.GPU!)
BOOT_INFO = {
    "on_space": ON_SPACE,
    "repository": REPOSITORY,
    "lm_folder": LM_FOLDER,
    "acemusic_compile": os.environ.get("ACEMUSIC_COMPILE", "default"),
    "download_seconds": None,
    "models_dir": None,
    "error": None,
}

MODELS_DIR = HERE / "models" / REPOSITORY.split("/")[-1]


def ensure_models(patterns):
    from huggingface_hub import snapshot_download

    t0 = time.perf_counter()
    snapshot_download(REPOSITORY, local_dir=MODELS_DIR, allow_patterns=patterns)
    return round(time.perf_counter() - t0, 3)


try:
    dt = ensure_models([f"{LM_FOLDER}/*", f"{LM_FOLDER}/**", "dit/**", "decoder/*"])
    BOOT_INFO["download_seconds"] = dt
    BOOT_INFO["models_dir"] = str(MODELS_DIR)
    log.info("Startup model download completed in {:.2f} s", dt)
except Exception as exc:
    BOOT_INFO["error"] = f"{type(exc).__name__}: {exc}"
    log.error("Startup download failed: {}", exc)

_gpu_models = None
_gpu_init_count = 0


def rss_mb() -> float:
    return round(psutil.Process(os.getpid()).memory_info().rss / (1024**2), 1)


def get_status() -> str:
    import torch

    info = dict(BOOT_INFO)
    info.update(
        {
            "torch_version": torch.__version__,
            "gradio_version": gr.__version__,
            "cuda_emulated_outside_gpu": torch.cuda.is_available(),
            "cpu_count": os.cpu_count(),
            "rss_mb_now": rss_mb(),
        }
    )
    return json.dumps(info, indent=2)


def _gpu_duration_full(caption, lyrics, seconds, seed, sampler, steps, *_):
    # Keep tight so ZeroGPU's 1.5x quota check on free accounts (300 s/day) fits cleanly.
    s = float(seconds or 15)
    return int(min(240, max(45, 35 + 0.35 * s)))


def _gpu_decorator_full(fn):
    if spaces is None:
        return fn
    return spaces.GPU(size="large", duration=_gpu_duration_full)(fn)


@_gpu_decorator_full
def bench_full_pytorch_gpu(caption: str, lyrics: str, seconds: int, seed: int, sampler: str, steps: int):
    """Run full in-process PyTorch GPU inference (lm-int4 nanovllm + DiT + Decoder)."""
    import torch
    from runner import InProcessPipeline, Models

    global _gpu_models, _gpu_init_count
    wall_enter = time.perf_counter()
    cpu_enter = time.process_time()

    # Probe GPU allocation & hardware
    cuda_ok = torch.cuda.is_available()
    gpu_name = torch.cuda.get_device_name(0) if cuda_ok else "none"
    vram_total_gb = round(torch.cuda.get_device_properties(0).total_memory / (1024**3), 2) if cuda_ok else 0.0
    gpu_alloc_probe_s = round(time.perf_counter() - wall_enter, 4)

    if cuda_ok:
        torch.cuda.reset_peak_memory_stats()

    # Model initialization (first call inside this GPU worker process)
    init_t0 = time.perf_counter()
    cold_init = _gpu_models is None
    if _gpu_models is None:
        _gpu_models = Models(MODELS_DIR, lm=LM_FOLDER, lm_backend="nanovllm")
        _gpu_init_count += 1
    init_s = round(time.perf_counter() - init_t0, 3)

    options = validate_options(
        {
            "caption": caption.strip(),
            "lyrics": lyrics.strip(),
            "duration": float(seconds),
            "seed": int(seed),
            "abc": False,
            "music": True,
            "streaming": False,
            "sampler": sampler,
            "steps": int(steps),
        }
    )

    out_dir = Path(tempfile.mkdtemp(prefix="ace-bench-"))
    session_root = out_dir / "session"
    session_root.mkdir(parents=True, exist_ok=True)
    session = Session(session_root, options)
    pipe = InProcessPipeline(_gpu_models, out_dir / "logs")

    gen_t0 = time.perf_counter()
    cpu_gen_t0 = time.process_time()
    cuda_ev_start = torch.cuda.Event(enable_timing=True) if cuda_ok else None
    cuda_ev_end = torch.cuda.Event(enable_timing=True) if cuda_ok else None
    if cuda_ok:
        cuda_ev_start.record()

    try:
        pipe.run(session)
    finally:
        pipe.close()

    if cuda_ok:
        cuda_ev_end.record()
        torch.cuda.synchronize()
        gpu_compute_ms = cuda_ev_start.elapsed_time(cuda_ev_end)
    else:
        gpu_compute_ms = 0.0

    gen_wall_s = round(time.perf_counter() - gen_t0, 3)
    gen_cpu_s = round(time.process_time() - cpu_gen_t0, 3)

    # Extract per-stage timings from session.events
    stage_timings = {}
    errors = []
    for ev in session.events:
        kind = ev.get("event")
        if kind == "stage_end":
            stage_timings[f"lm_{ev.get('stage')}"] = {
                "seconds": round(float(ev.get("seconds", 0.0)), 3),
                "tokens": ev.get("tokens"),
                "reason": ev.get("reason"),
            }
        elif kind in ("dit", "decoder", "first_pcm", "dit_condition"):
            stage_timings[kind] = {
                "seconds": round(float(ev.get("seconds", 0.0)), 3) if ev.get("seconds") is not None else None,
                "elapsed": round(float(ev.get("elapsed", 0.0)), 3) if ev.get("elapsed") is not None else None,
            }
        elif kind == "error":
            errors.append(ev.get("message"))

    pcm = committed_pcm(session.pcm)
    audio_seconds = round(float(len(pcm)) / float(SAMPLE_RATE), 2) if len(pcm) > 0 else 0.0
    out_mp3 = out_dir / "bench.mp3"
    if len(pcm) > 0:
        write_audio(pcm, out_mp3, "mp3")
        audio_path = str(out_mp3) if out_mp3.exists() else None
    else:
        audio_path = None

    peak_vram_alloc_gb = round(torch.cuda.max_memory_allocated() / (1024**3), 3) if cuda_ok else 0.0
    peak_vram_res_gb = round(torch.cuda.max_memory_reserved() / (1024**3), 3) if cuda_ok else 0.0

    report = {
        "mode": "full_pytorch_gpu (lm-int4 nanovllm + dit + decoder, size=large)",
        "requested_seconds": int(seconds),
        "actual_audio_seconds": audio_seconds,
        "sampler": sampler,
        "steps": int(steps),
        "gpu_name": gpu_name,
        "vram_total_gb": vram_total_gb,
        "cold_init": cold_init,
        "gpu_init_count": _gpu_init_count,
        "model_download_seconds": BOOT_INFO["download_seconds"],
        "gpu_alloc_overhead_seconds": gpu_alloc_probe_s,
        "model_init_seconds": init_s,
        "generation_wall_seconds": gen_wall_s,
        "total_call_wall_seconds": round(time.perf_counter() - wall_enter, 3),
        "cpu_process_seconds_gen": gen_cpu_s,
        "cpu_process_seconds_total": round(time.process_time() - cpu_enter, 3),
        "gpu_cuda_event_seconds": round(gpu_compute_ms / 1000.0, 3),
        "peak_vram_allocated_gb": peak_vram_alloc_gb,
        "peak_vram_reserved_gb": peak_vram_res_gb,
        "peak_system_rss_mb": rss_mb(),
        "rtf": round(gen_wall_s / audio_seconds, 3) if audio_seconds > 0 else None,
        "stage_timings": stage_timings,
        "status": session.status,
        "errors": errors,
    }
    return audio_path, json.dumps(report, indent=2)


def _gpu_decorator_audio_only(fn):
    if spaces is None:
        return fn
    return spaces.GPU(size="large", duration=60)(fn)


@_gpu_decorator_audio_only
def _render_audio_on_gpu(music_tokens_json: str, condition_json: str, seed: int, sampler: str, steps: int):
    import torch
    from acemusic.backend.audio import audio_handler
    from acemusic.backend.pytorch.audio_decoder import AceMusicFlashAudioDecoder
    from acemusic.backend.pytorch.dit import AceMusicFlashDiT
    from acemusic.backend.pytorch.worker import select_device
    from runner import serialize_autotuning

    t_enter = time.perf_counter()
    serialize_autotuning()
    device = select_device(None)
    if device.type == "cuda":
        torch.cuda.reset_peak_memory_stats()

    t_init = time.perf_counter()
    dit = AceMusicFlashDiT(MODELS_DIR / "dit", device=device)
    decoder = AceMusicFlashAudioDecoder(MODELS_DIR / "decoder", device=device)
    audio_fn = torch.inference_mode()(
        audio_handler(
            dit,
            decoder,
            backend="pytorch",
            to_array=lambda values: torch.from_numpy(values).to(device),
            to_numpy=lambda values: torch.as_tensor(values).float().cpu().numpy(),
        )
    )
    init_s = round(time.perf_counter() - t_init, 3)

    music_tokens = json.loads(music_tokens_json)
    condition = json.loads(condition_json)

    t_gen = time.perf_counter()
    # Run DiT + decoder directly on pre-sampled music tokens (whole-song)
    latent, dit_metrics = dit.generate(
        music_tokens,
        condition,
        np.zeros((0, 128), np.float32),
        seed=int(seed),
        redo=0,
        steps=int(steps),
        scale=1.0,
        sampler=sampler,
        full_context=True,
    )
    pcm = decoder.decode(latent)
    if torch.is_tensor(pcm):
        pcm_np = pcm.float().cpu().numpy()
    else:
        pcm_np = np.asarray(pcm, np.float32)
    gen_s = round(time.perf_counter() - t_gen, 3)

    out_dir = Path(tempfile.mkdtemp(prefix="ace-hybrid-"))
    out_mp3 = out_dir / "hybrid.mp3"
    write_audio(pcm_np, out_mp3, "mp3")

    return str(out_mp3), json.dumps(
        {
            "gpu_name": torch.cuda.get_device_name(0) if device.type == "cuda" else "cpu",
            "gpu_init_seconds": init_s,
            "gpu_dit_plus_decode_seconds": gen_s,
            "gpu_total_wall_seconds": round(time.perf_counter() - t_enter, 3),
            "audio_seconds": round(len(pcm_np) / SAMPLE_RATE, 2),
            "peak_vram_allocated_gb": round(torch.cuda.max_memory_allocated() / (1024**3), 3) if device.type == "cuda" else 0.0,
            "peak_vram_reserved_gb": round(torch.cuda.max_memory_reserved() / (1024**3), 3) if device.type == "cuda" else 0.0,
            "dit_metrics": {k: v for k, v in (dit_metrics or {}).items() if isinstance(v, (int, float, str, bool, type(None)))},
        }
    )


def bench_cpu_lm_gpu_audio(caption: str, lyrics: str, seconds: int, seed: int, sampler: str, steps: int):
    """Run LM on CPU OUTSIDE @spaces.GPU (0 GPU quota!), then DiT+decoder INSIDE @spaces.GPU."""
    from acemusic.backend.pytorch.lm_transformers import AceMusicFlashTransformersLM

    t_dl = time.perf_counter()
    bf16_lm_dir = MODELS_DIR / "lm"
    if not (bf16_lm_dir / "config.json").is_file():
        ensure_models(["lm/*", "lm/**"])
    dl_s = round(time.perf_counter() - t_dl, 3)

    t_cpu_init = time.perf_counter()
    lm = AceMusicFlashTransformersLM(bf16_lm_dir, device="cpu", dtype="float32")
    cpu_init_s = round(time.perf_counter() - t_cpu_init, 3)

    t_cpu_gen = time.perf_counter()
    cpu_proc_t0 = time.process_time()
    events = []

    def emit(ev, **kw):
        events.append({"event": ev, **kw})

    options = validate_options(
        {
            "caption": caption.strip(),
            "lyrics": lyrics.strip(),
            "duration": float(seconds),
            "seed": int(seed),
            "abc": False,
            "music": True,
            "streaming": False,
            "sampler": sampler,
            "steps": int(steps),
        }
    )
    job_dir = Path(tempfile.mkdtemp(prefix="ace-cpu-lm-"))
    job = {"job_id": "bench-hybrid", "cancel": str(job_dir / "cancel"), "options": options}
    res = lm.run(job, emit)
    cpu_gen_wall_s = round(time.perf_counter() - t_cpu_gen, 3)
    cpu_gen_proc_s = round(time.process_time() - cpu_proc_t0, 3)
    lm.close()

    tokens = (res.get("state") or {}).get("music_tokens") or res.get("music_tokens") or []
    condition = res.get("condition") or (res.get("state") or {}).get("condition") or {
        "caption": caption.strip(),
        "lyrics": lyrics.strip(),
    }
    audio_path, gpu_json = _render_audio_on_gpu(
        json.dumps(tokens), json.dumps(condition), int(seed), sampler, int(steps)
    )
    gpu_report = json.loads(gpu_json)

    report = {
        "mode": "hybrid_cpu_lm_gpu_audio (lm_transformers CPU -> DiT+Decoder GPU)",
        "requested_seconds": int(seconds),
        "lm_download_seconds": dl_s,
        "cpu_lm_init_seconds": cpu_init_s,
        "cpu_lm_wall_seconds": cpu_gen_wall_s,
        "cpu_lm_process_seconds": cpu_gen_proc_s,
        "music_tokens_generated": len(tokens),
        "peak_system_rss_mb": rss_mb(),
        "gpu_stage": gpu_report,
    }
    return audio_path, json.dumps(report, indent=2)


with gr.Blocks(title="ACE Music ZeroGPU Benchmark") as demo:
    gr.Markdown("## ACE Music V1 Flash — Phase 1 ZeroGPU Benchmark")
    status_btn = gr.Button("Get Environment & Download Status")
    status_out = gr.Code(label="Status JSON", language="json")
    status_btn.click(get_status, outputs=status_out, api_name="status")

    with gr.Row():
        caption = gr.Textbox(
            label="Caption",
            value="Warm dusty lo-fi chillhop beat, mellow Rhodes chords, vinyl crackle, soft boom bap drums, 85 BPM",
        )
        lyrics = gr.Textbox(label="Lyrics (optional)", value="")
    with gr.Row():
        seconds = gr.Number(label="Duration (s)", value=15, precision=0)
        seed = gr.Number(label="Seed", value=42, precision=0)
        sampler = gr.Dropdown(["ab3", "midpoint", "euler16"], value="ab3", label="Sampler")
        steps = gr.Number(label="Steps", value=15, precision=0)

    with gr.Row():
        gpu_btn = gr.Button("Benchmark Full PyTorch GPU (size=large)", variant="primary")
        hyb_btn = gr.Button("Benchmark CPU LM + GPU Audio")

    audio_out = gr.Audio(label="Generated Audio", type="filepath")
    metrics_out = gr.Code(label="Benchmark Metrics JSON", language="json")

    gpu_btn.click(
        bench_full_pytorch_gpu,
        inputs=[caption, lyrics, seconds, seed, sampler, steps],
        outputs=[audio_out, metrics_out],
        api_name="bench_gpu",
    )
    hyb_btn.click(
        bench_cpu_lm_gpu_audio,
        inputs=[caption, lyrics, seconds, seed, sampler, steps],
        outputs=[audio_out, metrics_out],
        api_name="bench_hybrid",
    )

if __name__ == "__main__":
    demo.queue().launch(ssr_mode=False)
