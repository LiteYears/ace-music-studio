// Pluggable cardless audio storage strategy (NO Cloudflare R2 in Phase 2.1).
//
// Why NO R2 here?
//   Cloudflare R2 offers a generous free tier (10 GB/mo), but activating R2 requires
//   a credit card / payment method on file with no hard spending cap.
//
// Why NOT store full 3-minute audio binaries in D1?
//   D1 has a 2 MB max row/BLOB limit and 500 MB max DB size on the Free plan.
//   A 3-minute MP3 (~2.8–4.3 MB) or WAV (~34 MB) would exceed row limits and burn
//   daily D1 write quotas quickly.
//
// Supported pluggable backends via STORAGE_BACKEND env var (wired in Phase 5):
//   - "unconfigured" (Phase 2.1 default): honest 501 until user picks cardless store.
//   - "external_url": worker uploads to an external cardless object store
//                     (e.g., private Hugging Face Dataset repo / Storage Bucket,
//                      Backblaze B2 free 10 GB, or Supabase Storage free 1 GB)
//                     and saves storage_key = https://... in D1. Worker redirects (302)
//                     or proxies safely after verifying ownership/signature.

/**
 * Resolve audio delivery response for a COMPLETED job.
 * @param {Record<string, any>} job
 * @param {Record<string, any>} env
 * @param {Request | null} [request]
 * @returns {Promise<Response>}
 */
export async function serveStoredAudio(job, env, request = null) {
  const backend = (job.storage_backend || env.STORAGE_BACKEND || "unconfigured").toLowerCase();

  if (backend === "unconfigured" || !job.storage_key) {
    return new Response(
      JSON.stringify({
        error: "STORAGE_NOT_CONFIGURED",
        message: "No cardless audio storage backend is configured yet.",
        job_id: job.id,
        storage_backend: backend,
      }),
      {
        status: 501,
        headers: { "content-type": "application/json; charset=utf-8" },
      },
    );
  }

  if (backend === "hf_dataset") {
    const repo = typeof env.HF_AUDIO_REPO === "string" ? env.HF_AUDIO_REPO.trim() : "";
    let hfToken = typeof env.HF_TOKEN === "string" ? env.HF_TOKEN.trim() : "";
    if (!hfToken && env.DB) {
      try {
        const cfg = await env.DB.prepare(`SELECT value FROM runtime_config WHERE key = 'hf_token'`).first();
        if (cfg?.value) hfToken = String(cfg.value).trim();
      } catch {
        // leave empty if table unavailable
      }
    }
    if (!repo || !hfToken) {
      return new Response(
        JSON.stringify({ error: "STORAGE_MISCONFIGURED", message: "HF_AUDIO_REPO or HF_TOKEN is missing on control plane." }),
        { status: 503, headers: { "content-type": "application/json; charset=utf-8" } },
      );
    }
    const cleanKey = String(job.storage_key).replace(/^\/+/, "");
    if (cleanKey.includes("..")) {
      return new Response(
        JSON.stringify({ error: "INVALID_STORAGE_KEY", message: "Invalid storage object key." }),
        { status: 400, headers: { "content-type": "application/json; charset=utf-8" } },
      );
    }
    const upstreamUrl = `https://huggingface.co/datasets/${repo}/resolve/main/${cleanKey}`;
    const headers = {
      authorization: `Bearer ${hfToken}`,
      "user-agent": "ace-music-control-plane/2.2",
    };
    const range = request?.headers?.get("range");
    if (range) headers.range = range;

    const upstream = await fetch(upstreamUrl, { headers, redirect: "follow" });
    if (!upstream.ok && upstream.status !== 206) {
      return new Response(
        JSON.stringify({
          error: "AUDIO_FETCH_FAILED",
          message: `Audio storage returned HTTP ${upstream.status}.`,
        }),
        { status: upstream.status === 404 ? 404 : 502, headers: { "content-type": "application/json; charset=utf-8" } },
      );
    }

    const mediaMap = {
      mp3: "audio/mpeg",
      wav: "audio/wav",
      flac: "audio/flac",
      ogg: "audio/ogg",
      opus: "audio/ogg",
      m4a: "audio/mp4",
    };
    const outHeaders = new Headers();
    const fmt = (job.audio_format || job.output_format || "mp3").toLowerCase();
    outHeaders.set("content-type", mediaMap[fmt] || upstream.headers.get("content-type") || "application/octet-stream");
    outHeaders.set("accept-ranges", upstream.headers.get("accept-ranges") || "bytes");
    outHeaders.set("cache-control", "private, max-age=300");
    outHeaders.set("content-disposition", `inline; filename="${job.id}.${fmt}"`);
    for (const h of ["content-length", "content-range", "etag"]) {
      const v = upstream.headers.get(h);
      if (v) outHeaders.set(h, v);
    }
    // Stream directly without buffering entire audio file in Worker RAM.
    return new Response(upstream.body, {
      status: upstream.status === 206 ? 206 : 200,
      headers: outHeaders,
    });
  }

  if (backend === "external_url") {
    // Only allow HTTPS redirect targets to prevent open-redirect / javascript: injection.
    let target;
    try {
      target = new URL(job.storage_key);
    } catch {
      return new Response(
        JSON.stringify({ error: "INVALID_STORAGE_KEY", message: "Stored audio URL is invalid." }),
        { status: 502, headers: { "content-type": "application/json; charset=utf-8" } },
      );
    }
    if (target.protocol !== "https:") {
      return new Response(
        JSON.stringify({ error: "INSECURE_STORAGE_TARGET", message: "External storage URL must use HTTPS." }),
        { status: 502, headers: { "content-type": "application/json; charset=utf-8" } },
      );
    }
    return Response.redirect(target.toString(), 302);
  }

  if (backend === "custom" && env.AUDIO_STORAGE && typeof env.AUDIO_STORAGE.get === "function") {
    return env.AUDIO_STORAGE.get(job);
  }

  return new Response(
    JSON.stringify({
      error: "UNSUPPORTED_STORAGE_BACKEND",
      message: `Storage backend '${backend}' is not implemented yet.`,
    }),
    { status: 501, headers: { "content-type": "application/json; charset=utf-8" } },
  );
}

/**
 * Best-effort cleanup of stored audio file in the private Hugging Face Dataset repo.
 * Uses the official HF commit API (application/x-ndjson) with runtime_config fallback.
 * Never throws so deleting a DB row always succeeds even if the remote file was already removed.
 * @param {{ id?: string, storage_backend?: string | null, storage_key?: string | null } | null} job
 * @param {Record<string, any>} env
 * @returns {Promise<{ ok: boolean, skipped?: boolean, status?: number }>}
 */
export async function deleteStoredAudio(job, env) {
  if (!job || !job.storage_key) return { ok: true, skipped: true };
  if (String(job.storage_backend || "").toLowerCase() !== "hf_dataset") {
    return { ok: true, skipped: true };
  }
  const repo = typeof env.HF_AUDIO_REPO === "string" ? env.HF_AUDIO_REPO.trim() : "";
  let hfToken = typeof env.HF_TOKEN === "string" ? env.HF_TOKEN.trim() : "";
  if (!hfToken && env.DB) {
    try {
      const cfg = await env.DB.prepare(`SELECT value FROM runtime_config WHERE key = 'hf_token'`).first();
      if (cfg?.value) hfToken = String(cfg.value).trim();
    } catch {
      // leave empty if table unavailable
    }
  }
  const cleanKey = String(job.storage_key).replace(/^\/+/, "");
  if (!repo || !hfToken || !cleanKey || cleanKey.includes("..")) {
    return { ok: false, skipped: true };
  }
  try {
    const ndjson = [
      JSON.stringify({ key: "header", value: { summary: `Delete audio for job ${job.id || cleanKey}` } }),
      JSON.stringify({ key: "deletedFile", value: { path: cleanKey } }),
    ].join("\n") + "\n";
    const res = await fetch(`https://huggingface.co/api/datasets/${repo}/commit/main`, {
      method: "POST",
      headers: {
        authorization: `Bearer ${hfToken}`,
        "content-type": "application/x-ndjson",
        "user-agent": "ace-music-control-plane/2.3",
      },
      body: ndjson,
    });
    return { ok: res.ok || res.status === 404, status: res.status };
  } catch {
    return { ok: false };
  }
}
