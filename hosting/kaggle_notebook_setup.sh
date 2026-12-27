#!/usr/bin/env bash
# Kaggle Notebook setup script for ACE-Music-V1-Flash.
# Defaults to CPU-only + Low-RAM mode first (MODE=cpu), and switches cleanly
# to GPU (MODE=gpu, e.g. T4 x2) whenever you want.
#
# Usage in a Kaggle cell:
#   !MODE=cpu bash kaggle_notebook_setup.sh   # CPU-only, low-RAM C++ backend (default)
#   !MODE=gpu bash kaggle_notebook_setup.sh   # GPU T4 x2 accelerated backend

set -euo pipefail

MODE="${MODE:-cpu}"
PORT="${ACEMUSIC_PORT:-23765}"
export PATH="$HOME/.local/bin:$PATH"
export ACEMUSIC_ALLOWED_HOSTS="*"

echo "[1/5] Installing acemusic..."
curl -fsSL https://github.com/ACE-Music/ACE-Music-V1-Flash/releases/latest/download/install.sh | sh

echo "[2/5] Downloading Cloudflare Tunnel binary..."
if [ ! -x /tmp/cloudflared ]; then
  curl -fsSL -o /tmp/cloudflared \
    https://github.com/cloudflare/cloudflared/releases/latest/download/cloudflared-linux-amd64
  chmod +x /tmp/cloudflared
fi

if [ "$MODE" = "cpu" ]; then
  echo "[3/5] Configuring CPU-only + Low-RAM staged mode (Q8_0, loop=1, no-drafter, AB3 15 steps, up to 4m)..."
  export ACEMUSIC_FORCE_CPU=1
  export ACEMUSIC_LOW_RAM=1
  export ACEMUSIC_LOOP_DEPTH=1
  export OMP_WAIT_POLICY=PASSIVE
  LOGICAL_CORES="$(nproc 2>/dev/null || echo 4)"
  if [ "$LOGICAL_CORES" -gt 2 ]; then
    export ACEMUSIC_CPU_THREADS="$((LOGICAL_CORES / 2))"
  else
    export ACEMUSIC_CPU_THREADS="$LOGICAL_CORES"
  fi
  BACKEND_ARGS="--backend cpp --staged --bits 8 --loop-depth 1 --draft-text 0 --draft-music 0 --fixed-window"
else
  echo "[3/5] Configuring GPU accelerated mode..."
  unset ACEMUSIC_FORCE_CPU || true
  unset ACEMUSIC_LOW_RAM || true
  BACKEND_ARGS=""
fi

echo "[4/5] Starting acemusic service on port ${PORT} (MODE=${MODE})..."
mkdir -p /kaggle/working/models /kaggle/working/songs
nohup acemusic serve \
  --models /kaggle/working/models \
  --out /kaggle/working/songs \
  --port "${PORT}" \
  ${BACKEND_ARGS} \
  > /tmp/acemusic.log 2>&1 &

echo "Waiting for acemusic to be ready (first run downloads models)..."
for i in $(seq 1 180); do
  if curl -fsS "http://127.0.0.1:${PORT}/api/info" >/dev/null 2>&1; then
    echo "acemusic is ready! (MODE=${MODE})"
    break
  fi
  sleep 5
done

echo "[5/5] Opening free Cloudflare Tunnel..."
echo "Copy the https://*.trycloudflare.com URL below into the Android app's Connect tab!"
/tmp/cloudflared tunnel --url "http://127.0.0.1:${PORT}" --http-host-header "127.0.0.1:${PORT}"
