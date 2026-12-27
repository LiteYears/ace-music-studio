"""
Serverless ACE-Music-V1-Flash proxy hosted on Modal (scales to zero when idle).

Usage:
  pip install modal
  modal setup
  modal deploy modal_server.py

Copy the printed *.modal.run HTTPS URL into the ACE Music Studio Android app.
Optional auth: create a Modal secret named "acemusic-token" with key API_TOKEN
and enter the same token in the Android app's Connect tab.
"""

import os
import subprocess
import time
import urllib.request
import modal

APP_NAME = "ace-music-flash"
PORT = 23765

app = modal.App(APP_NAME)
models_vol = modal.Volume.from_name("ace-music-models", create_if_missing=True)
songs_vol = modal.Volume.from_name("ace-music-songs", create_if_missing=True)

image = (
    modal.Image.debian_slim(python_version="3.12")
    .apt_install("curl", "git", "ffmpeg", "ca-certificates", "gcc")
    .run_commands(
        "curl -fsSL https://github.com/ACE-Music/ACE-Music-V1-Flash/releases/latest/download/install.sh | sh",
    )
    .env({"PATH": "/root/.local/bin:/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin"})
)


def wait_for_service(url: str, timeout_s: int = 300) -> None:
    deadline = time.time() + timeout_s
    while time.time() < deadline:
        try:
            with urllib.request.urlopen(f"{url}/api/info", timeout=3) as resp:
                if resp.status == 200:
                    return
        except Exception:
            pass
        time.sleep(2)
    raise RuntimeError(f"acemusic service did not become ready within {timeout_s}s")


@app.function(
    image=image,
    gpu="L4",  # 24 GB VRAM (BF16). Use "T4" (16 GB) for lower cost per second.
    volumes={
        "/data/models": models_vol,
        "/data/songs": songs_vol,
    },
    timeout=900,
    scaledown_window=300,  # Scale to zero after 5 min idle to preserve free credits
)
@modal.concurrent(max_inputs=4)
@modal.web_server(PORT, startup_timeout=600)
def serve():
    env = os.environ.copy()
    env["ACEMUSIC_ALLOWED_HOSTS"] = "*"

    # Download models into persistent volume once (skipped if already present)
    if not os.path.isdir("/data/models/lm"):
        subprocess.run(
            ["acemusic", "download", "--models", "/data/models"],
            env=env,
            check=True,
        )
        models_vol.commit()

    # Start acemusic in the background listening on loopback; Modal proxies traffic to PORT.
    proc = subprocess.Popen(
        [
            "acemusic",
            "serve",
            "--models",
            "/data/models",
            "--out",
            "/data/songs",
            "--host",
            "0.0.0.0",
            "--port",
            str(PORT),
        ],
        env=env,
    )
    try:
        wait_for_service(f"http://127.0.0.1:{PORT}", timeout_s=420)
    except Exception:
        proc.terminate()
        raise
