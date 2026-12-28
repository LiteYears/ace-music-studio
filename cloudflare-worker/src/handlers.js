// HTTP API router for ACE Music Cloudflare Control Plane (Phase 2.1).

import { authenticateClient, authenticateWorker, signAudioUrl, verifyAudioSignature } from "./auth.js";
import { handleCompatRequest } from "./compat.js";
import {
  STATUS,
  cancelOrDeleteJob,
  checkRateLimit,
  completeJob,
  createOrDeduplicateJob,
  failOrRetryJob,
  getQueuePosition,
  nowSeconds,
  recordEvent,
  updateJobProgress,
} from "./lifecycle.js";
import { deleteStoredAudio, serveStoredAudio } from "./storage.js";
import { JOB_ID_RE, readBoundedJson, validateCreateJob } from "./validation.js";

function json(data, status = 200, extraHeaders = {}) {
  return new Response(JSON.stringify(data), {
    status,
    headers: {
      "content-type": "application/json; charset=utf-8",
      "cache-control": "no-store",
      ...extraHeaders,
    },
  });
}

function errorJson(status, code, message, extra = {}) {
  return json({ error: { code, message, ...extra } }, status);
}

/**
 * Format public job response (never leaks secrets or internal lease tokens).
 */
async function formatJob(db, job, env, origin, ts = nowSeconds()) {
  const queuePosition = await getQueuePosition(db, job);
  let audioUrl = null;
  if (job.status === STATUS.COMPLETED && origin) {
    const ttl = Number(env.SIGNED_URL_TTL_SECONDS || 900);
    audioUrl = await signAudioUrl(origin, job.id, job.client_id, env.SIGNING_SECRET, ttl, ts);
  }
  return {
    job_id: job.id,
    status: job.status,
    queue_position: queuePosition,
    progress: {
      stage: job.progress_stage || null,
      // Explicitly null when unknown — never fabricate percentages.
      percent: job.progress_pct !== null && job.progress_pct !== undefined ? Number(job.progress_pct) : null,
    },
    prompt: job.prompt,
    duration_sec: job.duration_sec,
    sampler: job.sampler,
    steps: job.steps,
    output_format: job.output_format,
    provider_id: job.provider_id || null,
    attempt_count: job.attempt_count,
    max_attempts: job.max_attempts,
    audio_url: audioUrl,
    audio_metadata:
      job.status === STATUS.COMPLETED
        ? {
            storage_backend: job.storage_backend,
            format: job.audio_format,
            bytes: job.audio_bytes,
            sha256: job.audio_sha256,
            duration_sec: job.audio_duration_sec,
          }
        : null,
    error: job.error_code || job.error_message ? { code: job.error_code, message: job.error_message } : null,
    created_at: job.created_at,
    updated_at: job.updated_at,
    started_at: job.started_at,
    completed_at: job.completed_at,
    cancelled_at: job.cancelled_at,
  };
}

/**
 * Main HTTP request handler.
 * @param {Request} request
 * @param {Record<string, any>} env
 */
export async function handleRequest(request, env) {
  const url = new URL(request.url);
  const path = url.pathname.replace(/\/+$/, "") || "/";
  const method = request.method.toUpperCase();

  // Public health endpoint (no auth, reveals no secrets)
  if (method === "GET" && path === "/health") {
    return json({
      service: "ace-music-control-plane",
      phase: "2.1",
      status: "ok",
      storage_backend: env.STORAGE_BACKEND || "unconfigured",
    });
  }

  // ---- Internal Worker Callback Routes (X-Worker-Token auth) ----
  const workerMatch = path.match(/^\/internal\/workers\/([^/]+)\/(heartbeat|complete|fail)$/);
  if (method === "POST" && workerMatch) {
    if (!authenticateWorker(request, env)) {
      return errorJson(401, "UNAUTHORIZED_WORKER", "Invalid or missing worker token.");
    }
    const jobId = workerMatch[1];
    const action = workerMatch[2];
    if (!JOB_ID_RE.test(jobId)) {
      return errorJson(400, "INVALID_JOB_ID", "Malformed job ID.");
    }
    const parsed = await readBoundedJson(request);
    if (!parsed.ok) return errorJson(parsed.status, parsed.code, parsed.message);
    const body = parsed.data;
    const workerId = String(body.worker_id || "unknown-worker").slice(0, 64);
    const leaseSec = Math.max(30, Number(env.LEASE_SECONDS || 180));

    if (action === "heartbeat") {
      const targetStatus = body.status || STATUS.GENERATING;
      const res = await updateJobProgress(env.DB, jobId, workerId, targetStatus, body.stage || null, body.percent ?? null, leaseSec);
      if (!res.ok) return errorJson(res.status, res.code, res.message);
      return json({ ok: true, job_id: jobId, status: res.job.status });
    }
    if (action === "complete") {
      const res = await completeJob(env.DB, jobId, workerId, body);
      if (!res.ok) return errorJson(res.status, res.code, res.message);
      if (!res.idempotent) {
        const now = nowSeconds();
        const rawGpu = Number(body.gpu_elapsed_sec ?? body.elapsed_sec);
        const wallFallback = res.job.started_at && res.job.completed_at
          ? Math.max(0, Number(res.job.completed_at) - Number(res.job.started_at))
          : 0;
        const usedSec = Number.isFinite(rawGpu) && rawGpu > 0
          ? Math.min(240, rawGpu)
          : Math.min(240, wallFallback);
        if (usedSec > 0) {
          try {
            const ps = await env.DB
              .prepare(`SELECT quota_remaining_sec, quota_reset_at FROM provider_state WHERE provider_id = 'hf_zerogpu'`)
              .first();
            const resetAt = ps?.quota_reset_at ? Number(ps.quota_reset_at) : null;
            const expired = resetAt !== null && resetAt <= now;
            const baseRem = !expired && ps?.quota_remaining_sec !== null && ps?.quota_remaining_sec !== undefined
              ? Number(ps.quota_remaining_sec)
              : 300;
            const nextRem = Math.max(0, Math.round((baseRem - usedSec) * 100) / 100);
            await env.DB
              .prepare(
                `INSERT INTO provider_state (provider_id, enabled, available, quota_remaining_sec, quota_reset_at, max_duration_sec, cooldown_until, last_error, updated_at)
                 VALUES ('hf_zerogpu', 1, ?, ?, ?, 360, NULL, NULL, ?)
                 ON CONFLICT(provider_id) DO UPDATE SET
                   available = excluded.available,
                   quota_remaining_sec = excluded.quota_remaining_sec,
                   quota_reset_at = excluded.quota_reset_at,
                   updated_at = excluded.updated_at`,
              )
              .bind(nextRem > 0 ? 1 : 0, nextRem, expired ? null : resetAt, now)
              .run();
          } catch {
            // Non-fatal: never fail a completed job callback over quota bookkeeping
          }
        }
      }
      return json({ ok: true, job_id: jobId, status: res.job.status, idempotent: Boolean(res.idempotent) });
    }
    if (action === "fail") {
      const res = await failOrRetryJob(
        env.DB,
        jobId,
        workerId,
        body.error_code || "GENERATION_FAILED",
        body.error_message || "Worker reported failure.",
        body.retryable !== false,
      );
      if (!res.ok) return errorJson(res.status, res.code, res.message);
      if (res.requeued && env.JOBS_QUEUE) {
        const delaySeconds = Math.min(900, Math.max(0, Number(res.backoff_sec || 0)));
        const sendOpts = delaySeconds > 0 ? { delaySeconds } : undefined;
        await env.JOBS_QUEUE.send({ job_id: jobId, reason: "worker_retry", ts: nowSeconds() }, sendOpts);
        await env.DB.prepare(`UPDATE jobs SET last_enqueued_at = ? WHERE id = ?`).bind(nowSeconds(), jobId).run();
      }
      return json({ ok: true, job_id: jobId, status: res.job.status, requeued: Boolean(res.requeued) });
    }
  }

  // ---- Audio Download (Bearer auth OR short-lived HMAC signed URL) ----
  const audioMatch = path.match(/^\/api\/jobs\/([^/]+)\/audio$/);
  if (method === "GET" && audioMatch) {
    const jobId = audioMatch[1];
    if (!JOB_ID_RE.test(jobId)) {
      return errorJson(400, "INVALID_JOB_ID", "Malformed job ID.");
    }
    let clientId = null;
    if (url.searchParams.has("sig")) {
      const v = await verifyAudioSignature(url, jobId, env.SIGNING_SECRET);
      if (!v.ok) return errorJson(v.status, v.code, v.message);
      clientId = v.clientId;
    } else {
      const a = authenticateClient(request, env);
      if (!a.ok) return errorJson(a.status, a.code, a.message);
      clientId = a.clientId;
    }
    const job = await env.DB.prepare(`SELECT * FROM jobs WHERE id = ?`).bind(jobId).first();
    if (!job || job.client_id !== clientId) {
      return errorJson(404, "JOB_NOT_FOUND", "Job not found.");
    }
    if (job.status !== STATUS.COMPLETED) {
      return errorJson(409, "AUDIO_NOT_READY", `Job status is ${job.status}; audio is only available when COMPLETED.`);
    }
    return serveStoredAudio(job, env, request);
  }

  // ---- Legacy Android AceMusicApi.kt Compatibility Layer ----
  if (path.startsWith("/api/")) {
    const compatRes = await handleCompatRequest(request, url, path, env);
    if (compatRes !== null) return compatRes;
  }

  // ---- Authenticated Public Client API ----
  if (path.startsWith("/api/")) {
    const auth = authenticateClient(request, env);
    if (!auth.ok) return errorJson(auth.status, auth.code, auth.message);
    const { clientId } = auth;

    // POST /api/jobs
    if (method === "POST" && path === "/api/jobs") {
      const maxPerHour = Math.max(1, Number(env.RATE_LIMIT_MAX_PER_HOUR || 20));
      const rl = await checkRateLimit(env.DB, clientId, maxPerHour);
      if (!rl.allowed) {
        return errorJson(429, "RATE_LIMITED", `Rate limit exceeded (${rl.limit}/hour).`, { reset_at: rl.reset_at });
      }
      const parsed = await readBoundedJson(request);
      if (!parsed.ok) return errorJson(parsed.status, parsed.code, parsed.message);

      const headerKey = request.headers.get("idempotency-key");
      const validated = await validateCreateJob(parsed.data, headerKey);
      if (!validated.ok) return errorJson(400, validated.code, validated.message);

      const created = await createOrDeduplicateJob(env.DB, clientId, validated.value, env);
      if (!created.ok) return errorJson(created.status, created.code, created.message);

      if (!created.deduplicated && env.JOBS_QUEUE) {
        const enqueueTs = nowSeconds();
        await env.JOBS_QUEUE.send({ job_id: created.job.id, reason: "created", ts: enqueueTs });
        await env.DB.prepare(`UPDATE jobs SET last_enqueued_at = ? WHERE id = ?`).bind(enqueueTs, created.job.id).run();
        created.job.last_enqueued_at = enqueueTs;
        await recordEvent(env.DB, created.job.id, "enqueued", STATUS.QUEUED, "Dispatched to queue", null, enqueueTs);
      }

      const payload = await formatJob(env.DB, created.job, env, url.origin);
      return json(
        {
          ...payload,
          deduplicated: created.deduplicated,
          dedup_reason: created.reason,
        },
        created.deduplicated ? 200 : 202,
      );
    }

    // GET /api/jobs (owner-scoped list)
    if (method === "GET" && path === "/api/jobs") {
      const limit = Math.max(1, Math.min(50, Number(url.searchParams.get("limit") || 20)));
      const rows = await env.DB
        .prepare(`SELECT * FROM jobs WHERE client_id = ? ORDER BY created_at DESC, queue_seq DESC LIMIT ?`)
        .bind(clientId, limit)
        .all();
      const jobs = [];
      for (const row of rows?.results || []) {
        jobs.push(await formatJob(env.DB, row, env, url.origin));
      }
      return json({ jobs, count: jobs.length });
    }

    // GET /api/jobs/:id & DELETE /api/jobs/:id
    const jobMatch = path.match(/^\/api\/jobs\/([^/]+)$/);
    if (jobMatch) {
      const jobId = jobMatch[1];
      if (!JOB_ID_RE.test(jobId)) {
        return errorJson(400, "INVALID_JOB_ID", "Malformed job ID.");
      }
      if (method === "GET") {
        const job = await env.DB.prepare(`SELECT * FROM jobs WHERE id = ?`).bind(jobId).first();
        if (!job || job.client_id !== clientId) {
          return errorJson(404, "JOB_NOT_FOUND", "Job not found.");
        }
        return json(await formatJob(env.DB, job, env, url.origin));
      }
      if (method === "DELETE") {
        const res = await cancelOrDeleteJob(env.DB, jobId, clientId);
        if (!res.ok) return errorJson(res.status, res.code, res.message);
        if (res.action === "cancelled") {
          return json({
            job_id: jobId,
            action: "cancelled",
            status: res.job.status,
            cancelled_at: res.job.cancelled_at,
          });
        }
        if (res.deleted_job) {
          await deleteStoredAudio(res.deleted_job, env);
        }
        return json({ job_id: jobId, action: "deleted" });
      }
    }
  }

  return errorJson(404, "NOT_FOUND", `Route not found: ${method} ${path}`);
}
