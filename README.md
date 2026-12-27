# ACE Music Studio

A free-hosting toolkit, low-RAM/CPU C++ patch, and R8-optimized **Android app** (Kotlin + Jetpack Compose + Material 3) for [ACE-Music-V1-Flash](https://github.com/ACE-Music/ACE-Music-V1-Flash).

## What's Inside

- **[`android/`](android/)** — Native Android app (**ACE Music Studio**, ~2.5 MB R8-optimized APK):
  - **Create:** Description prompt + style presets, lyrics editor with section tags, one-tap duration chips (`15s`, `30s`, `60s`, `120s`, `4m`), **AB3 / 15 steps** & `abc: false` defaults, optional ABC score mode, advanced BPM/Seed/Key/Language controls, live progress card with Pause/Resume/Stop/Listen.
  - **Library:** Search & sort (`Newest`, `Oldest`, `Liked`), cover art, play/pause, like, download (`MP3`/`FLAC`/`WAV`/`M4A`/`OPUS`) to Music folder, Retake, ABC score viewer, and delete.
  - **Prompts:** Loads the 200 built-in examples from `/examples.json` (plus offline curated starters).
  - **Connect:** Server URL, optional Bearer token, format picker, live connection test, and quick hosting commands.
  - **Persistent Mini Player:** Media3 ExoPlayer with seek bar and buffering state.
- **[`hosting/`](hosting/)** — Free cloud & self-hosting scripts:
  - [`hosting/README.md`](hosting/README.md) — Comparison of Modal, Kaggle, Hugging Face Spaces, Lightning AI, and self-hosting.
  - [`hosting/kaggle_kernel/`](hosting/kaggle_kernel/) — Self-contained Kaggle server (CPU-first with selective `Q8_0` DiT, `Q8_0` LM, `--staged`, `--loop-depth 1`, `--draft-text 0 --draft-music 0`, `context=8192` up to 4m/240s, `OMP_WAIT_POLICY=PASSIVE`, and Cloudflare Tunnel). Switchable to GPU (`enable_gpu: true`, `MODE="gpu"`).
  - [`hosting/quantize_dit_q8.py`](hosting/quantize_dit_q8.py) — Selective `Q8_0` quantizer for `dit.gguf` (quantizes large 2D projection matrices only; keeps embeddings, norms, and biases exact).
  - [`hosting/low_ram_cpu.patch`](hosting/low_ram_cpu.patch) — C/C++ backend patch for `ACE-Music-V1-Flash` (`ACEMUSIC_FORCE_CPU=1`, `ACEMUSIC_LOW_RAM=1`, `ACEMUSIC_CPU_THREADS`, `shrink_to_fit()` buffer release, `madvise(MADV_SEQUENTIAL)`, bounds/null checks, and automatic CPU fallback).
  - [`hosting/modal_server.py`](hosting/modal_server.py) — Modal serverless deployment script (scales to zero when idle).
  - [`hosting/kaggle_notebook_setup.sh`](hosting/kaggle_notebook_setup.sh) & [`hosting/selfhost_tunnel.sh`](hosting/selfhost_tunnel.sh) — Shell setup scripts.

## Build the Android APK (R8 Optimized)

```bash
cd android
gradle assembleRelease --no-daemon
```

Output: `android/app/build/outputs/apk/release/app-release.apk` (~2.5 MB, signed with debug keystore for immediate personal install).

## Deploy on Kaggle (CPU-First)

1. Edit `hosting/kaggle_kernel/kernel-metadata.json` with your Kaggle username.
2. Push with the Kaggle CLI:
   ```bash
   kaggle kernels push -p hosting/kaggle_kernel
   ```
3. Copy the printed `https://*.trycloudflare.com` URL from the Kaggle log into the app's **Connect** tab.

To switch to GPU (`T4 x2`), set `"enable_gpu": true` in `kernel-metadata.json` and `MODE = "gpu"` in `ace_music_server.py`.

## License

Code in this repository is provided under the Apache 2.0 License (matching `ACE-Music-V1-Flash` application code).
