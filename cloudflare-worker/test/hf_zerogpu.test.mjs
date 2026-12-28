import assert from "node:assert/strict";
import fs from "node:fs";
import path from "node:path";
import { DatabaseSync } from "node:sqlite";
import { test } from "node:test";
import { fileURLToPath } from "node:url";

import worker, { handleQueueBatch } from "../src/index.js";
import { STATUS, nowSeconds } from "../src/lifecycle.js";
import {
  buildDispatchPayload,
  canAcceptZeroGpuJob,
  createHfZeroGpuDispatcher,
  estimateZeroGpuDurationSec,
} from "../src/providers/hf_zerogpu.js";

const __dirname = path.dirname(fileURLToPath(import.meta.url));
const MIGRATION_SQL = fs.readFileSync(path.join(__dirname, "../migrations/0001_init.sql"), "utf8");

const CLIENT_TOKEN = "tok_android_client_phase22";
const WORKER_TOKEN = "tok_worker_callback_phase22";
const DISPATCH_TOKEN = "tok_hf_dispatch_phase22";
const HF_READ_TOKEN = "tok_hf_private_space_read";
const SIGNING_SECRET = "hmac_signing_secret_phase22";

function createMockD1() {
  const db = new DatabaseSync(":memory:");
  db.exec(MIGRATION_SQL);
  return {
    prepare(sql) {
      const makeBound = (params) => ({
        async first() {
          const row = db.prepare(sql).get(...params);
          return row === undefined ? null : { ...row };
        },
        async all() {
          const rows = db.prepare(sql).all(...params).map((r) => ({ ...r }));
          return { results: rows, success: true };
        },
        async run() {
          const info = db.prepare(sql).run(...params);
          return {
            success: true,
            meta: { changes: Number(info.changes ?? 0), last_row_id: Number(info.lastInsertRowid ?? 0) },
          };
        },
      });
      return {
        bind: (...p) => makeBound(p),
        first: () => makeBound([]).first(),
        all: () => makeBound([]).all(),
        run: () => makeBound([]).run(),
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
    MAX_ACTIVE_JOBS_PER_CLIENT: "4",
    DEFAULT_MAX_ATTEMPTS: "3",
    LEASE_SECONDS: "180",
    STORAGE_BACKEND: "unconfigured",
    CLIENT_TOKENS_JSON: JSON.stringify({ "android-1": CLIENT_TOKEN }),
    WORKER_TOKEN,
    SIGNING_SECRET,
    ...overrides,
  };
}

function req(urlPath, { method = "GET", token = CLIENT_TOKEN, headers = {}, body = undefined } = {}) {
  const h = new Headers(headers);
  if (token) h.set("authorization", `Bearer ${token}`);
  let payload;
  if (body !== undefined) {
    payload = JSON.stringify(body);
    if (!h.has("content-type")) h.set("content-type", "application/json");
  }
  return new Request(`https://ace-api.example.test${urlPath}`, { method, headers: h, body: payload });
}

function makeMsg(body) {
  let acked = false;
  const retries = [];
  return {
    body,
    get acked() { return acked; },
    get retries() { return retries; },
    ack() { acked = true; },
    retry(opts) { retries.push(opts || {}); },
  };
}

test("hf_zerogpu duration estimator & quota preflight mirror Phase 1 measurements", () => {
  assert.equal(estimateZeroGpuDurationSec({ duration_sec: 15, steps: 15, sampler: "ab3" }), 45);
  const d180 = estimateZeroGpuDurationSec({ duration_sec: 180, steps: 15, sampler: "ab3" });
  assert.ok(d180 >= 60 && d180 <= 90, `Expected tight 3-min estimate, got ${d180}`);

  const okCheck = canAcceptZeroGpuJob({ duration_sec: 180, steps: 15, sampler: "ab3" }, { enabled: 1, available: 1, quota_remaining_sec: 200 });
  assert.equal(okCheck.ok, true);

  const lowQuota = canAcceptZeroGpuJob({ duration_sec: 180, steps: 15, sampler: "ab3" }, { enabled: 1, available: 1, quota_remaining_sec: 60 });
  assert.equal(lowQuota.ok, false);
  assert.equal(lowQuota.error_code, "QUOTA_EXHAUSTED");
  assert.equal(lowQuota.retryable, true);

  // Stale 105s error on provider_state must NOT bleed into a 20s song check
  const staleErrCheck = canAcceptZeroGpuJob(
    { duration_sec: 20, steps: 15, sampler: "ab3" },
    { enabled: 1, available: 0, quota_remaining_sec: 20, quota_reset_at: nowSeconds() + 3600, last_error: "105s requested vs. 20s left" },
  );
  assert.equal(staleErrCheck.ok, false);
  assert.equal(staleErrCheck.error_code, "QUOTA_EXHAUSTED");
  assert.ok(staleErrCheck.error_message.includes("20s song"), staleErrCheck.error_message);
  assert.ok(staleErrCheck.error_message.includes("68s"), staleErrCheck.error_message);
  assert.ok(!staleErrCheck.error_message.includes("105s"), staleErrCheck.error_message);

  // Once quota_reset_at passes, provider automatically accepts jobs again
  const afterReset = canAcceptZeroGpuJob(
    { duration_sec: 20, steps: 15, sampler: "ab3" },
    { enabled: 1, available: 0, quota_remaining_sec: 20, quota_reset_at: nowSeconds() - 10 },
  );
  assert.equal(afterReset.ok, true);

  const disabled = canAcceptZeroGpuJob({ duration_sec: 15 }, { enabled: 0, available: 1 });
  assert.equal(disabled.ok, false);
  assert.equal(disabled.error_code, "PROVIDER_DISABLED");
});

test("hf_zerogpu dispatcher returns null when secrets unset (safe Phase 2.2 local mode)", () => {
  assert.equal(createHfZeroGpuDispatcher({}), null);
  assert.equal(createHfZeroGpuDispatcher({ HF_SPACE_URL: "https://example.hf.space" }), null);
});

test("Android compat API + full options + mocked HF ZeroGPU end-to-end flow", async () => {
  const capturedCalls = [];
  const mockFetch = async (url, init) => {
    capturedCalls.push({ url, init, parsedBody: JSON.parse(init.body) });
    return new Response(JSON.stringify({ event_id: "gradio-ev-abc123" }), {
      status: 200,
      headers: { "content-type": "application/json" },
    });
  };

  const env = createEnv({
    HF_SPACE_URL: "https://guesmia-ace-music-zerogpu-worker.hf.space",
    HF_WORKER_DISPATCH_TOKEN: DISPATCH_TOKEN,
    HF_TOKEN: HF_READ_TOKEN,
  });
  env.PROVIDER_DISPATCHER = createHfZeroGpuDispatcher(env, { fetchFn: mockFetch });

  // 1. Identity, Info & Export Formats (legacy Android contract)
  const identity = await (await worker.fetch(req("/api/identity"), env)).json();
  assert.equal(identity.service, "acemusic");

  const formats = await (await worker.fetch(req("/api/export/formats"), env)).json();
  assert.deepEqual(formats.formats.map((f) => f.id).sort(), ["flac", "m4a", "mp3", "ogg", "opus", "wav"]);

  // 2. Legacy POST /api/sessions with advanced CreateSongRequest fields (incl. batch=2)
  const created = await worker.fetch(
    req("/api/sessions", {
      method: "POST",
      body: {
        caption: "Cinematic synthwave night drive",
        lyrics: "[Verse]\nNeon highway glows",
        duration: 180,
        max_duration: 150,
        seed: 77,
        abc: true,
        music: true,
        sampler: "euler50",
        steps: 50,
        cfg_scale: 3.5,
        bpm: 108,
        keyscale: "D minor",
        timesignature: "4/4",
        language: "en",
        redo: 32,
        hissyfilter: 0.25,
        plan_caption: "Analog retrowave instrumental groove",
        plan_caption_prompt: true,
        score: "X:1\nM:4/4\nK:Dm\nD F A d|",
        score_octaves: 1,
        score_semitones: -2,
        sampling: { music: { temperature: 0.95, top_k: 90 } },
        workspace: "favorites",
        batch: 2,
      },
    }),
    env,
  );
  assert.equal(created.status, 202);
  const sess = await created.json();
  assert.equal(sess.batch.length, 2);
  assert.equal(sess.status, "queued");
  assert.equal(sess.options.seed, 77);

  // 3. Queue dispatches job 1 to mocked HF ZeroGPU Space with all options preserved
  const msg = makeMsg({ job_id: sess.id });
  await handleQueueBatch({ messages: [msg] }, env);
  assert.equal(msg.acked, true);
  assert.equal(capturedCalls.length, 1);
  assert.equal(capturedCalls[0].url, "https://guesmia-ace-music-zerogpu-worker.hf.space/gradio_api/call/run_job");
  assert.equal(capturedCalls[0].init.headers.authorization, `Bearer ${HF_READ_TOKEN}`);
  assert.equal(capturedCalls[0].parsedBody.data[1], DISPATCH_TOKEN);

  const dispatchedPayload = JSON.parse(capturedCalls[0].parsedBody.data[0]);
  assert.equal(dispatchedPayload.duration_sec, 150); // clamped by max_duration
  assert.equal(dispatchedPayload.sampler, "euler50");
  assert.equal(dispatchedPayload.steps, 50);
  assert.equal(dispatchedPayload.options.cfg_scale, 3.5);
  assert.equal(dispatchedPayload.options.redo, 32);
  assert.equal(dispatchedPayload.options.hissyfilter, 0.25);
  assert.equal(dispatchedPayload.options.score_octaves, 1);
  assert.equal(dispatchedPayload.options.score_semitones, -2);
  assert.equal(dispatchedPayload.options.plan_caption_prompt, true);
  assert.equal(dispatchedPayload.options.sampling.music.top_k, 90);
  assert.equal(dispatchedPayload.options.streaming, false);

  // Verify provider_job_id recorded in D1
  const dbRow = await env.DB.prepare(`SELECT provider_job_id, status FROM jobs WHERE id = ?`).bind(sess.id).first();
  assert.equal(dbRow.provider_job_id, "gradio-ev-abc123");
  assert.equal(dbRow.status, STATUS.INITIALIZING);

  // 4. Worker reports progress & completes cleanly
  await worker.fetch(
    req(`/internal/workers/${sess.id}/heartbeat`, {
      method: "POST",
      token: null,
      headers: { "x-worker-token": WORKER_TOKEN },
      body: { worker_id: "hf-zerogpu-worker", status: "GENERATING", stage: "dit", percent: null },
    }),
    env,
  );
  await worker.fetch(
    req(`/internal/workers/${sess.id}/complete`, {
      method: "POST",
      token: null,
      headers: { "x-worker-token": WORKER_TOKEN },
      body: { worker_id: "hf-zerogpu-worker", audio_format: "mp3", audio_bytes: 2400000, audio_duration_sec: 149.8 },
    }),
    env,
  );

  // 5. Legacy Android GET /api/sessions/:id, /events, /api/sessions & /mp3
  const detail = await (await worker.fetch(req(`/api/sessions/${sess.id}`), env)).json();
  assert.equal(detail.status, "complete");
  assert.equal(detail.song.workspace, "favorites");
  assert.equal(detail.options.sampler, "euler50");

  const events = await (await worker.fetch(req(`/api/sessions/${sess.id}/events?since=0&progress=1`), env)).json();
  assert.equal(events.status, "complete");
  assert.ok(events.events.length >= 3);

  const list = await (await worker.fetch(req("/api/sessions?workspace=favorites"), env)).json();
  assert.equal(list.sessions.length, 2);

  // Audio returns honest 501 (no R2) until Phase 5 cardless backend is configured
  const audioRes = await worker.fetch(req(`/api/sessions/${sess.id}/mp3`), env);
  assert.equal(audioRes.status, 501);

  // Legacy stateful local-disk routes return honest 501 with flat string error
  const pauseRes = await worker.fetch(req(`/api/sessions/${sess.id}/pause`, { method: "POST" }), env);
  assert.equal(pauseRes.status, 501);
  assert.equal(typeof (await pauseRes.json()).error, "string");

  // Stop cancels the second still-queued batch job
  const stopRes = await worker.fetch(req(`/api/sessions/${sess.batch[1]}/stop`, { method: "POST" }), env);
  assert.equal(stopRes.status, 200);
  assert.equal((await stopRes.json()).status, "stopped");
});

test("HF ZeroGPU quota exhaustion (429) retains job in D1 QUEUED and sets cooldown", async () => {
  const env = createEnv({
    HF_SPACE_URL: "https://guesmia-ace-music-zerogpu-worker.hf.space",
    HF_WORKER_DISPATCH_TOKEN: DISPATCH_TOKEN,
    HF_QUOTA_COOLDOWN_SECONDS: "1800",
  });
  const fixedNow = nowSeconds();
  env.PROVIDER_DISPATCHER = createHfZeroGpuDispatcher(env, {
    nowFn: () => fixedNow,
    fetchFn: async () => new Response("Exceeded your ZeroGPU daily quota", { status: 429 }),
  });

  const created = await (
    await worker.fetch(req("/api/jobs", { method: "POST", body: { prompt: "quota preservation test", duration_sec: 60 } }), env)
  ).json();

  const msg = makeMsg({ job_id: created.job_id });
  await handleQueueBatch({ messages: [msg] }, env);

  // Job must NOT be lost, must NOT burn attempt_count, and must NOT hit DLQ retries.
  assert.equal(msg.acked, true);
  assert.equal(msg.retries.length, 0);

  const jobRow = await env.DB.prepare(`SELECT status, progress_stage, attempt_count, error_code, next_retry_at FROM jobs WHERE id = ?`).bind(created.job_id).first();
  assert.equal(jobRow.status, STATUS.QUEUED);
  assert.equal(jobRow.progress_stage, "quota_wait");
  assert.equal(jobRow.attempt_count, 0);
  assert.equal(jobRow.error_code, "QUOTA_EXHAUSTED");
  assert.ok(jobRow.next_retry_at > fixedNow);

  const ps = await env.DB.prepare(`SELECT available, cooldown_until FROM provider_state WHERE provider_id = 'hf_zerogpu'`).first();
  assert.equal(ps.available, 0);
  assert.equal(ps.cooldown_until, fixedNow + 1800);

  // /api/info reports honest 'ready' (not misleading 'warming') alongside tracked quota
  const info = await (await worker.fetch(req("/api/info"), env)).json();
  assert.equal(info.readiness, "ready");
  assert.equal(info.quota_remaining_sec, 0);
  assert.deepEqual(info.queued, [created.job_id]);

  // Simulate daily quota reset passing -> reconcileJobs resets provider_state and wakes job!
  const { reconcileJobs } = await import("../src/lifecycle.js");
  await env.DB.prepare(`UPDATE provider_state SET quota_reset_at = ? WHERE provider_id = 'hf_zerogpu'`).bind(fixedNow - 5).run();
  await env.DB.prepare(`UPDATE jobs SET next_retry_at = ? WHERE id = ?`).bind(fixedNow - 5, created.job_id).run();
  env.JOBS_QUEUE.sent.length = 0;
  const stats = await reconcileJobs(env.DB, env.JOBS_QUEUE, env, fixedNow);
  assert.equal(stats.reenqueued, 1);
  assert.equal(env.JOBS_QUEUE.sent[0].body.job_id, created.job_id);
  assert.equal(env.JOBS_QUEUE.sent[0].body.reason, "quota_reset_wake");
  const psAfter = await env.DB.prepare(`SELECT available, quota_remaining_sec FROM provider_state WHERE provider_id = 'hf_zerogpu'`).first();
  assert.equal(psAfter.available, 1);
  assert.equal(psAfter.quota_remaining_sec, 300);
});

test("buildDispatchPayload preserves caption, lyrics, and normalized options", () => {
  const payload = buildDispatchPayload({
    id: "66666666-6666-6666-6666-666666666666",
    prompt: "Acoustic folk",
    lyrics: "Morning fog",
    duration_sec: 90,
    seed: 12,
    sampler: "ab3",
    steps: 15,
    output_format: "flac",
    options_json: JSON.stringify({ bpm: 94, streaming: false }),
  });
  assert.equal(payload.caption, "Acoustic folk");
  assert.equal(payload.prompt, "Acoustic folk");
  assert.equal(payload.output_format, "flac");
  assert.equal(payload.options.bpm, 94);
  assert.equal(payload.options.streaming, false);
});

test("HF token rotation resets cached quota state, wakes quota_wait jobs, and GET /api/info clears stale rows", async () => {
  const env = createEnv();
  const now = nowSeconds();
  const originalFetch = globalThis.fetch;

  globalThis.fetch = async (url) => {
    const s = String(url);
    if (s.includes("/api/whoami-v2")) {
      return new Response(JSON.stringify({ name: "tester" }), { status: 200, headers: { "content-type": "application/json" } });
    }
    if (s.includes("/secrets")) {
      return new Response("{}", { status: 200 });
    }
    return new Response("not found", { status: 404 });
  };

  try {
    // Seed exhausted provider_state and a queued quota_wait job
    await env.DB
      .prepare(
        `INSERT INTO provider_state (provider_id, enabled, available, quota_remaining_sec, quota_reset_at, max_duration_sec, cooldown_until, last_error, updated_at)
         VALUES ('hf_zerogpu', 1, 0, 20, ?, 360, ?, 'quota exhausted', ?)`,
      )
      .bind(now + 3600, now + 1800, now - 60)
      .run();

    const createdRes = await worker.fetch(
      req("/api/jobs", {
        method: "POST",
        body: { prompt: "Waiting song", duration_sec: 120, output_format: "mp3" },
      }),
      env,
    );
    const created = await createdRes.json();
    await env.DB
      .prepare(`UPDATE jobs SET progress_stage = 'quota_wait', next_retry_at = ? WHERE id = ?`)
      .bind(now + 3600, created.job_id)
      .run();
    env.JOBS_QUEUE.sent.length = 0;

    // 1. Rotate to a new token -> resets provider_state and wakes waiting job
    const rotRes = await worker.fetch(
      req("/api/admin/hf-token", {
        method: "POST",
        body: { token: "hf_new_token_1234567890abcdef" },
      }),
      env,
    );
    assert.equal(rotRes.status, 200);
    const rotBody = await rotRes.json();
    assert.equal(rotBody.quota_reset, true);
    assert.equal(rotBody.woken_jobs, 1);
    assert.equal(env.JOBS_QUEUE.sent[0].body.job_id, created.job_id);
    assert.equal(env.JOBS_QUEUE.sent[0].body.reason, "hf_token_rotated");

    const infoAfterRotate = await (await worker.fetch(req("/api/info"), env)).json();
    assert.equal(infoAfterRotate.quota_remaining_sec, 300);
    assert.equal(infoAfterRotate.quota_reset_at, null);
    assert.equal(infoAfterRotate.quota_source, "daily_max");

    // 2. Simulate quota dropping on the new token, then re-saving the EXACT same token -> must NOT reset quota
    await env.DB
      .prepare(
        `UPDATE provider_state
         SET available = 0, quota_remaining_sec = 45, quota_reset_at = ?, updated_at = ?
         WHERE provider_id = 'hf_zerogpu'`,
      )
      .bind(now + 3600, now + 10)
      .run();

    const sameRes = await worker.fetch(
      req("/api/admin/hf-token", {
        method: "POST",
        body: { token: "hf_new_token_1234567890abcdef" },
      }),
      env,
    );
    assert.equal(sameRes.status, 200);
    const sameBody = await sameRes.json();
    assert.equal(sameBody.quota_reset, false);
    assert.equal(sameBody.woken_jobs, 0);

    const infoAfterSame = await (await worker.fetch(req("/api/info"), env)).json();
    assert.equal(infoAfterSame.quota_remaining_sec, 45);
    assert.equal(infoAfterSame.quota_source, "measured");

    // 3. Simulate pre-fix rotation where runtime_config.updated_at > provider_state.updated_at -> GET /api/info auto-resets it
    await env.DB
      .prepare(`UPDATE runtime_config SET updated_at = ? WHERE key = 'hf_token'`)
      .bind(now + 20)
      .run();

    const infoAfterStale = await (await worker.fetch(req("/api/info"), env)).json();
    assert.equal(infoAfterStale.quota_remaining_sec, 300);
    assert.equal(infoAfterStale.quota_reset_at, null);
    assert.equal(infoAfterStale.quota_source, "daily_max");

    const psFinal = await env.DB
      .prepare(`SELECT available, quota_remaining_sec, quota_reset_at, cooldown_until, last_error FROM provider_state WHERE provider_id = 'hf_zerogpu'`)
      .first();
    assert.equal(psFinal.available, 1);
    assert.equal(psFinal.quota_remaining_sec, null);
    assert.equal(psFinal.quota_reset_at, null);
    assert.equal(psFinal.cooldown_until, null);
    assert.equal(psFinal.last_error, null);
  } finally {
    globalThis.fetch = originalFetch;
  }
});

test("partial quota rejection avoids global cooldown, exact equality is rejected, complete deducts quota once, and /api/info uses D1 batch", async () => {
  // 1. Partial quota error (120s requested vs 120s left) must NOT set global cooldown_until
  const env = createEnv({
    HF_SPACE_URL: "https://example-space.hf.space",
    HF_WORKER_DISPATCH_TOKEN: DISPATCH_TOKEN,
    HF_QUOTA_COOLDOWN_SECONDS: "3600",
  });
  const fixedNow = nowSeconds();
  env.PROVIDER_DISPATCHER = createHfZeroGpuDispatcher(env, {
    nowFn: () => fixedNow,
    fetchFn: async (url) => {
      if (String(url).endsWith("/run_job")) {
        return new Response(JSON.stringify({ event_id: "evt_partial_1" }), { status: 200 });
      }
      const sse =
        'event: error\ndata: {"error":"You have exceeded your free ZeroGPU quota (120s requested vs. 120s left). Try again in 23:51:06."}\n\n';
      return new Response(sse, { status: 200, headers: { "content-type": "text/event-stream" } });
    },
  });

  const created = await (
    await worker.fetch(req("/api/jobs", { method: "POST", body: { prompt: "partial quota test", duration_sec: 120 } }), env)
  ).json();
  await handleQueueBatch({ messages: [makeMsg({ job_id: created.job_id })] }, env);

  const psPartial = await env.DB
    .prepare(`SELECT available, quota_remaining_sec, cooldown_until FROM provider_state WHERE provider_id = 'hf_zerogpu'`)
    .first();
  assert.equal(psPartial.available, 1);
  assert.equal(psPartial.quota_remaining_sec, 120);
  assert.equal(psPartial.cooldown_until, null);

  // Small 15s song fits in 120s left (est 45s -> 67.5s required < 120s)
  assert.equal(canAcceptZeroGpuJob({ duration_sec: 15, steps: 15, sampler: "ab3" }, psPartial, fixedNow).ok, true);
  // Exact boundary (120s left vs 120s required) must be rejected
  assert.equal(canAcceptZeroGpuJob({ duration_sec: 15, steps: 15, sampler: "ab3" }, { ...psPartial, quota_remaining_sec: 67.5 }, fixedNow).ok, false);

  // 2. Completing a job deducts elapsed_sec once (idempotent retry does not double-deduct)
  const j2 = await (
    await worker.fetch(req("/api/jobs", { method: "POST", body: { prompt: "deduct test", duration_sec: 30 } }), env)
  ).json();
  await env.DB
    .prepare(`UPDATE jobs SET status = 'GENERATING', lease_owner = 'hf-zerogpu-worker', lease_expires_at = ?, started_at = ? WHERE id = ?`)
    .bind(fixedNow + 180, fixedNow - 40, j2.job_id)
    .run();

  const completeBody = {
    worker_id: "hf-zerogpu-worker",
    storage_backend: "hf_dataset",
    storage_key: `audio/${j2.job_id}.mp3`,
    audio_format: "mp3",
    audio_bytes: 12345,
    audio_duration_sec: 30,
    elapsed_sec: 50,
  };
  const c1 = await worker.fetch(
    req(`/internal/workers/${j2.job_id}/complete`, { method: "POST", token: null, headers: { "x-worker-token": WORKER_TOKEN }, body: completeBody }),
    env,
  );
  assert.equal(c1.status, 200);
  const psDeducted = await env.DB.prepare(`SELECT quota_remaining_sec FROM provider_state WHERE provider_id = 'hf_zerogpu'`).first();
  assert.equal(psDeducted.quota_remaining_sec, 70);

  // Duplicate complete callback must be idempotent and NOT deduct again
  const c2 = await worker.fetch(
    req(`/internal/workers/${j2.job_id}/complete`, { method: "POST", token: null, headers: { "x-worker-token": WORKER_TOKEN }, body: completeBody }),
    env,
  );
  assert.equal(c2.status, 200);
  const psAfterDup = await env.DB.prepare(`SELECT quota_remaining_sec FROM provider_state WHERE provider_id = 'hf_zerogpu'`).first();
  assert.equal(psAfterDup.quota_remaining_sec, 70);

  // 3. GET /api/info uses env.DB.batch when available
  let batchCalls = 0;
  env.DB.batch = async (stmts) => {
    batchCalls++;
    const out = [];
    for (const s of stmts) out.push(await s.all());
    return out;
  };
  const info = await (await worker.fetch(req("/api/info"), env)).json();
  assert.equal(batchCalls, 1);
  assert.equal(info.quota_remaining_sec, 70);
});


