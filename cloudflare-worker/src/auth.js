// Authentication, constant-time token checks, and HMAC-SHA256 signed download URLs.

/**
 * Constant-time string comparison (avoids timing side-channels).
 * @param {string} a
 * @param {string} b
 * @returns {boolean}
 */
export function timingSafeEqual(a, b) {
  const enc = new TextEncoder();
  const ab = enc.encode(String(a));
  const bb = enc.encode(String(b));
  if (ab.length !== bb.length) return false;
  let diff = 0;
  for (let i = 0; i < ab.length; i++) {
    diff |= ab[i] ^ bb[i];
  }
  return diff === 0;
}

/**
 * Extract Bearer token from Authorization header.
 * @param {Request} request
 * @returns {string | null}
 */
export function extractBearer(request) {
  const auth = request.headers.get("authorization") || "";
  if (!auth.toLowerCase().startsWith("bearer ")) return null;
  const token = auth.slice(7).trim();
  return token || null;
}

/**
 * Authenticate an Android/public API client using CLIENT_TOKENS_JSON env secret.
 * Format: {"client-a": "tok_...", "client-b": "tok_..."}
 * Fails closed when secret is missing or malformed.
 * @param {Request} request
 * @param {Record<string, any>} env
 * @returns {{ ok: true, clientId: string } | { ok: false, status: number, code: string, message: string }}
 */
export function authenticateClient(request, env) {
  const token = extractBearer(request);
  if (!token) {
    return { ok: false, status: 401, code: "UNAUTHORIZED", message: "Missing Bearer authorization token." };
  }
  let tokenMap;
  try {
    tokenMap = typeof env.CLIENT_TOKENS_JSON === "string" ? JSON.parse(env.CLIENT_TOKENS_JSON) : null;
  } catch {
    tokenMap = null;
  }
  if (!tokenMap || typeof tokenMap !== "object") {
    return { ok: false, status: 503, code: "AUTH_NOT_CONFIGURED", message: "Server client auth is not configured." };
  }
  let matchedClientId = null;
  for (const [clientId, expected] of Object.entries(tokenMap)) {
    if (typeof expected === "string" && expected.length > 0 && timingSafeEqual(token, expected)) {
      matchedClientId = clientId;
    }
  }
  if (!matchedClientId) {
    return { ok: false, status: 401, code: "INVALID_TOKEN", message: "Invalid authorization token." };
  }
  return { ok: true, clientId: matchedClientId };
}

/**
 * Authenticate internal inference worker callbacks (X-Worker-Token or Bearer).
 * @param {Request} request
 * @param {Record<string, any>} env
 * @returns {boolean}
 */
export function authenticateWorker(request, env) {
  const expected = typeof env.WORKER_TOKEN === "string" ? env.WORKER_TOKEN.trim() : "";
  if (!expected) return false;
  const presented = (request.headers.get("x-worker-token") || extractBearer(request) || "").trim();
  if (!presented) return false;
  return timingSafeEqual(presented, expected);
}

/**
 * Compute base64url HMAC-SHA256 signature for short-lived audio download URLs.
 * @param {string} message
 * @param {string} secret
 * @returns {Promise<string>}
 */
async function hmacSign(message, secret) {
  const enc = new TextEncoder();
  const key = await crypto.subtle.importKey(
    "raw",
    enc.encode(secret),
    { name: "HMAC", hash: "SHA-256" },
    false,
    ["sign"],
  );
  const sig = await crypto.subtle.sign("HMAC", key, enc.encode(message));
  const bytes = new Uint8Array(sig);
  let bin = "";
  for (let i = 0; i < bytes.length; i++) bin += String.fromCharCode(bytes[i]);
  return btoa(bin).replace(/\+/g, "-").replace(/\//g, "_").replace(/=+$/, "");
}

/**
 * Sign a short-lived download URL path for GET /api/jobs/:id/audio.
 * @param {string} origin
 * @param {string} jobId
 * @param {string} clientId
 * @param {string} secret
 * @param {number} ttlSeconds
 * @param {number} [nowSec]
 * @returns {Promise<string | null>}
 */
export async function signAudioUrl(origin, jobId, clientId, secret, ttlSeconds = 900, nowSec = Math.floor(Date.now() / 1000)) {
  if (!secret) return null;
  const exp = nowSec + Math.max(60, Math.min(ttlSeconds, 3600));
  const payload = `${jobId}:${clientId}:${exp}`;
  const sig = await hmacSign(payload, secret);
  return `${origin.replace(/\/$/, "")}/api/jobs/${encodeURIComponent(jobId)}/audio?exp=${exp}&cid=${encodeURIComponent(clientId)}&sig=${sig}`;
}

/**
 * Verify a signed audio URL token.
 * @param {URL} url
 * @param {string} jobId
 * @param {string} secret
 * @param {number} [nowSec]
 * @returns {Promise<{ ok: true, clientId: string } | { ok: false, status: number, code: string, message: string }>}
 */
export async function verifyAudioSignature(url, jobId, secret, nowSec = Math.floor(Date.now() / 1000)) {
  if (!secret) {
    return { ok: false, status: 503, code: "SIGNING_NOT_CONFIGURED", message: "URL signing is not configured." };
  }
  const expStr = url.searchParams.get("exp") || "";
  const cid = url.searchParams.get("cid") || "";
  const sig = url.searchParams.get("sig") || "";
  if (!expStr || !cid || !sig) {
    return { ok: false, status: 401, code: "MISSING_SIGNATURE", message: "Provide Bearer token or valid signed URL." };
  }
  const exp = Number(expStr);
  if (!Number.isInteger(exp) || exp < nowSec) {
    return { ok: false, status: 403, code: "SIGNATURE_EXPIRED", message: "Signed download URL has expired." };
  }
  const expected = await hmacSign(`${jobId}:${cid}:${exp}`, secret);
  if (!timingSafeEqual(sig, expected)) {
    return { ok: false, status: 403, code: "INVALID_SIGNATURE", message: "Invalid download URL signature." };
  }
  return { ok: true, clientId: cid };
}
