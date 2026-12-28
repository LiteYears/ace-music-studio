"""GPU-independent core logic for the ACE Music Hugging Face ZeroGPU worker.

Handles:
- Constant-time dispatch authentication (fail-closed)
- Dynamic ZeroGPU duration & 1.5x quota estimation anchored to Phase 1 measurements
- Full ACE-Music-V1-Flash & Android CreateSongRequest option mapping/validation
- Structured error classification for Cloudflare Worker retry/quota policies
- Control-plane HTTP callbacks (heartbeat, complete, fail) via stdlib urllib
- Pluggable cardless audio artifact storage (NO Cloudflare R2)
- Full job lifecycle execution with cooperative cancellation & temp-dir cleanup
"""

from __future__ import annotations

from dataclasses import dataclass
import hashlib
import hmac
import json
import math
import os
from pathlib import Path
import re
import shutil
import tempfile
import threading
import time
from typing import Any, Callable
import urllib.error
import urllib.request

# Proven Phase 1 ZeroGPU parameters (docs/PHASE1_BENCHMARK.md)
ZEROGPU_SIZE = "large"  # 47.38 GB VRAM MIG, 1x daily quota (peak measured: 9.86 GB reserved)
MODEL_LM_FOLDER = "lm-int4"
FREE_DAILY_QUOTA_SEC = 300.0
QUOTA_PREFLIGHT_MULTIPLIER = 1.5
MIN_GPU_DURATION_SEC = 45
MAX_GPU_DURATION_SEC = 240

ALLOWED_SAMPLERS = frozenset({"euler", "euler50", "euler16", "ab3", "midpoint"})
ALLOWED_FORMATS = frozenset({"mp3", "wav", "flac", "ogg", "opus", "m4a"})
ALLOWED_REDO = frozenset({12, 16, 32})
MAX_COMBINED_TEXT_CHARS = 4096
MARKER_RE = re.compile(r"</?think>|<\|[^|]*\|>")
LANGUAGE_RE = re.compile(r"^[a-z]{2,3}$")


class JobCancelledError(RuntimeError):
    """Raised when the control plane reports a job has been cancelled or terminated."""


class InvalidJobError(ValueError):
    """Raised for non-retryable malformed job payloads."""


def verify_dispatch_token(presented: str | None, expected: str | None) -> bool:
    """Constant-time verification of WORKER_DISPATCH_TOKEN (fails closed)."""
    exp = (expected or "").strip()
    pres = (presented or "").strip()
    if not exp or not pres:
        return False
    return hmac.compare_digest(pres.encode("utf-8"), exp.encode("utf-8"))


def estimate_zerogpu_duration(
    duration_sec: float | None,
    *,
    steps: int = 15,
    sampler: str = "ab3",
    abc: bool = False,
) -> int:
    """Compute tight ZeroGPU allocation duration (seconds) from Phase 1 measurements.

    Real measured Phase 1 numbers (size='large'):
    - 15 s audio: 36.9 s gen (cold Triton JIT ~26 s), 50.3 s cold total
    - 180 s audio: 37.9 s gen (warm), 62.4 s cold total
    """
    secs = float(duration_sec) if duration_sec is not None else 120.0
    secs = max(15.0, min(360.0, secs))
    base_init_and_overhead = 35.0
    lm_and_audio_s = 0.25 * secs
    step_factor = max(1.0, float(steps) / 15.0)
    sampler_mult = 1.6 if sampler in ("midpoint", "euler50") else 1.0
    abc_overhead = 12.0 if abc else 0.0
    raw = base_init_and_overhead + (lm_and_audio_s * step_factor * sampler_mult) + abc_overhead
    # Account for small safety margin while staying tight under 1.5x free quota check.
    return int(min(MAX_GPU_DURATION_SEC, max(MIN_GPU_DURATION_SEC, math.ceil(raw))))


def estimate_quota_check_seconds(gpu_duration_sec: int) -> float:
    """ZeroGPU checks available quota against 1.5x the requested @spaces.GPU duration."""
    return round(float(gpu_duration_sec) * QUOTA_PREFLIGHT_MULTIPLIER, 2)


def _clean_single_line(value: Any, name: str) -> str | None:
    if value is None:
        return None
    text = str(value).strip()
    if not text:
        return None
    if "\r" in text or "\n" in text or MARKER_RE.search(text):
        raise InvalidJobError(f"{name} must be a single line without model markers.")
    return text


def build_ace_options(job_payload: dict[str, Any]) -> tuple[dict[str, Any], str]:
    """Translate a Cloudflare Worker job payload (or legacy /api/sessions payload)
    into full ACE-Music-V1-Flash options plus normalized output format.

    Returns (options_dict, output_format).
    """
    if not isinstance(job_payload, dict):
        raise InvalidJobError("job_payload must be a JSON object.")

    nested_opts = job_payload.get("options")
    if isinstance(job_payload.get("options_json"), str):
        try:
            parsed_opts = json.loads(job_payload["options_json"])
            if isinstance(parsed_opts, dict):
                nested_opts = {**parsed_opts, **(nested_opts if isinstance(nested_opts, dict) else {})}
        except json.JSONDecodeError as exc:
            raise InvalidJobError(f"Malformed options_json: {exc}") from exc
    if not isinstance(nested_opts, dict):
        nested_opts = {}

    def pick(key: str, *aliases: str, default: Any = None) -> Any:
        for k in (key, *aliases):
            if k in job_payload and job_payload[k] is not None:
                return job_payload[k]
        for k in (key, *aliases):
            if k in nested_opts and nested_opts[k] is not None:
                return nested_opts[k]
        return default

    caption = str(pick("caption", "prompt", default="") or "").strip()
    lyrics = str(pick("lyrics", default="") or "").strip()
    if not caption:
        raise InvalidJobError("caption (or prompt) is required.")
    if len(caption) + len(lyrics) > MAX_COMBINED_TEXT_CHARS:
        raise InvalidJobError(
            f"Combined caption and lyrics must fit {MAX_COMBINED_TEXT_CHARS} characters."
        )

    duration_raw = pick("duration", "duration_sec")
    duration = None
    if duration_raw is not None and duration_raw != "":
        d = float(duration_raw)
        if not math.isfinite(d) or d < 15 or d > 360:
            raise InvalidJobError("duration must be between 15 and 360 seconds.")
        duration = float(round(d))

    max_duration_raw = pick("max_duration")
    max_duration = None
    if max_duration_raw is not None and max_duration_raw != "":
        md = float(max_duration_raw)
        if not math.isfinite(md) or md < 15 or md > 360:
            raise InvalidJobError("max_duration must be between 15 and 360 seconds.")
        max_duration = float(round(md))
    if duration is not None and max_duration is not None:
        duration = min(duration, max_duration)

    sampler = str(pick("sampler", default="ab3") or "ab3").strip().lower()
    if sampler not in ALLOWED_SAMPLERS:
        raise InvalidJobError(f"sampler must be one of: {', '.join(sorted(ALLOWED_SAMPLERS))}.")

    steps_raw = pick("steps", default=15)
    steps = int(steps_raw)
    if steps < 1 or steps > 100:
        raise InvalidJobError("steps must be an integer between 1 and 100.")

    output_format = str(pick("output_format", "format", default="mp3") or "mp3").strip().lower()
    if output_format not in ALLOWED_FORMATS:
        raise InvalidJobError(f"output_format must be one of: {', '.join(sorted(ALLOWED_FORMATS))}.")

    cfg_raw = pick("cfg_scale")
    cfg_scale = None
    if cfg_raw is not None and cfg_raw != "":
        cfg_scale = float(cfg_raw)
        if not math.isfinite(cfg_scale) or cfg_scale < 1.0 or cfg_scale > 20.0:
            raise InvalidJobError("cfg_scale must be between 1 and 20.")

    bpm_raw = pick("bpm")
    bpm = None
    if bpm_raw is not None and bpm_raw != "":
        bpm = float(bpm_raw)
        if not math.isfinite(bpm) or bpm < 0.08 or bpm > 300.0:
            raise InvalidJobError("bpm must be between 0.08 and 300.")

    redo_raw = pick("redo")
    redo = 16
    if redo_raw is not None and redo_raw != "":
        redo = int(redo_raw)
        if redo not in ALLOWED_REDO:
            raise InvalidJobError("redo must be 12, 16, or 32.")

    seed_raw = pick("seed")
    seed = None
    if seed_raw is not None and seed_raw != "":
        seed = int(seed_raw)
        if seed < 0 or seed > 2147483647:
            raise InvalidJobError("seed must be an integer between 0 and 2147483647.")

    language = str(pick("language", default="") or "").strip().lower() or None
    if language is not None and not LANGUAGE_RE.fullmatch(language):
        raise InvalidJobError("language must be a 2-3 letter lowercase code such as 'en' or 'ar'.")

    keyscale = _clean_single_line(pick("keyscale"), "keyscale")
    timesignature = _clean_single_line(pick("timesignature"), "timesignature")

    plan_caption_raw = pick("plan_caption")
    plan_caption = " ".join(str(plan_caption_raw or "").split()) or None
    if plan_caption:
        if len(plan_caption) > 2048:
            raise InvalidJobError("plan_caption must fit 2048 characters.")
        if MARKER_RE.search(plan_caption):
            raise InvalidJobError("plan_caption cannot contain model markers.")

    plan_caption_prompt = bool(pick("plan_caption_prompt", default=False))
    if plan_caption_prompt and not plan_caption:
        raise InvalidJobError("plan_caption_prompt requires plan_caption.")

    hissy_raw = pick("hissyfilter")
    hissyfilter = None
    if hissy_raw is not None and hissy_raw != "" and hissy_raw is not False:
        hissyfilter = float(hissy_raw)
        if not math.isfinite(hissyfilter) or hissyfilter < 0.0 or hissyfilter > 1.0:
            raise InvalidJobError("hissyfilter must be between 0 and 1.")

    options: dict[str, Any] = {
        "caption": caption,
        "lyrics": lyrics,
        "abc": bool(pick("abc", default=False)),
        "music": bool(pick("music", default=True)),
        # Whole-song rendering is proven fastest & lowest overhead inside ZeroGPU.
        "streaming": False,
        "sampler": sampler,
        "steps": steps,
        "redo": redo,
    }
    if duration is not None:
        options["duration"] = duration
    if max_duration is not None:
        options["max_duration"] = max_duration
    if seed is not None:
        options["seed"] = seed
    if bpm is not None:
        options["bpm"] = bpm
    if keyscale is not None:
        options["keyscale"] = keyscale
    if timesignature is not None:
        options["timesignature"] = timesignature
    if language is not None:
        options["language"] = language
    if cfg_scale is not None:
        options["cfg_scale"] = cfg_scale
    if plan_caption is not None:
        options["plan_caption"] = plan_caption
        if plan_caption_prompt:
            options["plan_caption_prompt"] = True
    if hissyfilter is not None and hissyfilter > 0:
        options["hissyfilter"] = hissyfilter

    score_raw = pick("score")
    if isinstance(score_raw, str) and score_raw.strip():
        options["score"] = score_raw.strip()
        octaves = int(pick("score_octaves", default=0) or 0)
        semitones = int(pick("score_semitones", default=0) or 0)
        if not -2 <= octaves <= 2:
            raise InvalidJobError("score_octaves must be between -2 and 2.")
        if not -12 <= semitones <= 12:
            raise InvalidJobError("score_semitones must be between -12 and 12.")
        if octaves:
            options["score_octaves"] = octaves
        if semitones:
            options["score_semitones"] = semitones

    sampling = pick("sampling")
    if isinstance(sampling, dict) and sampling:
        options["sampling"] = sampling

    return options, output_format


def classify_error(exc: BaseException) -> dict[str, Any]:
    """Map worker exceptions to structured Cloudflare control-plane error reports."""
    msg = f"{type(exc).__name__}: {exc}".strip()
    lower = msg.lower()

    if isinstance(exc, InvalidJobError) or isinstance(exc, ValueError):
        return {
            "error_code": "INVALID_INPUT",
            "error_message": str(exc)[:500],
            "retryable": False,
            "quota_exhausted": False,
        }
    if any(k in lower for k in ("zerogpu", "gpu quota", "exceeded your gpu", "daily quota", "free gpu")):
        return {
            "error_code": "QUOTA_EXHAUSTED",
            "error_message": str(exc)[:500],
            "retryable": True,
            "quota_exhausted": True,
        }
    if any(k in lower for k in ("out of memory", "cuda oom", "cublas_status_alloc_failed")):
        return {
            "error_code": "CUDA_OOM",
            "error_message": str(exc)[:500],
            "retryable": False,
            "quota_exhausted": False,
        }
    if any(k in lower for k in ("timeout", "timed out", "duration exceeded", "deadline")):
        return {
            "error_code": "PROVIDER_TIMEOUT",
            "error_message": str(exc)[:500],
            "retryable": True,
            "quota_exhausted": False,
        }
    if any(k in lower for k in ("ffmpeg", "aac needs ffmpeg", "encoder")):
        return {
            "error_code": "ENCODER_UNAVAILABLE",
            "error_message": str(exc)[:500],
            "retryable": False,
            "quota_exhausted": False,
        }
    if any(k in lower for k in ("no cuda-capable device", "cuda error", "requires cuda")):
        return {
            "error_code": "GPU_UNAVAILABLE",
            "error_message": str(exc)[:500],
            "retryable": True,
            "quota_exhausted": False,
        }
    return {
        "error_code": "GENERATION_FAILED",
        "error_message": msg[:500],
        "retryable": True,
        "quota_exhausted": False,
    }


def sha256_file(path: Path) -> str:
    h = hashlib.sha256()
    with path.open("rb") as f:
        while chunk := f.read(65536):
            h.update(chunk)
    return h.hexdigest()


@dataclass(frozen=True)
class StoredArtifact:
    storage_backend: str
    storage_key: str | None
    audio_format: str
    audio_bytes: int
    audio_sha256: str
    audio_duration_sec: float


class AudioArtifactStore:
    """Pluggable cardless audio artifact store interface (NO Cloudflare R2)."""

    backend_name = "unconfigured"

    def store(self, job_id: str, audio_path: Path, audio_format: str, duration_sec: float) -> StoredArtifact:
        raise NotImplementedError


class UnconfiguredStore(AudioArtifactStore):
    """Honest Phase 2.2 default: validates file & metadata without claiming remote persistence."""

    backend_name = "unconfigured"

    def store(self, job_id: str, audio_path: Path, audio_format: str, duration_sec: float) -> StoredArtifact:
        return StoredArtifact(
            storage_backend="unconfigured",
            storage_key=None,
            audio_format=audio_format,
            audio_bytes=audio_path.stat().st_size,
            audio_sha256=sha256_file(audio_path),
            audio_duration_sec=round(float(duration_sec), 3),
        )


class LocalTempStore(AudioArtifactStore):
    """Copies generated audio into a local directory for offline testing only."""

    backend_name = "local_test"

    def __init__(self, root: Path):
        self.root = Path(root)
        self.root.mkdir(parents=True, exist_ok=True)

    def store(self, job_id: str, audio_path: Path, audio_format: str, duration_sec: float) -> StoredArtifact:
        dest = self.root / f"{job_id}.{audio_format}"
        shutil.copy2(audio_path, dest)
        return StoredArtifact(
            storage_backend="local_test",
            storage_key=str(dest),
            audio_format=audio_format,
            audio_bytes=dest.stat().st_size,
            audio_sha256=sha256_file(dest),
            audio_duration_sec=round(float(duration_sec), 3),
        )


class HfDatasetStore(AudioArtifactStore):
    """Cardless permanent audio storage using a private Hugging Face Dataset repo (no R2, no card)."""

    backend_name = "hf_dataset"

    def __init__(self, repo_id: str, token: str, *, path_prefix: str = "jobs", api_factory=None):
        if not repo_id or not token:
            raise ValueError("repo_id and token are required for HfDatasetStore.")
        self.repo_id = repo_id.strip()
        self._token = token.strip()
        self.path_prefix = path_prefix.strip("/") or "jobs"
        self._api_factory = api_factory

    def store(self, job_id: str, audio_path: Path, audio_format: str, duration_sec: float) -> StoredArtifact:
        if self._api_factory is not None:
            api = self._api_factory()
        else:
            from huggingface_hub import HfApi

            api = HfApi(token=self._token)

        key = f"{self.path_prefix}/{job_id}.{audio_format}"
        api.upload_file(
            path_or_fileobj=str(audio_path),
            path_in_repo=key,
            repo_id=self.repo_id,
            repo_type="dataset",
            commit_message=f"Store audio for job {job_id}",
        )
        return StoredArtifact(
            storage_backend="hf_dataset",
            storage_key=key,
            audio_format=audio_format,
            audio_bytes=audio_path.stat().st_size,
            audio_sha256=sha256_file(audio_path),
            audio_duration_sec=round(float(duration_sec), 3),
        )


class ControlPlaneClient:
    """Stdlib HTTP client for Cloudflare Worker /internal/workers/:id/* callbacks."""

    def __init__(self, base_url: str, worker_token: str, worker_id: str = "hf-zerogpu-worker", timeout: float = 15.0):
        if not base_url or not worker_token:
            raise ValueError("base_url and worker_token are required.")
        self.base_url = base_url.rstrip("/")
        self._worker_token = worker_token
        self.worker_id = worker_id
        self.timeout = timeout

    def _post(self, job_id: str, action: str, payload: dict[str, Any]) -> tuple[int, dict[str, Any]]:
        url = f"{self.base_url}/internal/workers/{job_id}/{action}"
        body = json.dumps({"worker_id": self.worker_id, **payload}).encode("utf-8")
        req = urllib.request.Request(
            url,
            data=body,
            method="POST",
            headers={
                "Content-Type": "application/json",
                "X-Worker-Token": self._worker_token,
                "User-Agent": "ace-music-hf-zerogpu-worker/2.2",
            },
        )
        try:
            with urllib.request.urlopen(req, timeout=self.timeout) as resp:
                raw = resp.read().decode("utf-8", errors="replace")
                return resp.status, json.loads(raw) if raw else {}
        except urllib.error.HTTPError as err:
            raw = err.read().decode("utf-8", errors="replace")
            try:
                data = json.loads(raw) if raw else {}
            except json.JSONDecodeError:
                data = {"error": {"code": f"HTTP_{err.code}", "message": raw[:200]}}
            return err.code, data

    def heartbeat(self, job_id: str, status: str, stage: str | None = None, percent: float | None = None) -> None:
        # Never fabricate percentages: pass explicit None when unknown.
        payload: dict[str, Any] = {"status": status, "stage": stage, "percent": percent}
        code, data = self._post(job_id, "heartbeat", payload)
        if code == 409:
            err_code = ((data.get("error") or {}).get("code") if isinstance(data.get("error"), dict) else None)
            if err_code in ("JOB_TERMINAL", "LEASE_MISMATCH"):
                raise JobCancelledError(f"Job {job_id} is no longer owned or was cancelled ({err_code}).")

    def complete(
        self,
        job_id: str,
        artifact: StoredArtifact,
        *,
        gpu_elapsed_sec: float | None = None,
    ) -> dict[str, Any]:
        payload: dict[str, Any] = {
            "storage_backend": artifact.storage_backend,
            "storage_key": artifact.storage_key,
            "audio_format": artifact.audio_format,
            "audio_bytes": artifact.audio_bytes,
            "audio_sha256": artifact.audio_sha256,
            "audio_duration_sec": artifact.audio_duration_sec,
        }
        if gpu_elapsed_sec is not None and gpu_elapsed_sec > 0:
            payload["gpu_elapsed_sec"] = round(float(gpu_elapsed_sec), 3)
        code, data = self._post(job_id, "complete", payload)
        if code == 409:
            err_code = ((data.get("error") or {}).get("code") if isinstance(data.get("error"), dict) else None)
            if err_code in ("JOB_TERMINAL", "LEASE_MISMATCH"):
                raise JobCancelledError(f"Cannot complete job {job_id}: {err_code}")
        if code >= 400:
            raise RuntimeError(f"Control plane complete failed (HTTP {code})")
        return data

    def fail(self, job_id: str, error_code: str, error_message: str, retryable: bool = True) -> dict[str, Any]:
        _, data = self._post(
            job_id,
            "fail",
            {
                "error_code": error_code,
                "error_message": str(error_message)[:500],
                "retryable": bool(retryable),
            },
        )
        return data


def _extract_stage_from_events(events: list[dict[str, Any]]) -> str | None:
    for ev in reversed(events or []):
        kind = ev.get("event")
        if kind in ("dit", "decoder", "dit_condition"):
            return str(kind)
        if kind in ("stage_start", "stage_end") and ev.get("stage"):
            return str(ev["stage"])
    return None


HEARTBEAT_INTERVAL_SEC = 10.0


def run_gpu_stage(
    job_payload: dict[str, Any],
    *,
    out_dir: Path,
    models_provider: Callable[[], Any],
    pipeline_factory: Callable[[Any, Path], Any],
    session_factory: Callable[[Path, dict[str, Any]], Any],
    committed_pcm_fn: Callable[[Any], Any],
    sample_rate: int = 48000,
    control_plane: Any | None = None,
    validate_options_fn: Callable[[dict[str, Any]], dict[str, Any]] | None = None,
    heartbeat_interval_sec: float = HEARTBEAT_INTERVAL_SEC,
) -> dict[str, Any]:
    """Run ONLY GPU inference inside @spaces.GPU, leaving encoding/upload to CPU."""
    job_id = str(job_payload.get("job_id") or "").strip()
    if not job_id:
        raise InvalidJobError("job_id is required.")

    out_dir.mkdir(parents=True, exist_ok=True)
    stop_heartbeat = threading.Event()
    cancelled = threading.Event()
    state_lock = threading.Lock()
    current_stage = {"status": "INITIALIZING", "stage": "loading_models"}
    gpu_start = time.perf_counter()

    def send_hb(status: str, stage: str | None, percent: float | None = None) -> None:
        if control_plane is None:
            return
        with state_lock:
            current_stage["status"] = status
            current_stage["stage"] = stage
        control_plane.heartbeat(job_id, status, stage=stage, percent=percent)

    def _hb_loop() -> None:
        # Poll faster (10s default) so user cancels stop burning ZeroGPU quota quickly.
        while not stop_heartbeat.wait(timeout=heartbeat_interval_sec):
            if control_plane is None:
                continue
            with state_lock:
                st, sg = current_stage["status"], current_stage["stage"]
            try:
                control_plane.heartbeat(job_id, st, stage=sg, percent=None)
            except JobCancelledError:
                cancelled.set()
                return
            except Exception:
                # Best-effort keepalive; main thread reports final state.
                pass

    hb_thread = threading.Thread(target=_hb_loop, name=f"hb-{job_id[:8]}", daemon=True)
    pipe = None
    try:
        options, output_format = build_ace_options(job_payload)
        if validate_options_fn is not None:
            options = validate_options_fn(options)

        send_hb("INITIALIZING", "loading_models", None)
        models = models_provider()
        if cancelled.is_set():
            raise JobCancelledError("Cancelled during model initialization.")

        session_root = out_dir / "session"
        session_root.mkdir(parents=True, exist_ok=True)
        session = session_factory(session_root, options)
        pipe = pipeline_factory(models, out_dir / "logs")

        send_hb("GENERATING", "plan", None)
        hb_thread.start()

        pipe.run(session)
        stop_heartbeat.set()
        hb_thread.join(timeout=2.0)

        if cancelled.is_set():
            raise JobCancelledError("Cancelled during generation.")

        stage = _extract_stage_from_events(getattr(session, "events", []))
        if getattr(session, "status", "complete") != "complete":
            errs = [e.get("message") for e in getattr(session, "events", []) if e.get("event") == "error"]
            raise RuntimeError("; ".join(str(x) for x in errs if x) or f"Session ended in status {session.status}")

        pcm = committed_pcm_fn(session.pcm)
        if pcm is None or len(pcm) == 0:
            raise RuntimeError("Decoder produced empty audio PCM buffer.")
        audio_duration_sec = round(float(len(pcm)) / float(sample_rate), 3)
        gpu_elapsed_sec = round(time.perf_counter() - gpu_start, 3)

        out_payload: dict[str, Any] = {
            "ok": True,
            "job_id": job_id,
            "status": "GPU_DONE",
            "output_format": output_format,
            "audio_duration_sec": audio_duration_sec,
            "gpu_elapsed_sec": gpu_elapsed_sec,
            "last_stage": stage,
            "gpu_size": ZEROGPU_SIZE,
            "lm_folder": MODEL_LM_FOLDER,
        }
        if isinstance(session.pcm, (str, Path)):
            out_payload["pcm_path"] = str(session.pcm)
        else:
            out_payload["_pcm_obj"] = pcm
        return out_payload
    except JobCancelledError as exc:
        return {
            "ok": False,
            "job_id": job_id,
            "status": "CANCELLED",
            "error_code": "JOB_CANCELLED",
            "error_message": str(exc),
            "retryable": False,
            "quota_exhausted": False,
            "gpu_elapsed_sec": round(time.perf_counter() - gpu_start, 3),
        }
    except BaseException as exc:
        info = classify_error(exc)
        if control_plane is not None:
            try:
                control_plane.fail(job_id, info["error_code"], info["error_message"], info["retryable"])
            except Exception:
                pass
        return {
            "ok": False,
            "job_id": job_id,
            "status": "FAILED",
            **info,
            "gpu_elapsed_sec": round(time.perf_counter() - gpu_start, 3),
            "elapsed_sec": round(time.perf_counter() - gpu_start, 3),
        }
    finally:
        stop_heartbeat.set()
        if pipe is not None:
            try:
                pipe.close()
            except Exception:
                pass


def finalize_cpu_stage(
    gpu_result: dict[str, Any],
    *,
    out_dir: Path,
    write_audio_fn: Callable[[Any, Path, str], Any],
    committed_pcm_fn: Callable[[Any], Any],
    control_plane: Any | None = None,
    artifact_store: AudioArtifactStore | None = None,
    wall_start: float | None = None,
) -> dict[str, Any]:
    """Encode audio, upload to HF Dataset, report completion, and clean up temp dir on CPU."""
    job_id = str(gpu_result.get("job_id") or "")
    store = artifact_store or UnconfiguredStore()
    start_ts = wall_start if wall_start is not None else time.perf_counter()
    gpu_elapsed_sec = gpu_result.get("gpu_elapsed_sec")
    try:
        if not gpu_result.get("ok"):
            return gpu_result

        output_format = str(gpu_result.get("output_format") or "mp3")
        audio_duration_sec = float(gpu_result.get("audio_duration_sec") or 0.0)
        stage = gpu_result.get("last_stage")

        if control_plane is not None:
            control_plane.heartbeat(job_id, "UPLOADING", stage="encode_audio", percent=None)

        if "_pcm_obj" in gpu_result:
            pcm = gpu_result["_pcm_obj"]
        else:
            pcm_path = Path(str(gpu_result["pcm_path"]))
            pcm = committed_pcm_fn(pcm_path)
        if pcm is None or len(pcm) == 0:
            raise RuntimeError("Decoder produced empty audio PCM buffer.")

        out_path = out_dir / f"{job_id}.{output_format}"
        write_audio_fn(pcm, out_path, output_format)
        if not out_path.is_file() or out_path.stat().st_size <= 0:
            raise RuntimeError(f"Audio encoder produced empty or missing {output_format} file.")

        artifact = store.store(job_id, out_path, output_format, audio_duration_sec)
        if control_plane is not None:
            try:
                control_plane.complete(job_id, artifact, gpu_elapsed_sec=gpu_elapsed_sec)
            except TypeError:
                control_plane.complete(job_id, artifact)

        total_elapsed = round(
            (time.perf_counter() - start_ts) if wall_start is not None else (float(gpu_elapsed_sec or 0.0) + (time.perf_counter() - start_ts)),
            3,
        )
        return {
            "ok": True,
            "job_id": job_id,
            "status": "COMPLETED",
            "storage_backend": artifact.storage_backend,
            "storage_key": artifact.storage_key,
            "audio_format": artifact.audio_format,
            "audio_bytes": artifact.audio_bytes,
            "audio_sha256": artifact.audio_sha256,
            "audio_duration_sec": artifact.audio_duration_sec,
            "gpu_elapsed_sec": gpu_elapsed_sec,
            "elapsed_sec": total_elapsed,
            "last_stage": stage,
            "gpu_size": ZEROGPU_SIZE,
            "lm_folder": MODEL_LM_FOLDER,
        }
    except JobCancelledError as exc:
        return {
            "ok": False,
            "job_id": job_id,
            "status": "CANCELLED",
            "error_code": "JOB_CANCELLED",
            "error_message": str(exc),
            "retryable": False,
            "quota_exhausted": False,
            "gpu_elapsed_sec": gpu_elapsed_sec,
        }
    except BaseException as exc:
        info = classify_error(exc)
        if control_plane is not None:
            try:
                control_plane.fail(job_id, info["error_code"], info["error_message"], info["retryable"])
            except Exception:
                pass
        return {
            "ok": False,
            "job_id": job_id,
            "status": "FAILED",
            **info,
            "gpu_elapsed_sec": gpu_elapsed_sec,
            "elapsed_sec": round(time.perf_counter() - start_ts, 3),
        }
    finally:
        shutil.rmtree(out_dir, ignore_errors=True)


def execute_generation_job(
    job_payload: dict[str, Any],
    *,
    models_provider: Callable[[], Any],
    pipeline_factory: Callable[[Any, Path], Any],
    session_factory: Callable[[Path, dict[str, Any]], Any],
    write_audio_fn: Callable[[Any, Path, str], Any],
    committed_pcm_fn: Callable[[Any], Any],
    sample_rate: int = 48000,
    control_plane: Any | None = None,
    artifact_store: AudioArtifactStore | None = None,
    validate_options_fn: Callable[[dict[str, Any]], dict[str, Any]] | None = None,
    heartbeat_interval_sec: float = HEARTBEAT_INTERVAL_SEC,
) -> dict[str, Any]:
    """Execute one ACE Music job end-to-end (convenience wrapper over GPU + CPU stages)."""
    job_id = str(job_payload.get("job_id") or "").strip()
    if not job_id:
        raise InvalidJobError("job_id is required.")
    out_dir = Path(tempfile.mkdtemp(prefix=f"ace-job-{job_id[:8]}-"))
    wall_start = time.perf_counter()
    gpu_result = run_gpu_stage(
        job_payload,
        out_dir=out_dir,
        models_provider=models_provider,
        pipeline_factory=pipeline_factory,
        session_factory=session_factory,
        committed_pcm_fn=committed_pcm_fn,
        sample_rate=sample_rate,
        control_plane=control_plane,
        validate_options_fn=validate_options_fn,
        heartbeat_interval_sec=heartbeat_interval_sec,
    )
    return finalize_cpu_stage(
        gpu_result,
        out_dir=out_dir,
        write_audio_fn=write_audio_fn,
        committed_pcm_fn=committed_pcm_fn,
        control_plane=control_plane,
        artifact_store=artifact_store,
        wall_start=wall_start,
    )
