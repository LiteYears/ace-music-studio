// Compatibility layer preserving the existing Android AceMusicApi.kt contract
// on top of the Phase 2.1/2.2 Cloudflare D1 control plane.
//
// Legacy Android errors use a flat {"error": "..."} string so Android's
// AceMusicApi.parseErrorMessage() displays crisp user-facing messages.

import { authenticateClient } from "./auth.js";
import { STATUS, cancelOrDeleteJob, checkRateLimit, createOrDeduplicateJob, nowSeconds, recordEvent } from "./lifecycle.js";
import { deleteStoredAudio, serveStoredAudio } from "./storage.js";
import { ALLOWED_FORMATS, JOB_ID_RE, readBoundedJson, validateCreateJob } from "./validation.js";

const FORMAT_MEDIA = {
  mp3: "audio/mpeg",
  wav: "audio/wav",
  flac: "audio/flac",
  ogg: "audio/ogg",
  opus: "audio/ogg",
  m4a: "audio/mp4",
};

const JOB_TO_ANDROID_STATUS = {
  [STATUS.QUEUED]: "queued",
  [STATUS.INITIALIZING]: "running",
  [STATUS.GENERATING]: "running",
  [STATUS.UPLOADING]: "running",
  [STATUS.COMPLETED]: "complete",
  [STATUS.FAILED]: "failed",
  [STATUS.CANCELLED]: "stopped",
};

function json(data, status = 200) {
  return new Response(JSON.stringify(data), {
    status,
    headers: {
      "content-type": "application/json; charset=utf-8",
      "cache-control": "no-store",
    },
  });
}

function compatError(status, message) {
  return json({ error: message }, status);
}

function parseOpts(job) {
  try {
    return typeof job.options_json === "string" ? JSON.parse(job.options_json) || {} : {};
  } catch {
    return {};
  }
}

function formatLegacySessionItem(job) {
  const opts = parseOpts(job);
  return {
    id: job.id,
    title: opts.title || job.prompt.slice(0, 48) || "Untitled",
    caption: job.prompt,
    status: JOB_TO_ANDROID_STATUS[job.status] || "queued",
    seconds: Number(job.audio_duration_sec ?? job.duration_sec ?? 0),
    seed: job.seed ?? null,
    rating: 0,
    workspace: opts.workspace || "default",
    comment: "",
    updated: job.updated_at,
    cover: null,
  };
}

function formatLegacySongDetail(job) {
  const opts = parseOpts(job);
  return {
    id: job.id,
    status: JOB_TO_ANDROID_STATUS[job.status] || "queued",
    options: {
      caption: job.prompt,
      lyrics: job.lyrics || "",
      duration: job.duration_sec ?? null,
      seed: job.seed ?? null,
      bpm: opts.bpm ?? null,
      keyscale: opts.keyscale ?? null,
      timesignature: opts.timesignature ?? null,
      language: opts.language ?? null,
      sampler: job.sampler,
      steps: job.steps,
      cfg_scale: opts.cfg_scale ?? null,
      abc: Boolean(opts.abc ?? false),
      music: opts.music !== false,
      redo: opts.redo ?? 16,
      hissyfilter: opts.hissyfilter ?? null,
      plan_caption: opts.plan_caption ?? null,
      streaming: false,
      ...opts,
    },
    song: {
      title: opts.title || job.prompt.slice(0, 48) || "Untitled",
      caption: job.prompt,
      lyrics: job.lyrics || "",
      comment: "",
      workspace: opts.workspace || "default",
      rating: 0,
      cover: null,
    },
  };
}

const SPACE_MODES = {
  bf16: {
    mode: "bf16",
    label: "Max Quality (BF16 + FP32)",
    lm_folder: "lm",
    lm_backend: "lm BF16 (nanovllm)",
    flash_precision: "BF16",
    audio_backend: "pytorch FP32",
    variables: {
      ACEMUSIC_LM: "lm",
      ACEMUSIC_NANOVLLM_BITS: "16",
      ACEMUSIC_ENCODER_BITS: "0",
      ACEMUSIC_DECODER_HALF: "0",
    },
  },
  int4: {
    mode: "int4",
    label: "More Songs/Day (INT4)",
    lm_folder: "lm-int4",
    lm_backend: "lm-int4 (nanovllm)",
    flash_precision: "INT4",
    audio_backend: "pytorch FP16",
    variables: {
      ACEMUSIC_LM: "lm-int4",
      ACEMUSIC_NANOVLLM_BITS: "4",
      ACEMUSIC_ENCODER_BITS: "4",
      ACEMUSIC_DECODER_HALF: "1",
    },
  },
};

async function getStoredSpaceMode(env) {
  try {
    const row = await env.DB.prepare(`SELECT value, updated_at FROM runtime_config WHERE key = 'space_mode'`).first();
    const val = typeof row?.value === "string" ? row.value.trim().toLowerCase() : "";
    if (val === "int4" || val === "bf16") {
      return { mode: val, updated_at: row?.updated_at ? Number(row.updated_at) : null };
    }
  } catch {
    // Table may not exist on older snapshots
  }
  return { mode: "bf16", updated_at: null };
}

async function resetHfQuotaState(db, now) {
  await db
    .prepare(
      `INSERT INTO provider_state (provider_id, enabled, available, quota_remaining_sec, quota_reset_at, max_duration_sec, cooldown_until, last_error, updated_at)
       VALUES ('hf_zerogpu', 1, 1, NULL, NULL, 360, NULL, NULL, ?)
       ON CONFLICT(provider_id) DO UPDATE SET
         available = 1,
         quota_remaining_sec = NULL,
         quota_reset_at = NULL,
         cooldown_until = NULL,
         last_error = NULL,
         updated_at = excluded.updated_at`,
    )
    .bind(now)
    .run();
}

/**
 * Handle legacy Android AceMusicApi.kt endpoints.
 * Returns a Response when matched, or null to let the core /api/jobs router handle it.
 * @param {Request} request
 * @param {URL} url
 * @param {string} path
 * @param {Record<string, any>} env
 */
export async function handleCompatRequest(request, url, path, env) {
  const method = request.method.toUpperCase();

  // Check if path belongs to legacy Android contract before requiring auth
  const isCompatPath =
    path === "/api/identity" ||
    path === "/api/info" ||
    path === "/api/export/formats" ||
    path === "/api/examples" ||
    path === "/api/prompts" ||
    path === "/api/logs" ||
    path === "/api/model/wake" ||
    path === "/api/library" ||
    path === "/api/library/upload" ||
    path === "/api/admin/hf-token" ||
    path === "/api/admin/space-mode" ||
    path === "/api/sessions" ||
    path.startsWith("/api/sessions/");

  if (!isCompatPath) return null;

  const auth = authenticateClient(request, env);
  if (!auth.ok) return compatError(auth.status, auth.message);
  const { clientId } = auth;

  if (method === "GET" && path === "/api/identity") {
    return json({
      service: "acemusic",
      version: "2.3-control-plane",
      build: "phase2.3-space-mode-toggle",
    });
  }

  if (method === "GET" && path === "/api/info") {
    const now = nowSeconds();
    let activeRows = null;
    let providerState = null;
    let tokenUpdatedAt = 0;
    let spaceModeInfo = { mode: "bf16", updated_at: null };

    if (typeof env.DB.batch === "function") {
      try {
        const [jobsRes, psRes, tokRes, modeRes] = await env.DB.batch([
          env.DB
            .prepare(
              `SELECT id, status FROM jobs
               WHERE client_id = ? AND status IN ('QUEUED', 'INITIALIZING', 'GENERATING', 'UPLOADING')
               ORDER BY queue_seq ASC LIMIT 25`,
            )
            .bind(clientId),
          env.DB.prepare(
            `SELECT available, cooldown_until, quota_remaining_sec, quota_reset_at, last_error, updated_at FROM provider_state WHERE provider_id = 'hf_zerogpu'`,
          ),
          env.DB.prepare(`SELECT updated_at FROM runtime_config WHERE key = 'hf_token'`),
          env.DB.prepare(`SELECT value, updated_at FROM runtime_config WHERE key = 'space_mode'`),
        ]);
        activeRows = jobsRes;
        providerState = psRes?.results?.[0] || null;
        const tokRow = tokRes?.results?.[0] || null;
        tokenUpdatedAt = tokRow?.updated_at ? Number(tokRow.updated_at) : 0;
        const modeRow = modeRes?.results?.[0] || null;
        const val = typeof modeRow?.value === "string" ? modeRow.value.trim().toLowerCase() : "";
        if (val === "int4" || val === "bf16") {
          spaceModeInfo = { mode: val, updated_at: modeRow?.updated_at ? Number(modeRow.updated_at) : null };
        }
      } catch {
        // Fallback to sequential queries if batch fails (e.g. older snapshot missing runtime_config)
        activeRows = null;
      }
    }

    if (activeRows === null) {
      activeRows = await env.DB
        .prepare(
          `SELECT id, status FROM jobs
           WHERE client_id = ? AND status IN ('QUEUED', 'INITIALIZING', 'GENERATING', 'UPLOADING')
           ORDER BY queue_seq ASC LIMIT 25`,
        )
        .bind(clientId)
        .all();
      providerState = await env.DB
        .prepare(`SELECT available, cooldown_until, quota_remaining_sec, quota_reset_at, last_error, updated_at FROM provider_state WHERE provider_id = 'hf_zerogpu'`)
        .first();
      try {
        const tokRow = await env.DB.prepare(`SELECT updated_at FROM runtime_config WHERE key = 'hf_token'`).first();
        tokenUpdatedAt = tokRow?.updated_at ? Number(tokRow.updated_at) : 0;
      } catch {
        tokenUpdatedAt = 0;
      }
      spaceModeInfo = await getStoredSpaceMode(env);
    }

    const running = [];
    const queued = [];
    for (const r of activeRows?.results || []) {
      if (r.status === STATUS.QUEUED) queued.push(r.id);
      else running.push(r.id);
    }

    const providerUpdatedAt = providerState?.updated_at ? Number(providerState.updated_at) : 0;
    // If the HF token was rotated after the last cached quota measurement,
    // clear the stale old-account quota row so refresh immediately shows 300s.
    if (providerState && tokenUpdatedAt > providerUpdatedAt) {
      await resetHfQuotaState(env.DB, now);
      providerState = null;
    }
    const modeSpec = SPACE_MODES[spaceModeInfo.mode];

    const dailyLimitSec = 300;
    const resetAt = providerState?.quota_reset_at ? Number(providerState.quota_reset_at) : null;
    const quotaResetElapsed = resetAt !== null && resetAt <= now;
    const hasMeasuredQuota =
      !quotaResetElapsed &&
      providerState?.quota_remaining_sec !== null &&
      providerState?.quota_remaining_sec !== undefined;
    const quotaRemainingSec = hasMeasuredQuota
      ? Math.max(0, Math.round(Number(providerState.quota_remaining_sec)))
      : dailyLimitSec;

    // Report 'ready' when the control plane & Space are up instead of misleadingly
    // saying 'warming' during a daily ZeroGPU quota cooldown (the UI already displays
    // the exact quota_remaining_sec and reset countdown separately).
    return json({
      readiness: "ready",
      busy: running.length > 0,
      current: running[0] || null,
      running,
      queued,
      lm_backend: modeSpec.lm_backend,
      flash_precision: modeSpec.flash_precision,
      audio_backend: modeSpec.audio_backend,
      audio_device: "cuda (zerogpu-large)",
      space_mode: modeSpec.mode,
      warmup_seconds: null,
      loop_depth: 2,
      can_initialize: false,
      quota_daily_limit_sec: dailyLimitSec,
      quota_remaining_sec: quotaRemainingSec,
      quota_reset_at: quotaResetElapsed ? null : resetAt,
      quota_source: hasMeasuredQuota ? "measured" : "daily_max",
    });
  }

  if (method === "GET" && path === "/api/logs") {
    const errorsOnly = url.searchParams.get("errors") === "1" || url.searchParams.get("errors") === "true";
    const lines = [];
    const now = nowSeconds();

    const ps = await env.DB
      .prepare(`SELECT available, quota_remaining_sec, quota_reset_at, cooldown_until, last_error, updated_at FROM provider_state WHERE provider_id = 'hf_zerogpu'`)
      .first();
    if (ps) {
      const rem = ps.quota_remaining_sec !== null && ps.quota_remaining_sec !== undefined ? `${Math.round(Number(ps.quota_remaining_sec))}s` : "unknown";
      const resetNote = ps.quota_reset_at && Number(ps.quota_reset_at) > now
        ? ` reset in ${Math.round((Number(ps.quota_reset_at) - now) / 60)}m`
        : "";
      const isErr = Boolean(ps.last_error) && Number(ps.available) === 0;
      if (!errorsOnly || isErr) {
        lines.push({
          text: `[provider:hf_zerogpu] avail=${ps.available} quota_left=${rem}${resetNote}${ps.last_error ? ` err=${ps.last_error}` : ""}`,
          error: isErr,
        });
      }
    } else if (!errorsOnly) {
      lines.push({ text: "[provider:hf_zerogpu] healthy (no quota rejections recorded)", error: false });
    }

    const evQuery = errorsOnly
      ? `SELECT e.id, e.job_id, e.event_type, e.status, e.message, e.created_at
         FROM job_events e
         INNER JOIN jobs j ON j.id = e.job_id
         WHERE j.client_id = ?
           AND (e.event_type IN ('error', 'retry', 'cancel') OR e.status IN ('FAILED', 'CANCELLED'))
         ORDER BY e.id DESC LIMIT 60`
      : `SELECT e.id, e.job_id, e.event_type, e.status, e.message, e.created_at
         FROM job_events e
         INNER JOIN jobs j ON j.id = e.job_id
         WHERE j.client_id = ?
         ORDER BY e.id DESC LIMIT 80`;
    const evRows = await env.DB.prepare(evQuery).bind(clientId).all();
    const ordered = (evRows?.results || []).slice().reverse();
    for (const r of ordered) {
      const ts = new Date(Number(r.created_at) * 1000).toISOString().replace("T", " ").slice(11, 19);
      const isErr = r.event_type === "error" || r.event_type === "retry" || r.status === "FAILED";
      lines.push({
        text: `[${ts} UTC] #${r.id} ${String(r.job_id).slice(0, 8)} ${r.event_type}->${r.status}${r.message ? ` | ${r.message}` : ""}`,
        error: isErr,
      });
    }

    return json({ available: true, lines });
  }

  // GET /api/admin/hf-token -> status only (NEVER returns token plaintext)
  if (method === "GET" && path === "/api/admin/hf-token") {
    let row = null;
    try {
      row = await env.DB.prepare(`SELECT meta_json, updated_at FROM runtime_config WHERE key = 'hf_token'`).first();
    } catch {
      row = null;
    }
    let meta = {};
    if (row?.meta_json) {
      try {
        meta = JSON.parse(row.meta_json) || {};
      } catch {
        meta = {};
      }
    }
    const envConfigured = Boolean(typeof env.HF_TOKEN === "string" && env.HF_TOKEN.trim());
    return json({
      configured: Boolean(row) || envConfigured,
      source: row ? "app" : envConfigured ? "server_secret" : "none",
      username: meta.username || null,
      updated_at: row?.updated_at || null,
    });
  }

  // POST /api/admin/hf-token -> validate new HF token, save to D1, sync Space secret
  if (method === "POST" && path === "/api/admin/hf-token") {
    const parsed = await readBoundedJson(request);
    if (!parsed.ok) return compatError(parsed.status, parsed.message);
    const newToken = typeof parsed.data.token === "string" ? parsed.data.token.trim() : "";
    if (!newToken.startsWith("hf_") || newToken.length < 20) {
      return compatError(400, "Invalid Hugging Face token format (must start with hf_).");
    }

    // Validate token directly against Hugging Face API before saving
    let username = null;
    try {
      const whoRes = await fetch("https://huggingface.co/api/whoami-v2", {
        headers: { Authorization: `Bearer ${newToken}`, "User-Agent": "ace-music-control-plane/2.3" },
      });
      if (!whoRes.ok) {
        return compatError(400, `Hugging Face rejected this token (HTTP ${whoRes.status}).`);
      }
      const who = await whoRes.json();
      username = who?.name || null;
    } catch (e) {
      return compatError(502, `Could not reach Hugging Face to validate token: ${e?.message || e}`);
    }

    let prevRow = null;
    try {
      prevRow = await env.DB
        .prepare(`SELECT value, updated_at FROM runtime_config WHERE key = 'hf_token'`)
        .first();
    } catch {
      prevRow = null;
    }
    const prevToken = typeof prevRow?.value === "string" ? prevRow.value.trim() : "";
    const tokenChanged = prevToken !== newToken;

    const now = nowSeconds();
    const storedUpdatedAt = tokenChanged ? now : Number(prevRow?.updated_at || now);
    const metaJson = JSON.stringify({ username });
    await env.DB
      .prepare(
        `INSERT INTO runtime_config (key, value, meta_json, updated_at)
         VALUES ('hf_token', ?, ?, ?)
         ON CONFLICT(key) DO UPDATE SET
           value = excluded.value,
           meta_json = excluded.meta_json,
           updated_at = excluded.updated_at`,
      )
      .bind(newToken, metaJson, storedUpdatedAt)
      .run();

    // New token means fresh ZeroGPU quota — clear the stale cached row and wake quota_wait jobs
    let quotaReset = false;
    let wokenJobs = 0;
    if (tokenChanged) {
      await resetHfQuotaState(env.DB, now);
      quotaReset = true;
      const waitingRes = await env.DB
        .prepare(
          `SELECT id FROM jobs
           WHERE status = 'QUEUED' AND progress_stage = 'quota_wait'
           ORDER BY queue_seq ASC
           LIMIT 25`,
        )
        .all();
      for (const row of waitingRes?.results || []) {
        await env.DB
          .prepare(
            `UPDATE jobs
             SET progress_stage = NULL,
                 next_retry_at = NULL,
                 last_enqueued_at = ?,
                 updated_at = ?
             WHERE id = ?`,
          )
          .bind(now, now, row.id)
          .run();
        if (env.JOBS_QUEUE) {
          await env.JOBS_QUEUE.send({ job_id: row.id, reason: "hf_token_rotated", ts: now });
        }
        await recordEvent(env.DB, row.id, "re_enqueued", STATUS.QUEUED, "HF token rotated — quota reset, re-enqueued automatically", null, now);
        wokenJobs++;
      }
    }

    // Best-effort sync to HF Space secret ONLY when the token belongs to the Space owner
    // (rotating a secondary account's quota token must not overwrite the owner upload token).
    let spaceSecretUpdated = false;
    const spaceRepo = typeof env.HF_SPACE_REPO === "string" && env.HF_SPACE_REPO.trim()
      ? env.HF_SPACE_REPO.trim()
      : username
        ? `${username}/ace-music-zerogpu-worker`
        : "";
    const spaceOwner = spaceRepo.includes("/") ? spaceRepo.split("/")[0].toLowerCase() : "";
    const isSpaceOwnerToken = Boolean(spaceOwner && username && username.toLowerCase() === spaceOwner);
    if (spaceRepo && isSpaceOwnerToken) {
      try {
        const spRes = await fetch(`https://huggingface.co/api/spaces/${spaceRepo}/secrets`, {
          method: "POST",
          headers: {
            Authorization: `Bearer ${newToken}`,
            "Content-Type": "application/json",
            "User-Agent": "ace-music-control-plane/2.3",
          },
          body: JSON.stringify({ key: "HF_TOKEN", value: newToken }),
        });
        spaceSecretUpdated = spRes.ok;
      } catch {
        spaceSecretUpdated = false;
      }
    }

    return json({
      ok: true,
      configured: true,
      source: "app",
      username,
      space_secret_updated: spaceSecretUpdated,
      quota_reset: quotaReset,
      woken_jobs: wokenJobs,
      updated_at: storedUpdatedAt,
      message: spaceSecretUpdated
        ? `HF token verified (@${username || "ok"})${quotaReset ? ", quota reset to 300s," : ""} and synced to Cloudflare + Space.`
        : `HF token verified (@${username || "ok"})${quotaReset ? ", quota reset to 300s," : ""} and saved on Cloudflare.`,
    });
  }

  // GET /api/admin/space-mode -> current precision/quota mode on the HF Space
  if (method === "GET" && path === "/api/admin/space-mode") {
    const info = await getStoredSpaceMode(env);
    const spec = SPACE_MODES[info.mode];
    let hasToken = Boolean(typeof env.HF_TOKEN === "string" && env.HF_TOKEN.trim());
    if (!hasToken) {
      try {
        const tokRow = await env.DB.prepare(`SELECT value FROM runtime_config WHERE key = 'hf_token'`).first();
        hasToken = Boolean(tokRow?.value);
      } catch {
        hasToken = false;
      }
    }
    return json({
      mode: spec.mode,
      label: spec.label,
      lm_folder: spec.lm_folder,
      updated_at: info.updated_at,
      hf_token_configured: hasToken,
    });
  }

  // POST /api/admin/space-mode -> switch HF Space vars between bf16 (max quality) and int4 (more songs/day)
  if (method === "POST" && path === "/api/admin/space-mode") {
    const parsed = await readBoundedJson(request);
    if (!parsed.ok) return compatError(parsed.status, parsed.message);
    const targetMode = typeof parsed.data.mode === "string" ? parsed.data.mode.trim().toLowerCase() : "";
    const spec = SPACE_MODES[targetMode];
    if (!spec) {
      return compatError(400, "Invalid mode. Use 'bf16' (Max Quality) or 'int4' (More Songs/Day).");
    }

    let hfToken = typeof env.HF_TOKEN === "string" ? env.HF_TOKEN.trim() : "";
    let username = null;
    try {
      const tokRow = await env.DB.prepare(`SELECT value, meta_json FROM runtime_config WHERE key = 'hf_token'`).first();
      if (tokRow?.value) {
        hfToken = String(tokRow.value).trim();
        if (tokRow.meta_json) {
          const meta = JSON.parse(tokRow.meta_json) || {};
          username = meta.username || null;
        }
      }
    } catch {
      // Fallback to env.HF_TOKEN
    }
    if (!hfToken) {
      return compatError(400, "No HF token configured. Add one in Connect -> Hugging Face Token first.");
    }

    const spaceRepo = typeof env.HF_SPACE_REPO === "string" && env.HF_SPACE_REPO.trim()
      ? env.HF_SPACE_REPO.trim()
      : username
        ? `${username}/ace-music-zerogpu-worker`
        : "Guesmia/ace-music-zerogpu-worker";

    const updatedVars = [];
    for (const [key, value] of Object.entries(spec.variables)) {
      const res = await fetch(`https://huggingface.co/api/spaces/${spaceRepo}/variables`, {
        method: "POST",
        headers: {
          Authorization: `Bearer ${hfToken}`,
          "Content-Type": "application/json",
          "User-Agent": "ace-music-control-plane/2.3",
        },
        body: JSON.stringify({ key, value }),
      });
      if (!res.ok) {
        return compatError(502, `Hugging Face rejected variable ${key} (HTTP ${res.status}). Check token write permission.`);
      }
      updatedVars.push(key);
    }

    const now = nowSeconds();
    await env.DB
      .prepare(
        `INSERT INTO runtime_config (key, value, meta_json, updated_at)
         VALUES ('space_mode', ?, ?, ?)
         ON CONFLICT(key) DO UPDATE SET
           value = excluded.value,
           meta_json = excluded.meta_json,
           updated_at = excluded.updated_at`,
      )
      .bind(spec.mode, JSON.stringify({ space_repo: spaceRepo, lm_folder: spec.lm_folder, updated_vars: updatedVars }), now)
      .run();

    return json({
      ok: true,
      mode: spec.mode,
      label: spec.label,
      lm_folder: spec.lm_folder,
      updated_at: now,
      restarting: true,
      message: `Switched to ${spec.label}. Space is restarting (~1–2 min).`,
    });
  }

  if (method === "GET" && path === "/api/export/formats") {
    const storageConfigured = (env.STORAGE_BACKEND || "unconfigured").toLowerCase() !== "unconfigured";
    const formats = [...ALLOWED_FORMATS].map((id) => ({
      id,
      media: FORMAT_MEDIA[id] || "application/octet-stream",
      available: storageConfigured,
      reason: storageConfigured ? null : "Audio storage backend pending configuration (no R2).",
    }));
    return json({ formats });
  }

  if (method === "GET" && path === "/api/examples") {
    return json({ examples: [] });
  }

  if (method === "GET" && path === "/api/prompts") {
    return json({ prompts: [] });
  }

  if (method === "GET" && path === "/api/library") {
    return json({ workspaces: [{ id: "default", name: "" }], playlists: [] });
  }

  if (method === "POST" && path === "/api/library") {
    const parsed = await readBoundedJson(request);
    if (!parsed.ok) return compatError(parsed.status, parsed.message);
    if (parsed.data.action === "delete_song" && parsed.data.id) {
      const targetId = String(parsed.data.id);
      if (!JOB_ID_RE.test(targetId)) return compatError(400, "Malformed song ID.");
      const delRes = await cancelOrDeleteJob(env.DB, targetId, clientId);
      if (delRes?.deleted_job) {
        await deleteStoredAudio(delRes.deleted_job, env);
      }
      return json({ workspaces: [{ id: "default", name: "" }], playlists: [] });
    }
    return compatError(501, `Library action '${parsed.data.action || ""}' is not supported on the cloud control plane.`);
  }

  // POST /api/sessions -> creates job(s) preserving all Android CreateSongRequest options (incl. batch 1..4)
  if (method === "POST" && path === "/api/sessions") {
    const parsed = await readBoundedJson(request);
    if (!parsed.ok) return compatError(parsed.status, parsed.message);

    const raw = parsed.data;
    const batchCount = Math.max(1, Math.min(4, Number(raw.batch || 1) || 1));
    const headerKey = request.headers.get("idempotency-key");
    const maxPerHour = Math.max(1, Number(env.RATE_LIMIT_MAX_PER_HOUR || 20));
    const batchIds = [];
    let firstJob = null;

    for (let i = 0; i < batchCount; i++) {
      const rl = await checkRateLimit(env.DB, clientId, maxPerHour);
      if (!rl.allowed) {
        if (batchIds.length === 0) {
          return compatError(429, `Rate limit exceeded (${rl.limit}/hour).`);
        }
        break;
      }
      const itemRaw = i === 0 ? raw : { ...raw, seed: raw.seed !== undefined && raw.seed !== null ? Number(raw.seed) + i : undefined };
      const itemKey = headerKey ? (batchCount > 1 ? `${headerKey}-${i}` : headerKey) : null;
      const validated = await validateCreateJob(itemRaw, itemKey);
      if (!validated.ok) return compatError(400, validated.message);

      const created = await createOrDeduplicateJob(env.DB, clientId, validated.value, env);
      if (!created.ok) {
        if (batchIds.length === 0) return compatError(created.status, created.message);
        break;
      }

      if (!created.deduplicated && env.JOBS_QUEUE) {
        const enqueueTs = nowSeconds();
        await env.JOBS_QUEUE.send({ job_id: created.job.id, reason: "created_compat", ts: enqueueTs });
        await env.DB.prepare(`UPDATE jobs SET last_enqueued_at = ? WHERE id = ?`).bind(enqueueTs, created.job.id).run();
        await recordEvent(env.DB, created.job.id, "enqueued", STATUS.QUEUED, "Dispatched to queue", null, enqueueTs);
      }

      if (!firstJob) firstJob = created.job;
      batchIds.push(created.job.id);
    }

    return json(
      {
        id: firstJob.id,
        status: JOB_TO_ANDROID_STATUS[firstJob.status] || "queued",
        batch: batchIds,
        options: {
          seed: firstJob.seed ?? null,
          duration: firstJob.duration_sec ?? null,
          sampler: firstJob.sampler,
          steps: firstJob.steps,
        },
      },
      202,
    );
  }

  // GET /api/sessions -> owner-scoped library page
  if (method === "GET" && path === "/api/sessions") {
    const query = (url.searchParams.get("q") || "").trim().toLowerCase();
    const offset = Math.max(0, Number(url.searchParams.get("offset") || 0) || 0);
    const workspace = (url.searchParams.get("workspace") || "").trim();
    const pageSize = 25;

    const rows = await env.DB
      .prepare(`SELECT * FROM jobs WHERE client_id = ? ORDER BY updated_at DESC, queue_seq DESC LIMIT ? OFFSET ?`)
      .bind(clientId, pageSize + 1, offset)
      .all();
    const allRows = rows?.results || [];
    const more = allRows.length > pageSize;
    const filtered = allRows
      .slice(0, pageSize)
      .map(formatLegacySessionItem)
      .filter((item) => (!workspace || workspace === "all" || item.workspace === workspace))
      .filter((item) => (!query || item.title.toLowerCase().includes(query) || item.caption.toLowerCase().includes(query)));

    return json({ sessions: filtered, more });
  }

  // GET /api/sessions/:id
  const detailMatch = path.match(/^\/api\/sessions\/([^/]+)$/);
  if (method === "GET" && detailMatch) {
    const jobId = detailMatch[1];
    if (!JOB_ID_RE.test(jobId)) return compatError(400, "Malformed session ID.");
    const job = await env.DB.prepare(`SELECT * FROM jobs WHERE id = ?`).bind(jobId).first();
    if (!job || job.client_id !== clientId) return compatError(404, "Session not found.");
    return json(formatLegacySongDetail(job));
  }

  // GET /api/sessions/:id/events?since=N&progress=1
  const eventsMatch = path.match(/^\/api\/sessions\/([^/]+)\/events$/);
  if (method === "GET" && eventsMatch) {
    const jobId = eventsMatch[1];
    if (!JOB_ID_RE.test(jobId)) return compatError(400, "Malformed session ID.");
    const job = await env.DB.prepare(`SELECT * FROM jobs WHERE id = ?`).bind(jobId).first();
    if (!job || job.client_id !== clientId) return compatError(404, "Session not found.");
    const since = Math.max(0, Number(url.searchParams.get("since") || 0) || 0);
    const evRows = await env.DB
      .prepare(`SELECT id, event_type, status, message, created_at FROM job_events WHERE job_id = ? AND id > ? ORDER BY id ASC LIMIT 100`)
      .bind(jobId, since)
      .all();

    const events = (evRows?.results || []).map((e) => ({
      seq: e.id,
      event: e.event_type === "transition" ? "status" : e.event_type,
      status: JOB_TO_ANDROID_STATUS[e.status] || e.status.toLowerCase(),
      stage: job.progress_stage || null,
      message: e.message || null,
      elapsed: job.started_at ? Math.max(0, e.created_at - job.started_at) : null,
    }));

    return json({
      status: JOB_TO_ANDROID_STATUS[job.status] || "queued",
      events,
      progress: {
        stage: job.progress_stage || (job.status === STATUS.QUEUED ? "queued" : ""),
        // Honest progress only: never fabricate numeric totals.
        current: job.progress_pct !== null && job.progress_pct !== undefined ? Math.round(Number(job.progress_pct)) : 0,
        total: job.progress_pct !== null && job.progress_pct !== undefined ? 100 : null,
      },
    });
  }

  // POST /api/sessions/:id/stop -> cancel job
  const stopMatch = path.match(/^\/api\/sessions\/([^/]+)\/stop$/);
  if (method === "POST" && stopMatch) {
    const jobId = stopMatch[1];
    if (!JOB_ID_RE.test(jobId)) return compatError(400, "Malformed session ID.");
    const res = await cancelOrDeleteJob(env.DB, jobId, clientId);
    if (!res.ok) return compatError(res.status, res.message);
    return json({ id: jobId, status: "stopped", action: res.action });
  }

  // POST /api/sessions/:id/song -> update song title/workspace metadata in options_json
  const songMetaMatch = path.match(/^\/api\/sessions\/([^/]+)\/song$/);
  if (method === "POST" && songMetaMatch) {
    const jobId = songMetaMatch[1];
    if (!JOB_ID_RE.test(jobId)) return compatError(400, "Malformed session ID.");
    const job = await env.DB.prepare(`SELECT * FROM jobs WHERE id = ?`).bind(jobId).first();
    if (!job || job.client_id !== clientId) return compatError(404, "Session not found.");
    const parsed = await readBoundedJson(request);
    if (!parsed.ok) return compatError(parsed.status, parsed.message);
    const opts = parseOpts(job);
    if (typeof parsed.data.title === "string" && parsed.data.title.trim()) {
      opts.title = parsed.data.title.trim().slice(0, 120);
    }
    if (typeof parsed.data.workspace === "string" && parsed.data.workspace.trim()) {
      opts.workspace = parsed.data.workspace.trim().slice(0, 64);
    }
    await env.DB
      .prepare(`UPDATE jobs SET options_json = ?, updated_at = ? WHERE id = ? AND client_id = ?`)
      .bind(JSON.stringify(opts), nowSeconds(), jobId, clientId)
      .run();
    return json({ ok: true, id: jobId });
  }

  // GET /api/sessions/:id/:format -> delegates to cardless pluggable storage (Range-aware)
  const audioMatch = path.match(/^\/api\/sessions\/([^/]+)\/(mp3|wav|flac|ogg|opus|m4a)$/);
  if (method === "GET" && audioMatch) {
    const jobId = audioMatch[1];
    if (!JOB_ID_RE.test(jobId)) return compatError(400, "Malformed session ID.");
    const job = await env.DB.prepare(`SELECT * FROM jobs WHERE id = ?`).bind(jobId).first();
    if (!job || job.client_id !== clientId) return compatError(404, "Session not found.");
    if (job.status !== STATUS.COMPLETED) {
      return compatError(409, `Audio not ready yet (status: ${JOB_TO_ANDROID_STATUS[job.status] || job.status}).`);
    }
    return serveStoredAudio(job, env, request);
  }

  // Server-local legacy features remain available on direct Kaggle/self-host mode.
  return compatError(
    501,
    `Endpoint ${method} ${path} requires a stateful local-disk host or Phase 5 storage backend and is not active on the Phase 2.2 control plane.`,
  );
}
