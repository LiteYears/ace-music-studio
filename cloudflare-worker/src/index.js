// Cloudflare Worker entrypoint: HTTP fetch, Queue consumer, and Cron reconciliation.

import { handleRequest } from "./handlers.js";
import { STATUS, claimJobForWorker, failOrRetryJob, holdJobForQuota, reconcileJobs } from "./lifecycle.js";
import { createHfZeroGpuDispatcher } from "./providers/hf_zerogpu.js";

/**
 * Consume a batch of queued job messages.
 * Uses env.PROVIDER_DISPATCHER if injected (tests / Phase 4 router), otherwise
 * instantiates the HF ZeroGPU dispatcher when HF_SPACE_URL + HF_WORKER_DISPATCH_TOKEN are set.
 * @param {any} batch
 * @param {Record<string, any>} env
 */
export async function handleQueueBatch(batch, env) {
  const leaseSeconds = Math.max(30, Number(env.LEASE_SECONDS || 180));
  const dispatcher = env.PROVIDER_DISPATCHER || createHfZeroGpuDispatcher(env);

  for (const msg of batch.messages || []) {
    const jobId = msg?.body?.job_id;
    if (!jobId) {
      msg.ack();
      continue;
    }
    try {
      const existing = await env.DB.prepare(`SELECT * FROM jobs WHERE id = ?`).bind(jobId).first();
      if (!existing || existing.status !== STATUS.QUEUED) {
        // Already cancelled, completed, failed, or claimed by another delivery
        msg.ack();
        continue;
      }

      const now = Math.floor(Date.now() / 1000);
      if (existing.next_retry_at && Number(existing.next_retry_at) > now) {
        const delaySeconds = Math.min(300, Math.max(1, Number(existing.next_retry_at) - now));
        msg.retry({ delaySeconds });
        continue;
      }

      // If no provider dispatcher is attached yet, leave the job safely in D1 as QUEUED
      // and ack the message; Cron will re-enqueue until a provider is ready.
      if (!dispatcher || typeof dispatcher.dispatch !== "function") {
        msg.ack();
        continue;
      }

      const claimed = await claimJobForWorker(
        env.DB,
        jobId,
        dispatcher.workerId || "dispatcher",
        dispatcher.providerId || "unassigned",
        leaseSeconds,
      );
      if (!claimed) {
        const recheck = await env.DB.prepare(`SELECT status, next_retry_at FROM jobs WHERE id = ?`).bind(jobId).first();
        if (recheck && recheck.status === STATUS.QUEUED && recheck.next_retry_at && Number(recheck.next_retry_at) > now) {
          msg.retry({ delaySeconds: Math.min(300, Math.max(1, Number(recheck.next_retry_at) - now)) });
        } else {
          msg.ack();
        }
        continue;
      }

      const result = await dispatcher.dispatch(claimed);
      if (result?.ok) {
        if (result.provider_job_id) {
          await env.DB
            .prepare(`UPDATE jobs SET provider_job_id = ?, updated_at = ? WHERE id = ?`)
            .bind(String(result.provider_job_id).slice(0, 128), now, jobId)
            .run();
        }
        msg.ack();
      } else if (result?.quota_exhausted || result?.error_code === "QUOTA_EXHAUSTED") {
        // Never burn retry attempts or send to DLQ on daily quota exhaustion.
        // Cron reconcileJobs() will automatically wake & re-enqueue when quota resets.
        await holdJobForQuota(
          env.DB,
          jobId,
          result?.error_message || "Daily ZeroGPU quota exhausted; queued until reset.",
          result?.retry_at || (now + 3600),
        );
        msg.ack();
      } else {
        const retryable = result?.retryable !== false;
        const failRes = await failOrRetryJob(
          env.DB,
          jobId,
          dispatcher.workerId || "dispatcher",
          result?.error_code || "PROVIDER_UNAVAILABLE",
          result?.error_message || "No compute provider available.",
          retryable,
        );
        if (failRes.requeued) {
          const delaySeconds = Math.min(300, Math.max(1, Number(failRes.backoff_sec || 30)));
          msg.retry({ delaySeconds });
        } else {
          msg.ack();
        }
      }
    } catch (err) {
      await failOrRetryJob(env.DB, jobId, null, "DISPATCH_EXCEPTION", String(err?.message || err), true);
      msg.retry();
    }
  }
}

export default {
  async fetch(request, env) {
    return handleRequest(request, env);
  },

  async queue(batch, env) {
    return handleQueueBatch(batch, env);
  },

  async scheduled(_controller, env) {
    return reconcileJobs(env.DB, env.JOBS_QUEUE, env);
  },
};
