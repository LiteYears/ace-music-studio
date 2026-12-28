// Production Hugging Face ZeroGPU provider adapter (Phase 2.2, local-only, NO deployment).
//
// Targets the proven Phase 1 recipe:
//   - Space hardware: zero-a10g, @spaces.GPU(size="large") (47.38 GB VRAM, 1x daily quota)
//   - Backend: lm-int4 (nanovllm) + PyTorch DiT + PyTorch FP16 audio decoder
//   - Whole-song (streaming=False), ACEMUSIC_COMPILE=0
//
// Secrets stay server-side only (never exposed to Android):
//   - env.HF_SPACE_URL             (e.g. https://user-ace-music-zerogpu-worker.hf.space)
//   - env.HF_WORKER_DISPATCH_TOKEN (sent as dispatch_token argument to run_job)
//   - env.HF_TOKEN                 (optional, for private Space Gradio access)

export const HF_ZEROGPU_PROVIDER_ID = "hf_zerogpu";
export const FREE_DAILY_QUOTA_SEC = 300;
export const QUOTA_PREFLIGHT_MULTIPLIER = 1.5;
export const MIN_GPU_DURATION_SEC = 45;
export const MAX_GPU_DURATION_SEC = 240;

/**
 * Mirrors hf-zerogpu-worker/worker_core.py estimate_zerogpu_duration()
 * anchored to real Phase 1 benchmark measurements.
 * @param {Record<string, any>} job
 * @returns {number}
 */
export function estimateZeroGpuDurationSec(job) {
  let opts = {};
  if (typeof job?.options_json === "string") {
    try {
      opts = JSON.parse(job.options_json) || {};
    } catch {
      opts = {};
    }
  }
  const secs = Math.max(15, Math.min(360, Number(job?.duration_sec ?? 120)));
  const steps = Number(job?.steps ?? 15);
  const sampler = String(job?.sampler ?? "ab3").toLowerCase();
  const abc = Boolean(opts.abc ?? false);

  const base = 35;
  const work = 0.25 * secs;
  const stepFactor = Math.max(1, steps / 15);
  const samplerMult = sampler === "midpoint" || sampler === "euler50" ? 1.6 : 1.0;
  const abcOverhead = abc ? 12 : 0;
  return Math.min(MAX_GPU_DURATION_SEC, Math.max(MIN_GPU_DURATION_SEC, Math.ceil(base + work * stepFactor * samplerMult + abcOverhead)));
}

function formatDurationBrief(sec) {
  const s = Math.max(0, Math.round(sec));
  const h = Math.floor(s / 3600);
  const m = Math.floor((s % 3600) / 60);
  if (h > 0) return `${h}h ${m}m`;
  if (m > 0) return `${m}m`;
  return `${s}s`;
}

/**
 * Evaluate whether HF ZeroGPU can currently accept the given job without losing it.
 * Checks enabled, quota reset expiry, 1.5x quota preflight, max_duration_sec, and cooldown.
 * Always computes a fresh per-job message instead of echoing stale errors from earlier jobs.
 */
export function canAcceptZeroGpuJob(job, providerState, nowSec = Math.floor(Date.now() / 1000)) {
  const estGpuSec = estimateZeroGpuDurationSec(job);
  const requiredQuotaSec = Math.round(estGpuSec * QUOTA_PREFLIGHT_MULTIPLIER * 100) / 100;
  const requestedSongSec = Number(job?.duration_sec ?? 120);

  if (providerState) {
    if (Number(providerState.enabled) === 0) {
      return { ok: false, error_code: "PROVIDER_DISABLED", error_message: "Hugging Face ZeroGPU provider is disabled.", retryable: true, estGpuSec, requiredQuotaSec };
    }

    const resetAt = providerState.quota_reset_at ? Number(providerState.quota_reset_at) : null;
    const quotaResetElapsed = resetAt !== null && resetAt <= nowSec;

    if (!quotaResetElapsed) {
      if (providerState.max_duration_sec && Number(job?.duration_sec ?? 0) > Number(providerState.max_duration_sec)) {
        return {
          ok: false,
          error_code: "DURATION_EXCEEDS_PROVIDER_LIMIT",
          error_message: `Requested duration exceeds provider max (${providerState.max_duration_sec}s).`,
          retryable: false,
          estGpuSec,
          requiredQuotaSec,
        };
      }
      if (
        providerState.quota_remaining_sec !== null &&
        providerState.quota_remaining_sec !== undefined &&
        Number(providerState.quota_remaining_sec) <= requiredQuotaSec
      ) {
        const rem = Math.max(0, Math.round(Number(providerState.quota_remaining_sec)));
        const reqInt = Math.ceil(requiredQuotaSec);
        const resetNote = resetAt && resetAt > nowSec ? ` Resets in ${formatDurationBrief(resetAt - nowSec)}.` : "";
        return {
          ok: false,
          error_code: "QUOTA_EXHAUSTED",
          quota_exhausted: true,
          retry_at: resetAt && resetAt > nowSec ? resetAt : nowSec + 3600,
          error_message: `Not enough ZeroGPU time for a ${requestedSongSec}s song (needs ~${reqInt}s GPU check, ${rem}s left today).${resetNote}`,
          retryable: true,
          estGpuSec,
          requiredQuotaSec,
        };
      }
      if (providerState.cooldown_until && Number(providerState.cooldown_until) > nowSec) {
        return {
          ok: false,
          error_code: "PROVIDER_COOLDOWN",
          retry_at: Number(providerState.cooldown_until),
          error_message: `ZeroGPU is cooling down for ${formatDurationBrief(Number(providerState.cooldown_until) - nowSec)}.`,
          retryable: true,
          estGpuSec,
          requiredQuotaSec,
        };
      }
      if (Number(providerState.available) === 0 && !resetAt) {
        return {
          ok: false,
          error_code: "PROVIDER_UNAVAILABLE",
          error_message: "Hugging Face ZeroGPU provider is temporarily unavailable.",
          retryable: true,
          estGpuSec,
          requiredQuotaSec,
        };
      }
    }
  }

  return { ok: true, estGpuSec, requiredQuotaSec };
}

/**
 * Build the complete dispatch payload preserving every ACE Music & Android option.
 */
export function buildDispatchPayload(job) {
  let options = {};
  if (typeof job.options_json === "string") {
    try {
      options = JSON.parse(job.options_json) || {};
    } catch {
      options = {};
    }
  }
  return {
    job_id: job.id,
    prompt: job.prompt,
    caption: job.prompt,
    lyrics: job.lyrics || "",
    duration_sec: job.duration_sec ?? null,
    seed: job.seed ?? null,
    sampler: job.sampler || "ab3",
    steps: Number(job.steps || 15),
    output_format: job.output_format || "mp3",
    options,
  };
}

/**
 * Create a PROVIDER_DISPATCHER implementation for the Hugging Face ZeroGPU worker Space.
 * Returns null if HF_SPACE_URL or HF_WORKER_DISPATCH_TOKEN are not configured.
 * @param {Record<string, any>} env
 * @param {{ fetchFn?: typeof fetch, nowFn?: () => number }} [deps]
 */
export function createHfZeroGpuDispatcher(env, deps = {}) {
  const spaceUrl = typeof env.HF_SPACE_URL === "string" ? env.HF_SPACE_URL.trim().replace(/\/+$/, "") : "";
  const dispatchToken = typeof env.HF_WORKER_DISPATCH_TOKEN === "string" ? env.HF_WORKER_DISPATCH_TOKEN.trim() : "";
  if (!spaceUrl || !dispatchToken) {
    return null;
  }

  const hfToken = typeof env.HF_TOKEN === "string" ? env.HF_TOKEN.trim() : "";
  const workerId = typeof env.HF_WORKER_ID === "string" && env.HF_WORKER_ID.trim()
    ? env.HF_WORKER_ID.trim()
    : "hf-zerogpu-worker";
  const fetchFn = deps.fetchFn || fetch;
  const nowFn = deps.nowFn || (() => Math.floor(Date.now() / 1000));
  const quotaCooldownSec = Math.max(60, Number(env.HF_QUOTA_COOLDOWN_SECONDS || 3600));
  const apiName = typeof env.HF_GRADIO_API_NAME === "string" && env.HF_GRADIO_API_NAME.trim()
    ? env.HF_GRADIO_API_NAME.trim()
    : "run_job";

  /**
   * Parse exact remaining quota seconds and reset timestamp from HF ZeroGPU error messages.
   * Example: "You have exceeded your free ZeroGPU quota (208s requested vs. 110s left). Try again in 21:28:13."
   */
  function parseZeroGpuQuotaError(errMsg, nowSec) {
    const s = String(errMsg || "");
    let remaining = null;
    let resetAt = null;
    const remMatch = s.match(/vs\.\s*(\d+(?:\.\d+)?)\s*s\s*left/i) || s.match(/(\d+(?:\.\d+)?)\s*s\s*left/i);
    if (remMatch) remaining = Math.max(0, Number(remMatch[1]));
    const timeMatch = s.match(/try again in\s*(\d+):(\d{2}):(\d{2})/i);
    if (timeMatch) {
      const h = Number(timeMatch[1]);
      const m = Number(timeMatch[2]);
      const sec = Number(timeMatch[3]);
      resetAt = nowSec + h * 3600 + m * 60 + sec;
    }
    return { remaining, resetAt };
  }

  async function recordCooldown(errorCode, errorMessage, cooldownSec, quotaRemaining = null, quotaResetAt = null) {
    if (!env.DB) return;
    const now = nowFn();
    const hasPartialQuota = quotaRemaining !== null && Number.isFinite(Number(quotaRemaining)) && Number(quotaRemaining) > 0;
    const available = hasPartialQuota ? 1 : 0;
    const effectiveCooldownUntil = hasPartialQuota
      ? null
      : quotaResetAt && quotaResetAt > now
        ? Math.min(quotaResetAt, now + Math.max(cooldownSec, 300))
        : now + cooldownSec;
    await env.DB
      .prepare(
        `INSERT INTO provider_state (provider_id, enabled, available, quota_remaining_sec, quota_reset_at, max_duration_sec, cooldown_until, last_error, updated_at)
         VALUES (?, 1, ?, ?, ?, 360, ?, ?, ?)
         ON CONFLICT(provider_id) DO UPDATE SET
           available = excluded.available,
           quota_remaining_sec = COALESCE(excluded.quota_remaining_sec, provider_state.quota_remaining_sec),
           quota_reset_at = COALESCE(excluded.quota_reset_at, provider_state.quota_reset_at),
           cooldown_until = excluded.cooldown_until,
           last_error = excluded.last_error,
           updated_at = excluded.updated_at`,
      )
      .bind(
        HF_ZEROGPU_PROVIDER_ID,
        available,
        quotaRemaining,
        quotaResetAt,
        effectiveCooldownUntil,
        String(errorMessage).slice(0, 300),
        now,
      )
      .run();
  }

  return {
    providerId: HF_ZEROGPU_PROVIDER_ID,
    workerId,
    async dispatch(job) {
      const now = nowFn();
      const state = env.DB
        ? await env.DB.prepare(`SELECT * FROM provider_state WHERE provider_id = ?`).bind(HF_ZEROGPU_PROVIDER_ID).first()
        : null;

      const check = canAcceptZeroGpuJob(job, state, now);
      if (!check.ok) {
        return {
          ok: false,
          retryable: check.retryable,
          error_code: check.error_code,
          error_message: check.error_message,
          estimated_gpu_sec: check.estGpuSec,
        };
      }

      let activeHfToken = hfToken;
      if (env.DB) {
        try {
          const cfg = await env.DB.prepare(`SELECT value FROM runtime_config WHERE key = 'hf_token'`).first();
          if (cfg?.value) activeHfToken = String(cfg.value).trim();
        } catch {
          // fallback to env.HF_TOKEN if table unavailable in legacy mock
        }
      }

      const payloadJson = JSON.stringify(buildDispatchPayload(job));
      const headers = {
        "content-type": "application/json",
        "user-agent": "ace-music-control-plane/2.2",
      };
      if (activeHfToken) {
        headers.authorization = `Bearer ${activeHfToken}`;
      }

      const callUrl = `${spaceUrl}/gradio_api/call/${apiName}`;
      try {
        const res = await fetchFn(callUrl, {
          method: "POST",
          headers,
          body: JSON.stringify({ data: [payloadJson, dispatchToken] }),
        });

        const text = await res.text().catch(() => "");
        const lower = text.toLowerCase();

        if (res.status === 429 || lower.includes("quota") || lower.includes("exceeded your gpu")) {
          const msg = "Hugging Face ZeroGPU daily quota exhausted; job retained in D1 queue.";
          await recordCooldown("QUOTA_EXHAUSTED", msg, quotaCooldownSec, 0);
          return {
            ok: false,
            retryable: true,
            quota_exhausted: true,
            error_code: "QUOTA_EXHAUSTED",
            error_message: msg,
          };
        }
        if (res.status === 401 || res.status === 403) {
          return {
            ok: false,
            retryable: false,
            error_code: "PROVIDER_AUTH_FAILED",
            error_message: `HF Space rejected dispatch auth (HTTP ${res.status}).`,
          };
        }
        if (res.status >= 500 || !res.ok) {
          return {
            ok: false,
            retryable: res.status >= 500 || res.status === 408,
            error_code: "PROVIDER_HTTP_ERROR",
            error_message: `HF Space returned HTTP ${res.status}.`,
          };
        }

        let data = {};
        try {
          data = text ? JSON.parse(text) : {};
        } catch {
          data = {};
        }
        const eventId = data.event_id || null;

        // Gradio 6 returns HTTP 200 {"event_id": ...} even when ZeroGPU rejects immediately
        // for quota exhaustion. Peek the SSE stream briefly so we fail/cooldown in seconds
        // instead of hanging silently until the 180s worker lease expires.
        if (eventId && typeof AbortController !== "undefined") {
          const ac = new AbortController();
          const timer = setTimeout(() => ac.abort(), 3500);
          try {
            const sseRes = await fetchFn(`${callUrl}/${eventId}`, {
              method: "GET",
              headers: activeHfToken ? { authorization: `Bearer ${activeHfToken}` } : {},
              signal: ac.signal,
            });
            if (sseRes.ok && sseRes.body) {
              const reader = sseRes.body.getReader();
              const dec = new TextDecoder();
              let buf = "";
              while (buf.length < 4096) {
                const { value, done } = await reader.read();
                if (value) buf += dec.decode(value, { stream: true });
                if (buf.includes("event: error")) {
                  ac.abort();
                  const lowerBuf = buf.toLowerCase();
                  let errMsg = "ZeroGPU rejected the job before starting.";
                  const m = buf.match(/data:\s*(\{.*\})/);
                  if (m) {
                    try {
                      const parsed = JSON.parse(m[1]);
                      if (parsed.error) errMsg = String(parsed.error).slice(0, 300);
                    } catch {
                      // keep default
                    }
                  }
                  if (lowerBuf.includes("quota") || lowerBuf.includes("exceeded")) {
                    const q = parseZeroGpuQuotaError(errMsg, nowFn());
                    await recordCooldown("QUOTA_EXHAUSTED", errMsg, quotaCooldownSec, q.remaining ?? 0, q.resetAt);
                    return {
                      ok: false,
                      retryable: true,
                      quota_exhausted: true,
                      retry_at: q.resetAt || (nowFn() + quotaCooldownSec),
                      error_code: "QUOTA_EXHAUSTED",
                      error_message: errMsg,
                    };
                  }
                  return {
                    ok: false,
                    retryable: true,
                    error_code: "PROVIDER_REJECTED",
                    error_message: errMsg,
                  };
                }
                if (done || buf.includes("event: complete") || buf.includes("event: heartbeat")) {
                  ac.abort();
                  break;
                }
              }
            }
          } catch {
            // AbortError or read timeout means the job is accepted and running on GPU.
          } finally {
            clearTimeout(timer);
          }
        }

        return {
          ok: true,
          provider_job_id: eventId,
          estimated_gpu_sec: check.estGpuSec,
        };
      } catch (err) {
        return {
          ok: false,
          retryable: true,
          error_code: "PROVIDER_NETWORK_ERROR",
          error_message: String(err?.message || err).slice(0, 300),
        };
      }
    },
  };
}
