# Free Hosting Guide for ACE Music V1 Flash

`ACE-Music-V1-Flash` needs a GPU with **at least 8 GB VRAM** and **~13 GB disk** for model weights. Because the Android app talks to the `acemusic` HTTP API (`docs/API.md`), you can run the heavy inference in the cloud for free and connect from your phone.

## Best Free Options (as of late 2026)

| Option | Free Quota | GPU | Best For | URL Type |
| --- | --- | --- | --- | --- |
| **1. Modal (Recommended)** | **$30/month free credits** (scales to 0 when idle) | T4 / L4 / A10G | Always-on API from your phone without leaving a tab open | Permanent HTTPS URL |
| **2. Kaggle Notebooks** | **~30 GPU-hours/week** (no credit card, 12h max/session) | **2× Tesla T4 (32 GB total)** | Long sessions & heavy generation | Temporary `trycloudflare.com` HTTPS URL |
| **3. Hugging Face Spaces** | Official demo already live (free ZeroGPU: a few mins/day) | Shared ZeroGPU | Instant testing in browser (no setup) | https://huggingface.co/spaces/ACE-Music/ACE-Music-V1-Flash |
| **4. Lightning AI Studio** | ~15 free credits/month (~22 T4 hrs) | T4 | Persistent disk + notebook UX | Temporary tunnel / Studio URL |
| **5. Your own PC / Mac** | **Unlimited ($0)** | 8+ GB NVIDIA/AMD or Apple Silicon | Fastest, zero limits, private | Tailscale IP (`http://100.x.x.x:23765`) or Cloudflare Tunnel |

> **Note on Google Colab Free:** Colab Free offers a single T4 (15 GB VRAM), and community notebooks exist (`TeamAIQ/Colab-notebooks`), **but** Google Colab's free-tier ToS restricts running remote proxies / web servers. Prefer **Kaggle**, **Modal**, or **your own PC + Tailscale/Cloudflare Tunnel** for API hosting.

---

## Option 1: Modal (Always-On, Pay-Only-While-Generating, Free $30/mo)

1. Install Modal and log in (no credit card needed for starter credits, or check current billing requirements on modal.com):
   ```bash
   pip install modal
   modal setup
   ```
2. Deploy `modal_server.py` (in this folder):
   ```bash
   modal deploy modal_server.py
   ```
3. Modal prints a permanent HTTPS URL like `https://<your-user>--ace-music-flash-serve.modal.run`.
4. First request warms up the container and downloads the weights into a persistent Modal Volume (`ace-music-models`). Subsequent requests reuse the cached weights and scale back to **0 GPUs** after 5 minutes idle.
5. Paste that HTTPS URL into the **Connect** tab of the **ACE Music Studio** Android app!

---

## Option 2: Kaggle Notebooks (Free 2× T4, 30 hrs/week)

1. Go to [kaggle.com/code](https://www.kaggle.com/code) → **New Notebook**.
2. In **Settings → Accelerator**, pick **GPU T4 x2** and enable **Internet → On**.
3. Run the commands from `kaggle_notebook_setup.sh` in a notebook cell.
4. Copy the `https://xxxx.trycloudflare.com` URL printed by `cloudflared` and paste it into the **Connect** tab of the Android app!
5. Tip: Use `ACEMUSIC_ALLOWED_HOSTS` so `acemusic` accepts requests coming through the Cloudflare Tunnel (already set in the script).

---

## Option 3: Self-Host on Your PC / Mac + Phone Access

1. Install `acemusic` on your computer (from the repo README):
   - **macOS / Linux:**
     ```bash
     curl -fsSL https://github.com/ACE-Music/ACE-Music-V1-Flash/releases/latest/download/install.sh | sh
     ```
   - **Windows (PowerShell):**
     ```powershell
     irm https://github.com/ACE-Music/ACE-Music-V1-Flash/releases/latest/download/install.ps1 | iex
     ```
2. Run `selfhost_tunnel.sh` (or set `ACEMUSIC_ALLOWED_HOSTS="*"` / your tunnel domain when starting `acemusic service start`).
3. Expose port `23765` privately using **Tailscale** (recommended, free personal tier) or **Cloudflare Tunnel**:
   ```bash
   cloudflared tunnel --url http://127.0.0.1:23765
   ```
4. Paste the URL into the Android app's **Connect** tab.

---

## Security Reminder

The `acemusic` HTTP API has **no built-in authentication** (`docs/API.md`). Anyone with your public tunnel URL can generate songs or browse your library.
- Use **Tailscale** (private mesh VPN) if connecting only from your own devices.
- If using a public tunnel URL, stop the tunnel when you're done, or add a reverse-proxy Bearer token (supported in the Android app's **Connect → Optional API Token** field).
