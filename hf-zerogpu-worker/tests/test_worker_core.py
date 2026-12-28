"""Local unit & lifecycle tests for hf-zerogpu-worker/worker_core.py (zero GPU, zero network)."""

from pathlib import Path
import sys
import tempfile
import unittest

WORKER_DIR = Path(__file__).resolve().parent.parent
sys.path.insert(0, str(WORKER_DIR))

from worker_core import (  # noqa: E402
    InvalidJobError,
    JobCancelledError,
    LocalTempStore,
    UnconfiguredStore,
    ZEROGPU_SIZE,
    build_ace_options,
    classify_error,
    estimate_quota_check_seconds,
    estimate_zerogpu_duration,
    execute_generation_job,
    verify_dispatch_token,
)


class FakeControlPlane:
    def __init__(self, *, cancel_on_stage: str | None = None):
        self.heartbeats = []
        self.completed = []
        self.failed = []
        self.cancel_on_stage = cancel_on_stage

    def heartbeat(self, job_id, status, stage=None, percent=None):
        self.heartbeats.append((job_id, status, stage, percent))
        if self.cancel_on_stage and stage == self.cancel_on_stage:
            raise JobCancelledError(f"Cancelled at {stage}")

    def complete(self, job_id, artifact):
        self.completed.append((job_id, artifact))
        return {"ok": True}

    def fail(self, job_id, error_code, error_message, retryable=True):
        self.failed.append((job_id, error_code, error_message, retryable))
        return {"ok": True}


class FakeSession:
    def __init__(self, root: Path, options: dict, *, status="complete", pcm=None, events=None):
        self.root = root
        self.options = options
        self.status = status
        self.pcm = pcm if pcm is not None else [0.0] * (48000 * 2)
        self.events = events or [
            {"event": "stage_end", "stage": "music"},
            {"event": "dit"},
            {"event": "decoder"},
        ]


class FakePipeline:
    def __init__(self, models, logs: Path, *, error=None):
        self.models = models
        self.logs = logs
        self.error = error
        self.closed = False

    def run(self, session):
        if self.error is not None:
            raise self.error
        return session

    def close(self):
        self.closed = True


def fake_write_audio(pcm, path: Path, fmt: str):
    path.write_bytes(b"ID3" + b"\x00" * 1024 + fmt.encode("ascii"))


class WorkerCoreTests(unittest.TestCase):
    def test_verify_dispatch_token_fails_closed(self):
        self.assertFalse(verify_dispatch_token("", "secret"))
        self.assertFalse(verify_dispatch_token("secret", ""))
        self.assertFalse(verify_dispatch_token(None, "secret"))
        self.assertFalse(verify_dispatch_token("wrong", "secret"))
        self.assertTrue(verify_dispatch_token("tok_exact_123", "tok_exact_123"))

    def test_estimate_zerogpu_duration_anchored_to_phase1(self):
        d15 = estimate_zerogpu_duration(15, steps=15, sampler="ab3")
        d180 = estimate_zerogpu_duration(180, steps=15, sampler="ab3")
        d360_mid = estimate_zerogpu_duration(360, steps=30, sampler="midpoint", abc=True)
        self.assertEqual(d15, 45)
        self.assertLessEqual(d180, 90)
        self.assertLessEqual(estimate_quota_check_seconds(d180), 135.0)
        self.assertEqual(d360_mid, 240)
        self.assertEqual(ZEROGPU_SIZE, "large")

    def test_build_ace_options_preserves_full_android_contract(self):
        payload = {
            "job_id": "11111111-1111-1111-1111-111111111111",
            "prompt": "Modern Rai pop fusion",
            "lyrics": "[Verse]\nMidnight lights",
            "duration_sec": 180,
            "seed": 42,
            "sampler": "euler50",
            "steps": 50,
            "output_format": "m4a",
            "options_json": (
                '{"abc": true, "music": true, "max_duration": 150, "bpm": 106, '
                '"keyscale": "A minor", "timesignature": "4/4", "language": "ar", '
                '"cfg_scale": 3.5, "redo": 32, "hissyfilter": 0.2, '
                '"plan_caption": "Rai acoustic fusion", "plan_caption_prompt": true, '
                '"score": "X:1\\nM:4/4\\nK:Am\\nA B c d|", "score_octaves": 1, "score_semitones": -2, '
                '"sampling": {"music": {"temperature": 0.9, "top_k": 80}}}'
            ),
        }
        opts, fmt = build_ace_options(payload)
        self.assertEqual(fmt, "m4a")
        self.assertEqual(opts["caption"], "Modern Rai pop fusion")
        self.assertEqual(opts["duration"], 150.0)  # clamped by max_duration
        self.assertEqual(opts["sampler"], "euler50")
        self.assertEqual(opts["steps"], 50)
        self.assertEqual(opts["streaming"], False)
        self.assertEqual(opts["abc"], True)
        self.assertEqual(opts["bpm"], 106.0)
        self.assertEqual(opts["keyscale"], "A minor")
        self.assertEqual(opts["language"], "ar")
        self.assertEqual(opts["cfg_scale"], 3.5)
        self.assertEqual(opts["redo"], 32)
        self.assertEqual(opts["hissyfilter"], 0.2)
        self.assertEqual(opts["plan_caption_prompt"], True)
        self.assertEqual(opts["score_octaves"], 1)
        self.assertEqual(opts["score_semitones"], -2)
        self.assertEqual(opts["sampling"]["music"]["top_k"], 80)

    def test_build_ace_options_rejects_invalid_and_markers(self):
        with self.assertRaises(InvalidJobError):
            build_ace_options({"prompt": ""})
        with self.assertRaises(InvalidJobError):
            build_ace_options({"prompt": "x" * 2000, "lyrics": "y" * 2200})
        with self.assertRaises(InvalidJobError):
            build_ace_options({"prompt": "ok", "cfg_scale": 0.5})
        with self.assertRaises(InvalidJobError):
            build_ace_options({"prompt": "ok", "redo": 7})
        with self.assertRaises(InvalidJobError):
            build_ace_options({"prompt": "ok", "keyscale": "C</think>"})
        with self.assertRaises(InvalidJobError):
            build_ace_options({"prompt": "ok", "plan_caption_prompt": True})

    def test_classify_error_structured_codes(self):
        q = classify_error(RuntimeError("You have exceeded your GPU daily quota on ZeroGPU"))
        self.assertEqual(q["error_code"], "QUOTA_EXHAUSTED")
        self.assertTrue(q["quota_exhausted"])
        self.assertTrue(q["retryable"])

        oom = classify_error(RuntimeError("CUDA out of memory"))
        self.assertEqual(oom["error_code"], "CUDA_OOM")
        self.assertFalse(oom["retryable"])

        tmo = classify_error(TimeoutError("Job deadline timed out"))
        self.assertEqual(tmo["error_code"], "PROVIDER_TIMEOUT")
        self.assertTrue(tmo["retryable"])

        ff = classify_error(RuntimeError("AAC needs FFmpeg"))
        self.assertEqual(ff["error_code"], "ENCODER_UNAVAILABLE")
        self.assertFalse(ff["retryable"])

    def test_execute_generation_job_success_unconfigured_store(self):
        cp = FakeControlPlane()
        res = execute_generation_job(
            {"job_id": "22222222-2222-2222-2222-222222222222", "prompt": "warm lo-fi chords", "duration_sec": 15, "output_format": "mp3"},
            models_provider=lambda: {"fake": True},
            pipeline_factory=FakePipeline,
            session_factory=FakeSession,
            write_audio_fn=fake_write_audio,
            committed_pcm_fn=lambda pcm: pcm,
            control_plane=cp,
            artifact_store=UnconfiguredStore(),
        )
        self.assertTrue(res["ok"])
        self.assertEqual(res["status"], "COMPLETED")
        self.assertEqual(res["storage_backend"], "unconfigured")
        self.assertIsNone(res["storage_key"])
        self.assertEqual(res["audio_duration_sec"], 2.0)
        self.assertEqual(len(res["audio_sha256"]), 64)
        self.assertEqual(res["gpu_size"], "large")
        self.assertEqual(res["lm_folder"], "lm-int4")
        # Confirm honest heartbeats (never fabricated percentages)
        self.assertEqual([h[1] for h in cp.heartbeats], ["INITIALIZING", "GENERATING", "UPLOADING"])
        self.assertTrue(all(h[3] is None for h in cp.heartbeats))
        self.assertEqual(len(cp.completed), 1)
        self.assertEqual(len(cp.failed), 0)

    def test_execute_generation_job_local_store_copies_artifact(self):
        with tempfile.TemporaryDirectory() as tmp:
            store = LocalTempStore(Path(tmp))
            res = execute_generation_job(
                {"job_id": "33333333-3333-3333-3333-333333333333", "prompt": "synthwave", "output_format": "wav"},
                models_provider=lambda: {},
                pipeline_factory=FakePipeline,
                session_factory=FakeSession,
                write_audio_fn=fake_write_audio,
                committed_pcm_fn=lambda pcm: pcm,
                artifact_store=store,
            )
            self.assertTrue(res["ok"])
            self.assertEqual(res["storage_backend"], "local_test")
            self.assertTrue(Path(res["storage_key"]).is_file())

    def test_execute_generation_job_handles_cancellation(self):
        cp = FakeControlPlane(cancel_on_stage="plan")
        res = execute_generation_job(
            {"job_id": "44444444-4444-4444-4444-444444444444", "prompt": "cancelled track"},
            models_provider=lambda: {},
            pipeline_factory=FakePipeline,
            session_factory=FakeSession,
            write_audio_fn=fake_write_audio,
            committed_pcm_fn=lambda pcm: pcm,
            control_plane=cp,
        )
        self.assertFalse(res["ok"])
        self.assertEqual(res["status"], "CANCELLED")
        self.assertEqual(res["error_code"], "JOB_CANCELLED")
        self.assertEqual(len(cp.completed), 0)
        self.assertEqual(len(cp.failed), 0)

    def test_execute_generation_job_reports_quota_exhausted_structurally(self):
        cp = FakeControlPlane()
        res = execute_generation_job(
            {"job_id": "55555555-5555-5555-5555-555555555555", "prompt": "quota test"},
            models_provider=lambda: {},
            pipeline_factory=lambda m, l: FakePipeline(m, l, error=RuntimeError("Exceeded your ZeroGPU daily quota")),
            session_factory=FakeSession,
            write_audio_fn=fake_write_audio,
            committed_pcm_fn=lambda pcm: pcm,
            control_plane=cp,
        )
        self.assertFalse(res["ok"])
        self.assertEqual(res["error_code"], "QUOTA_EXHAUSTED")
        self.assertTrue(res["quota_exhausted"])
        self.assertTrue(res["retryable"])
        self.assertEqual(cp.failed[0][1], "QUOTA_EXHAUSTED")


if __name__ == "__main__":
    unittest.main()
