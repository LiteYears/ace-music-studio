import assert from "node:assert/strict";
import fs from "node:fs";
import path from "node:path";
import { DatabaseSync } from "node:sqlite";
import { test } from "node:test";
import { fileURLToPath } from "node:url";

import { signAudioUrl } from "../src/auth.js";
import worker, { handleQueueBatch } from "../src/index.js";
import { STATUS, claimJobForWorker, nowSeconds, reconcileJobs } from "../src/lifecycle.js";

const __dirname = path.dirname(fileURLToPath(import.meta.url));
const MIGRATION_SQL = fs.readFileSync(path.join(__dirname, "../migrations/0001_init.sql"), "utf8");

const TOKENS = {
  "client-a": "tok_client_a_secret_001",
  "client-b": "tok_client_b_secret_002",
};
const WORKER_TOKEN = "tok_worker_internal_secret_999";
const SIGNING_SECRET = "hmac_signing_secret_phase21_test";

/**
 * Minimal Cloudflare D1-compatible wrapper over Node 22's built-in node:sqlite DatabaseSync.
 * Loads the exact migrations/0001_init.sql DDL and exposes prepare(sql).bind(...).{first,all,run}().
 */
function createMockD1() {
  const db = new DatabaseSync(":memory:");
  db.exec(MIGRATION_SQL);

  return {
    raw: db,
    prepare(sql) {
      const makeBound = (params) => ({
        async first() {
          const stmt = db.prepare(sql);
          const row = stmt.get(...params);
          return row === undefined ? null : { ...row };
        },
        async all() {
          const stmt = db.prepare(sql);
          const rows = stmt.all(...params).map((r) => ({ ...r }));
          return { results: rows, success: true };
        },
        async run() {
          const stmt = db.prepare(sql);
          const info = stmt.run(...params);
          return {
            success: true,
            meta: {
              changes: Number(info.changes ?? 0),
              last_row_id: Number(info.lastInsertRowid ?? 0),
            },
          };
        },
      });
      return {
        bind(...params) {
          return makeBound(params);
        },
        first() {
          return makeBound([]).first();
        },
        all() {
          return makeBound([]).all();
        },
        run() {
          return makeBound([]).run();
        },
      };
    },
  };
}

function createMockQueue() {
  const sent = [];
  return {
    sent,
    async send(body, options) {
      sent.push({ body, options: options || null });
    },
  };
}

function createEnv(overrides = {}) {
  return {
    DB: createMockD1(),
    JOBS_QUEUE: createMockQueue(),
    ENVIRONMENT: "test",
    RATE_LIMIT_MAX_PER_HOUR: "20",
    MAX_ACTIVE_JOBS_PER_CLIENT: "3",
    DEFAULT_MAX_ATTEMPTS: "3",
    LEASE_SECONDS: "180",
    QUEUE_REENQUEUE_AFTER_HOURS: "20",
    SIGNED_URL_TTL_SECONDS: "900",
    STORAGE_BACKEND: "unconfigured",
    CLIENT_TOKENS_JSON: JSON.stringify(TOKENS),
    WORKER_TOKEN,
    SIGNING_SECRET,
    ...overrides,
  };
}

function req(urlPath, { method = "GET", token = null, headers = {}, body = undefined } = {}) {
  const h = new Headers(headers);
  if (token) h.set("authorization", `Bearer ${token}`);
  let payload;
  if (body !== undefined) {
    if (typeof body === "string") {
      payload = body;
      if (!h.has("content-type")) h.set("content-type", "application/json");
    } else {
      payload = JSON.stringify(body);
      if (!h.has("content-type")) h.set("content-type", "application/json");
    }
  }
  return new Request(`https://ace-api.example.test${urlPath}`, { method, headers: h, body: payload });
}

function makeQueueMsg(body) {
  let acked = false;
  const retries = [];
  return {
    body,
    get acked() {
      return acked;
    },
    get retries() {
      return retries;
    },
    ack() {
      acked = true;
    },
    retry(opts) {
      retries.push(opts || {});
    },
  };
}

test("GET /health returns ok without auth and reveals no secrets", async () => {
  const env = createEnv();
  const res = await worker.fetch(req("/health"), env);
  assert.equal(res.status, 200);
  const data = await res.json();
  assert.equal(data.status, "ok");
  assert.equal(data.phase, "2.1");
  assert.equal(data.storage_backend, "unconfigured");
  const raw = JSON.stringify(data);
  assert.ok(!raw.includes(WORKER_TOKEN));
  assert.ok(!raw.includes(SIGNING_SECRET));
  assert.ok(!raw.includes(TOKENS["client-a"]));
});

test("auth fails with 401 on missing/invalid token and fails closed with 503 when secret missing", async () => {
  const env = createEnv();
  assert.equal((await worker.fetch(req("/api/jobs"), env)).status, 401);
  assert.equal((await worker.fetch(req("/api/jobs", { token: "wrong" }), env)).status, 401);

  const unconfigured = createEnv({ CLIENT_TOKENS_JSON: undefined });
  const res503 = await worker.fetch(req("/api/jobs", { token: TOKENS["client-a"] }), unconfigured);
  assert.equal(res503.status, 503);
  const err = await res503.json();
  assert.equal(err.error.code, "AUTH_NOT_CONFIGURED");
});

test("POST /api/jobs validates inputs and enforces 64 KiB body limit", async () => {
  const env = createEnv();
  const badCases = [
    [{}, "INVALID_PROMPT"],
    [{ prompt: "ok", duration_sec: 10 }, "INVALID_DURATION"],
    [{ prompt: "ok", duration_sec: 600 }, "INVALID_DURATION"],
    [{ prompt: "ok", sampler: "ddim" }, "INVALID_SAMPLER"],
    [{ prompt: "ok", steps: 101 }, "INVALID_STEPS"],
    [{ prompt: "ok", output_format: "wma" }, "INVALID_FORMAT"],
    [{ prompt: "ok", bpm: 500 }, "INVALID_BPM"],
    [{ prompt: "ok", seed: -1 }, "INVALID_SEED"],
    [{ prompt: "ok", idempotency_key: "bad key with spaces!" }, "INVALID_IDEMPOTENCY_KEY"],
  ];

  for (const [body, expectedCode] of badCases) {
    const res = await worker.fetch(
      req("/api/jobs", { method: "POST", token: TOKENS["client-a"], body }),
      env,
    );
    assert.equal(res.status, 400, `Expected 400 for ${JSON.stringify(body)}`);
    const data = await res.json();
    assert.equal(data.error.code, expectedCode);
  }

  const hugeBody = JSON.stringify({ prompt: "x".repeat(70 * 1024) });
  const res413 = await worker.fetch(
    req("/api/jobs", { method: "POST", token: TOKENS["client-a"], body: hugeBody }),
    env,
  );
  assert.equal(res413.status, 413);
  assert.equal((await res413.json()).error.code, "PAYLOAD_TOO_LARGE");
});

test("POST /api/jobs creates FIFO queued jobs with honest null progress percent", async () => {
  const env = createEnv();
  const r1 = await worker.fetch(
    req("/api/jobs", {
      method: "POST",
      token: TOKENS["client-a"],
      body: { prompt: "ambient synthwave night drive", duration_sec: 30, output_format: "mp3" },
    }),
    env,
  );
  assert.equal(r1.status, 202);
  const j1 = await r1.json();
  assert.equal(j1.status, STATUS.QUEUED);
  assert.equal(j1.queue_position, 1);
  assert.equal(j1.progress.percent, null);
  assert.equal(j1.deduplicated, false);
  assert.equal(j1.audio_url, null);

  const r2 = await worker.fetch(
    req("/api/jobs", {
      method: "POST",
      token: TOKENS["client-a"],
      body: { prompt: "lo-fi rain piano beats", duration_sec: 60, output_format: "wav" },
    }),
    env,
  );
  assert.equal(r2.status, 202);
  const j2 = await r2.json();
  assert.equal(j2.status, STATUS.QUEUED);
  assert.equal(j2.queue_position, 2);

  assert.equal(env.JOBS_QUEUE.sent.length, 2);
  assert.equal(env.JOBS_QUEUE.sent[0].body.job_id, j1.job_id);
  assert.equal(env.JOBS_QUEUE.sent[1].body.job_id, j2.job_id);

  // Confirm last_enqueued_at was updated after successful send
  const row1 = await env.DB.prepare(`SELECT last_enqueued_at FROM jobs WHERE id = ?`).bind(j1.job_id).first();
  assert.ok(row1.last_enqueued_at > 0);
});

test("duplicate prevention layer 1 (Idempotency-Key) and layer 2 (active request_hash)", async () => {
  const env = createEnv();

  // Layer 1: Idempotency-Key replay returns 200 and does not send another queue message
  const first = await worker.fetch(
    req("/api/jobs", {
      method: "POST",
      token: TOKENS["client-a"],
      headers: { "idempotency-key": "req-key-alpha-1" },
      body: { prompt: "jazz trio midnight", duration_sec: 45 },
    }),
    env,
  );
  assert.equal(first.status, 202);
  const j1 = await first.json();

  const replay = await worker.fetch(
    req("/api/jobs", {
      method: "POST",
      token: TOKENS["client-a"],
      headers: { "idempotency-key": "req-key-alpha-1" },
      body: { prompt: "different prompt ignored for idempotency replay", duration_sec: 90 },
    }),
    env,
  );
  assert.equal(replay.status, 200);
  const jr = await replay.json();
  assert.equal(jr.job_id, j1.job_id);
  assert.equal(jr.deduplicated, true);
  assert.equal(jr.dedup_reason, "idempotency_key");
  assert.equal(env.JOBS_QUEUE.sent.length, 1);

  // Layer 2: Same canonical payload while active returns 200 active_duplicate
  const dupActive = await worker.fetch(
    req("/api/jobs", {
      method: "POST",
      token: TOKENS["client-a"],
      body: { prompt: "  jazz trio midnight  ", duration_sec: 45, lyrics: "   " },
    }),
    env,
  );
  assert.equal(dupActive.status, 200);
  const jd = await dupActive.json();
  assert.equal(jd.job_id, j1.job_id);
  assert.equal(jd.deduplicated, true);
  assert.equal(jd.dedup_reason, "active_duplicate");
  assert.equal(env.JOBS_QUEUE.sent.length, 1);

  // Different client submitting identical prompt gets its own isolated job
  const clientB = await worker.fetch(
    req("/api/jobs", {
      method: "POST",
      token: TOKENS["client-b"],
      headers: { "idempotency-key": "req-key-alpha-1" },
      body: { prompt: "jazz trio midnight", duration_sec: 45 },
    }),
    env,
  );
  assert.equal(clientB.status, 202);
  const jb = await clientB.json();
  assert.notEqual(jb.job_id, j1.job_id);
  assert.equal(env.JOBS_QUEUE.sent.length, 2);

  // Even after j1 completes, Layer 1 idempotency-key still returns j1
  await claimJobForWorker(env.DB, j1.job_id, "worker-1", "hf_zerogpu", 180);
  const completeRes = await worker.fetch(
    req(`/internal/workers/${j1.job_id}/complete`, {
      method: "POST",
      headers: { "x-worker-token": WORKER_TOKEN },
      body: { worker_id: "worker-1", audio_format: "mp3", audio_bytes: 123456 },
    }),
    env,
  );
  assert.equal(completeRes.status, 200);

  const replayAfterComplete = await worker.fetch(
    req("/api/jobs", {
      method: "POST",
      token: TOKENS["client-a"],
      headers: { "idempotency-key": "req-key-alpha-1" },
      body: { prompt: "jazz trio midnight", duration_sec: 45 },
    }),
    env,
  );
  assert.equal(replayAfterComplete.status, 200);
  const rac = await replayAfterComplete.json();
  assert.equal(rac.job_id, j1.job_id);
  assert.equal(rac.status, STATUS.COMPLETED);
  assert.equal(rac.dedup_reason, "idempotency_key");
});

test("rate limiting and active-job cap enforce 429", async () => {
  const env = createEnv({ RATE_LIMIT_MAX_PER_HOUR: "4", MAX_ACTIVE_JOBS_PER_CLIENT: "2" });

  for (const p of ["track one", "track two"]) {
    const res = await worker.fetch(
      req("/api/jobs", { method: "POST", token: TOKENS["client-a"], body: { prompt: p } }),
      env,
    );
    assert.equal(res.status, 202);
  }

  // Third distinct active job hits MAX_ACTIVE_JOBS_PER_CLIENT=2
  const resCap = await worker.fetch(
    req("/api/jobs", { method: "POST", token: TOKENS["client-a"], body: { prompt: "track three" } }),
    env,
  );
  assert.equal(resCap.status, 429);
  assert.equal((await resCap.json()).error.code, "TOO_MANY_ACTIVE_JOBS");

  // Fourth request succeeds or caps; fifth hits hourly RATE_LIMIT_MAX_PER_HOUR=4
  await worker.fetch(
    req("/api/jobs", { method: "POST", token: TOKENS["client-a"], body: { prompt: "track four" } }),
    env,
  );
  const resRL = await worker.fetch(
    req("/api/jobs", { method: "POST", token: TOKENS["client-a"], body: { prompt: "track five" } }),
    env,
  );
  assert.equal(resRL.status, 429);
  assert.equal((await resRL.json()).error.code, "RATE_LIMITED");
});

test("cross-client ownership isolation hides other clients' jobs", async () => {
  const env = createEnv();
  const created = await (
    await worker.fetch(
      req("/api/jobs", { method: "POST", token: TOKENS["client-a"], body: { prompt: "private track" } }),
      env,
    )
  ).json();

  assert.equal((await worker.fetch(req(`/api/jobs/${created.job_id}`, { token: TOKENS["client-b"] }), env)).status, 404);
  assert.equal(
    (await worker.fetch(req(`/api/jobs/${created.job_id}`, { method: "DELETE", token: TOKENS["client-b"] }), env)).status,
    404,
  );
  assert.equal(
    (await worker.fetch(req(`/api/jobs/${created.job_id}/audio`, { token: TOKENS["client-b"] }), env)).status,
    404,
  );

  // List endpoint only returns client-b's own jobs
  const listB = await (await worker.fetch(req("/api/jobs", { token: TOKENS["client-b"] }), env)).json();
  assert.equal(listB.count, 0);
});

test("full lifecycle via queue consumer + worker callbacks + invalid transitions rejected", async () => {
  const dispatched = [];
  const env = createEnv({
    PROVIDER_DISPATCHER: {
      workerId: "hf-worker-01",
      providerId: "hf_zerogpu",
      async dispatch(job) {
        dispatched.push(job.id);
        return { ok: true };
      },
    },
  });

  const created = await (
    await worker.fetch(
      req("/api/jobs", { method: "POST", token: TOKENS["client-a"], body: { prompt: "epic orchestral film cue", duration_sec: 180 } }),
      env,
    )
  ).json();

  // Unauthorized worker callback rejected
  const unauthHb = await worker.fetch(
    req(`/internal/workers/${created.job_id}/heartbeat`, {
      method: "POST",
      headers: { "x-worker-token": "bad-token" },
      body: { worker_id: "hf-worker-01", status: "GENERATING" },
    }),
    env,
  );
  assert.equal(unauthHb.status, 401);

  // Unclaimed QUEUED job cannot be heartbeated or completed by a worker
  const unclaimedHb = await worker.fetch(
    req(`/internal/workers/${created.job_id}/heartbeat`, {
      method: "POST",
      headers: { "x-worker-token": WORKER_TOKEN },
      body: { worker_id: "hf-worker-01", status: "INITIALIZING" },
    }),
    env,
  );
  assert.equal(unclaimedHb.status, 409);
  assert.equal((await unclaimedHb.json()).error.code, "LEASE_MISMATCH");

  // Queue consumer claims job -> INITIALIZING
  const msg1 = makeQueueMsg({ job_id: created.job_id });
  await handleQueueBatch({ messages: [msg1] }, env);
  assert.equal(msg1.acked, true);
  assert.deepEqual(dispatched, [created.job_id]);

  // Duplicate queue delivery leaves already-claimed job untouched and acks safely
  const msgDup = makeQueueMsg({ job_id: created.job_id });
  await handleQueueBatch({ messages: [msgDup] }, env);
  assert.equal(msgDup.acked, true);
  assert.deepEqual(dispatched, [created.job_id]);

  // Invalid skip transition INITIALIZING -> UPLOADING rejected with 409
  const badTrans = await worker.fetch(
    req(`/internal/workers/${created.job_id}/heartbeat`, {
      method: "POST",
      headers: { "x-worker-token": WORKER_TOKEN },
      body: { worker_id: "hf-worker-01", status: "UPLOADING" },
    }),
    env,
  );
  assert.equal(badTrans.status, 409);
  assert.equal((await badTrans.json()).error.code, "INVALID_TRANSITION");

  // Wrong lease owner rejected with 409
  const wrongOwner = await worker.fetch(
    req(`/internal/workers/${created.job_id}/heartbeat`, {
      method: "POST",
      headers: { "x-worker-token": WORKER_TOKEN },
      body: { worker_id: "rogue-worker", status: "GENERATING" },
    }),
    env,
  );
  assert.equal(wrongOwner.status, 409);

  // INITIALIZING -> GENERATING -> UPLOADING -> COMPLETED
  assert.equal(
    (
      await worker.fetch(
        req(`/internal/workers/${created.job_id}/heartbeat`, {
          method: "POST",
          headers: { "x-worker-token": WORKER_TOKEN },
          body: { worker_id: "hf-worker-01", status: "GENERATING", stage: "dit", percent: 50 },
        }),
        env,
      )
    ).status,
    200,
  );
  assert.equal(
    (
      await worker.fetch(
        req(`/internal/workers/${created.job_id}/heartbeat`, {
          method: "POST",
          headers: { "x-worker-token": WORKER_TOKEN },
          body: { worker_id: "hf-worker-01", status: "UPLOADING", stage: "upload", percent: null },
        }),
        env,
      )
    ).status,
    200,
  );
  const doneRes = await worker.fetch(
    req(`/internal/workers/${created.job_id}/complete`, {
      method: "POST",
      headers: { "x-worker-token": WORKER_TOKEN },
      body: {
        worker_id: "hf-worker-01",
        audio_format: "mp3",
        audio_bytes: 2880000,
        audio_duration_sec: 179.4,
      },
    }),
    env,
  );
  assert.equal(doneRes.status, 200);

  // Idempotent duplicate complete callback succeeds cleanly
  const doneDup = await worker.fetch(
    req(`/internal/workers/${created.job_id}/complete`, {
      method: "POST",
      headers: { "x-worker-token": WORKER_TOKEN },
      body: { worker_id: "hf-worker-01", audio_format: "mp3" },
    }),
    env,
  );
  assert.equal(doneDup.status, 200);
  assert.equal((await doneDup.json()).idempotent, true);

  // Public GET shows COMPLETED + honest storage_backend="unconfigured" + signed audio_url
  const fetched = await (await worker.fetch(req(`/api/jobs/${created.job_id}`, { token: TOKENS["client-a"] }), env)).json();
  assert.equal(fetched.status, STATUS.COMPLETED);
  assert.equal(fetched.audio_metadata.storage_backend, "unconfigured");
  assert.ok(fetched.audio_url && fetched.audio_url.includes("sig="));
});

test("signed /audio URL verification and pluggable cardless storage responses", async () => {
  const env = createEnv();
  const created = await (
    await worker.fetch(
      req("/api/jobs", { method: "POST", token: TOKENS["client-a"], body: { prompt: "acoustic guitar ballad" } }),
      env,
    )
  ).json();

  // Audio before completion returns 409
  const notReady = await worker.fetch(req(`/api/jobs/${created.job_id}/audio`, { token: TOKENS["client-a"] }), env);
  assert.equal(notReady.status, 409);

  await claimJobForWorker(env.DB, created.job_id, "w-1", "hf_zerogpu", 180);
  await worker.fetch(
    req(`/internal/workers/${created.job_id}/complete`, {
      method: "POST",
      headers: { "x-worker-token": WORKER_TOKEN },
      body: { worker_id: "w-1", audio_format: "mp3" },
    }),
    env,
  );

  // Valid signed URL delegates to storage -> honest 501 when unconfigured (no R2)
  const validSigned = await signAudioUrl("https://ace-api.example.test", created.job_id, "client-a", SIGNING_SECRET, 300);
  const validRes = await worker.fetch(new Request(validSigned), env);
  assert.equal(validRes.status, 501);
  assert.equal((await validRes.json()).error, "STORAGE_NOT_CONFIGURED");

  // Tampered signature -> 403
  const tampered = validSigned.replace(/sig=[^&]+/, "sig=tampered_invalid_signature");
  assert.equal((await worker.fetch(new Request(tampered), env)).status, 403);

  // Expired signature -> 403
  const expiredSigned = await signAudioUrl(
    "https://ace-api.example.test",
    created.job_id,
    "client-a",
    SIGNING_SECRET,
    60,
    nowSeconds() - 120,
  );
  const expRes = await worker.fetch(new Request(expiredSigned), env);
  assert.equal(expRes.status, 403);
  assert.equal((await expRes.json()).error.code, "SIGNATURE_EXPIRED");

  // External HTTPS storage redirects 302
  await env.DB.prepare(`UPDATE jobs SET storage_backend = 'external_url', storage_key = 'https://storage.example.org/song.mp3' WHERE id = ?`)
    .bind(created.job_id)
    .run();
  const redirRes = await worker.fetch(new Request(validSigned), env);
  assert.equal(redirRes.status, 302);
  assert.equal(redirRes.headers.get("location"), "https://storage.example.org/song.mp3");

  // Insecure HTTP target rejected with 502
  await env.DB.prepare(`UPDATE jobs SET storage_key = 'http://insecure.example.org/song.mp3' WHERE id = ?`)
    .bind(created.job_id)
    .run();
  const insecureRes = await worker.fetch(new Request(validSigned), env);
  assert.equal(insecureRes.status, 502);
  assert.equal((await insecureRes.json()).error, "INSECURE_STORAGE_TARGET");
});

test("DELETE cancels active job, blocks late complete overwrite, then deletes on second DELETE", async () => {
  const env = createEnv();
  const created = await (
    await worker.fetch(
      req("/api/jobs", { method: "POST", token: TOKENS["client-a"], body: { prompt: "cancel me please" } }),
      env,
    )
  ).json();

  await claimJobForWorker(env.DB, created.job_id, "w-1", "hf_zerogpu", 180);

  const del1 = await worker.fetch(req(`/api/jobs/${created.job_id}`, { method: "DELETE", token: TOKENS["client-a"] }), env);
  assert.equal(del1.status, 200);
  const d1 = await del1.json();
  assert.equal(d1.action, "cancelled");
  assert.equal(d1.status, STATUS.CANCELLED);

  // Late worker completion must NOT overwrite CANCELLED
  const lateComplete = await worker.fetch(
    req(`/internal/workers/${created.job_id}/complete`, {
      method: "POST",
      headers: { "x-worker-token": WORKER_TOKEN },
      body: { worker_id: "w-1", audio_format: "mp3" },
    }),
    env,
  );
  assert.equal(lateComplete.status, 409);
  assert.equal((await lateComplete.json()).error.code, "JOB_TERMINAL");

  // Queue message for cancelled job is acked safely
  const msgCancelled = makeQueueMsg({ job_id: created.job_id });
  await handleQueueBatch({ messages: [msgCancelled] }, env);
  assert.equal(msgCancelled.acked, true);

  // Second DELETE removes terminal row
  const del2 = await worker.fetch(req(`/api/jobs/${created.job_id}`, { method: "DELETE", token: TOKENS["client-a"] }), env);
  assert.equal(del2.status, 200);
  assert.equal((await del2.json()).action, "deleted");
  assert.equal((await worker.fetch(req(`/api/jobs/${created.job_id}`, { token: TOKENS["client-a"] }), env)).status, 404);
});

test("worker failure retries with exponential backoff and stops at max_attempts or retryable=false", async () => {
  const env = createEnv({ DEFAULT_MAX_ATTEMPTS: "2" });
  const created = await (
    await worker.fetch(
      req("/api/jobs", { method: "POST", token: TOKENS["client-a"], body: { prompt: "retry behavior test" } }),
      env,
    )
  ).json();

  // Attempt 1 fails retryably -> requeued with delaySeconds=30
  await claimJobForWorker(env.DB, created.job_id, "w-1", "hf_zerogpu", 180);
  const fail1 = await worker.fetch(
    req(`/internal/workers/${created.job_id}/fail`, {
      method: "POST",
      headers: { "x-worker-token": WORKER_TOKEN },
      body: { worker_id: "w-1", error_code: "TEMP_ERROR", error_message: "Transient timeout", retryable: true },
    }),
    env,
  );
  assert.equal(fail1.status, 200);
  const f1 = await fail1.json();
  assert.equal(f1.status, STATUS.QUEUED);
  assert.equal(f1.requeued, true);
  assert.equal(env.JOBS_QUEUE.sent.at(-1).options?.delaySeconds, 30);

  // Early queue delivery during backoff calls msg.retry({delaySeconds}) instead of acking away
  const msgEarly = makeQueueMsg({ job_id: created.job_id });
  await handleQueueBatch({ messages: [msgEarly] }, env);
  assert.equal(msgEarly.acked, false);
  assert.equal(msgEarly.retries.length, 1);
  assert.ok(msgEarly.retries[0].delaySeconds > 0);

  // Force backoff elapsed -> attempt 2 fails -> permanent FAILED (attempt_count == max_attempts == 2)
  await env.DB.prepare(`UPDATE jobs SET next_retry_at = ? WHERE id = ?`).bind(nowSeconds() - 1, created.job_id).run();
  await claimJobForWorker(env.DB, created.job_id, "w-2", "hf_zerogpu", 180);
  const fail2 = await worker.fetch(
    req(`/internal/workers/${created.job_id}/fail`, {
      method: "POST",
      headers: { "x-worker-token": WORKER_TOKEN },
      body: { worker_id: "w-2", error_code: "GPU_ERROR", error_message: "Out of attempts", retryable: true },
    }),
    env,
  );
  assert.equal(fail2.status, 200);
  const f2 = await fail2.json();
  assert.equal(f2.status, STATUS.FAILED);
  assert.equal(f2.requeued, false);

  // Non-retryable failure immediately transitions to FAILED even on attempt 1
  const created2 = await (
    await worker.fetch(
      req("/api/jobs", { method: "POST", token: TOKENS["client-a"], body: { prompt: "non-retryable error test" } }),
      env,
    )
  ).json();
  await claimJobForWorker(env.DB, created2.job_id, "w-3", "hf_zerogpu", 180);
  const failNonRetry = await worker.fetch(
    req(`/internal/workers/${created2.job_id}/fail`, {
      method: "POST",
      headers: { "x-worker-token": WORKER_TOKEN },
      body: { worker_id: "w-3", error_code: "INVALID_OUTPUT", error_message: "Corrupt audio", retryable: false },
    }),
    env,
  );
  assert.equal(failNonRetry.status, 200);
  assert.equal((await failNonRetry.json()).status, STATUS.FAILED);
});

test("reconcileJobs recovers expired leases, fails exhausted leases, re-enqueues >20h queued & enqueue-failed jobs, prunes rate limits", async () => {
  const env = createEnv({ DEFAULT_MAX_ATTEMPTS: "2", QUEUE_REENQUEUE_AFTER_HOURS: "20" });
  const baseTs = nowSeconds();

  const jRecover = await (
    await worker.fetch(req("/api/jobs", { method: "POST", token: TOKENS["client-a"], body: { prompt: "expired lease recover" } }), env)
  ).json();
  const jExhaust = await (
    await worker.fetch(req("/api/jobs", { method: "POST", token: TOKENS["client-a"], body: { prompt: "expired lease exhaust" } }), env)
  ).json();
  const jAged = await (
    await worker.fetch(req("/api/jobs", { method: "POST", token: TOKENS["client-a"], body: { prompt: "aged queued 21h" } }), env)
  ).json();
  const jSendFail = await (
    await worker.fetch(req("/api/jobs", { method: "POST", token: TOKENS["client-b"], body: { prompt: "initial enqueue failed" } }), env)
  ).json();

  // Set up expired active lease on jRecover (attempt 1 of 2)
  await claimJobForWorker(env.DB, jRecover.job_id, "dead-w1", "hf_zerogpu", 60, baseTs - 120);
  // Set up expired active lease on jExhaust (attempt 2 of 2)
  await claimJobForWorker(env.DB, jExhaust.job_id, "dead-w2", "hf_zerogpu", 60, baseTs - 120);
  await env.DB.prepare(`UPDATE jobs SET attempt_count = 2 WHERE id = ?`).bind(jExhaust.job_id).run();
  // Age jAged beyond 20h threshold (21h ago)
  await env.DB.prepare(`UPDATE jobs SET last_enqueued_at = ? WHERE id = ?`).bind(baseTs - 21 * 3600, jAged.job_id).run();
  // Simulate initial JOBS_QUEUE.send failure on jSendFail (last_enqueued_at=0)
  await env.DB.prepare(`UPDATE jobs SET last_enqueued_at = 0 WHERE id = ?`).bind(jSendFail.job_id).run();
  // Insert stale rate_limits bucket (> 2h old)
  await env.DB.prepare(`INSERT INTO rate_limits (client_id, window_start, count) VALUES ('old-client', ?, 5)`)
    .bind(baseTs - 10800)
    .run();

  env.JOBS_QUEUE.sent.length = 0;
  const stats = await reconcileJobs(env.DB, env.JOBS_QUEUE, env, baseTs);
  assert.deepEqual(stats, { recovered: 1, failed: 1, reenqueued: 2 });

  const recoverRow = await env.DB.prepare(`SELECT status, error_code FROM jobs WHERE id = ?`).bind(jRecover.job_id).first();
  assert.equal(recoverRow.status, STATUS.QUEUED);
  assert.equal(recoverRow.error_code, "WORKER_LEASE_EXPIRED");

  const exhaustRow = await env.DB.prepare(`SELECT status, error_code FROM jobs WHERE id = ?`).bind(jExhaust.job_id).first();
  assert.equal(exhaustRow.status, STATUS.FAILED);
  assert.equal(exhaustRow.error_code, "WORKER_LEASE_EXPIRED");

  const agedRow = await env.DB.prepare(`SELECT last_enqueued_at FROM jobs WHERE id = ?`).bind(jAged.job_id).first();
  assert.equal(agedRow.last_enqueued_at, baseTs);

  const sendFailRow = await env.DB.prepare(`SELECT last_enqueued_at FROM jobs WHERE id = ?`).bind(jSendFail.job_id).first();
  assert.equal(sendFailRow.last_enqueued_at, baseTs);

  const prunedBucket = await env.DB.prepare(`SELECT count FROM rate_limits WHERE client_id = 'old-client'`).first();
  assert.equal(prunedBucket, null);
});
