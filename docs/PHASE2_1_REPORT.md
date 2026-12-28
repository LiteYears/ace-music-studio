# Phase 2.1 — Cloudflare Control Plane Architecture Proposal & Implementation Report

> **Status:** Local implementation & tests complete — **STOPPED for review**
>
> **Scope Confirmation:**
> - **No deployment** (no `wrangler deploy`, no Cloudflare API calls, no live resources created)
> - **No paid services** (designed strictly around cardless Workers Free, D1 Free, Queues Free, and Cron Triggers)
> - **No Cloudflare R2** (no R2 binding in `wrangler.toml`; pluggable cardless storage adapter instead)
> - **No Android changes** (`android/` untouched; existing v2.0.1 APK remains intact)

---

## 1. Cloudflare Worker Design

The Phase 2.1 control plane lives under [`cloudflare-worker/`](file:///home/antigravity/ace-music-studio/cloudflare-worker) as a zero-dependency ES-module Worker (`type: "module"`, Node `>=22.5.0` for local testing).

```mermaid
flowchart LR
  Android["Android App (unchanged in 2.1)"] -->|"Bearer token"| Fetch["Worker fetch() / handlers.js"]
  Android -->|"Signed URL (?exp&cid&sig)"| Audio["GET /api/jobs/:id/audio"]
  Fetch --> Auth["auth.js (fail-closed)"]
  Fetch --> Val["validation.js (<=64 KiB, SHA-256)"]
  Fetch --> Life["lifecycle.js (state machine, dedup, CAS)"]
  Life --> D1[("D1 SQLite (authoritative)")]
  Fetch -->|"enqueue job_id"| Q["Queues: ace-music-jobs"]
  Q --> Consumer["Worker queue() / index.js"]
  Consumer -->|"stubbed in 2.1"| Disp["env.PROVIDER_DISPATCHER (Phases 3-4)"]
  Q -.->|"after 3 retries"| DLQ["DLQ: ace-music-jobs-dlq"]
  Cron["Cron */5 * * * *"] --> Reconcile["reconcileJobs()"]
  Reconcile --> D1
  Reconcile --> Q
  Worker["Future Inference Worker (Phase 3)"] -->|"X-Worker-Token"| Internal["/internal/workers/:id/*"]
  Internal --> Life
  Audio --> Store["storage.js (cardless adapter, NO R2)"]
```

### Module Layout

| File | Responsibility |
| --- | --- |
| [`wrangler.toml`](file:///home/antigravity/ace-music-studio/cloudflare-worker/wrangler.toml) | Bindings for D1 (`DB`), Queue producer/consumer (`JOBS_QUEUE` + DLQ `ace-music-jobs-dlq`), 5-min Cron (`*/5 * * * *`), operational vars, and documented secrets. **No R2 binding.** Placeholder `database_id`. |
| [`package.json`](file:///home/antigravity/ace-music-studio/cloudflare-worker/package.json) | Zero runtime dependencies; `npm run check` (`node --check`) and `npm test` (`node --test`). |
| [`migrations/0001_init.sql`](file:///home/antigravity/ace-music-studio/cloudflare-worker/migrations/0001_init.sql) | Authoritative D1 SQLite schema: 5 tables + 6 targeted indexes. |
| [`src/index.js`](file:///home/antigravity/ace-music-studio/cloudflare-worker/src/index.js) | Worker entrypoint exporting `fetch`, `queue`, and `scheduled`, plus `handleQueueBatch` (safe ack/retry backoff handling). |
| [`src/handlers.js`](file:///home/antigravity/ace-music-studio/cloudflare-worker/src/handlers.js) | Public REST API, signed audio route, internal worker callbacks, and public `/health` endpoint. |
| [`src/lifecycle.js`](file:///home/antigravity/ace-music-studio/cloudflare-worker/src/lifecycle.js) | State transition table, rate limiting, atomic `queue_seq`, 2-layer dedup, lease CAS, exponential backoff retry, cancel/delete, and Cron reconciliation. |
| [`src/auth.js`](file:///home/antigravity/ace-music-studio/cloudflare-worker/src/auth.js) | Constant-time string compare, Bearer token client auth (`CLIENT_TOKENS_JSON`), worker callback auth (`WORKER_TOKEN`), and Web Crypto HMAC-SHA256 signed download URLs. |
| [`src/validation.js`](file:///home/antigravity/ace-music-studio/cloudflare-worker/src/validation.js) | 64 KiB body cap, parameter normalization (`prompt`/`caption`, `duration_sec`/`duration`, `sampler`, `steps`, `output_format`/`format`, `bpm`, `cfg_scale`, `seed`, `idempotency_key`), and canonical SHA-256 `request_hash`. |
| [`src/storage.js`](file:///home/antigravity/ace-music-studio/cloudflare-worker/src/storage.js) | Cardless pluggable audio delivery (`unconfigured` → `501`, `external_url` → HTTPS-only `302`, `custom` → `env.AUDIO_STORAGE.get(job)`). |
| [`test/worker.test.mjs`](file:///home/antigravity/ace-music-studio/cloudflare-worker/test/worker.test.mjs) | 12 automated integration tests using Node 22 built-in `node:sqlite` (`DatabaseSync`) loaded with the exact `0001_init.sql` schema. |

### Phase 2.1 Queue Behavior
In Phase 2.1, `env.PROVIDER_DISPATCHER` is intentionally unset. When a message arrives in `handleQueueBatch`, the Worker verifies D1 state and safely calls `msg.ack()` while leaving the job durably in D1 as `QUEUED`. When Phases 3–4 attach the Hugging Face ZeroGPU (and optional secondary provider) dispatcher, no schema or API redesign is needed.

---

## 2. D1 Schema (`migrations/0001_init.sql`)

D1 is the **single authoritative source of truth**; Cloudflare Queues is used strictly as a wake-up/dispatch transport.

### Tables

1. **`jobs`** — Primary job state, validated inputs, provider/lease metadata, audio storage pointers, structured errors, and UTC Unix timestamps.
   - `status` constrained via `CHECK`: `'QUEUED' | 'INITIALIZING' | 'GENERATING' | 'UPLOADING' | 'COMPLETED' | 'FAILED' | 'CANCELLED'`.
   - `queue_seq` (`INTEGER NOT NULL UNIQUE`) provides deterministic FIFO ordering for `queue_position`.
   - `progress_pct` is nullable (`NULL` when unknown — never fabricated).
   - `last_enqueued_at` starts at `0` on `INSERT` and is updated only after `JOBS_QUEUE.send()` succeeds, ensuring transient enqueue failures are recovered on the next 5-minute Cron tick.
   - `storage_backend`, `storage_key`, `audio_format`, `audio_bytes`, `audio_sha256`, `audio_duration_sec` store provider-agnostic metadata (no binary audio BLOBs).
2. **`job_events`** — Append-only audit log (`ON DELETE CASCADE` to `jobs`) recording `created`, `deduplicated`, `enqueued`, `re_enqueued`, `transition`, `retry`, `error`, and `cancel` events.
3. **`counters`** — Atomic monotonic sequence counter (`name = 'queue_seq'`) incremented via `UPDATE ... SET value = value + 1 ... RETURNING value` to avoid `MAX()+1` races.
4. **`rate_limits`** — Fixed-window per-client hourly counters keyed by `(client_id, window_start)` (avoids paid Durable Objects or KV writes). Pruned after 2 hours by Cron.
5. **`provider_state`** — Health, cooldown, and quota tracking table reserved for Phase 4 multi-provider chaining (`hf_zerogpu`, `lightning_ai`, etc.).

### Indexes (Designed for D1 Free Row-Read Efficiency)

| Index | Purpose |
| --- | --- |
| `idx_jobs_client_idempotency` (unique partial, `WHERE idempotency_key IS NOT NULL`) | Enforces Layer 1 idempotency key uniqueness per client under concurrent requests. |
| `idx_jobs_status_queue_seq` | Fast FIFO ordering and 1-based `queue_position` calculation. |
| `idx_jobs_client_created` | Owner-scoped listing (`GET /api/jobs`) and active-job cap check. |
| `idx_jobs_client_hash_status` | Fast Layer 2 active duplicate lookup by `(client_id, request_hash, status)`. |
| `idx_jobs_lease_expiry` (partial, active states) | Fast Cron scan for expired worker leases. |
| `idx_jobs_reenqueue` (partial, `status = 'QUEUED'`) | Fast Cron scan for enqueue-failed (`0`) or aged (`>20 h`) queued jobs. |
| `idx_job_events_job_id` | Ordered event retrieval per job. |

---

## 3. API Endpoints

### Public Client Endpoints (Bearer Auth via `CLIENT_TOKENS_JSON`)

| Method & Path | Purpose | Status Codes |
| --- | --- | --- |
| `GET /health` | Unauthenticated liveness & active `storage_backend` check (exposes no secrets) | `200` |
| `POST /api/jobs` | Validate, rate-limit, deduplicate, persist to D1, enqueue job | `202` (new), `200` (deduplicated), `400`, `401`, `413`, `429`, `503` |
| `GET /api/jobs?limit=20` | List caller-owned jobs (`limit` clamped `1..50`) | `200`, `401`, `503` |
| `GET /api/jobs/:id` | Fetch owner-scoped job status, honest progress, FIFO queue position, signed `audio_url` when `COMPLETED` | `200`, `400`, `401`, `404`, `503` |
| `DELETE /api/jobs/:id` | First call on active job transitions to `CANCELLED`; call on terminal job deletes the row (and cascades `job_events`) | `200`, `400`, `401`, `404`, `503` |
| `GET /api/jobs/:id/audio` | Bearer auth **or** HMAC-signed URL (`?exp&cid&sig`). Delegates to pluggable `storage.js` adapter | `302` (`external_url`), `501` (`unconfigured`), `400`, `401`, `403`, `404`, `409`, `502` |

### Internal Worker Endpoints (`X-Worker-Token` or Bearer `WORKER_TOKEN`)

| Method & Path | Purpose | Status Codes |
| --- | --- | --- |
| `POST /internal/workers/:id/heartbeat` | Advance state (validated by `ALLOWED_TRANSITIONS`), store stage & optional honest `0..100` percent, refresh lease | `200`, `400`, `401`, `404`, `409`, `413` |
| `POST /internal/workers/:id/complete` | CAS transition active leased job → `COMPLETED` with audio metadata (idempotent if already `COMPLETED`; refuses `CANCELLED`/`FAILED`) | `200`, `400`, `401`, `404`, `409`, `413` |
| `POST /internal/workers/:id/fail` | Retry with exponential backoff (`next_retry_at` + `delaySeconds`) when `retryable` and `attempt_count < max_attempts`, else `FAILED` | `200`, `400`, `401`, `404`, `409`, `413` |

### Example `POST /api/jobs` Request & Response

Request (body limit `<= 64 KiB`, optional `Idempotency-Key` header):
```json
{
  "prompt": "ambient synthwave night drive",
  "lyrics": "",
  "duration_sec": 180,
  "sampler": "ab3",
  "steps": 15,
  "output_format": "mp3"
}
```

Response (`202 Accepted` for new job; `200 OK` with `"deduplicated": true` for replays):
```json
{
  "job_id": "550e8400-e29b-41d4-a716-446655440000",
  "status": "QUEUED",
  "queue_position": 1,
  "progress": { "stage": null, "percent": null },
  "prompt": "ambient synthwave night drive",
  "duration_sec": 180,
  "sampler": "ab3",
  "steps": 15,
  "output_format": "mp3",
  "provider_id": null,
  "attempt_count": 0,
  "max_attempts": 3,
  "audio_url": null,
  "audio_metadata": null,
  "error": null,
  "created_at": 1798470000,
  "updated_at": 1798470000,
  "started_at": null,
  "completed_at": null,
  "cancelled_at": null,
  "deduplicated": false,
  "dedup_reason": null
}
```

### Input Validation Rules (`src/validation.js`)
- Body limit: `<= 64 KiB` (checked via `Content-Length` and actual UTF-8 byte length).
- `prompt` (alias `caption`): required, non-empty, `<= 2,000` chars.
- `lyrics`: optional string, `<= 8,000` chars.
- `duration_sec` (alias `duration`): optional `15..360` s (rounded integer) or `null` (auto).
- `seed`: optional integer `0..2147483647` or `null`.
- `sampler`: `ab3` (default), `euler16`, or `midpoint`.
- `steps`: integer `1..64` (default `15`).
- `output_format` (alias `format`): `mp3` (default), `wav`, or `flac`.
- `bpm`: optional `20..300`; `cfg_scale`: optional `0..20`.
- `idempotency_key` (header `Idempotency-Key` or body field): `^[A-Za-z0-9._:-]{1,128}$`.

---

## 4. Job Lifecycle & Reconciliation

```mermaid
stateDiagram-v2
  [*] --> QUEUED
  QUEUED --> INITIALIZING : claimJobForWorker (CAS)
  QUEUED --> FAILED : fatal error
  QUEUED --> CANCELLED : DELETE
  INITIALIZING --> GENERATING : heartbeat
  INITIALIZING --> QUEUED : retry / expired lease
  INITIALIZING --> FAILED : max attempts / non-retryable
  INITIALIZING --> CANCELLED : DELETE
  GENERATING --> UPLOADING : heartbeat
  GENERATING --> QUEUED : retry / expired lease
  GENERATING --> FAILED : max attempts / non-retryable
  GENERATING --> CANCELLED : DELETE
  UPLOADING --> COMPLETED : completeJob (CAS)
  UPLOADING --> QUEUED : retry / expired lease
  UPLOADING --> FAILED : max attempts / non-retryable
  UPLOADING --> CANCELLED : DELETE
  FAILED --> QUEUED : guarded manual/admin retry only
  COMPLETED --> [*]
  CANCELLED --> [*]
```

### Reliability Guarantees
- **Strict Lease Ownership:** `claimJobForWorker()` performs a compare-and-swap `UPDATE ... WHERE id = ? AND status = 'QUEUED' AND (next_retry_at IS NULL OR next_retry_at <= ?)`. Both `updateJobProgress()` and `completeJob()` require `job.lease_owner === workerId` (and `completeJob()` re-checks `lease_owner` in SQL), preventing unclaimed or rogue workers from mutating jobs.
- **No Late Overwrites:** `CANCELLED` and `COMPLETED` are terminal; late worker callbacks return `409 JOB_TERMINAL` (duplicate `complete` on an already-`COMPLETED` job returns `200 { idempotent: true }`).
- **Honest Progress:** `progress.percent` is `null` unless the worker supplies a finite number (clamped to `0..100`).
- **Exponential Backoff Retries:** Retryable failures compute `min(900, 30 * 2^(attempt_count - 1))` seconds (30 s, 60 s, 120 s, … up to 900 s), pass `delaySeconds` to `JOBS_QUEUE.send()`, and guard against early delivery in `handleQueueBatch()` by calling `msg.retry({ delaySeconds: min(300, remaining) })` instead of `msg.ack()`.
- **Surviving Queues Free 24 h Retention & Send Failures:** Every 5 minutes, `reconcileJobs()` (1) recovers expired active leases (`QUEUED` + re-enqueued, or `FAILED` at `max_attempts`), (2) re-enqueues `QUEUED` jobs whose `last_enqueued_at <= now - 20h` (which also immediately catches `last_enqueued_at = 0` from any transient `JOBS_QUEUE.send()` failure), and (3) deletes `rate_limits` rows older than 2 hours.

---

## 5. Duplicate-Job Prevention (Two Layers)

To protect scarce daily free GPU quota from network retries and user double-taps, `createOrDeduplicateJob()` enforces two client-scoped layers:

1. **Layer 1 — Explicit `Idempotency-Key`:**
   - Looked up by `(client_id, idempotency_key)` before insert.
   - Returns `200 OK` with `deduplicated: true`, `dedup_reason: "idempotency_key"`, and **no new queue message** — even after the job completes.
   - Concurrent race condition is resolved by the unique partial index `idx_jobs_client_idempotency`; the loser catches the unique constraint error and returns the winning row.
2. **Layer 2 — Active Content Hash (`request_hash`):**
   - SHA-256 of canonical normalized parameters (`prompt`, trimmed `lyrics`, `duration_sec`, `seed`, `sampler`, `steps`, `output_format`, and `options`).
   - If an **active** job (`QUEUED`, `INITIALIZING`, `GENERATING`, `UPLOADING`) already matches `(client_id, request_hash)`, returns `200 OK` with `deduplicated: true`, `dedup_reason: "active_duplicate"`, and **no new queue message**.
   - Different clients submitting identical prompts remain isolated and receive separate jobs.

---

## 6. Authentication & Abuse Controls

- **Fail-Closed Client Auth (`CLIENT_TOKENS_JSON`):** Maps `{"client_id": "bearer_token"}`. Missing or invalid Bearer token returns `401`; missing/malformed server secret returns `503 AUTH_NOT_CONFIGURED`.
- **Internal Worker Auth (`WORKER_TOKEN`):** Required on `/internal/workers/:id/*` via `X-Worker-Token` (or `Authorization: Bearer`). Missing/mismatched secret always returns `401`.
- **Constant-Time Comparison:** `timingSafeEqual()` XOR-accumulates UTF-8 byte differences.
  - *Note:* Lengths are checked first (`ab.length !== bb.length`); fixed-length high-entropy random tokens (≥32 bytes) should be used when provisioned.
- **Cross-Client Isolation:** Every client-facing query checks `job.client_id === clientId` (returns `404` on mismatch to avoid ID enumeration).
- **Signed Short-Lived Audio URLs:** `signAudioUrl()` signs `${jobId}:${clientId}:${exp}` using Web Crypto HMAC-SHA256 (`SIGNING_SECRET`, TTL clamped to `60..3600 s`, default `900 s`). Tampered or expired signatures return `403`.
- **Quotas & Rate Limits:** Fixed-window hourly cap (`RATE_LIMIT_MAX_PER_HOUR`, default `20/h`) and concurrent active job cap (`MAX_ACTIVE_JOBS_PER_CLIENT`, default `3`), both returning `429`.
- **Secrets Hygiene:** No tokens or keys are stored in git or `wrangler.toml`; all three secrets (`CLIENT_TOKENS_JSON`, `WORKER_TOKEN`, `SIGNING_SECRET`) are reserved for `wrangler secret put` after Phase 2.1 approval.

---

## 7. Storage Strategy (Cardless — NO R2, NO D1 BLOBs)

| Option | Status | Rationale |
| --- | --- | --- |
| **Cloudflare R2** | **Excluded** | Even though R2 Standard includes 10 GB-month / 1M Class A / 10M Class B free, enabling R2 **requires a credit card / payment method on file** with no hard spending cap. Additionally, Cloudflare announced a Standard storage rate increase for overages starting Jan 1, 2027 (`$0.015 → $0.0185/GB-month`). |
| **D1 BLOBs** | **Excluded** | D1 enforces a **2 MB max row/BLOB size** and **500 MB max DB size** on Free tier. A 3-minute MP3 (~2.8–4.3 MB) or WAV (~34 MB) exceeds a single row and would quickly exhaust the 100k/day row write quota. |
| **Phase 2.1 Default (`unconfigured`)** | **Active** | `GET /api/jobs/:id/audio` honestly returns `501 STORAGE_NOT_CONFIGURED` until a cardless storage backend is selected in Phase 5. `completeJob()` also honestly records `storage_backend = "unconfigured"` when no `storage_key` is supplied. |
| **`external_url` Adapter** | **Ready** | Validates HTTPS-only target URLs (`502` on invalid or `http://`) and returns `302` after auth/signature verification. |
| **`custom` Adapter** | **Ready** | Delegates to `env.AUDIO_STORAGE.get(job)` for future direct streaming/proxying. |

**Candidate cardless storage backends for Phase 5 decision:**
1. **Private Hugging Face Dataset Repo / Bucket** (already integrated with the ZeroGPU account; zero card needed).
2. **Backblaze B2** (10 GB free allowance — verify current card requirement before choosing).
3. **Supabase Storage Free** (1 GB free, cardless, auto-pauses on inactivity — fine for active use with cleanup policy).

---

## 8. Verified Cloudflare Free-Tier Limits (Dec 2026)

Verified against official Cloudflare documentation and changelogs:

| Service | Free-Tier Limit | Operational Impact on This Design |
| --- | --- | --- |
| **Workers Free** | `100,000` req/day (resets `00:00 UTC`); `10 ms` CPU time/HTTP req & Cron; `128 MB` RAM; `50` subrequests/req; `6` simultaneous outbound connections; `30 s` `waitUntil()` | Fits lightweight JSON/SQL/HMAC control plane comfortably; no audio transcoding or buffering in Worker. |
| **D1 Free** | `5,000,000` rows read/day; `100,000` rows written/day; `5 GB` total storage (`500 MB` max/DB); `10` DBs max; `7 days` Time Travel; `2 MB` max row/BLOB; `100` bound params/query; **`50` queries/Worker invocation**; `30 s` max query duration; `50 MB` max query result size (eff. Nov 4, 2026). **Queries fail after daily cap** (enforced since Sep 1, 2026). | Targeted indexes keep row scans minimal. Note: `GET /api/jobs?limit=50` calls `getQueuePosition()` per `QUEUED` row, which stays well below 50 queries because `MAX_ACTIVE_JOBS_PER_CLIENT=3` (max ~4 queries). |
| **Queues Free** *(since Feb 4, 2026)* | `10,000` standard ops/day (write + read + delete = 3 ops per `<64 KB` msg → ~`3,333` msgs/day); `10,000` queues/account; **`24 hours` non-configurable max retention** (vs 14 days Paid). | 20-hour Cron re-enqueue prevents message loss; D1 remains authoritative. Note: a 5-min Cron = 288 invocations/day, with `LIMIT 25` batch scans so idle ticks consume almost zero D1 rows. |
| **R2** | `10 GB-month` Standard free allowance — **requires payment method on file** | **Excluded** from Phase 2.1. |

**Sources:**
- Cloudflare Workers Limits & Pricing (`developers.cloudflare.com/workers/platform/limits/`, `/pricing/`)
- Cloudflare D1 Limits, Pricing & Sep 1, 2026 Enforcement Changelog (`developers.cloudflare.com/d1/platform/limits/`, `/changelog/post/2026-09-01-d1-free-tier-limit-enforcement/`)
- Cloudflare Queues Free Plan Changelog (Feb 4, 2026) & Limits (`developers.cloudflare.com/changelog/post/2026-02-04-queues-free-plan/`, `/queues/platform/limits/`)

---

## 9. Fixes Applied During Phase 2.1 Inspection & Local Verification

Before finalizing the report, code inspection caught and fixed four subtle correctness/security edge cases:
1. **Transient enqueue failure recovery:** Initial `INSERT` now sets `last_enqueued_at = 0`, and `last_enqueued_at` is bumped only after `JOBS_QUEUE.send()` succeeds (in `POST /api/jobs`, worker `/fail` retry, and Cron stale-lease recovery). If `send()` throws transiently, the very next 5-minute Cron tick automatically re-enqueues the job instead of waiting 20 hours.
2. **Delayed retry protection:** `failOrRetryJob()` now returns `backoff_sec` so callers pass `{ delaySeconds }` to `JOBS_QUEUE.send()`, and `handleQueueBatch()` calls `msg.retry({ delaySeconds })` (instead of `msg.ack()`) if a backed-off job is delivered early.
3. **Strict lease ownership on worker callbacks:** `updateJobProgress()` and `completeJob()` now reject unclaimed jobs (`!job.lease_owner || job.lease_owner !== workerId`), and `completeJob()` includes `AND lease_owner = ?` in its SQL CAS clause.
4. **Honest default `storage_backend`:** `completeJob()` defaults to `"unconfigured"` (not `"external_url"`) when neither `storage_backend` nor `storage_key` is provided.

### Exact Test Output (`npm run check && npm test`)

Executed in `/home/antigravity/ace-music-studio/cloudflare-worker` on Node `v22.23.5`:

- `node --check src/index.js src/handlers.js src/lifecycle.js src/auth.js src/validation.js src/storage.js` → **exit 0**
- `node --test test/*.test.mjs` → **12 tests, 12 passed, 0 failed** (`duration_ms: 575.293616`)

Covered scenarios:
1. `GET /health` returns `ok` without auth and leaks no secrets
2. Auth returns `401` on missing/invalid tokens and fails closed with `503 AUTH_NOT_CONFIGURED`
3. `POST /api/jobs` validation (`400` on invalid prompt/duration/sampler/steps/format/bpm/seed/idempotency_key) and `413` on `>64 KiB` body
4. FIFO `queue_position` (`1`, `2`), honest `progress.percent: null`, and `last_enqueued_at` update after send
5. 2-layer duplicate prevention (`Idempotency-Key` replay even after completion; active `request_hash` match; cross-client isolation)
6. Per-client hourly rate limit (`429 RATE_LIMITED`) and active-job cap (`429 TOO_MANY_ACTIVE_JOBS`)
7. Cross-client ownership isolation (`404` on GET/DELETE/audio, filtered list)
8. Full lifecycle (`QUEUED → INITIALIZING → GENERATING → UPLOADING → COMPLETED`) via queue consumer + worker callbacks, duplicate queue delivery safety, `401` unauthorized worker, `409` unclaimed heartbeat, `409` invalid transition, `409` wrong lease owner, idempotent duplicate `complete`
9. Signed `/audio` URL verification (`409` before complete, `501` unconfigured with valid signature, `403` tampered, `403` expired, `302` HTTPS `external_url`, `502` insecure `http://`)
10. `DELETE /api/jobs/:id` cancels active job, blocks late `complete` overwrite (`409 JOB_TERMINAL`), acks queued message safely, deletes row on second `DELETE`
11. Retry with exponential backoff (`delaySeconds: 30`), early delivery `msg.retry({ delaySeconds })`, permanent `FAILED` at `max_attempts`, immediate `FAILED` on `retryable: false`
12. `reconcileJobs()`: recovers expired lease, fails exhausted lease, re-enqueues >20 h `QUEUED` job and `last_enqueued_at = 0` enqueue-failed job, prunes `rate_limits` rows older than 2 hours

---

## 10. Open Decisions Needed Before Next Phase

1. **Review & approve** the Phase 2.1 Worker design, D1 schema, API contract, and test results.
2. **Choose cardless Phase 5 audio storage backend** (e.g., private Hugging Face Dataset/Bucket, Backblaze B2, or Supabase Storage Free).
3. **Confirm whether to commit** `hf-zerogpu-bench/`, `docs/PHASE1_BENCHMARK.md`, `cloudflare-worker/`, and `docs/PHASE2_1_REPORT.md` to `LiteYears/ace-music-studio` (`main`).
4. **Security reminder:** Rotate/revoke the Hugging Face token pasted earlier once Phase 3 worker setup is finalized.

*Stopped here awaiting user review and approval before any deployment or Phase 2.2 / Phase 3 work.*
