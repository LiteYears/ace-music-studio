"""
Self-contained Kaggle server for ACE-Music-V1-Flash.
- Default MODE=auto: auto-detects NVIDIA GPU; falls back cleanly to CPU staged mode.
- MODE=cpu:
  1. Patched low-RAM CPU C++ backend (acemusic-lm + acemusic-audio) with clamped context=10240
  2. Selective Q8_0 DiT quantization (~5.6 GB -> ~3.5 GB; loaded ~4.68 GB -> ~2.55 GB)
     keeping embeddings, norms, biases, and small projections exact
  3. Q8_0 Language Model (lm-Q8_0.gguf with --bits 8) for high quality
  4. Staged mode (--staged): LM runs alone, unloads, then DiT + decoder load
  5. Skips slow CPU warmup song (ACEMUSIC_SKIP_WARMUP=1) so server is ready in seconds
  6. Pairs with AB3 / 15-step sampler defaults in the Android app
- MODE=gpu: downloads weights, verifies CUDA PyTorch, and runs GPU-accelerated server.
"""

import base64
import glob
import json
import os
import re
import shutil
import subprocess
import sys
import threading
import time
import urllib.request


def detect_mode() -> str:
    requested = os.environ.get("MODE", "auto").strip().lower()
    if requested in ("cpu", "gpu"):
        return requested
    # Auto-detect NVIDIA GPU via nvidia-smi (not installed on CPU-only hosts)
    if not shutil.which("nvidia-smi"):
        return "cpu"
    try:
        res = subprocess.run(["nvidia-smi"], stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
        return "gpu" if res.returncode == 0 else "cpu"
    except OSError:
        return "cpu"


MODE = detect_mode()
PORT = os.environ.get("ACEMUSIC_PORT", "23765")
WORK_DIR = "/kaggle/working"
REPO_DIR = os.path.join(WORK_DIR, "ACE-Music-V1-Flash")
BUILD_DIR = os.path.join(REPO_DIR, "src", "cpp", "build")
MODELS_DIR = os.path.join(WORK_DIR, "models")
SONGS_DIR = os.path.join(WORK_DIR, "songs")
GGUF_DIR = os.path.join(MODELS_DIR, "gguf")

LOW_RAM_PATCH_B64 = "ZGlmZiAtLWdpdCBhL3NyYy9jcHAvc3JjL2JhY2tlbmQuaCBiL3NyYy9jcHAvc3JjL2JhY2tlbmQuaAppbmRleCA1OWJkNWMzLi42ZDY1M2NmIDEwMDY0NAotLS0gYS9zcmMvY3BwL3NyYy9iYWNrZW5kLmgKKysrIGIvc3JjL2NwcC9zcmMvYmFja2VuZC5oCkBAIC0yMywxMyArMjMsMjQgQEAgc3RhdGljIEJhY2tlbmRQYWlyIGdfYmFja2VuZF9jYWNoZSA9IHt9Owogc3RhdGljIGludCAgICAgICAgIGdfYmFja2VuZF9yZWZzICA9IDA7CiAKIC8vIFBoeXNpY2FsIGNvcmUgY291bnQgaGV1cmlzdGljIChsb2dpY2FsIC8gMiBmb3IgSFQvU01UKS4KLS8vIFVzZWQgZm9yIEdHTUwgQ1BVIHRocmVhZCBjb3VudDogR0VNTSBzaGFyZXMgU0lNRCB1bml0cyBhY3Jvc3MgaHlwZXJ0aHJlYWRzLAotLy8gc28gb25lIHRocmVhZCBwZXIgcGh5c2ljYWwgY29yZSBpcyBvcHRpbWFsLgorLy8gSG9ub3JzIEFDRU1VU0lDX0NQVV9USFJFQURTIGlmIHNldCAoPiAwKSBmb3IgY29udGFpbmVyL0NQVS1vbmx5IHR1bmluZy4KIHN0YXRpYyBpbnQgYmFja2VuZF9jcHVfbl90aHJlYWRzKHZvaWQpIHsKLSAgICBpbnQgbiA9IChpbnQpIHN0ZDo6dGhyZWFkOjpoYXJkd2FyZV9jb25jdXJyZW5jeSgpIC8gMjsKKyAgICBpZiAoY29uc3QgY2hhciAqIGVudiA9IHN0ZDo6Z2V0ZW52KCJBQ0VNVVNJQ19DUFVfVEhSRUFEUyIpKSB7CisgICAgICAgIGludCBwYXJzZWQgPSBzdGQ6OmF0b2koZW52KTsKKyAgICAgICAgaWYgKHBhcnNlZCA+IDApIHsKKyAgICAgICAgICAgIHJldHVybiBwYXJzZWQ7CisgICAgICAgIH0KKyAgICB9CisgICAgaW50IGh3ID0gKGludCkgc3RkOjp0aHJlYWQ6OmhhcmR3YXJlX2NvbmN1cnJlbmN5KCk7CisgICAgaW50IG4gID0gaHcgPiAyID8gaHcgLyAyIDogaHc7CiAgICAgcmV0dXJuIG4gPiAwID8gbiA6IDE7CiB9CiAKK3N0YXRpYyBib29sIGJhY2tlbmRfZW52X2ZsYWcoY29uc3QgY2hhciAqIG5hbWUpIHsKKyAgICBjb25zdCBjaGFyICogdiA9IHN0ZDo6Z2V0ZW52KG5hbWUpOworICAgIHJldHVybiB2ICYmIChzdHJjbXAodiwgIjEiKSA9PSAwIHx8IHN0cmNtcCh2LCAidHJ1ZSIpID09IDAgfHwgc3RyY21wKHYsICJUUlVFIikgPT0gMCB8fCBzdHJjbXAodiwgInllcyIpID09IDApOworfQorCiAvLyBTdGFuZGFsb25lIENQVSBiYWNrZW5kIHZpYSBSZWdpc3RyeSBBUEkgKERMLXNhZmUsIG5vIGdnbWwtY3B1LmggbmVlZGVkKS4KIC8vIFNldHMgdGhyZWFkIGNvdW50IHZpYSBwcm9jIGFkZHJlc3Mgc2luY2UgZ2dtbF9iYWNrZW5kX2NwdV9kZXZpY2VfaW5pdF9iYWNrZW5kCiAvLyBpZ25vcmVzIGl0cyBwYXJhbXMgc3RyaW5nIGFuZCBhbHdheXMgZGVmYXVsdHMgdG8gR0dNTF9ERUZBVUxUX05fVEhSRUFEUyAoNCkuCkBAIC0xMTYsNiArMTI3LDcgQEAgc3RhdGljIGJvb2wgYmFja2VuZF9zZXRfZGV2aWNlKGNvbnN0IGNoYXIgKiBuYW1lKSB7CiAKIC8vIEluaXRpYWxpemUgYmFja2VuZHM6IHRoZSBkZXZpY2UgbmFtZWQgYnkgLS1kZXZpY2Ugb3IgdGhlIGJlc3QgYXZhaWxhYmxlCiAvLyBvbmUgKENVREEsIE1ldGFsLCBWdWxrYW4uLi4pLCBrZWVwIENQVSBhcyBmYWxsYmFjay4KKy8vIEhvbm9ycyBBQ0VNVVNJQ19GT1JDRV9DUFU9MSB0byBydW4gQ1BVLW9ubHkgZXZlbiB3aGVuIGEgR1BVIGlzIHByZXNlbnQuCiAvLyBsYWJlbDogbG9nIHByZWZpeCwgZS5nLiAiRGlUIiwgIlZBRSIsICJMTSIKIC8vIFN1YnNlcXVlbnQgY2FsbHMgcmV1c2UgdGhlIHNhbWUgYmFja2VuZCAoc2luZ2xlIFZNTSBwb29sKS4KIHN0YXRpYyBCYWNrZW5kUGFpciBiYWNrZW5kX2luaXQoY29uc3QgY2hhciAqIGxhYmVsKSB7CkBAIC0xMjcsMjYgKzEzOSwzOCBAQCBzdGF0aWMgQmFja2VuZFBhaXIgYmFja2VuZF9pbml0KGNvbnN0IGNoYXIgKiBsYWJlbCkgewogICAgICAgICByZXR1cm4gZ19iYWNrZW5kX2NhY2hlOwogICAgIH0KIAotICAgIEJhY2tlbmRQYWlyIGJwID0ge307Ci0gICAgYnAuYmFja2VuZCAgICAgPSBnX2JhY2tlbmRfZGV2aWNlID8gZ2dtbF9iYWNrZW5kX2luaXRfYnlfbmFtZShnX2JhY2tlbmRfZGV2aWNlLCBudWxscHRyKSA6IGdnbWxfYmFja2VuZF9pbml0X2Jlc3QoKTsKLSAgICBpZiAoIWJwLmJhY2tlbmQpIHsKLSAgICAgICAgZnByaW50ZihzdGRlcnIsICJbTG9hZF0gRkFUQUw6IG5vIGJhY2tlbmQgYXZhaWxhYmxlXG4iKTsKLSAgICAgICAgZXhpdCgxKTsKLSAgICB9Ci0gICAgYm9vbCBiZXN0X2lzX2NwdSA9IChzdHJjbXAoZ2dtbF9iYWNrZW5kX25hbWUoYnAuYmFja2VuZCksICJDUFUiKSA9PSAwKTsKLSAgICBpbnQgIG5fdGhyZWFkcyAgID0gYmFja2VuZF9jcHVfbl90aHJlYWRzKCk7Ci0gICAgaWYgKGJlc3RfaXNfY3B1KSB7Ci0gICAgICAgIGdnbWxfYmFja2VuZF9mcmVlKGJwLmJhY2tlbmQpOworICAgIEJhY2tlbmRQYWlyIGJwICAgICAgICA9IHt9OworICAgIGNvbnN0IGludCAgIG5fdGhyZWFkcyA9IGJhY2tlbmRfY3B1X25fdGhyZWFkcygpOworICAgIGNvbnN0IGJvb2wgIGZvcmNlX2NwdSA9IGJhY2tlbmRfZW52X2ZsYWcoIkFDRU1VU0lDX0ZPUkNFX0NQVSIpOworCisgICAgaWYgKGZvcmNlX2NwdSkgeworICAgICAgICBmcHJpbnRmKHN0ZGVyciwgIltMb2FkXSAlczogQUNFTVVTSUNfRk9SQ0VfQ1BVPTEsIHVzaW5nIENQVSBiYWNrZW5kXG4iLCBsYWJlbCk7CiAgICAgICAgIGJwLmJhY2tlbmQgICAgID0gY3B1X2JhY2tlbmRfbmV3KG5fdGhyZWFkcyk7CiAgICAgICAgIGJwLmNwdV9iYWNrZW5kID0gYnAuYmFja2VuZDsKKyAgICAgICAgYnAuaGFzX2dwdSAgICAgPSBmYWxzZTsKICAgICB9IGVsc2UgewotICAgICAgICBicC5jcHVfYmFja2VuZCA9IGNwdV9iYWNrZW5kX25ldyhuX3RocmVhZHMpOworICAgICAgICBicC5iYWNrZW5kID0gZ19iYWNrZW5kX2RldmljZSA/IGdnbWxfYmFja2VuZF9pbml0X2J5X25hbWUoZ19iYWNrZW5kX2RldmljZSwgbnVsbHB0cikgOiBnZ21sX2JhY2tlbmRfaW5pdF9iZXN0KCk7CisgICAgICAgIGlmICghYnAuYmFja2VuZCkgeworICAgICAgICAgICAgZnByaW50ZihzdGRlcnIsICJbTG9hZF0gJXM6IEdQVS9wcmVmZXJyZWQgYmFja2VuZCB1bmF2YWlsYWJsZSwgZmFsbGluZyBiYWNrIHRvIENQVVxuIiwgbGFiZWwpOworICAgICAgICAgICAgYnAuYmFja2VuZCAgICAgPSBjcHVfYmFja2VuZF9uZXcobl90aHJlYWRzKTsKKyAgICAgICAgICAgIGJwLmNwdV9iYWNrZW5kID0gYnAuYmFja2VuZDsKKyAgICAgICAgICAgIGJwLmhhc19ncHUgICAgID0gZmFsc2U7CisgICAgICAgIH0gZWxzZSB7CisgICAgICAgICAgICBib29sIGJlc3RfaXNfY3B1ID0gKHN0cmNtcChnZ21sX2JhY2tlbmRfbmFtZShicC5iYWNrZW5kKSwgIkNQVSIpID09IDApOworICAgICAgICAgICAgaWYgKGJlc3RfaXNfY3B1KSB7CisgICAgICAgICAgICAgICAgZ2dtbF9iYWNrZW5kX2ZyZWUoYnAuYmFja2VuZCk7CisgICAgICAgICAgICAgICAgYnAuYmFja2VuZCAgICAgPSBjcHVfYmFja2VuZF9uZXcobl90aHJlYWRzKTsKKyAgICAgICAgICAgICAgICBicC5jcHVfYmFja2VuZCA9IGJwLmJhY2tlbmQ7CisgICAgICAgICAgICB9IGVsc2UgeworICAgICAgICAgICAgICAgIGJwLmNwdV9iYWNrZW5kID0gY3B1X2JhY2tlbmRfbmV3KG5fdGhyZWFkcyk7CisgICAgICAgICAgICB9CisgICAgICAgICAgICBicC5oYXNfZ3B1ID0gIWJlc3RfaXNfY3B1OworICAgICAgICB9CiAgICAgfQotICAgIGlmICghYnAuY3B1X2JhY2tlbmQpIHsKKyAgICBpZiAoIWJwLmJhY2tlbmQgfHwgIWJwLmNwdV9iYWNrZW5kKSB7CiAgICAgICAgIGZwcmludGYoc3RkZXJyLCAiW0xvYWRdIEZBVEFMOiBmYWlsZWQgdG8gaW5pdCBDUFUgYmFja2VuZFxuIik7CiAgICAgICAgIGV4aXQoMSk7CiAgICAgfQotICAgIGJwLmhhc19ncHUgPSAhYmVzdF9pc19jcHU7CiAgICAgZnByaW50ZihzdGRlcnIsICJbTG9hZF0gJXMgYmFja2VuZDogJXMgKENQVSB0aHJlYWRzOiAlZClcbiIsIGxhYmVsLCBnZ21sX2JhY2tlbmRfbmFtZShicC5iYWNrZW5kKSwgbl90aHJlYWRzKTsKIAogICAgIGdfYmFja2VuZF9jYWNoZSA9IGJwOwpkaWZmIC0tZ2l0IGEvc3JjL2NwcC9zcmMvZ2d1Zi13ZWlnaHRzLmggYi9zcmMvY3BwL3NyYy9nZ3VmLXdlaWdodHMuaAppbmRleCA2YWRjMmIwLi41OGJkMzM4IDEwMDY0NAotLS0gYS9zcmMvY3BwL3NyYy9nZ3VmLXdlaWdodHMuaAorKysgYi9zcmMvY3BwL3NyYy9nZ3VmLXdlaWdodHMuaApAQCAtMTA0LDE1ICsxMDQsMjMgQEAgc3RhdGljIGJvb2wgZ2ZfbG9hZChHR1VGTW9kZWwgKiBnZiwgY29uc3QgY2hhciAqIHBhdGgpIHsKICAgICAgICAgcmV0dXJuIGZhbHNlOwogICAgIH0KICAgICBzdHJ1Y3Qgc3RhdCBzYjsKLSAgICBmc3RhdChnZi0+ZmQsICZzYik7CisgICAgaWYgKGZzdGF0KGdmLT5mZCwgJnNiKSAhPSAwIHx8IHNiLnN0X3NpemUgPD0gMCkgeworICAgICAgICBjbG9zZShnZi0+ZmQpOworICAgICAgICBnZi0+ZmQgPSAtMTsKKyAgICAgICAgZnByaW50ZihzdGRlcnIsICJbR0dVRl0gRW1wdHkgb3IgdW5yZWFkYWJsZSBmaWxlICVzXG4iLCBwYXRoKTsKKyAgICAgICAgcmV0dXJuIGZhbHNlOworICAgIH0KICAgICBnZi0+ZmlsZV9zaXplID0gKHNpemVfdCkgc2Iuc3Rfc2l6ZTsKICAgICBnZi0+bWFwcGluZyAgID0gKHVpbnQ4X3QgKikgbW1hcChOVUxMLCBnZi0+ZmlsZV9zaXplLCBQUk9UX1JFQUQsIE1BUF9QUklWQVRFLCBnZi0+ZmQsIDApOwogICAgIGlmIChnZi0+bWFwcGluZyA9PSBNQVBfRkFJTEVEKSB7CiAgICAgICAgIGNsb3NlKGdmLT5mZCk7CisgICAgICAgIGdmLT5mZCAgICAgID0gLTE7CiAgICAgICAgIGdmLT5tYXBwaW5nID0gTlVMTDsKICAgICAgICAgZnByaW50ZihzdGRlcnIsICJbR0dVRl0gTW1hcCBmYWlsZWQgJXNcbiIsIHBhdGgpOwogICAgICAgICByZXR1cm4gZmFsc2U7CiAgICAgfQorICAgIC8vIEFkdmlzZSB0aGUga2VybmVsIHRvIHN0cmVhbSBwYWdlcyBzZXF1ZW50aWFsbHkgd2l0aG91dCBob2FyZGluZyBvbGQgY2FjaGUgb24gbG93LVJBTSBzeXN0ZW1zLgorICAgIG1hZHZpc2UoZ2YtPm1hcHBpbmcsIGdmLT5maWxlX3NpemUsIE1BRFZfU0VRVUVOVElBTCk7CiAjZW5kaWYKIAogICAgIC8vIFBhcnNlIEdHVUYgaGVhZGVyLCBjcmVhdGUgdGVuc29yIG1ldGFkYXRhIGNvbnRleHQKQEAgLTEzNCwxMCArMTQyLDE1IEBAIHN0YXRpYyBib29sIGdmX2xvYWQoR0dVRk1vZGVsICogZ2YsIGNvbnN0IGNoYXIgKiBwYXRoKSB7CiAgICAgLy8gY3VNZW1jcHlIdG9EQXN5bmMgd2hlbiB0aGUgYmFja2VuZCByZWFkcyBwYXN0IHRoZSBtbWFwLgogICAgIGZvciAoaW50NjRfdCBpID0gMDsgaSA8IG47IGkrKykgewogICAgICAgICBjb25zdCBjaGFyICogICAgICAgICB0bmFtZSA9IGdndWZfZ2V0X3RlbnNvcl9uYW1lKGdmLT5nZ3VmLCBpKTsKLSAgICAgICAgc3RydWN0IGdnbWxfdGVuc29yICogdCAgICAgPSBnZ21sX2dldF90ZW5zb3IoZ2YtPm1ldGEsIHRuYW1lKTsKLSAgICAgICAgc2l6ZV90ICAgICAgICAgICAgICAgdG9mZiAgPSBnZ3VmX2dldF90ZW5zb3Jfb2Zmc2V0KGdmLT5nZ3VmLCBpKTsKLSAgICAgICAgc2l6ZV90ICAgICAgICAgICAgICAgdHNpemUgPSBnZ21sX25ieXRlcyh0KTsKLSAgICAgICAgc2l6ZV90ICAgICAgICAgICAgICAgZW5kICAgPSBnZi0+ZGF0YV9vZmZzZXQgKyB0b2ZmICsgdHNpemU7CisgICAgICAgIHN0cnVjdCBnZ21sX3RlbnNvciAqIHQgICAgID0gdG5hbWUgPyBnZ21sX2dldF90ZW5zb3IoZ2YtPm1ldGEsIHRuYW1lKSA6IE5VTEw7CisgICAgICAgIGlmICghdCkgeworICAgICAgICAgICAgZnByaW50ZihzdGRlcnIsICJbR0dVRl0gRkFUQUw6IHRlbnNvciBtZXRhZGF0YSBtaXNzaW5nIGZvciBpbmRleCAlbGxkIGluICclcydcbiIsIChsb25nIGxvbmcpIGksIHBhdGgpOworICAgICAgICAgICAgZ2ZfY2xvc2UoZ2YpOworICAgICAgICAgICAgcmV0dXJuIGZhbHNlOworICAgICAgICB9CisgICAgICAgIHNpemVfdCB0b2ZmICA9IGdndWZfZ2V0X3RlbnNvcl9vZmZzZXQoZ2YtPmdndWYsIGkpOworICAgICAgICBzaXplX3QgdHNpemUgPSBnZ21sX25ieXRlcyh0KTsKKyAgICAgICAgc2l6ZV90IGVuZCAgID0gZ2YtPmRhdGFfb2Zmc2V0ICsgdG9mZiArIHRzaXplOwogICAgICAgICBpZiAoZW5kID4gZ2YtPmZpbGVfc2l6ZSkgewogICAgICAgICAgICAgZnByaW50ZihzdGRlcnIsCiAgICAgICAgICAgICAgICAgICAgICJbR0dVRl0gRkFUQUw6ICclcycgaXMgdHJ1bmNhdGVkIG9yIGNvcnJ1cHQuXG4iCmRpZmYgLS1naXQgYS9zcmMvY3BwL3NyYy93ZWlnaHQtY3R4LmggYi9zcmMvY3BwL3NyYy93ZWlnaHQtY3R4LmgKaW5kZXggZTQzZjU3My4uMjJjODJiZCAxMDA2NDQKLS0tIGEvc3JjL2NwcC9zcmMvd2VpZ2h0LWN0eC5oCisrKyBiL3NyYy9jcHAvc3JjL3dlaWdodC1jdHguaApAQCAtNTAsMTAgKzUwLDE5IEBAIHN0YXRpYyB2b2lkIHdjdHhfaW5pdChXZWlnaHRDdHggKiB3Y3R4LCBpbnQgbl90ZW5zb3JzKSB7CiAgICAgd2N0eC0+cGVuZGluZy5yZXNlcnZlKG5fdGVuc29ycyk7CiB9CiAKLXN0YXRpYyBib29sIHdjdHhfYWxsb2MoV2VpZ2h0Q3R4ICogd2N0eCwgZ2dtbF9iYWNrZW5kX3QgYmFja2VuZCkgeworc3RhdGljIGJvb2wgd2N0eF9hbGxvYyhXZWlnaHRDdHggKiB3Y3R4LCBnZ21sX2JhY2tlbmRfdCBiYWNrZW5kLCBnZ21sX2JhY2tlbmRfdCBmYWxsYmFja19iYWNrZW5kID0gTlVMTCkgewogICAgIHdjdHgtPmJ1ZmZlciA9IGdnbWxfYmFja2VuZF9hbGxvY19jdHhfdGVuc29ycyh3Y3R4LT5jdHgsIGJhY2tlbmQpOworICAgIGlmICghd2N0eC0+YnVmZmVyICYmIGZhbGxiYWNrX2JhY2tlbmQgJiYgZmFsbGJhY2tfYmFja2VuZCAhPSBiYWNrZW5kKSB7CisgICAgICAgIGZwcmludGYoc3RkZXJyLCAiW1dlaWdodEN0eF0gUHJpbWFyeSBiYWNrZW5kICglcykgYWxsb2NhdGlvbiBmYWlsZWQsIGZhbGxpbmcgYmFjayB0byAlc1xuIiwKKyAgICAgICAgICAgICAgICBnZ21sX2JhY2tlbmRfbmFtZShiYWNrZW5kKSwgZ2dtbF9iYWNrZW5kX25hbWUoZmFsbGJhY2tfYmFja2VuZCkpOworICAgICAgICB3Y3R4LT5idWZmZXIgPSBnZ21sX2JhY2tlbmRfYWxsb2NfY3R4X3RlbnNvcnMod2N0eC0+Y3R4LCBmYWxsYmFja19iYWNrZW5kKTsKKyAgICB9CiAgICAgaWYgKCF3Y3R4LT5idWZmZXIpIHsKICAgICAgICAgZnByaW50ZihzdGRlcnIsICJbV2VpZ2h0Q3R4XSBGQVRBTDogZmFpbGVkIHRvIGFsbG9jYXRlIGJhY2tlbmQgYnVmZmVyXG4iKTsKKyAgICAgICAgd2N0eC0+cGVuZGluZy5jbGVhcigpOworICAgICAgICB3Y3R4LT5wZW5kaW5nLnNocmlua190b19maXQoKTsKKyAgICAgICAgd2N0eC0+c3RhZ2luZy5jbGVhcigpOworICAgICAgICB3Y3R4LT5zdGFnaW5nLnNocmlua190b19maXQoKTsKICAgICAgICAgcmV0dXJuIGZhbHNlOwogICAgIH0KICAgICAvLyBNYXJrIGFzIHdlaWdodCBidWZmZXIgc28gZ2dtbF9iYWNrZW5kX3NjaGVkIGFzc2lnbnMgb3BzIHRvIHRoZSBjb3JyZWN0CkBAIC02Nyw3ICs3Niw5IEBAIHN0YXRpYyBib29sIHdjdHhfYWxsb2MoV2VpZ2h0Q3R4ICogd2N0eCwgZ2dtbF9iYWNrZW5kX3QgYmFja2VuZCkgewogICAgIGZwcmludGYoc3RkZXJyLCAiW1dlaWdodEN0eF0gTG9hZGVkICV6dSB0ZW5zb3JzLCAlLjFmIE1CIGludG8gYmFja2VuZFxuIiwgd2N0eC0+cGVuZGluZy5zaXplKCksCiAgICAgICAgICAgICAoZmxvYXQpIHRvdGFsIC8gKDEwMjQgKiAxMDI0KSk7CiAgICAgd2N0eC0+cGVuZGluZy5jbGVhcigpOworICAgIHdjdHgtPnBlbmRpbmcuc2hyaW5rX3RvX2ZpdCgpOwogICAgIHdjdHgtPnN0YWdpbmcuY2xlYXIoKTsKKyAgICB3Y3R4LT5zdGFnaW5nLnNocmlua190b19maXQoKTsKICAgICByZXR1cm4gdHJ1ZTsKIH0KIApkaWZmIC0tZ2l0IGEvc3JjL2NwcC90b29scy9hY2VtdXNpYy1hdWRpby5jcHAgYi9zcmMvY3BwL3Rvb2xzL2FjZW11c2ljLWF1ZGlvLmNwcAppbmRleCBkZDJhZGY2Li4zNWYxODU0IDEwMDY0NAotLS0gYS9zcmMvY3BwL3Rvb2xzL2FjZW11c2ljLWF1ZGlvLmNwcAorKysgYi9zcmMvY3BwL3Rvb2xzL2FjZW11c2ljLWF1ZGlvLmNwcApAQCAtMzMsNiArMzMsMTQgQEAgc3RydWN0IFRleHRDYWNoZSB7CiAgICAgc3RkOjpkZXF1ZTxzdGQ6OnBhaXI8c3RkOjp2ZWN0b3I8aW50MzJfdD4sIHN0ZDo6dmVjdG9yPGZsb2F0Pj4+IGVudHJpZXM7CiB9OwogCitzdGF0aWMgc2l6ZV90IHRleHRfY2FjaGVfbGltaXQoKSB7CisgICAgY29uc3QgY2hhciAqIGxvd19yYW0gPSBzdGQ6OmdldGVudigiQUNFTVVTSUNfTE9XX1JBTSIpOworICAgIGlmIChsb3dfcmFtICYmICghc3RyY21wKGxvd19yYW0sICIxIikgfHwgIXN0cmNtcChsb3dfcmFtLCAidHJ1ZSIpIHx8ICFzdHJjbXAobG93X3JhbSwgIlRSVUUiKSkpIHsKKyAgICAgICAgcmV0dXJuIDI7CisgICAgfQorICAgIHJldHVybiA4OworfQorCiBzdGF0aWMgY29uc3Qgc3RkOjp2ZWN0b3I8ZmxvYXQ+ICYgZW5jb2RlKERpdCAqICAgICAgICAgICAgICAgICAgICAgICAgZGl0LAogICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgICBjb25zdCBEaXRUb3dlciAmICAgICAgICAgICAgIHRvd2VyLAogICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgICBjb25zdCBnZ21sX2ZwMTZfdCAqICAgICAgICAgIHRhYmxlLApAQCAtNTAsNyArNTgsMTAgQEAgc3RhdGljIGNvbnN0IHN0ZDo6dmVjdG9yPGZsb2F0PiAmIGVuY29kZShEaXQgKiAgICAgICAgICAgICAgICAgICAgICAgIGRpdCwKICAgICB9CiAgICAgKmhpdCA9IGZhbHNlOwogICAgIGNhY2hlLmVudHJpZXMuZW1wbGFjZV9iYWNrKGlkcywgZGl0X2VuY29kZV90ZXh0KGRpdCwgdG93ZXIsIHRhYmxlLCBpZHMuZGF0YSgpLCAoaW50KSBpZHMuc2l6ZSgpKSk7Ci0gICAgaWYgKGNhY2hlLmVudHJpZXMuc2l6ZSgpID4gOCkgeworICAgIGNvbnN0IHNpemVfdCBsaW1pdCA9IHRleHRfY2FjaGVfbGltaXQoKTsKKyAgICB3aGlsZSAoY2FjaGUuZW50cmllcy5zaXplKCkgPiBsaW1pdCkgeworICAgICAgICBjYWNoZS5lbnRyaWVzLmZyb250KCkuc2Vjb25kLmNsZWFyKCk7CisgICAgICAgIGNhY2hlLmVudHJpZXMuZnJvbnQoKS5zZWNvbmQuc2hyaW5rX3RvX2ZpdCgpOwogICAgICAgICBjYWNoZS5lbnRyaWVzLnBvcF9mcm9udCgpOwogICAgIH0KICAgICByZXR1cm4gY2FjaGUuZW50cmllcy5iYWNrKCkuc2Vjb25kOwpAQCAtNzQsNiArODUsMTAgQEAgaW50IG1haW4oaW50IGFyZ2MsIGNoYXIgKiogYXJndikgewogICAgICAgICAgICAgcmV0dXJuIDE7CiAgICAgICAgIH0KICAgICB9CisgICAgaWYgKCFkaXRfcGF0aCB8fCAhZGVjb2Rlcl9wYXRoKSB7CisgICAgICAgIGZwcmludGYoc3RkZXJyLCAiVXNhZ2U6IGFjZW11c2ljLWF1ZGlvIC0tZGl0IDxkaXQuZ2d1Zj4gLS1kZWNvZGVyIDxhdWRpby1kZWNvZGVyLmdndWY+IFstLWRldmljZSBOQU1FXVxuIik7CisgICAgICAgIHJldHVybiAxOworICAgIH0KICAgICB1c2luZyBjbG9jayA9IHN0ZDo6Y2hyb25vOjpzdGVhZHlfY2xvY2s7CiAgICAgYXV0byBzaW5jZSAgPSBbXShjbG9jazo6dGltZV9wb2ludCBzdGFydCkgewogICAgICAgICByZXR1cm4gc3RkOjpjaHJvbm86OmR1cmF0aW9uPGRvdWJsZT4oY2xvY2s6Om5vdygpIC0gc3RhcnQpLmNvdW50KCk7CmRpZmYgLS1naXQgYS9zcmMvY3BwL3Rvb2xzL2FjZW11c2ljLWxtLmNwcCBiL3NyYy9jcHAvdG9vbHMvYWNlbXVzaWMtbG0uY3BwCmluZGV4IDRiYmZlMTUuLmVhMWYzMTUgMTAwNjQ0Ci0tLSBhL3NyYy9jcHAvdG9vbHMvYWNlbXVzaWMtbG0uY3BwCisrKyBiL3NyYy9jcHAvdG9vbHMvYWNlbXVzaWMtbG0uY3BwCkBAIC02NzgsMjkgKzY3OCw2NyBAQCBpbnQgbWFpbihpbnQgYXJnYywgY2hhciAqKiBhcmd2KSB7CiAjZW5kaWYKIAogICAgIHN0ZDo6c3RyaW5nIG1vZGVsX3BhdGgsIGRyYWZ0ZXJfcGF0aCwgbG9yYV9wYXRoOwotICAgIGJvb2wgICAgICAgIHZvY2FiX29ubHkgPSBmYWxzZTsKKyAgICBib29sICAgICAgICB2b2NhYl9vbmx5ICAgICAgID0gZmFsc2U7CisgICAgYm9vbCAgICAgICAgbG93X3JhbSAgICAgICAgICA9IGZhbHNlOworICAgIGJvb2wgICAgICAgIGV4cGxpY2l0X2NvbnRleHQgPSBmYWxzZTsKICAgICBmbG9hdCAgICAgICBleHBlY3RlZF9lcHNpbG9uID0gLTEuMGY7CiAgICAgaW50ICAgICAgICAgY29udGV4dCA9IDI0NTc2LCBncHVfbGF5ZXJzID0gOTk5LCB0aHJlYWRzID0gLTE7CisgICAgaWYgKGNvbnN0IGNoYXIgKiBlbnYgPSBzdGQ6OmdldGVudigiQUNFTVVTSUNfTE9XX1JBTSIpKSB7CisgICAgICAgIGxvd19yYW0gPSAoc3RkOjpzdHJjbXAoZW52LCAiMSIpID09IDAgfHwgc3RkOjpzdHJjbXAoZW52LCAidHJ1ZSIpID09IDAgfHwgc3RkOjpzdHJjbXAoZW52LCAiVFJVRSIpID09IDApOworICAgIH0KKyAgICBpZiAoY29uc3QgY2hhciAqIGVudiA9IHN0ZDo6Z2V0ZW52KCJBQ0VNVVNJQ19GT1JDRV9DUFUiKSkgeworICAgICAgICBpZiAoc3RkOjpzdHJjbXAoZW52LCAiMSIpID09IDAgfHwgc3RkOjpzdHJjbXAoZW52LCAidHJ1ZSIpID09IDAgfHwgc3RkOjpzdHJjbXAoZW52LCAiVFJVRSIpID09IDApIHsKKyAgICAgICAgICAgIGdwdV9sYXllcnMgPSAwOworICAgICAgICB9CisgICAgfQorICAgIGlmIChjb25zdCBjaGFyICogZW52ID0gc3RkOjpnZXRlbnYoIkFDRU1VU0lDX0NQVV9USFJFQURTIikpIHsKKyAgICAgICAgY29uc3QgaW50IHBhcnNlZCA9IHN0ZDo6YXRvaShlbnYpOworICAgICAgICBpZiAocGFyc2VkID4gMCkgeworICAgICAgICAgICAgdGhyZWFkcyA9IHBhcnNlZDsKKyAgICAgICAgfQorICAgIH0KICAgICBmb3IgKGludCBpID0gMTsgaSA8IGFyZ2M7IGkrKykgewogICAgICAgICBzdGQ6OnN0cmluZyB3b3JkID0gYXJndltpXTsKICAgICAgICAgaWYgKHdvcmQgPT0gIi0tdm9jYWItb25seSIpIHsKICAgICAgICAgICAgIHZvY2FiX29ubHkgPSB0cnVlOwotICAgICAgICB9IGVsc2UgaWYgKHdvcmQgPT0gIi0tbW9kZWwiKSB7CisgICAgICAgIH0gZWxzZSBpZiAod29yZCA9PSAiLS1sb3ctcmFtIikgeworICAgICAgICAgICAgbG93X3JhbSA9IHRydWU7CisgICAgICAgIH0gZWxzZSBpZiAod29yZCA9PSAiLS1tb2RlbCIgJiYgaSArIDEgPCBhcmdjKSB7CiAgICAgICAgICAgICBtb2RlbF9wYXRoID0gYXJndlsrK2ldOwogICAgICAgICB9IGVsc2UgaWYgKHdvcmQgPT0gIi0tbG9yYSIgJiYgaSArIDEgPCBhcmdjKSB7CiAgICAgICAgICAgICBsb3JhX3BhdGggPSBhcmd2WysraV07Ci0gICAgICAgIH0gZWxzZSBpZiAod29yZCA9PSAiLS1kcmFmdGVyIikgeworICAgICAgICB9IGVsc2UgaWYgKHdvcmQgPT0gIi0tZHJhZnRlciIgJiYgaSArIDEgPCBhcmdjKSB7CiAgICAgICAgICAgICBkcmFmdGVyX3BhdGggPSBhcmd2WysraV07Ci0gICAgICAgIH0gZWxzZSBpZiAod29yZCA9PSAiLS1leHBlY3Qtb3J0aG8tZXBzIikgeworICAgICAgICB9IGVsc2UgaWYgKHdvcmQgPT0gIi0tZXhwZWN0LW9ydGhvLWVwcyIgJiYgaSArIDEgPCBhcmdjKSB7CiAgICAgICAgICAgICBleHBlY3RlZF9lcHNpbG9uID0gc3RkOjpzdG9mKGFyZ3ZbKytpXSk7Ci0gICAgICAgIH0gZWxzZSBpZiAod29yZCA9PSAiLS1jb250ZXh0IikgewotICAgICAgICAgICAgY29udGV4dCA9IGF0b2koYXJndlsrK2ldKTsKLSAgICAgICAgfSBlbHNlIGlmICh3b3JkID09ICItLWdwdS1sYXllcnMiKSB7CisgICAgICAgIH0gZWxzZSBpZiAod29yZCA9PSAiLS1jb250ZXh0IiAmJiBpICsgMSA8IGFyZ2MpIHsKKyAgICAgICAgICAgIGNvbnRleHQgICAgICAgICAgPSBhdG9pKGFyZ3ZbKytpXSk7CisgICAgICAgICAgICBleHBsaWNpdF9jb250ZXh0ID0gdHJ1ZTsKKyAgICAgICAgfSBlbHNlIGlmICh3b3JkID09ICItLWdwdS1sYXllcnMiICYmIGkgKyAxIDwgYXJnYykgewogICAgICAgICAgICAgZ3B1X2xheWVycyA9IGF0b2koYXJndlsrK2ldKTsKLSAgICAgICAgfSBlbHNlIGlmICh3b3JkID09ICItLXRocmVhZHMiKSB7CisgICAgICAgIH0gZWxzZSBpZiAod29yZCA9PSAiLS10aHJlYWRzIiAmJiBpICsgMSA8IGFyZ2MpIHsKICAgICAgICAgICAgIHRocmVhZHMgPSBhdG9pKGFyZ3ZbKytpXSk7CiAgICAgICAgIH0KICAgICB9CisgICAgaWYgKG1vZGVsX3BhdGguZW1wdHkoKSkgeworICAgICAgICBmcHJpbnRmKHN0ZGVyciwgIlVzYWdlOiBhY2VtdXNpYy1sbSAtLW1vZGVsIDxsbS5nZ3VmPiBbLS1kcmFmdGVyIDxkLmdndWY+XSBbLS1jb250ZXh0IE5dIFstLWdwdS1sYXllcnMgTl0gWy0tdGhyZWFkcyBOXSBbLS1sb3ctcmFtXVxuIik7CisgICAgICAgIHJldHVybiAxOworICAgIH0KKyAgICBpZiAobG93X3JhbSkgeworICAgICAgICBpbnQgY2FwID0gMTAyNDA7CisgICAgICAgIGlmIChjb25zdCBjaGFyICogbWF4X2VudiA9IHN0ZDo6Z2V0ZW52KCJBQ0VNVVNJQ19NQVhfQ09OVEVYVCIpKSB7CisgICAgICAgICAgICBjb25zdCBpbnQgcGFyc2VkID0gc3RkOjphdG9pKG1heF9lbnYpOworICAgICAgICAgICAgaWYgKHBhcnNlZCA+IDApIHsKKyAgICAgICAgICAgICAgICBjYXAgPSBwYXJzZWQ7CisgICAgICAgICAgICB9CisgICAgICAgIH0KKyAgICAgICAgaWYgKCFleHBsaWNpdF9jb250ZXh0IHx8IGNvbnRleHQgPiBjYXApIHsKKyAgICAgICAgICAgIGZwcmludGYoc3RkZXJyLCAiW0xNXSBsb3ctUkFNIG1vZGUgZW5hYmxlZDogY29udGV4dD0lZCAoY2xhbXBlZCBmcm9tICVkKSwgYmF0Y2g9MTI4XG4iLCBjYXAsIGNvbnRleHQpOworICAgICAgICAgICAgY29udGV4dCA9IGNhcDsKKyAgICAgICAgfSBlbHNlIHsKKyAgICAgICAgICAgIGZwcmludGYoc3RkZXJyLCAiW0xNXSBsb3ctUkFNIG1vZGUgZW5hYmxlZDogY29udGV4dD0lZCwgYmF0Y2g9MTI4XG4iLCBjb250ZXh0KTsKKyAgICAgICAgfQorICAgIH0KICAgICAvLyBBIGRyYWZ0ZXIgbXVzdCBtYXRjaCB0aGUgdGFyZ2V0IGRlcHRoIGFuZCBpbmplY3Rpb24gZGVjbGFyZWQgaW4gaXRzIG1ldGFkYXRhLgogICAgIGJvb2wgb3J0aG8gPSBmYWxzZTsKICAgICBpZiAoZXhwZWN0ZWRfZXBzaWxvbiA+PSAwIHx8ICFkcmFmdGVyX3BhdGguZW1wdHkoKSkgewpAQCAtNzQ0LDYgKzc4Miw5IEBAIGludCBtYWluKGludCBhcmdjLCBjaGFyICoqIGFyZ3YpIHsKICAgICAgICAgdGhyZWFkcyA9IDE7CiAgICAgfQogICAgIEVuZ2luZSAgICAgICAgICAgICAgICAgICAgICAgICAgICAgZTsKKyAgICBpZiAobG93X3JhbSkgeworICAgICAgICBlLm5fYmF0Y2ggPSAxMjg7CisgICAgfQogICAgIC8vIFdpdGggYSBkcmFmdCBtb2RlbCwgbGxhbWEuY3BwJ3Mgb3duIGhlbHBlcnMgY3JlYXRlIGJvdGggbW9kZWxzIGFuZCBjb250ZXh0cyB3aXRoIHRoZQogICAgIC8vIHNldHRpbmdzIGl0cyBzcGVjdWxhdGlvbiBuZWVkcyAoc3RhdGUgc25hcHNob3RzIG9mIHRoZSByZWN1cnJlbnQgbGF5ZXJzIGFtb25nIHRoZW0pLgogICAgIGNvbW1vbl9wYXJhbXMgICAgICAgICAgICAgICAgICAgICAgcGFyYW1zOwpAQCAtODI4LDYgKzg2OSwxMiBAQCBpbnQgbWFpbihpbnQgYXJnYywgY2hhciAqKiBhcmd2KSB7CiAgICAgICAgIHJlcG9ydF9kZXZpY2VzKCk7CiAgICAgICAgIHJlcG9ydF9tb2RlbF9wYXJhbXMoInRhcmdldCIsIG1wYXJhbXMpOwogICAgICAgICBlLm1vZGVsID0gbGxhbWFfbW9kZWxfbG9hZF9mcm9tX2ZpbGUobW9kZWxfcGF0aC5jX3N0cigpLCBtcGFyYW1zKTsKKyAgICAgICAgaWYgKCFlLm1vZGVsICYmIGdwdV9sYXllcnMgIT0gMCkgeworICAgICAgICAgICAgZnByaW50ZihzdGRlcnIsICJbTE1dIEdQVSBtb2RlbCBsb2FkIGZhaWxlZCwgcmV0cnlpbmcgQ1BVLW9ubHkgKG5fZ3B1X2xheWVycz0wKS4uLlxuIik7CisgICAgICAgICAgICBncHVfbGF5ZXJzICAgICAgICAgICA9IDA7CisgICAgICAgICAgICBtcGFyYW1zLm5fZ3B1X2xheWVycyA9IDA7CisgICAgICAgICAgICBlLm1vZGVsICAgICAgICAgICAgICA9IGxsYW1hX21vZGVsX2xvYWRfZnJvbV9maWxlKG1vZGVsX3BhdGguY19zdHIoKSwgbXBhcmFtcyk7CisgICAgICAgIH0KICAgICAgICAgaWYgKCFlLm1vZGVsKSB7CiAgICAgICAgICAgICBmcHJpbnRmKHN0ZGVyciwgIltMTV0gRkFUQUw6IGNhbm5vdCBsb2FkICVzXG4iLCBtb2RlbF9wYXRoLmNfc3RyKCkpOwogICAgICAgICAgICAgcmV0dXJuIDE7CkBAIC04NDMsNiArODkwLDE2IEBAIGludCBtYWluKGludCBhcmdjLCBjaGFyICoqIGFyZ3YpIHsKICAgICAgICAgICAgIH0KICAgICAgICAgICAgIHJlcG9ydF9jb250ZXh0X3BhcmFtcygidGFyZ2V0IiwgY3BhcmFtcyk7CiAgICAgICAgICAgICBlLmNvbnRleHQgPSBsbGFtYV9pbml0X2Zyb21fbW9kZWwoZS5tb2RlbCwgY3BhcmFtcyk7CisgICAgICAgICAgICBpZiAoIWUuY29udGV4dCAmJiBncHVfbGF5ZXJzICE9IDApIHsKKyAgICAgICAgICAgICAgICBmcHJpbnRmKHN0ZGVyciwgIltMTV0gR1BVIGNvbnRleHQgY3JlYXRpb24gZmFpbGVkIChsaWtlbHkgbG93IFZSQU0pLCByZXRyeWluZyBDUFUtb25seS4uLlxuIik7CisgICAgICAgICAgICAgICAgbGxhbWFfbW9kZWxfZnJlZShlLm1vZGVsKTsKKyAgICAgICAgICAgICAgICBncHVfbGF5ZXJzICAgICAgICAgICA9IDA7CisgICAgICAgICAgICAgICAgbXBhcmFtcy5uX2dwdV9sYXllcnMgPSAwOworICAgICAgICAgICAgICAgIGUubW9kZWwgICAgICAgICAgICAgID0gbGxhbWFfbW9kZWxfbG9hZF9mcm9tX2ZpbGUobW9kZWxfcGF0aC5jX3N0cigpLCBtcGFyYW1zKTsKKyAgICAgICAgICAgICAgICBpZiAoZS5tb2RlbCkgeworICAgICAgICAgICAgICAgICAgICBlLmNvbnRleHQgPSBsbGFtYV9pbml0X2Zyb21fbW9kZWwoZS5tb2RlbCwgY3BhcmFtcyk7CisgICAgICAgICAgICAgICAgfQorICAgICAgICAgICAgfQogICAgICAgICAgICAgaWYgKCFlLmNvbnRleHQpIHsKICAgICAgICAgICAgICAgICBmcHJpbnRmKHN0ZGVyciwgIltMTV0gRkFUQUw6IGNhbm5vdCBjcmVhdGUgdGhlIGNvbnRleHRcbiIpOwogICAgICAgICAgICAgICAgIHJldHVybiAxOwo="
QUANTIZE_DIT_B64 = "IyEvdXNyL2Jpbi9lbnYgcHl0aG9uMwoiIiIKU2VsZWN0aXZlIFE4XzAgcXVhbnRpemVyIGZvciBBQ0UtTXVzaWMtVjEtRmxhc2ggZGl0LmdndWYuCgpDb252ZXJ0cyBPTkxZIGxhcmdlIDJEIHByb2plY3Rpb24gbWF0cmljZXMgKG1scC9hdHRuL2dkbiB3ZWlnaHRzIHdob3NlCmlubmVybW9zdCBkaW1lbnNpb24gaXMgZGl2aXNpYmxlIGJ5IDMyIGFuZCBlbGVtZW50IGNvdW50ID49IDY1NTM2KSB0byBROF8wLAprZWVwaW5nIGVtYmVkZGluZ3MsIG5vcm1zLCBiaWFzZXMsIGFuZCBzbWFsbCBwcm9qZWN0aW9ucyBleGFjdCAoRjE2L0YzMikuCgpUeXBpY2FsIHJlc3VsdDogRGlUIGZpbGUgfjUuNiBHQiAtPiB+My41IEdCLCBsb2FkZWQgd2VpZ2h0cyB+NC42OCBHQiAtPiB+Mi41NSBHQi4KIiIiCgppbXBvcnQgYXJncGFyc2UKZnJvbSBwYXRobGliIGltcG9ydCBQYXRoCmltcG9ydCBudW1weSBhcyBucAppbXBvcnQgZ2d1ZgoKUFJPSl9LRVlXT1JEUyA9ICgiLm1scC5nYXRlIiwgIi5tbHAudXAiLCAiLm1scC5kb3duIiwgIi5hdHRuLnEiLCAiLmF0dG4uayIsICIuYXR0bi52IiwgIi5hdHRuLm8iLCAiLmdkbi5xa3YiLCAiLmdkbi56IiwgIi5nZG4uYSIsICIuZ2RuLmIiLCAiLmdkbi5vdXQiKQpLRUVQX0tFWVdPUkRTID0gKCJlbWJlZCIsICJub3JtIiwgImJpYXMiLCAidF9lbWJlZCIsICJmbG93X2hlYWQiLCAicHJval9pbiIsICJ0YXJnZXRfcHJvaiIsICJzcmNfcHJvaiIsICJwcm9tcHRfcHJvaiIsICJseXJpY19wcm9qIikKCgpkZWYgc2hvdWxkX3F1YW50aXplKG5hbWU6IHN0ciwgYXJyOiBucC5uZGFycmF5KSAtPiBib29sOgogICAgaWYgYXJyLm5kaW0gIT0gMjoKICAgICAgICByZXR1cm4gRmFsc2UKICAgIGlmIGFueShrIGluIG5hbWUgZm9yIGsgaW4gS0VFUF9LRVlXT1JEUyk6CiAgICAgICAgcmV0dXJuIEZhbHNlCiAgICBpZiBub3QgYW55KGsgaW4gbmFtZSBmb3IgayBpbiBQUk9KX0tFWVdPUkRTKToKICAgICAgICByZXR1cm4gRmFsc2UKICAgIGlmIGFyci5zaGFwZVstMV0gJSAzMiAhPSAwOgogICAgICAgIHJldHVybiBGYWxzZQogICAgaWYgYXJyLnNpemUgPCA2NTUzNjoKICAgICAgICByZXR1cm4gRmFsc2UKICAgIHJldHVybiBUcnVlCgoKZGVmIHF1YW50aXplX2RpdChzcmM6IFBhdGgsIGRzdDogUGF0aCkgLT4gTm9uZToKICAgIHJlYWRlciA9IGdndWYuR0dVRlJlYWRlcihzdHIoc3JjKSkKICAgIGFyY2hfZmllbGQgPSByZWFkZXIuZ2V0X2ZpZWxkKCJnZW5lcmFsLmFyY2hpdGVjdHVyZSIpCiAgICBhcmNoID0gc3RyKGJ5dGVzKGFyY2hfZmllbGQucGFydHNbLTFdKSwgInV0Zi04IikgaWYgYXJjaF9maWVsZCBlbHNlICJhY2UtbXVzaWMtZmxhc2gtZGl0IgoKICAgIHdyaXRlciA9IGdndWYuR0dVRldyaXRlcihzdHIoZHN0KSwgYXJjaCkKCiAgICAjIENvcHkgS1YgbWV0YWRhdGEgdmVyYmF0aW0KICAgIGZvciBmaWVsZCBpbiByZWFkZXIuZmllbGRzLnZhbHVlcygpOgogICAgICAgIGlmIGZpZWxkLm5hbWUgaW4gKCJHR1VGLnZlcnNpb24iLCAiR0dVRi50ZW5zb3JfY291bnQiLCAiR0dVRi5rdl9jb3VudCIsICJnZW5lcmFsLmFyY2hpdGVjdHVyZSIpOgogICAgICAgICAgICBjb250aW51ZQogICAgICAgIHQgPSBmaWVsZC50eXBlc1swXQogICAgICAgIGlmIHQgPT0gZ2d1Zi5HR1VGVmFsdWVUeXBlLlNUUklORzoKICAgICAgICAgICAgd3JpdGVyLmFkZF9zdHJpbmcoZmllbGQubmFtZSwgc3RyKGJ5dGVzKGZpZWxkLnBhcnRzWy0xXSksICJ1dGYtOCIpKQogICAgICAgIGVsaWYgdCA9PSBnZ3VmLkdHVUZWYWx1ZVR5cGUuVUlOVDMyOgogICAgICAgICAgICB3cml0ZXIuYWRkX3VpbnQzMihmaWVsZC5uYW1lLCBpbnQoZmllbGQucGFydHNbLTFdWzBdKSkKICAgICAgICBlbGlmIHQgPT0gZ2d1Zi5HR1VGVmFsdWVUeXBlLklOVDMyOgogICAgICAgICAgICB3cml0ZXIuYWRkX2ludDMyKGZpZWxkLm5hbWUsIGludChmaWVsZC5wYXJ0c1stMV1bMF0pKQogICAgICAgIGVsaWYgdCA9PSBnZ3VmLkdHVUZWYWx1ZVR5cGUuRkxPQVQzMjoKICAgICAgICAgICAgd3JpdGVyLmFkZF9mbG9hdDMyKGZpZWxkLm5hbWUsIGZsb2F0KGZpZWxkLnBhcnRzWy0xXVswXSkpCiAgICAgICAgZWxpZiB0ID09IGdndWYuR0dVRlZhbHVlVHlwZS5CT09MOgogICAgICAgICAgICB3cml0ZXIuYWRkX2Jvb2woZmllbGQubmFtZSwgYm9vbChmaWVsZC5wYXJ0c1stMV1bMF0pKQoKICAgIHFfY291bnQgPSAwCiAgICBrZWVwX2NvdW50ID0gMAogICAgcV9ieXRlc19iZWZvcmUgPSAwCiAgICBxX2J5dGVzX2FmdGVyID0gMAoKICAgIGZvciB0ZW5zb3IgaW4gcmVhZGVyLnRlbnNvcnM6CiAgICAgICAgYXJyID0gbnAuYXJyYXkodGVuc29yLmRhdGEpCiAgICAgICAgaWYgdGVuc29yLnRlbnNvcl90eXBlIGluIChnZ3VmLkdHTUxRdWFudGl6YXRpb25UeXBlLkYxNiwgZ2d1Zi5HR01MUXVhbnRpemF0aW9uVHlwZS5CRjE2LCBnZ3VmLkdHTUxRdWFudGl6YXRpb25UeXBlLkYzMik6CiAgICAgICAgICAgIGlmIHNob3VsZF9xdWFudGl6ZSh0ZW5zb3IubmFtZSwgYXJyKToKICAgICAgICAgICAgICAgIGYzMiA9IGFyci5hc3R5cGUobnAuZmxvYXQzMikKICAgICAgICAgICAgICAgIHFfYXJyID0gZ2d1Zi5xdWFudHMucXVhbnRpemUoZjMyLCBnZ3VmLkdHTUxRdWFudGl6YXRpb25UeXBlLlE4XzApCiAgICAgICAgICAgICAgICB3cml0ZXIuYWRkX3RlbnNvcih0ZW5zb3IubmFtZSwgcV9hcnIsIHJhd19kdHlwZT1nZ3VmLkdHTUxRdWFudGl6YXRpb25UeXBlLlE4XzApCiAgICAgICAgICAgICAgICBxX2NvdW50ICs9IDEKICAgICAgICAgICAgICAgIHFfYnl0ZXNfYmVmb3JlICs9IGFyci5uYnl0ZXMKICAgICAgICAgICAgICAgIHFfYnl0ZXNfYWZ0ZXIgKz0gcV9hcnIubmJ5dGVzCiAgICAgICAgICAgICAgICBjb250aW51ZQogICAgICAgIHdyaXRlci5hZGRfdGVuc29yKHRlbnNvci5uYW1lLCBhcnIsIHJhd19kdHlwZT10ZW5zb3IudGVuc29yX3R5cGUpCiAgICAgICAga2VlcF9jb3VudCArPSAxCgogICAgd3JpdGVyLndyaXRlX2hlYWRlcl90b19maWxlKCkKICAgIHdyaXRlci53cml0ZV9rdl9kYXRhX3RvX2ZpbGUoKQogICAgd3JpdGVyLndyaXRlX3RlbnNvcnNfdG9fZmlsZSgpCiAgICB3cml0ZXIuY2xvc2UoKQoKICAgIHByaW50KAogICAgICAgIGYiU2VsZWN0aXZlIFE4XzAgY29tcGxldGU6IHtxX2NvdW50fSBtYXRyaWNlcyBxdWFudGl6ZWQgIgogICAgICAgIGYiKHtxX2J5dGVzX2JlZm9yZSAvIDFlOTouMmZ9IEdCIC0+IHtxX2J5dGVzX2FmdGVyIC8gMWU5Oi4yZn0gR0IpLCAiCiAgICAgICAgZiJ7a2VlcF9jb3VudH0gdGVuc29ycyBrZXB0IGV4YWN0LiIKICAgICkKCgpkZWYgbWFpbigpIC0+IE5vbmU6CiAgICBwYXJzZXIgPSBhcmdwYXJzZS5Bcmd1bWVudFBhcnNlcigpCiAgICBwYXJzZXIuYWRkX2FyZ3VtZW50KCJzcmMiLCB0eXBlPVBhdGgpCiAgICBwYXJzZXIuYWRkX2FyZ3VtZW50KCJkc3QiLCB0eXBlPVBhdGgpCiAgICBhcmdzID0gcGFyc2VyLnBhcnNlX2FyZ3MoKQogICAgcXVhbnRpemVfZGl0KGFyZ3Muc3JjLCBhcmdzLmRzdCkKCgppZiBfX25hbWVfXyA9PSAiX19tYWluX18iOgogICAgbWFpbigpCg=="


def run(cmd: str, cwd: str | None = None, env: dict | None = None) -> None:
    print(f">>> {cmd}", flush=True)
    subprocess.run(cmd, shell=True, check=True, cwd=cwd, env=env)


def is_valid_file(path: str, min_bytes: int = 1024) -> bool:
    return os.path.isfile(path) and os.path.getsize(path) >= min_bytes


def ensure_symlink(target: str, link_path: str) -> None:
    if os.path.islink(link_path):
        if os.path.exists(link_path) and os.path.realpath(link_path) == os.path.realpath(target):
            return
        os.unlink(link_path)
    elif os.path.exists(link_path):
        return
    os.symlink(target, link_path)


def ensure_ffmpeg(env: dict) -> None:
    if shutil.which("ffmpeg"):
        return
    print("Installing ffmpeg for MP3/M4A/Opus audio export...", flush=True)
    subprocess.run(
        "apt-get update -qq && apt-get install -y -qq ffmpeg",
        shell=True,
        check=False,
        env=env,
    )


def install_acemusic_cli() -> None:
    bin_dir = os.path.expanduser("~/.local/bin")
    os.makedirs(bin_dir, exist_ok=True)
    target = os.path.join(bin_dir, "acemusic")
    if os.path.exists(target):
        return
    run(
        "curl -fsSL -o /tmp/acemusic.tar.gz "
        "https://github.com/ACE-Music/ACE-Music-V1-Flash/releases/latest/download/acemusic-linux-x86_64.tar.gz "
        "&& tar -xzf /tmp/acemusic.tar.gz -C /tmp "
        f"&& install -m 755 /tmp/acemusic {target} || true"
    )
    if not os.path.exists(target):
        subprocess.run(
            "curl -fsSL https://github.com/ACE-Music/ACE-Music-V1-Flash/releases/latest/download/install.sh | sh",
            shell=True,
            check=False,
        )


def patch_skip_warmup(repo_dir: str) -> bool:
    engine_py = os.path.join(repo_dir, "acemusic", "engine.py")
    with open(engine_py, "r", encoding="utf-8") as ef:
        etxt = ef.read()
    if "ACEMUSIC_SKIP_WARMUP" in etxt:
        print("engine.py already patched to honor ACEMUSIC_SKIP_WARMUP.", flush=True)
        return True
    pattern = re.compile(
        r"^(?P<indent>[ \t]+)self\.pipeline\.run\(warm\)\s*\n(?P=indent)self\.check_warmup\(warm\)",
        re.MULTILINE,
    )
    match = pattern.search(etxt)
    if not match:
        print("WARNING: Could not match warmup block in engine.py; CPU warmup may run slowly!", flush=True)
        return False
    ind = match.group("indent")
    replacement = (
        f"{ind}if os.environ.get('ACEMUSIC_SKIP_WARMUP') == '1':\n"
        f"{ind}    log.info('skipping startup warmup song (ACEMUSIC_SKIP_WARMUP=1)')\n"
        f"{ind}else:\n"
        f"{ind}    self.pipeline.run(warm)\n"
        f"{ind}    self.check_warmup(warm)"
    )
    with open(engine_py, "w", encoding="utf-8") as ef:
        ef.write(etxt[:match.start()] + replacement + etxt[match.end():])
    print("Patched engine.py to skip slow CPU warmup song (ready in seconds!).", flush=True)
    return True


def dump_log_tail(path: str = "/tmp/acemusic.log", chars: int = 8000) -> None:
    try:
        with open(path, "r", encoding="utf-8", errors="replace") as lf:
            print(lf.read()[-chars:], flush=True)
    except OSError as exc:
        print(f"(Could not read {path}: {exc})", flush=True)


def main() -> None:
    os.makedirs(MODELS_DIR, exist_ok=True)
    os.makedirs(SONGS_DIR, exist_ok=True)
    os.makedirs(GGUF_DIR, exist_ok=True)

    env = os.environ.copy()
    env["PATH"] = f"{os.path.expanduser('~/.local/bin')}:{env.get('PATH', '')}"
    env["ACEMUSIC_ALLOWED_HOSTS"] = "*"

    print(f"=== ACE Music V1 Flash Kaggle Server (MODE={MODE}, Q8_0 + Staged + AB3) ===", flush=True)
    run("free -h && nproc", env=env)
    ensure_ffmpeg(env)

    # 1. Install acemusic CLI binary
    install_acemusic_cli()

    # 2. Clone repo & apply CPU / low-RAM C++ patch
    if not os.path.isdir(REPO_DIR):
        run(f"git clone --depth=1 https://github.com/ACE-Music/ACE-Music-V1-Flash.git {REPO_DIR}", env=env)
    patch_path = "/tmp/low_ram_cpu.patch"
    with open(patch_path, "wb") as pf:
        pf.write(base64.b64decode(LOW_RAM_PATCH_B64))
    res = subprocess.run(f"git apply --check {patch_path}", shell=True, cwd=REPO_DIR, capture_output=True)
    if res.returncode == 0:
        run(f"git apply {patch_path}", cwd=REPO_DIR, env=env)
        print("Applied low_ram_cpu.patch successfully!", flush=True)
    else:
        print("Patch already applied or skipped.", flush=True)

    # 3. Install all base Python deps from pyproject.toml (CPU-only safe, no CUDA bloat)
    run(
        "pip install -q --no-deps -e . && "
        "pip install -q numpy scipy pyyaml soundfile tinytag loguru transformers safetensors "
        "'py3langid>=0.3,<0.4' huggingface_hub sentencepiece gguf",
        cwd=REPO_DIR,
        env=env,
    )
    env["ACEMUSIC_PYTHON"] = sys.executable

    # In GPU mode, verify PyTorch + CUDA are usable; otherwise fall back cleanly to CPU C++ backend
    effective_mode = MODE
    if effective_mode == "gpu":
        chk = subprocess.run(
            [sys.executable, "-c", "import torch; print(torch.cuda.is_available())"],
            capture_output=True,
            text=True,
        )
        if chk.returncode != 0 or chk.stdout.strip() != "True":
            print("WARNING: GPU requested but CUDA PyTorch is unavailable; falling back to CPU staged mode.", flush=True)
            effective_mode = "cpu"

    nproc = max(1, os.cpu_count() or 2)

    # 4. Build patched C++ workers (required for CPU mode; optional fallback for GPU)
    if effective_mode == "cpu":
        cmake_flags = "-DLLAMA_BUILD_TOOLS=ON -DCMAKE_BUILD_TYPE=Release"
        run(f"cmake -S src/cpp -B src/cpp/build {cmake_flags}", cwd=REPO_DIR, env=env)
        run(
            f"cmake --build src/cpp/build -j{nproc} --target acemusic-lm acemusic-audio llama-quantize",
            cwd=REPO_DIR,
            env=env,
        )
        env["ACEMUSIC_CPP_DIR"] = BUILD_DIR
        env["LD_LIBRARY_PATH"] = f"{BUILD_DIR}/bin:{BUILD_DIR}:{env.get('LD_LIBRARY_PATH', '')}"
        run(f"ls -lh {BUILD_DIR}/acemusic-lm {BUILD_DIR}/acemusic-audio {BUILD_DIR}/bin/ 2>&1 || true", env=env)
        run(f"ldd {BUILD_DIR}/acemusic-lm {BUILD_DIR}/acemusic-audio 2>&1 | grep -E 'not found|=>' | head -n 40 || true", env=env)
        run("python3 -c 'import acemusic.engine, acemusic.backend.cpp.worker; print(\"Python worker imports OK!\")'", cwd=REPO_DIR, env=env)

    # 5. Configure CPU low-RAM staged mode (Q8_0 LM) vs GPU mode
    server_args = [
        "acemusic",
        "serve",
        "--models", MODELS_DIR,
        "--out", SONGS_DIR,
        "--port", PORT,
    ]
    if effective_mode == "cpu":
        env["ACEMUSIC_FORCE_CPU"] = "1"
        env["ACEMUSIC_LOW_RAM"] = "1"
        env["ACEMUSIC_LOOP_DEPTH"] = "1"
        env["ACEMUSIC_MAX_CONTEXT"] = "10240"
        env["OMP_WAIT_POLICY"] = "PASSIVE"
        env["OMP_NUM_THREADS"] = str(nproc)
        env["MKL_NUM_THREADS"] = str(nproc)
        env["OPENBLAS_NUM_THREADS"] = str(nproc)
        env["NUMEXPR_NUM_THREADS"] = str(nproc)
        env["ACEMUSIC_CPU_THREADS"] = str(nproc)
        server_args.extend([
            "--backend", "cpp",
            "--staged",
            "--bits", "8",
            "--loop-depth", "1",
            "--draft-text", "0",
            "--draft-music", "0",
            "--fixed-window",
        ])
        print(
            f"CPU-only staged Q8_0 mode ACTIVE (all_cores={nproc}, loop=1, no-drafter, "
            f"context=10240 [supports up to ~5-6m], batch=128, OMP/BLAS threads={nproc}, PASSIVE).",
            flush=True,
        )
    else:
        print(f"GPU mode ACTIVE (CUDA PyTorch verified, host_cores={nproc}).", flush=True)

    # 6. Install cloudflared
    if not is_valid_file("/tmp/cloudflared", 1_000_000):
        run(
            "curl -fsSL -o /tmp/cloudflared "
            "https://github.com/cloudflare/cloudflared/releases/latest/download/cloudflared-linux-amd64 "
            "&& chmod +x /tmp/cloudflared",
            env=env,
        )

    # 7. Reuse cached GGUFs from an attached Kaggle Dataset if present
    if effective_mode == "cpu":
        for cand in glob.glob("/kaggle/input/*/gguf"):
            if (
                is_valid_file(os.path.join(cand, "lm-Q8_0.gguf"), 100_000_000)
                and is_valid_file(os.path.join(cand, "dit.gguf"), 100_000_000)
                and is_valid_file(os.path.join(cand, "decoder.gguf"), 50_000_000)
            ):
                print(f"Found cached GGUF dataset at {cand}; reusing without re-downloading!", flush=True)
                for fname in ("lm-Q8_0.gguf", "dit.gguf", "decoder.gguf"):
                    ensure_symlink(os.path.join(cand, fname), os.path.join(GGUF_DIR, fname))
                break

    # Check if raw Hugging Face model folders exist (required for BOTH GPU mode and CPU tokenizer/conversion)
    def has_hf_models() -> bool:
        return all(
            is_valid_file(os.path.join(MODELS_DIR, sub, "config.json"), 10)
            for sub in ("lm", "dit", "decoder")
        )

    lm_gguf_q8 = os.path.join(GGUF_DIR, "lm-Q8_0.gguf")
    dit_gguf = os.path.join(GGUF_DIR, "dit.gguf")
    dec_gguf = os.path.join(GGUF_DIR, "decoder.gguf")
    need_gguf = effective_mode == "cpu" and not (
        is_valid_file(lm_gguf_q8, 100_000_000)
        and is_valid_file(dit_gguf, 100_000_000)
        and is_valid_file(dec_gguf, 50_000_000)
    )

    if not has_hf_models() and (effective_mode == "gpu" or need_gguf):
        print("Downloading ACE-Music-V1-Flash weights from Hugging Face...", flush=True)
        from huggingface_hub import snapshot_download
        snapshot_download(
            "ACE-Music/ACE-Music-V1-Flash",
            local_dir=MODELS_DIR,
            allow_patterns=["lm/*", "dit/*", "decoder/*"],
        )

    if need_gguf:
        llama_src = os.path.join(BUILD_DIR, "_deps", "llama-src")
        q_matches = sorted(glob.glob(os.path.join(BUILD_DIR, "**", "llama-quantize"), recursive=True))
        if not q_matches:
            raise FileNotFoundError(f"Could not find llama-quantize anywhere under {BUILD_DIR}")
        quantize = q_matches[0]
        print(f"Using llama-quantize at: {quantize}", flush=True)

        # LM -> Q8_0 (high quality, much smaller than F16)
        run(f"python3 {llama_src}/convert_hf_to_gguf.py {MODELS_DIR}/lm --outfile /tmp/lm-24.gguf --outtype f16", cwd=REPO_DIR, env=env)
        run(f"python3 src/cpp/convert/convert_lm.py --gguf /tmp/lm-24.gguf --lm {MODELS_DIR}/lm --out /tmp/lm.gguf", cwd=REPO_DIR, env=env)
        run(f"{quantize} /tmp/lm.gguf {lm_gguf_q8} Q8_0 && rm -f /tmp/lm-24.gguf /tmp/lm.gguf", cwd=REPO_DIR, env=env)

        # DiT -> F16 -> Selective Q8_0 (only big projection matrices; embeddings/norms/biases kept exact)
        dit_f16 = "/tmp/dit-f16.gguf"
        run(f"python3 src/cpp/convert/convert_dit.py --dit {MODELS_DIR}/dit --out {dit_f16}", cwd=REPO_DIR, env=env)
        qscript_path = "/tmp/quantize_dit_q8.py"
        with open(qscript_path, "wb") as qf:
            qf.write(base64.b64decode(QUANTIZE_DIT_B64))
        run(f"python3 {qscript_path} {dit_f16} {dit_gguf} && rm -f {dit_f16}", cwd=REPO_DIR, env=env)

        # Audio decoder -> F16
        run(f"python3 src/cpp/convert/convert_audio_decoder.py --decoder {MODELS_DIR}/decoder --out {dec_gguf} --f16", cwd=REPO_DIR, env=env)

    # Ensure lm.gguf exists (audio worker reads tokenizer vocabulary from it; --bits 8 loads lm-Q8_0.gguf)
    lm_gguf_link = os.path.join(GGUF_DIR, "lm.gguf")
    if effective_mode == "cpu" and is_valid_file(lm_gguf_q8, 100_000_000):
        ensure_symlink(lm_gguf_q8, lm_gguf_link)
        print(f"Ensured symlink {lm_gguf_link} -> {lm_gguf_q8} for audio worker tokenizer.", flush=True)

    # Skip slow 35s warmup song on CPU-only hosts so /api/info flips to 'ready' in seconds.
    if effective_mode == "cpu":
        patch_skip_warmup(REPO_DIR)
        env["ACEMUSIC_SKIP_WARMUP"] = "1"

    # 8. Start acemusic HTTP API server (stream log cleanly if warmup fails)
    log_file = open("/tmp/acemusic.log", "w", encoding="utf-8")
    proc = subprocess.Popen(server_args, env=env, stdout=log_file, stderr=subprocess.STDOUT)

    print("Waiting for acemusic service to report readiness='ready'...", flush=True)
    ready = False
    for attempt in range(180):
        if proc.poll() is not None:
            print("ERROR: acemusic exited early. Full log tail:", flush=True)
            dump_log_tail()
            sys.exit(1)
        try:
            with urllib.request.urlopen(f"http://127.0.0.1:{PORT}/api/info", timeout=3) as resp:
                info = json.loads(resp.read().decode("utf-8", "replace"))
                readiness = info.get("readiness", "")
                if readiness == "ready":
                    backend_desc = (
                        f"{info.get('lm_backend') or 'staged-cpp'} / {info.get('audio_backend') or 'staged-cpp'}"
                    )
                    print(f"READY! acemusic API is live on port {PORT} ({backend_desc}).", flush=True)
                    ready = True
                    break
                if readiness == "failed":
                    print(f"ERROR: acemusic warmup FAILED! /api/info={info}", flush=True)
                    dump_log_tail()
                    proc.terminate()
                    sys.exit(1)
                if attempt % 6 == 0:
                    print(f"  still starting... readiness={readiness!r} ({attempt * 5}s elapsed)", flush=True)
        except Exception:
            pass
        time.sleep(5)

    if not ready:
        print("ERROR: Timed out waiting for acemusic readiness='ready' (900s). Log tail:", flush=True)
        dump_log_tail()
        proc.terminate()
        sys.exit(1)

    # 9. Open free Cloudflare HTTPS Tunnel and monitor both tunnel + server liveness
    tunnel = subprocess.Popen(
        [
            "/tmp/cloudflared",
            "tunnel",
            "--url", f"http://127.0.0.1:{PORT}",
            "--http-host-header", f"127.0.0.1:{PORT}",
        ],
        stdout=subprocess.PIPE,
        stderr=subprocess.STDOUT,
        text=True,
    )

    def stream_tunnel() -> None:
        assert tunnel.stdout is not None
        for line in tunnel.stdout:
            print(line, end="", flush=True)

    t_reader = threading.Thread(target=stream_tunnel, daemon=True)
    t_reader.start()

    try:
        while True:
            if proc.poll() is not None:
                print(f"ERROR: acemusic server exited unexpectedly (code={proc.returncode}). Log tail:", flush=True)
                dump_log_tail()
                tunnel.terminate()
                sys.exit(1)
            if tunnel.poll() is not None:
                print(f"WARNING: cloudflared exited (code={tunnel.returncode}). Restarting tunnel...", flush=True)
                tunnel = subprocess.Popen(
                    [
                        "/tmp/cloudflared",
                        "tunnel",
                        "--url", f"http://127.0.0.1:{PORT}",
                        "--http-host-header", f"127.0.0.1:{PORT}",
                    ],
                    stdout=subprocess.PIPE,
                    stderr=subprocess.STDOUT,
                    text=True,
                )
                t_reader = threading.Thread(target=stream_tunnel, daemon=True)
                t_reader.start()
            time.sleep(5)
    except KeyboardInterrupt:
        tunnel.terminate()
        proc.terminate()


if __name__ == "__main__":
    main()
