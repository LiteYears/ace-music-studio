#!/usr/bin/env bash
# Self-host ACE-Music-V1-Flash on your own GPU PC/Mac and expose it via Cloudflare Tunnel.
set -euo pipefail

PORT="${ACEMUSIC_PORT:-23765}"
export ACEMUSIC_ALLOWED_HOSTS="*"

if ! command -v acemusic >/dev/null 2>&1; then
  echo "Installing acemusic..."
  curl -fsSL https://github.com/ACE-Music/ACE-Music-V1-Flash/releases/latest/download/install.sh | sh
  export PATH="$HOME/.local/bin:$PATH"
fi

echo "Starting acemusic service on 127.0.0.1:${PORT}..."
acemusic service start

if command -v cloudflared >/dev/null 2>&1; then
  echo "Starting Cloudflare Tunnel (paste the printed HTTPS URL into the Android app)..."
  cloudflared tunnel --url "http://127.0.0.1:${PORT}" --http-host-header "127.0.0.1:${PORT}"
else
  echo "Tip: install cloudflared (https://developers.cloudflare.com/cloudflare-one/connections/connect-networks/downloads/)"
  echo "or Tailscale (https://tailscale.com) to access http://127.0.0.1:${PORT} from your phone."
fi
