-- ACE Music Studio — Phase 2.1 D1 Schema (Authoritative Job State Store)
-- Compatible with Cloudflare D1 (SQLite) Free tier (5 GB total, 500 MB max/DB).

PRAGMA foreign_keys = ON;

CREATE TABLE IF NOT EXISTS jobs (
  id                  TEXT PRIMARY KEY,              -- UUID v4 (or 32-char hex)
  queue_seq           INTEGER NOT NULL UNIQUE,       -- Monotonic sequence for deterministic FIFO queue_position
  client_id           TEXT NOT NULL,                 -- Authenticated owner ID (derived from Bearer token)

  -- Duplicate-job prevention
  idempotency_key     TEXT,                          -- Optional caller-supplied key (unique per client)
  request_hash        TEXT NOT NULL,                 -- SHA-256 of canonical generation parameters

  -- State machine
  status              TEXT NOT NULL CHECK (status IN (
                        'QUEUED',
                        'INITIALIZING',
                        'GENERATING',
                        'UPLOADING',
                        'COMPLETED',
                        'FAILED',
                        'CANCELLED'
                      )),
  progress_stage      TEXT,                          -- plan | abc | music | dit | decoder | upload | NULL
  progress_pct        REAL,                          -- 0..100 ONLY when reliable; NULL otherwise (never fabricated)

  -- Validated generation inputs (JSON body limit <= 64 KiB)
  prompt              TEXT NOT NULL,
  lyrics              TEXT NOT NULL DEFAULT '',
  duration_sec        INTEGER,                       -- 15..360 or NULL (auto)
  seed                INTEGER,                       -- Non-negative integer or NULL (random)
  sampler             TEXT NOT NULL DEFAULT 'ab3',   -- ab3 | euler16 | midpoint
  steps               INTEGER NOT NULL DEFAULT 15,   -- 1..64
  output_format       TEXT NOT NULL DEFAULT 'mp3',   -- mp3 | wav | flac
  options_json        TEXT NOT NULL DEFAULT '{}',    -- Full normalized options (bpm, key, meter, language, etc.)

  -- Provider & retry leasing
  provider_id         TEXT,                          -- e.g. hf_zerogpu | lightning_ai | NULL while unassigned
  provider_job_id     TEXT,
  attempt_count       INTEGER NOT NULL DEFAULT 0,
  max_attempts        INTEGER NOT NULL DEFAULT 3,
  next_retry_at       INTEGER,                       -- Unix seconds when eligible to dispatch
  last_enqueued_at    INTEGER NOT NULL,              -- Unix seconds (used to re-enqueue before 24h Queue expiry)
  lease_owner         TEXT,                          -- Worker ID holding active execution lease
  lease_expires_at    INTEGER,                       -- Unix seconds; expired leases are recovered by Cron

  -- Audio storage metadata (pluggable backend; NO R2 required in Phase 2.1)
  storage_backend     TEXT,                          -- e.g. external_s3 | hf_bucket | gdrive | NULL
  storage_key         TEXT,                          -- Provider-agnostic object key or URI
  audio_format        TEXT,                          -- mp3 | wav | flac
  audio_bytes         INTEGER,
  audio_sha256        TEXT,
  audio_duration_sec  REAL,

  -- Structured error details
  error_code          TEXT,                          -- e.g. QUOTA_EXHAUSTED | PROVIDER_TIMEOUT | INVALID_OUTPUT
  error_message       TEXT,

  -- Timestamps (Unix seconds UTC)
  created_at          INTEGER NOT NULL,
  updated_at          INTEGER NOT NULL,
  started_at          INTEGER,
  completed_at        INTEGER,
  cancelled_at        INTEGER
);

-- Enforce idempotency key uniqueness per client (when provided)
CREATE UNIQUE INDEX IF NOT EXISTS idx_jobs_client_idempotency
  ON jobs (client_id, idempotency_key)
  WHERE idempotency_key IS NOT NULL;

-- Fast FIFO queue ordering & position calculation
CREATE INDEX IF NOT EXISTS idx_jobs_status_queue_seq
  ON jobs (status, queue_seq);

-- Owner-scoped listing & active-job count queries
CREATE INDEX IF NOT EXISTS idx_jobs_client_created
  ON jobs (client_id, created_at DESC);

-- Fast active duplicate-request lookup by content hash
CREATE INDEX IF NOT EXISTS idx_jobs_client_hash_status
  ON jobs (client_id, request_hash, status);

-- Fast stale-lease recovery scan for Cron
CREATE INDEX IF NOT EXISTS idx_jobs_lease_expiry
  ON jobs (status, lease_expires_at)
  WHERE status IN ('INITIALIZING', 'GENERATING', 'UPLOADING');

-- Fast 24-hour queue retention reconciliation scan for Cron
CREATE INDEX IF NOT EXISTS idx_jobs_reenqueue
  ON jobs (status, last_enqueued_at)
  WHERE status = 'QUEUED';

-- Append-only job audit & transition log
CREATE TABLE IF NOT EXISTS job_events (
  id                  INTEGER PRIMARY KEY AUTOINCREMENT,
  job_id              TEXT NOT NULL REFERENCES jobs(id) ON DELETE CASCADE,
  event_type          TEXT NOT NULL,                 -- created | deduplicated | enqueued | re_enqueued | transition | error | retry | cancel
  status              TEXT NOT NULL,
  message             TEXT,
  metadata_json       TEXT,
  created_at          INTEGER NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_job_events_job_id
  ON job_events (job_id, id);

-- Monotonic sequence counter for queue_seq (avoids MAX()+1 race in D1)
CREATE TABLE IF NOT EXISTS counters (
  name                TEXT PRIMARY KEY,
  value               INTEGER NOT NULL
);

INSERT OR IGNORE INTO counters (name, value) VALUES ('queue_seq', 0);

-- Fixed-window per-client rate limiting (avoids paid DOs or extra KV)
CREATE TABLE IF NOT EXISTS rate_limits (
  client_id           TEXT NOT NULL,
  window_start        INTEGER NOT NULL,              -- Unix hour bucket
  count               INTEGER NOT NULL,
  PRIMARY KEY (client_id, window_start)
);

-- Provider health & quota state (used in Phase 4 multi-provider chaining)
CREATE TABLE IF NOT EXISTS provider_state (
  provider_id         TEXT PRIMARY KEY,
  enabled             INTEGER NOT NULL DEFAULT 1,
  available           INTEGER NOT NULL DEFAULT 1,
  quota_remaining_sec REAL,                          -- NULL when provider does not expose exact remaining quota
  quota_reset_at      INTEGER,                       -- Unix seconds UTC
  max_duration_sec    INTEGER,
  cooldown_until      INTEGER,
  last_error          TEXT,
  updated_at          INTEGER NOT NULL
);

-- Server-side runtime config (stores rotated HF token without leaking it to GET endpoints)
CREATE TABLE IF NOT EXISTS runtime_config (
  key                 TEXT PRIMARY KEY,
  value               TEXT NOT NULL,
  meta_json           TEXT,
  updated_at          INTEGER NOT NULL
);
