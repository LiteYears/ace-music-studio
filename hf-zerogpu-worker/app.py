"""Production Hugging Face ZeroGPU worker Space for ACE-Music-V1-Flash (Phase 2.2, local only).

Recipe (proven in docs/PHASE1_BENCHMARK.md):
- spaces.GPU(size="large") -> 47.38 GB VRAM, 1x daily quota (peak measured: 9.86 GB reserved)
- lm-int4 (nanovllm) + PyTorch DiT + PyTorch FP16 audio decoder
- streaming=False (whole-song) + ACEMUSIC_COMPILE=0
- NO Cloudflare R2, NO payment card, NO paid services.

NOT deployed during Phase 2.2.
"""

from __future__ import annotations

import json
import os
from pathlib import Path
import shutil
import sys
import tempfile
import time

# MUST import spaces before torch on Hugging Face ZeroGPU.
try:
    import spaces
except ImportError:
    spaces = None

import gradio as gr
import psutil

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))
# Reuse bundled acemusic package locally during development/testing if present alongside.
if not (HERE / "acemusic").is_dir() and (HERE.parent / "hf-zerogpu-bench" / "acemusic").is_dir():
    sys.path.insert(0, str(HERE.parent / "hf-zerogpu-bench"))

from worker_core import (  # noqa: E402
    ControlPlaneClient,
    FREE_DAILY_QUOTA_SEC,
    HfDatasetStore,
    MODEL_LM_FOLDER,
    QUOTA_PREFLIGHT_MULTIPLIER,
    UnconfiguredStore,
    ZEROGPU_SIZE,
    estimate_zerogpu_duration,
    finalize_cpu_stage,
    run_gpu_stage,
    verify_dispatch_token,
)

ON_SPACE = os.environ.get("SPACE_ID") is not None
if ON_SPACE:
    os.environ.setdefault("ACEMUSIC_COMPILE", "0")

REPOSITORY = os.environ.get("ACEMUSIC_REPOSITORY", "ACE-Music/ACE-Music-V1-Flash")
LM_FOLDER = os.environ.get("ACEMUSIC_LM", MODEL_LM_FOLDER)
MODELS_DIR = HERE / "models" / REPOSITORY.split("/")[-1]

_BOOT = {
    "service": "ace-music-hf-zerogpu-worker",
    "phase": "3",
    "on_space": ON_SPACE,
    "repository": REPOSITORY,
    "lm_folder": LM_FOLDER,
    "gpu_size": ZEROGPU_SIZE,
    "acemusic_compile": os.environ.get("ACEMUSIC_COMPILE", "0"),
    "free_daily_quota_sec": FREE_DAILY_QUOTA_SEC,
    "quota_preflight_multiplier": QUOTA_PREFLIGHT_MULTIPLIER,
    "download_seconds": None,
    "storage_backend": "hf_dataset" if (os.environ.get("HF_AUDIO_REPO") and (os.environ.get("HF_AUDIO_TOKEN") or os.environ.get("HF_TOKEN"))) else "unconfigured",
    "error": None,
}

_gpu_models = None


def _ensure_models() -> float:
    from huggingface_hub import snapshot_download

    t0 = time.perf_counter()
    snapshot_download(
        REPOSITORY,
        local_dir=MODELS_DIR,
        allow_patterns=[f"{LM_FOLDER}/*", f"{LM_FOLDER}/**", "dit/**", "decoder/*"],
    )
    return round(time.perf_counter() - t0, 3)


if ON_SPACE:
    try:
        _BOOT["download_seconds"] = _ensure_models()
    except Exception as exc:
        _BOOT["error"] = f"{type(exc).__name__}: {exc}"


def _get_models():
    global _gpu_models
    if _gpu_models is None:
        from runner import Models

        _gpu_models = Models(MODELS_DIR, lm=LM_FOLDER, lm_backend="nanovllm")
    return _gpu_models


def _build_control_plane() -> ControlPlaneClient | None:
    url = os.environ.get("CONTROL_PLANE_URL", "").strip()
    token = os.environ.get("WORKER_TOKEN", "").strip()
    worker_id = os.environ.get("WORKER_ID", "hf-zerogpu-worker").strip() or "hf-zerogpu-worker"
    if not url or not token:
        return None
    return ControlPlaneClient(url, token, worker_id=worker_id)


def _build_artifact_store():
    repo = os.environ.get("HF_AUDIO_REPO", "").strip()
    token = (os.environ.get("HF_AUDIO_TOKEN") or os.environ.get("HF_TOKEN") or "").strip()
    if repo and token:
        return HfDatasetStore(repo, token)
    return UnconfiguredStore()


def _gpu_duration(job_json: str, *_):
    try:
        payload = json.loads(job_json or "{}")
    except json.JSONDecodeError:
        return estimate_zerogpu_duration(15)
    opts = payload.get("options") if isinstance(payload.get("options"), dict) else {}
    return estimate_zerogpu_duration(
        payload.get("duration_sec", payload.get("duration")),
        steps=int(payload.get("steps", opts.get("steps", 15)) or 15),
        sampler=str(payload.get("sampler", opts.get("sampler", "ab3")) or "ab3"),
        abc=bool(payload.get("abc", opts.get("abc", False))),
    )


def _gpu_decorator(fn):
    if spaces is None:
        return fn
    return spaces.GPU(size=ZEROGPU_SIZE, duration=_gpu_duration)(fn)


@_gpu_decorator
def _run_gpu_stage(job_json: str, out_dir_str: str) -> str:
    """Runs strictly GPU inference inside @spaces.GPU so ZeroGPU releases immediately after PCM is ready."""
    from acemusic.audio_output import committed_pcm
    from acemusic.options import validate_options
    from acemusic.session import Session
    from acemusic.timeline import SAMPLE_RATE
    from runner import InProcessPipeline

    payload = json.loads(job_json)
    result = run_gpu_stage(
        payload,
        out_dir=Path(out_dir_str),
        models_provider=_get_models,
        pipeline_factory=lambda models, logs: InProcessPipeline(models, logs),
        session_factory=lambda root, opts: Session(root, opts),
        committed_pcm_fn=committed_pcm,
        sample_rate=SAMPLE_RATE,
        control_plane=_build_control_plane(),
        validate_options_fn=validate_options,
    )
    return json.dumps(result)


def run_job(job_json: str, dispatch_token: str) -> str:
    """Authenticated Gradio API entrypoint called server-side by the Cloudflare Worker."""
    expected = os.environ.get("WORKER_DISPATCH_TOKEN", "")
    if not verify_dispatch_token(dispatch_token, expected):
        return json.dumps(
            {
                "ok": False,
                "status": "FAILED",
                "error_code": "UNAUTHORIZED_DISPATCH",
                "error_message": "Invalid or missing worker dispatch token.",
                "retryable": False,
                "quota_exhausted": False,
            }
        )
    try:
        parsed = json.loads(job_json or "{}")
        prefix = f"ace-job-{str(parsed.get('job_id') or 'tmp')[:8]}-"
    except Exception:
        prefix = "ace-job-"
    out_dir = Path(tempfile.mkdtemp(prefix=prefix))
    wall_start = time.perf_counter()

    # Phase 1 (GPU): allocate ZeroGPU, generate raw PCM on shared tmpfs, release GPU immediately.
    try:
        gpu_result = json.loads(_run_gpu_stage(job_json, str(out_dir)))
    except BaseException:
        shutil.rmtree(out_dir, ignore_errors=True)
        raise

    # Phase 2 (CPU): encode MP3/FLAC/WAV, upload to HF Dataset, notify control plane, clean up.
    from acemusic.audio_output import committed_pcm, write_audio

    final_result = finalize_cpu_stage(
        gpu_result,
        out_dir=out_dir,
        write_audio_fn=write_audio,
        committed_pcm_fn=committed_pcm,
        control_plane=_build_control_plane(),
        artifact_store=_build_artifact_store(),
        wall_start=wall_start,
    )
    return json.dumps(final_result)


def status() -> str:
    """Public secret-free worker health & recipe metadata."""
    info = dict(_BOOT)
    info["rss_mb"] = round(psutil.Process(os.getpid()).memory_info().rss / (1024**2), 1)
    info["dispatch_auth_configured"] = bool(os.environ.get("WORKER_DISPATCH_TOKEN", "").strip())
    info["control_plane_configured"] = bool(
        os.environ.get("CONTROL_PLANE_URL", "").strip() and os.environ.get("WORKER_TOKEN", "").strip()
    )
    return json.dumps(info, indent=2)


with gr.Blocks(title="ACE Music ZeroGPU Worker") as demo:
    gr.Markdown("## ACE Music V1 Flash — Production ZeroGPU Worker (Phase 2.2)")
    gr.Markdown("Authenticated backend worker using `lm-int4` + full PyTorch GPU (`size='large'`).")
    status_btn = gr.Button("Status")
    status_out = gr.Code(label="Worker Status", language="json")
    status_btn.click(status, outputs=status_out, api_name="status")

    job_in = gr.Textbox(label="Job JSON", visible=False)
    tok_in = gr.Textbox(label="Dispatch Token", type="password", visible=False)
    out_box = gr.Code(label="Job Result", language="json", visible=False)
    run_btn = gr.Button("Dispatch", visible=False)
    run_btn.click(run_job, inputs=[job_in, tok_in], outputs=out_box, api_name="run_job")


if __name__ == "__main__":
    demo.queue().launch(ssr_mode=False)
