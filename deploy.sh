#!/usr/bin/env bash
set -euo pipefail

# One-command re-deploy script for ACE Music Studio Cloud Control Plane + HF ZeroGPU Worker.
# Reads ALL credentials from environment variables — NEVER hardcode tokens here.
#
# Required env vars:
#   CF_API_TOKEN    Cloudflare API token (Workers Scripts Edit + D1 Edit)
#   CF_ACCOUNT_ID   Cloudflare account ID
#   CF_D1_ID        Cloudflare D1 database UUID
#
# Optional env vars (to also re-upload the Hugging Face Space):
#   HF_TOKEN        Hugging Face write token
#   SPACE_REPO      HF Space repo ID (e.g. Guesmia/ace-music-zerogpu-worker)
#   WORKER_NAME     Cloudflare Worker name (default: ace-music-control-plane)

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
WORKER_NAME="${WORKER_NAME:-ace-music-control-plane}"

if [[ -z "${CF_API_TOKEN:-}" || -z "${CF_ACCOUNT_ID:-}" || -z "${CF_D1_ID:-}" ]]; then
  echo "ERROR: CF_API_TOKEN, CF_ACCOUNT_ID, and CF_D1_ID must be set in your environment." >&2
  exit 1
fi

echo "==> 1/3 Checking & testing Cloudflare Worker..."
npm --prefix "${SCRIPT_DIR}/cloudflare-worker" run check
npm --prefix "${SCRIPT_DIR}/cloudflare-worker" test

echo "==> 2/3 Applying D1 schema migrations (idempotent)..."
SCHEMA_SQL="$(cat "${SCRIPT_DIR}/cloudflare-worker/schema.sql")"
PAYLOAD="$(python3 -c 'import json,sys; print(json.dumps({"sql": sys.stdin.read()}))' <<< "${SCHEMA_SQL}")"
curl -fsS -X POST \
  "https://api.cloudflare.com/client/v4/accounts/${CF_ACCOUNT_ID}/d1/database/${CF_D1_ID}/query" \
  -H "Authorization: Bearer ${CF_API_TOKEN}" \
  -H "Content-Type: application/json" \
  --data "${PAYLOAD}" | python3 -c 'import json,sys; d=json.load(sys.stdin); assert d.get("success"), d; print("D1 schema OK")'

echo "==> 3/3 Uploading Cloudflare Worker (${WORKER_NAME})..."
python3 - "${SCRIPT_DIR}/cloudflare-worker/src" "${CF_ACCOUNT_ID}" "${WORKER_NAME}" "${CF_API_TOKEN}" "${CF_D1_ID}" <<'PY'
import json, os, sys, urllib.request

src_dir, acct, name, token, d1_id = sys.argv[1:6]
files = {}
for root, _, names in os.walk(src_dir):
    for fn in sorted(names):
        if fn.endswith(".js"):
            full = os.path.join(root, fn)
            rel = os.path.relpath(full, src_dir).replace(os.sep, "/")
            with open(full, "rb") as f:
                files[rel] = f.read()

bindings = [
    {"type": "d1", "name": "DB", "id": d1_id},
    {"type": "queue", "name": "JOBS_QUEUE", "queue_name": os.environ.get("CF_QUEUE_NAME", "ace-music-jobs")},
    {"type": "plain_text", "name": "ENVIRONMENT", "text": "production"},
    {"type": "plain_text", "name": "RATE_LIMIT_MAX_PER_HOUR", "text": "20"},
    {"type": "plain_text", "name": "MAX_ACTIVE_JOBS_PER_CLIENT", "text": "3"},
    {"type": "plain_text", "name": "DEFAULT_MAX_ATTEMPTS", "text": "3"},
    {"type": "plain_text", "name": "LEASE_SECONDS", "text": "180"},
    {"type": "plain_text", "name": "QUEUE_REENQUEUE_AFTER_HOURS", "text": "20"},
    {"type": "plain_text", "name": "SIGNED_URL_TTL_SECONDS", "text": "900"},
    {"type": "plain_text", "name": "STORAGE_BACKEND", "text": "hf_dataset"},
    {"type": "plain_text", "name": "HF_AUDIO_REPO", "text": os.environ.get("HF_AUDIO_REPO", "Guesmia/ace-music-audio-store")},
    {"type": "plain_text", "name": "HF_SPACE_URL", "text": os.environ.get("HF_SPACE_URL", "https://guesmia-ace-music-zerogpu-worker.hf.space")},
    {"type": "plain_text", "name": "HF_WORKER_ID", "text": "hf-zerogpu-worker"},
    {"type": "plain_text", "name": "HF_QUOTA_COOLDOWN_SECONDS", "text": "3600"},
    {"type": "plain_text", "name": "HF_SPACE_REPO", "text": os.environ.get("SPACE_REPO", "Guesmia/ace-music-zerogpu-worker")},
]

boundary = "----AceMusicDeployBoundary"
parts = []
metadata = {
    "main_module": "index.js",
    "compatibility_date": "2026-12-01",
    "compatibility_flags": ["nodejs_compat"],
    "keep_bindings": ["secret_text"],
    "bindings": bindings,
}
parts.append(
    f"--{boundary}\r\n"
    f'Content-Disposition: form-data; name="metadata"\r\n'
    f"Content-Type: application/json\r\n\r\n"
    f"{json.dumps(metadata)}\r\n".encode()
)
for rel, data in files.items():
    parts.append(
        f"--{boundary}\r\n"
        f'Content-Disposition: form-data; name="{rel}"; filename="{rel}"\r\n'
        f"Content-Type: application/javascript+module\r\n\r\n".encode()
        + data + b"\r\n"
    )
parts.append(f"--{boundary}--\r\n".encode())
body = b"".join(parts)

req = urllib.request.Request(
    f"https://api.cloudflare.com/client/v4/accounts/{acct}/workers/scripts/{name}",
    data=body,
    method="PUT",
    headers={
        "Authorization": f"Bearer {token}",
        "Content-Type": f"multipart/form-data; boundary={boundary}",
    },
)
with urllib.request.urlopen(req, timeout=60) as resp:
    out = json.loads(resp.read().decode())
    assert out.get("success"), out
    print(f"Worker {name} deployed successfully ({len(files)} modules)")
PY

if [[ -n "${HF_TOKEN:-}" && -n "${SPACE_REPO:-}" ]]; then
  echo "==> Bonus: Uploading Hugging Face Space (${SPACE_REPO})..."
  python3 - "${SCRIPT_DIR}/hf-zerogpu-worker" "${SPACE_REPO}" "${HF_TOKEN}" <<'PY'
import sys
from huggingface_hub import HfApi
folder, repo_id, token = sys.argv[1:4]
api = HfApi(token=token)
api.upload_folder(
    folder_path=folder,
    repo_id=repo_id,
    repo_type="space",
    commit_message="Deploy ACE Music ZeroGPU worker",
)
print(f"HF Space {repo_id} updated.")
PY
else
  echo "INFO: HF_TOKEN / SPACE_REPO not set; skipped HF Space upload."
fi

echo "==> Done!"
