"""Production in-process runner for ACE-Music-V1-Flash on Hugging Face ZeroGPU.

Uses ONLY the Phase 1 verified full-PyTorch GPU recipe:
- Language model: lm-int4 (nanovllm captured-graph runtime, ~1.94 GiB weights)
- DiT: PyTorch GPU whole-song (streaming=False)
- Audio decoder: PyTorch FP16 GPU
- TorchInductor disabled via ACEMUSIC_COMPILE=0 (set in app.py before import)

Hybrid CPU-LM (transformers) is intentionally disallowed here because
flash-linear-attention invokes a CUDA Triton kernel outside @spaces.GPU.
"""

import json
import os
from pathlib import Path
from queue import Queue
from threading import Lock, RLock, Thread
import traceback

from acemusic.backend.audio import audio_handler
from acemusic.host.logging_setup import get_logger
from acemusic.pipeline import Pipeline
from acemusic.process import Worker

log = get_logger("zerogpu-worker")


def serialize_autotuning():
    """Prevent concurrent Triton Autotuner.nargs clobbering across threads."""
    try:
        from triton.runtime import autotuner
    except ImportError:
        return
    if getattr(autotuner.Autotuner.run, "serialized", False):
        return
    lock = RLock()
    run = autotuner.Autotuner.run

    def locked(self, *args, **kwargs):
        with lock:
            return run(self, *args, **kwargs)

    locked.serialized = True
    autotuner.Autotuner.run = locked


def plain(message):
    return json.loads(json.dumps(message, ensure_ascii=False))


class Running:
    def __init__(self, thread):
        self.thread = thread

    def poll(self):
        return None if self.thread.is_alive() else 0


class ThreadWorker(Worker):
    def __init__(self, name, serve, *, control=None):
        self.name = name
        self.on_load = None
        self.quiet = True
        self.tee = None
        self.ready = None
        self.writing = Lock()
        self.control = control
        self.requests = Queue()
        self.replies = Queue()
        self.thread = Thread(target=self.run, args=(serve,), name=f"acemusic-{name}", daemon=True)
        self.process = Running(self.thread)
        self.thread.start()

    def run(self, serve):
        try:
            serve(self.replies.put, self.requests)
        except BaseException as error:
            traceback.print_exc()
            self.replies.put({"event": "error", "error": f"{type(error).__name__}: {error}", "message": str(error)})
        finally:
            self.replies.put(None)

    def read(self):
        reply = self.replies.get()
        if reply is None:
            self.replies.put(None)
            raise RuntimeError(f"the {self.name} model stopped")
        return reply

    def send(self, request):
        if "control" in request:
            if self.control is not None:
                self.control(plain(request))
            return
        self.wait_ready()
        self.requests.put(plain(request))

    def detach(self):
        pass

    def close(self):
        self.requests.put(None)
        self.thread.join(timeout=60)


def serve_language_model(model, backend):
    def serve(put, requests):
        def emit(event, **values):
            put(plain({"event": event, **values}))

        emit(
            "ready",
            worker="lm",
            apc=False,
            backend=backend,
            weight_precision=model.weight_precision,
            loop_depth=2,
            max_batch=model.max_batch,
        )
        while (request := requests.get()) is not None:
            request.pop("_warmup", None)
            try:
                emit("result", **model.run(request, emit))
            except Exception as error:
                traceback.print_exc()
                emit("error", message=str(error))

    return serve


def serve_audio(handle, device):
    def serve(put, requests):
        put({"ready": "audio", "backend": "pytorch", "device": str(device)})
        while (request := requests.get()) is not None:
            request.pop("_warmup", None)
            try:
                put(plain({"result": handle(request)}))
            except Exception as error:
                traceback.print_exc()
                put({"error": str(error)})

    return serve


class Models:
    """Resident GPU model bundle: lm-int4 (nanovllm) + DiT + FP16 audio decoder."""

    def __init__(self, models: Path, *, lm: str = "lm-int4", lm_backend: str = "nanovllm"):
        if lm_backend != "nanovllm":
            raise ValueError(
                f"Unsupported lm_backend '{lm_backend}' for ZeroGPU worker. "
                "Only the Phase 1 verified 'nanovllm' (lm-int4) full-PyTorch GPU backend is enabled."
            )

        import torch

        from acemusic.backend.pytorch.audio_decoder import AceMusicFlashAudioDecoder
        from acemusic.backend.pytorch.dit import AceMusicFlashDiT
        from acemusic.backend.pytorch.lm_nanovllm import AceMusicFlashNanoVLLMLM
        from acemusic.backend.pytorch.worker import select_device, take_turns

        serialize_autotuning()
        self.device = select_device(None)
        if self.device.type != "cuda":
            raise RuntimeError(
                f"ZeroGPU worker requires CUDA, but select_device() returned '{self.device}'."
            )
        self.lm_backend = lm_backend
        self.lm_folder = lm

        dit = AceMusicFlashDiT(models / "dit", device=self.device)
        decoder = AceMusicFlashAudioDecoder(models / "decoder", device=self.device)
        if os.environ.get("ACEMUSIC_LOW_VRAM") == "1":
            dit, decoder = take_turns(dit, decoder, self.device)
        self.audio = torch.inference_mode()(
            audio_handler(
                dit,
                decoder,
                backend="pytorch",
                to_array=lambda values: torch.from_numpy(values).to(self.device),
                to_numpy=lambda values: torch.as_tensor(values).float().cpu().numpy(),
            )
        )
        self.lm = AceMusicFlashNanoVLLMLM(models / lm)
        log.info("Loaded ZeroGPU models ({}, dit, decoder) on {}", lm, self.device)

    def close(self):
        if hasattr(self, "lm") and self.lm is not None:
            self.lm.close()


class InProcessPipeline(Pipeline):
    def __init__(self, models: Models, logs: Path):
        self.models = models
        super().__init__({"lm": ["in-process"], "audio": ["in-process"]}, logs, quiet=True)

    def start(self, *names):
        if "lm" in names and "lm" not in self.workers:
            lm = self.models.lm
            self.workers["lm"] = ThreadWorker(
                "lm", serve_language_model(lm, self.models.lm_backend), control=lm.controls.apply
            )
        if ("dit" in names or "decoder" in names) and "dit" not in self.workers:
            audio = ThreadWorker("audio", serve_audio(self.models.audio, self.models.device))
            self.workers["dit"] = self.workers["decoder"] = audio
