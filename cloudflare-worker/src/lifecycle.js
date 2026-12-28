// Authoritative D1 job lifecycle, state machine, duplicate prevention, leasing & reconciliation.

export const STATUS = Object.freeze({
  QUEUED: "QUEUED",
  INITIALIZING: "INITIALIZING",
  GENERATING: "GENERATING",
  UPLOADING: "UPLOADING",
  COMPLETED: "COMPLETED",
  FAILED: "FAILED",
  CANCELLED: "CANCELLED",
});

export const ACTIVE_STATUSES = [
  STATUS.QUEUED,
  STATUS.INITIALIZING,
  STATUS.GENERATING,
  STATUS.UPLOADING,
];

export const TERMINAL_STATUSES = new Set([
  STATUS.COMPLETED,
  STATUS.FAILED,
  STATUS.CANCELLED,
]);

/** Strict state transition table — prevents impossible or late-overwrite transitions. */
export const ALLOWED_TRANSITIONS = Object.freeze({
  [STATUS.QUEUED]: new Set([STATUS.INITIALIZING, STATUS.FAILED, STATUS.CANCELLED]),
  [STATUS.INITIALIZING]: new Set([STATUS.GENERATING, STATUS.QUEUED, STATUS.FAILED, STATUS.CANCELLED]),
  [STATUS.GENERATING]: new Set([STATUS.UPLOADING, STATUS.QUEUED, STATUS.FAILED, STATUS.CANCELLED]),
  [STATUS.UPLOADING]: new Set([STATUS.COMPLETED, STATUS.QUEUED, STATUS.FAILED, STATUS.CANCELLED]),
  [STATUS.COMPLETED]: new Set([]),
  [STATUS.FAILED]: new Set([STATUS.QUEUED]), // Manual/admin retry only (guarded)
  [STATUS.CANCELLED]: new Set([]),
});

export function nowSeconds() {
  return Math.floor(Date.now() / 1000);
}

export function canTransition(fromStatus, toStatus) {
  const allowed = ALLOWED_TRANSITIONS[fromStatus];
  return Boolean(allowed && allowed.has(toStatus));
}

export async function recordEvent(db, jobId, eventType, status, message = null, metadata = null, ts = nowSeconds()) {
  await db
    .prepare(
      `INSERT INTO job_events (job_id, event_type, status, message, metadata_json, created_at)
       VALUES (?, ?, ?, ?, ?, ?)`,
    )
    .bind(jobId, eventType, status, message, metadata ? JSON.stringify(metadata) : null, ts)
    .run();
}

/**
 * Fixed-window per-client hourly rate limiter stored in D1.
 * @param {any} db
 * @param {string} clientId
 * @param {number} maxPerHour
 * @param {number} [ts]
 */
export async function checkRateLimit(db, clientId, maxPerHour = 20, ts = nowSeconds()) {
  const windowStart = Math.floor(ts / 3600) * 3600;
  await db
    .prepare(
      `INSERT INTO rate_limits (client_id, window_start, count)
       VALUES (?, ?, 1)
       ON CONFLICT(client_id, window_start) DO UPDATE SET count = count + 1`,
    )
    .bind(clientId, windowStart)
    .run();
  const row = await db
    .prepare(`SELECT count FROM rate_limits WHERE client_id = ? AND window_start = ?`)
    .bind(clientId, windowStart)
    .first();
  const count = Number(row?.count ?? 0);
  return {
    allowed: count <= maxPerHour,
    count,
    limit: maxPerHour,
    reset_at: windowStart + 3600,
  };
}

/**
 * Compute 1-based queue position for a QUEUED job (returns null if not QUEUED).
 * @param {any} db
 * @param {Record<string, any>} job
 */
export async function getQueuePosition(db, job) {
  if (!job || job.status !== STATUS.QUEUED) return null;
  const row = await db
    .prepare(`SELECT COUNT(*) AS ahead FROM jobs WHERE status = 'QUEUED' AND queue_seq < ?`)
    .bind(job.queue_seq)
    .first();
  return Number(row?.ahead ?? 0) + 1;
}

/**
 * Count active (non-terminal) jobs owned by clientId.
 */
export async function countActiveJobs(db, clientId) {
  const row = await db
    .prepare(
      `SELECT COUNT(*) AS cnt FROM jobs
       WHERE client_id = ? AND status IN ('QUEUED', 'INITIALIZING', 'GENERATING', 'UPLOADING')`,
    )
    .bind(clientId)
    .first();
  return Number(row?.cnt ?? 0);
}

/**
 * Atomically allocate the next monotonic queue_seq.
 */
async function nextQueueSeq(db) {
  const row = await db
    .prepare(`UPDATE counters SET value = value + 1 WHERE name = 'queue_seq' RETURNING value`)
    .first();
  if (!row || row.value === undefined) {
    throw new Error("Counter 'queue_seq' missing from D1 counters table.");
  }
  return Number(row.value);
}

/**
 * Create a job with two layers of duplicate prevention:
 *   1. Exact idempotency_key match for the same client (returns existing job, even if completed).
 *   2. Active content-hash match (same client + same canonical params while job is active).
 */
export async function createOrDeduplicateJob(db, clientId, validated, env) {
  const ts = nowSeconds();
  const maxAttempts = Math.max(1, Number(env.DEFAULT_MAX_ATTEMPTS || 3));
  const maxActive = Math.max(1, Number(env.MAX_ACTIVE_JOBS_PER_CLIENT || 3));

  // Layer 1: Explicit Idempotency-Key deduplication
  if (validated.idempotency_key) {
    const existing = await db
      .prepare(`SELECT * FROM jobs WHERE client_id = ? AND idempotency_key = ?`)
      .bind(clientId, validated.idempotency_key)
      .first();
    if (existing) {
      await recordEvent(db, existing.id, "deduplicated", existing.status, "Matched idempotency_key", null, ts);
      return { ok: true, job: existing, deduplicated: true, reason: "idempotency_key" };
    }
  }

  // Layer 2: Active identical request_hash deduplication (protects GPU quota from double-taps)
  const dupActive = await db
    .prepare(
      `SELECT * FROM jobs
       WHERE client_id = ? AND request_hash = ?
         AND status IN ('QUEUED', 'INITIALIZING', 'GENERATING', 'UPLOADING')
       ORDER BY queue_seq ASC LIMIT 1`,
    )
    .bind(clientId, validated.request_hash)
    .first();
  if (dupActive) {
    await recordEvent(db, dupActive.id, "deduplicated", dupActive.status, "Matched active request_hash", null, ts);
    return { ok: true, job: dupActive, deduplicated: true, reason: "active_duplicate" };
  }

  // Enforce per-client concurrent active job cap
  const activeCount = await countActiveJobs(db, clientId);
  if (activeCount >= maxActive) {
    return {
      ok: false,
      status: 429,
      code: "TOO_MANY_ACTIVE_JOBS",
      message: `Maximum of ${maxActive} active jobs allowed per client.`,
    };
  }

  const jobId = crypto.randomUUID();
  const queueSeq = await nextQueueSeq(db);

  try {
    await db
      .prepare(
        `INSERT INTO jobs (
          id, queue_seq, client_id, idempotency_key, request_hash,
          status, prompt, lyrics, duration_sec, seed, sampler, steps,
          output_format, options_json, max_attempts, last_enqueued_at,
          created_at, updated_at
        ) VALUES (?, ?, ?, ?, ?, 'QUEUED', ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)`,
      )
      .bind(
        jobId,
        queueSeq,
        clientId,
        validated.idempotency_key,
        validated.request_hash,
        validated.prompt,
        validated.lyrics,
        validated.duration_sec,
        validated.seed,
        validated.sampler,
        validated.steps,
        validated.output_format,
        validated.options_json,
        maxAttempts,
        0,
        ts,
        ts,
      )
      .run();
  } catch (err) {
    // Handle concurrent idempotency_key race via UNIQUE index
    const msg = String(err?.message || err);
    if (validated.idempotency_key && msg.toLowerCase().includes("unique")) {
      const winner = await db
        .prepare(`SELECT * FROM jobs WHERE client_id = ? AND idempotency_key = ?`)
        .bind(clientId, validated.idempotency_key)
        .first();
      if (winner) {
        return { ok: true, job: winner, deduplicated: true, reason: "idempotency_key" };
      }
    }
    throw err;
  }

  await recordEvent(db, jobId, "created", STATUS.QUEUED, "Job accepted", { queue_seq: queueSeq }, ts);
  const job = await db.prepare(`SELECT * FROM jobs WHERE id = ?`).bind(jobId).first();
  return { ok: true, job, deduplicated: false, reason: null };
}

/**
 * Atomically claim a QUEUED job for a worker lease (compare-and-swap).
 */
export async function claimJobForWorker(db, jobId, workerId, providerId, leaseSeconds = 180, ts = nowSeconds()) {
  const leaseExpires = ts + leaseSeconds;
  const res = await db
    .prepare(
      `UPDATE jobs
       SET status = 'INITIALIZING',
           provider_id = ?,
           lease_owner = ?,
           lease_expires_at = ?,
           attempt_count = attempt_count + 1,
           next_retry_at = NULL,
           progress_stage = 'initializing',
           progress_pct = NULL,
           started_at = COALESCE(started_at, ?),
           updated_at = ?
       WHERE id = ?
         AND status = 'QUEUED'
         AND (next_retry_at IS NULL OR next_retry_at <= ?)`,
    )
    .bind(providerId, workerId, leaseExpires, ts, ts, jobId, ts)
    .run();

  const changed = Number(res?.meta?.changes ?? 0);
  if (changed === 0) return null;
  await recordEvent(db, jobId, "transition", STATUS.INITIALIZING, `Claimed by ${workerId}`, { provider_id: providerId }, ts);
  return db.prepare(`SELECT * FROM jobs WHERE id = ?`).bind(jobId).first();
}

/**
 * Advance an active job's status and refresh its lease (never overwrites terminal states).
 */
export async function updateJobProgress(db, jobId, workerId, toStatus, stage, pct, leaseSeconds = 180, ts = nowSeconds()) {
  const job = await db.prepare(`SELECT * FROM jobs WHERE id = ?`).bind(jobId).first();
  if (!job) return { ok: false, status: 404, code: "JOB_NOT_FOUND", message: "Job not found." };
  if (TERMINAL_STATUSES.has(job.status)) {
    return { ok: false, status: 409, code: "JOB_TERMINAL", message: `Job is already ${job.status}.` };
  }
  if (!job.lease_owner || job.lease_owner !== workerId) {
    return { ok: false, status: 409, code: "LEASE_MISMATCH", message: "Lease is held by another worker or job is not claimed." };
  }
  if (toStatus !== job.status && !canTransition(job.status, toStatus)) {
    return { ok: false, status: 409, code: "INVALID_TRANSITION", message: `Cannot transition ${job.status} -> ${toStatus}.` };
  }
  // Never store fabricated percentages outside 0..100
  const cleanPct = typeof pct === "number" && Number.isFinite(pct) ? Math.max(0, Math.min(100, pct)) : null;

  await db
    .prepare(
      `UPDATE jobs
       SET status = ?,
           progress_stage = COALESCE(?, progress_stage),
           progress_pct = ?,
           lease_expires_at = ?,
           updated_at = ?
       WHERE id = ? AND status = ?`,
    )
    .bind(toStatus, stage || null, cleanPct, ts + leaseSeconds, ts, jobId, job.status)
    .run();

  if (toStatus !== job.status) {
    await recordEvent(db, jobId, "transition", toStatus, stage || null, { pct: cleanPct }, ts);
  }
  const updated = await db.prepare(`SELECT * FROM jobs WHERE id = ?`).bind(jobId).first();
  return { ok: true, job: updated };
}

/**
 * Complete a job atomically (CAS refuses overwriting CANCELLED/FAILED/COMPLETED).
 */
export async function completeJob(db, jobId, workerId, payload, ts = nowSeconds()) {
  const job = await db.prepare(`SELECT * FROM jobs WHERE id = ?`).bind(jobId).first();
  if (!job) return { ok: false, status: 404, code: "JOB_NOT_FOUND", message: "Job not found." };
  if (job.status === STATUS.COMPLETED) {
    return { ok: true, job, idempotent: true };
  }
  if (TERMINAL_STATUSES.has(job.status)) {
    return { ok: false, status: 409, code: "JOB_TERMINAL", message: `Cannot complete job in status ${job.status}.` };
  }
  if (!job.lease_owner || job.lease_owner !== workerId) {
    return { ok: false, status: 409, code: "LEASE_MISMATCH", message: "Lease is held by another worker or job is not claimed." };
  }

  const res = await db
    .prepare(
      `UPDATE jobs
       SET status = 'COMPLETED',
           progress_stage = 'done',
           progress_pct = 100,
           storage_backend = ?,
           storage_key = ?,
           audio_format = ?,
           audio_bytes = ?,
           audio_sha256 = ?,
           audio_duration_sec = ?,
           lease_owner = NULL,
           lease_expires_at = NULL,
           error_code = NULL,
           error_message = NULL,
           completed_at = ?,
           updated_at = ?
       WHERE id = ?
         AND status IN ('INITIALIZING', 'GENERATING', 'UPLOADING')
         AND lease_owner = ?`,
    )
    .bind(
      payload.storage_backend || (payload.storage_key ? "external_url" : "unconfigured"),
      payload.storage_key || null,
      payload.audio_format || job.output_format,
      payload.audio_bytes ?? null,
      payload.audio_sha256 || null,
      payload.audio_duration_sec ?? null,
      ts,
      ts,
      jobId,
      workerId,
    )
    .run();

  if (Number(res?.meta?.changes ?? 0) === 0) {
    return { ok: false, status: 409, code: "STATE_CONFLICT", message: "Job state changed concurrently." };
  }
  await recordEvent(db, jobId, "transition", STATUS.COMPLETED, "Audio ready", { bytes: payload.audio_bytes }, ts);
  const updated = await db.prepare(`SELECT * FROM jobs WHERE id = ?`).bind(jobId).first();
  return { ok: true, job: updated, idempotent: false };
}

/**
 * Fail or retry a job based on retryability and attempt_count < max_attempts.
 */
export async function failOrRetryJob(db, jobId, workerId, errorCode, errorMessage, retryable = true, ts = nowSeconds()) {
  const job = await db.prepare(`SELECT * FROM jobs WHERE id = ?`).bind(jobId).first();
  if (!job) return { ok: false, status: 404, code: "JOB_NOT_FOUND", message: "Job not found." };
  if (TERMINAL_STATUSES.has(job.status)) {
    return { ok: false, status: 409, code: "JOB_TERMINAL", message: `Job is already ${job.status}.` };
  }
  if (workerId && job.lease_owner && job.lease_owner !== workerId) {
    return { ok: false, status: 409, code: "LEASE_MISMATCH", message: "Lease is held by another worker." };
  }

  const canRetry = retryable && Number(job.attempt_count) < Number(job.max_attempts);
  const safeMsg = String(errorMessage || "Inference failed").slice(0, 500);
  let backoffSec = 0;

  if (canRetry) {
    backoffSec = Math.min(900, 30 * (2 ** Math.max(0, Number(job.attempt_count) - 1)));
    await db
      .prepare(
        `UPDATE jobs
         SET status = 'QUEUED',
             progress_stage = 'retry_wait',
             progress_pct = NULL,
             next_retry_at = ?,
             lease_owner = NULL,
             lease_expires_at = NULL,
             error_code = ?,
             error_message = ?,
             updated_at = ?
         WHERE id = ? AND status NOT IN ('COMPLETED', 'FAILED', 'CANCELLED')`,
      )
      .bind(ts + backoffSec, errorCode || "TRANSIENT_ERROR", safeMsg, ts, jobId)
      .run();
    await recordEvent(db, jobId, "retry", STATUS.QUEUED, safeMsg, { error_code: errorCode, backoff_sec: backoffSec }, ts);
  } else {
    await db
      .prepare(
        `UPDATE jobs
         SET status = 'FAILED',
             progress_stage = 'failed',
             lease_owner = NULL,
             lease_expires_at = NULL,
             error_code = ?,
             error_message = ?,
             updated_at = ?
         WHERE id = ? AND status NOT IN ('COMPLETED', 'FAILED', 'CANCELLED')`,
      )
      .bind(errorCode || "GENERATION_FAILED", safeMsg, ts, jobId)
      .run();
    await recordEvent(db, jobId, "error", STATUS.FAILED, safeMsg, { error_code: errorCode }, ts);
  }
  const updated = await db.prepare(`SELECT * FROM jobs WHERE id = ?`).bind(jobId).first();
  return { ok: true, job: updated, requeued: canRetry, backoff_sec: backoffSec };
}

/**
 * Hold a job safely in QUEUED when a provider's daily quota is exhausted.
 * Refunds the claim attempt_count so overnight waits NEVER mark the job FAILED.
 */
export async function holdJobForQuota(db, jobId, errorMessage, retryAt, ts = nowSeconds()) {
  const job = await db.prepare(`SELECT * FROM jobs WHERE id = ?`).bind(jobId).first();
  if (!job) return { ok: false, status: 404, code: "JOB_NOT_FOUND", message: "Job not found." };
  if (TERMINAL_STATUSES.has(job.status)) {
    return { ok: false, status: 409, code: "JOB_TERMINAL", message: `Job is already ${job.status}.` };
  }
  const safeMsg = String(errorMessage || "Daily GPU quota exhausted; waiting for reset.").slice(0, 500);
  const nextRetry = retryAt && Number(retryAt) > ts ? Math.floor(Number(retryAt)) : ts + 3600;

  await db
    .prepare(
      `UPDATE jobs
       SET status = 'QUEUED',
           progress_stage = 'quota_wait',
           progress_pct = NULL,
           attempt_count = MAX(0, attempt_count - 1),
           next_retry_at = ?,
           lease_owner = NULL,
           lease_expires_at = NULL,
           error_code = 'QUOTA_EXHAUSTED',
           error_message = ?,
           updated_at = ?
       WHERE id = ? AND status NOT IN ('COMPLETED', 'FAILED', 'CANCELLED')`,
    )
    .bind(nextRetry, safeMsg, ts, jobId)
    .run();
  await recordEvent(db, jobId, "quota_wait", STATUS.QUEUED, safeMsg, { next_retry_at: nextRetry }, ts);
  const updated = await db.prepare(`SELECT * FROM jobs WHERE id = ?`).bind(jobId).first();
  return { ok: true, job: updated, next_retry_at: nextRetry };
}

/**
 * Cancel an active job or delete a terminal job (returning deleted storage metadata for cleanup).
 */
export async function cancelOrDeleteJob(db, jobId, clientId, ts = nowSeconds()) {
  const job = await db.prepare(`SELECT * FROM jobs WHERE id = ?`).bind(jobId).first();
  if (!job || job.client_id !== clientId) {
    return { ok: false, status: 404, code: "JOB_NOT_FOUND", message: "Job not found." };
  }
  if (!TERMINAL_STATUSES.has(job.status)) {
    await db
      .prepare(
        `UPDATE jobs
         SET status = 'CANCELLED',
             progress_stage = 'cancelled',
             lease_owner = NULL,
             lease_expires_at = NULL,
             cancelled_at = ?,
             updated_at = ?
         WHERE id = ? AND status NOT IN ('COMPLETED', 'FAILED', 'CANCELLED')`,
      )
      .bind(ts, ts, jobId)
      .run();
    await recordEvent(db, jobId, "cancel", STATUS.CANCELLED, "Cancelled by client", null, ts);
    const updated = await db.prepare(`SELECT * FROM jobs WHERE id = ?`).bind(jobId).first();
    return { ok: true, action: "cancelled", job: updated };
  }
  await db.prepare(`DELETE FROM jobs WHERE id = ? AND client_id = ?`).bind(jobId, clientId).run();
  return {
    ok: true,
    action: "deleted",
    job_id: jobId,
    deleted_job: {
      id: job.id,
      storage_backend: job.storage_backend,
      storage_key: job.storage_key,
    },
  };
}

/**
 * Cron reconciliation:
 *   0. Auto-reset expired daily ZeroGPU quota in provider_state.
 *   1. Detect stale leases on INITIALIZING/GENERATING/UPLOADING and requeue or fail them.
 *   2. Wake quota_wait jobs whose reset window passed AND re-enqueue QUEUED jobs
 *      older than QUEUE_REENQUEUE_AFTER_HOURS (default 20h) to survive 24h Queue retention.
 *   3. Prune old rate_limits windows (> 2 hours old).
 */
export async function reconcileJobs(db, queue, env, ts = nowSeconds()) {
  const reenqueueAfterSec = Math.max(1, Number(env.QUEUE_REENQUEUE_AFTER_HOURS || 20)) * 3600;
  let recovered = 0;
  let failed = 0;
  let reenqueued = 0;

  // 0. Auto-reset expired provider daily quota window
  await db
    .prepare(
      `UPDATE provider_state
       SET available = 1,
           quota_remaining_sec = 300,
           quota_reset_at = NULL,
           cooldown_until = NULL,
           last_error = NULL,
           updated_at = ?
       WHERE quota_reset_at IS NOT NULL AND quota_reset_at <= ?`,
    )
    .bind(ts, ts)
    .run();

  // 1. Stale active leases
  const staleRes = await db
    .prepare(
      `SELECT id, attempt_count, max_attempts FROM jobs
       WHERE status IN ('INITIALIZING', 'GENERATING', 'UPLOADING')
         AND lease_expires_at IS NOT NULL
         AND lease_expires_at <= ?
       LIMIT 25`,
    )
    .bind(ts)
    .all();

  for (const row of staleRes?.results || []) {
    const out = await failOrRetryJob(db, row.id, null, "WORKER_LEASE_EXPIRED", "Worker lease expired before completion.", true, ts);
    if (out.ok && out.requeued) {
      recovered++;
      if (queue) {
        const delaySeconds = Math.min(900, Math.max(0, Number(out.backoff_sec || 0)));
        const sendOpts = delaySeconds > 0 ? { delaySeconds } : undefined;
        await queue.send({ job_id: row.id, reason: "stale_lease_recovery", ts }, sendOpts);
        await db.prepare(`UPDATE jobs SET last_enqueued_at = ?, updated_at = ? WHERE id = ?`).bind(ts, ts, row.id).run();
      }
    } else if (out.ok) {
      failed++;
    }
  }

  // 2. Wake quota_wait jobs whose reset arrived + re-enqueue aged QUEUED jobs (24h retention)
  const agedRes = await db
    .prepare(
      `SELECT id, progress_stage FROM jobs
       WHERE status = 'QUEUED'
         AND (
           (progress_stage = 'quota_wait' AND (next_retry_at IS NULL OR next_retry_at <= ?))
           OR (last_enqueued_at <= ? AND (next_retry_at IS NULL OR next_retry_at <= ?))
         )
       ORDER BY queue_seq ASC
       LIMIT 25`,
    )
    .bind(ts, ts - reenqueueAfterSec, ts)
    .all();

  for (const row of agedRes?.results || []) {
    const isQuotaWake = row.progress_stage === "quota_wait";
    if (queue) {
      await queue.send({ job_id: row.id, reason: isQuotaWake ? "quota_reset_wake" : "retention_reenqueue", ts });
    }
    await db
      .prepare(
        `UPDATE jobs
         SET last_enqueued_at = ?,
             next_retry_at = CASE WHEN progress_stage = 'quota_wait' THEN NULL ELSE next_retry_at END,
             progress_stage = CASE WHEN progress_stage = 'quota_wait' THEN NULL ELSE progress_stage END,
             updated_at = ?
         WHERE id = ?`,
      )
      .bind(ts, ts, row.id)
      .run();
    await recordEvent(
      db,
      row.id,
      "re_enqueued",
      STATUS.QUEUED,
      isQuotaWake ? "Quota window reset — re-enqueued automatically" : "Re-enqueued before 24h queue retention expiry",
      null,
      ts,
    );
    reenqueued++;
  }

  // 3. Cleanup old rate-limit buckets
  await db.prepare(`DELETE FROM rate_limits WHERE window_start < ?`).bind(ts - 7200).run();

  return { recovered, failed, reenqueued };
}
