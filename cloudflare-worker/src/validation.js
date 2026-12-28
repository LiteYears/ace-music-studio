// Strict input validation, size limiting, and canonical request hashing.
// Aligned with ACE-Music-V1-Flash (acemusic/options.py, acemusic/audio_output.py)
// and the existing Android CreateSongRequest contract.

export const MAX_REQUEST_BYTES = 64 * 1024; // 64 KiB, matching ACE Music API limit
export const MAX_PROMPT_CHARS = 2000;
export const MAX_LYRICS_CHARS = 4096;
export const MAX_COMBINED_TEXT_CHARS = 4096;
export const MAX_PLAN_CAPTION_CHARS = 2048;
export const MAX_IDEMPOTENCY_KEY_CHARS = 128;

export const ALLOWED_SAMPLERS = new Set(["euler", "euler50", "euler16", "ab3", "midpoint"]);
export const ALLOWED_FORMATS = new Set(["mp3", "wav", "flac", "ogg", "opus", "m4a"]);
export const ALLOWED_REDO = new Set([12, 16, 32]);
export const JOB_ID_RE = /^[a-f0-9-]{16,64}$/i;
export const IDEMPOTENCY_KEY_RE = /^[A-Za-z0-9._:-]{1,128}$/;
const LANGUAGE_RE = /^[a-z]{2,3}$/;
const MARKER_RE = /<\/?think>|<\|[^|]*\|>/;

/**
 * Compute lowercase hex SHA-256 of a UTF-8 string using Web Crypto.
 * @param {string} text
 * @returns {Promise<string>}
 */
export async function sha256Hex(text) {
  const bytes = new TextEncoder().encode(text);
  const digest = await crypto.subtle.digest("SHA-256", bytes);
  return Array.from(new Uint8Array(digest), (b) => b.toString(16).padStart(2, "0")).join("");
}

/**
 * Parse JSON request body with strict byte-size enforcement.
 * @param {Request} request
 * @returns {Promise<{ ok: true, data: any } | { ok: false, status: number, code: string, message: string }>}
 */
export async function readBoundedJson(request) {
  const contentLength = Number(request.headers.get("content-length") || "0");
  if (contentLength > MAX_REQUEST_BYTES) {
    return { ok: false, status: 413, code: "PAYLOAD_TOO_LARGE", message: `Request exceeds ${MAX_REQUEST_BYTES} bytes.` };
  }
  const text = await request.text();
  const byteLen = new TextEncoder().encode(text).byteLength;
  if (byteLen > MAX_REQUEST_BYTES) {
    return { ok: false, status: 413, code: "PAYLOAD_TOO_LARGE", message: `Request exceeds ${MAX_REQUEST_BYTES} bytes.` };
  }
  if (!text.trim()) {
    return { ok: false, status: 400, code: "EMPTY_BODY", message: "Request body must be valid JSON." };
  }
  try {
    const data = JSON.parse(text);
    if (!data || typeof data !== "object" || Array.isArray(data)) {
      return { ok: false, status: 400, code: "INVALID_JSON", message: "JSON body must be an object." };
    }
    return { ok: true, data };
  } catch {
    return { ok: false, status: 400, code: "INVALID_JSON", message: "Malformed JSON request body." };
  }
}

function cleanSingleLine(val, fieldName, maxLen) {
  if (val === undefined || val === null || val === "") return { ok: true, value: null };
  if (typeof val !== "string") return { ok: false, code: `INVALID_${fieldName.toUpperCase()}`, message: `'${fieldName}' must be a string.` };
  const text = val.trim();
  if (!text) return { ok: true, value: null };
  if (/[\r\n]/.test(text) || MARKER_RE.test(text)) {
    return {
      ok: false,
      code: `INVALID_${fieldName.toUpperCase()}`,
      message: `'${fieldName}' must be a single line without model markers.`,
    };
  }
  return { ok: true, value: text.slice(0, maxLen) };
}

/**
 * Validate and normalize POST /api/jobs (or legacy POST /api/sessions) payload.
 * Preserves all ACE Music V1 Flash and Android CreateSongRequest fields.
 * @param {Record<string, any>} raw
 * @param {string | null} headerIdempotencyKey
 * @returns {Promise<{ ok: true, value: any } | { ok: false, code: string, message: string }>}
 */
export async function validateCreateJob(raw, headerIdempotencyKey = null) {
  const prompt = typeof raw.prompt === "string"
    ? raw.prompt.trim()
    : typeof raw.caption === "string"
      ? raw.caption.trim()
      : "";
  if (!prompt) {
    return { ok: false, code: "INVALID_PROMPT", message: "'prompt' (or 'caption') is required." };
  }
  if (prompt.length > MAX_PROMPT_CHARS) {
    return { ok: false, code: "INVALID_PROMPT", message: `'prompt' must be <= ${MAX_PROMPT_CHARS} characters.` };
  }

  const lyrics = typeof raw.lyrics === "string" ? raw.lyrics : "";
  if (lyrics.length > MAX_LYRICS_CHARS) {
    return { ok: false, code: "INVALID_LYRICS", message: `'lyrics' must be <= ${MAX_LYRICS_CHARS} characters.` };
  }
  if (prompt.length + lyrics.trim().length > MAX_COMBINED_TEXT_CHARS) {
    return {
      ok: false,
      code: "INVALID_LYRICS",
      message: `Combined 'prompt' and 'lyrics' must fit ${MAX_COMBINED_TEXT_CHARS} characters.`,
    };
  }

  let durationSec = null;
  if (raw.duration_sec !== undefined && raw.duration_sec !== null && raw.duration_sec !== "") {
    const d = Number(raw.duration_sec);
    if (!Number.isFinite(d) || d < 15 || d > 360) {
      return { ok: false, code: "INVALID_DURATION", message: "'duration_sec' must be between 15 and 360 seconds." };
    }
    durationSec = Math.round(d);
  } else if (raw.duration !== undefined && raw.duration !== null && raw.duration !== "") {
    const d = Number(raw.duration);
    if (!Number.isFinite(d) || d < 15 || d > 360) {
      return { ok: false, code: "INVALID_DURATION", message: "'duration' must be between 15 and 360 seconds." };
    }
    durationSec = Math.round(d);
  }

  let maxDuration = null;
  if (raw.max_duration !== undefined && raw.max_duration !== null && raw.max_duration !== "") {
    const md = Number(raw.max_duration);
    if (!Number.isFinite(md) || md < 15 || md > 360) {
      return { ok: false, code: "INVALID_DURATION", message: "'max_duration' must be between 15 and 360 seconds." };
    }
    maxDuration = Math.round(md);
    if (durationSec !== null) durationSec = Math.min(durationSec, maxDuration);
  }

  let seed = null;
  if (raw.seed !== undefined && raw.seed !== null && raw.seed !== "") {
    const s = Number(raw.seed);
    if (!Number.isInteger(s) || s < 0 || s > 2147483647) {
      return { ok: false, code: "INVALID_SEED", message: "'seed' must be an integer between 0 and 2147483647." };
    }
    seed = s;
  }

  const sampler = typeof raw.sampler === "string" && raw.sampler.trim() ? raw.sampler.trim().toLowerCase() : "ab3";
  if (!ALLOWED_SAMPLERS.has(sampler)) {
    return { ok: false, code: "INVALID_SAMPLER", message: `'sampler' must be one of: ${[...ALLOWED_SAMPLERS].join(", ")}.` };
  }

  let steps = 15;
  if (raw.steps !== undefined && raw.steps !== null && raw.steps !== "") {
    const st = Number(raw.steps);
    if (!Number.isInteger(st) || st < 1 || st > 100) {
      return { ok: false, code: "INVALID_STEPS", message: "'steps' must be an integer between 1 and 100." };
    }
    steps = st;
  }

  const outputFormat = typeof raw.output_format === "string" && raw.output_format.trim()
    ? raw.output_format.trim().toLowerCase()
    : typeof raw.format === "string" && raw.format.trim()
      ? raw.format.trim().toLowerCase()
      : "mp3";
  if (!ALLOWED_FORMATS.has(outputFormat)) {
    return { ok: false, code: "INVALID_FORMAT", message: `'output_format' must be one of: ${[...ALLOWED_FORMATS].join(", ")}.` };
  }

  const rawKey = (headerIdempotencyKey || (typeof raw.idempotency_key === "string" ? raw.idempotency_key : "")).trim();
  let idempotencyKey = null;
  if (rawKey) {
    if (rawKey.length > MAX_IDEMPOTENCY_KEY_CHARS || !IDEMPOTENCY_KEY_RE.test(rawKey)) {
      return {
        ok: false,
        code: "INVALID_IDEMPOTENCY_KEY",
        message: "Idempotency key must be 1..128 chars matching [A-Za-z0-9._:-].",
      };
    }
    idempotencyKey = rawKey;
  }

  const keyRes = cleanSingleLine(raw.keyscale, "keyscale", 32);
  if (!keyRes.ok) return keyRes;
  const meterRes = cleanSingleLine(raw.timesignature, "timesignature", 16);
  if (!meterRes.ok) return meterRes;

  let language = null;
  if (typeof raw.language === "string" && raw.language.trim()) {
    const lang = raw.language.trim().toLowerCase();
    if (!LANGUAGE_RE.test(lang)) {
      return { ok: false, code: "INVALID_LANGUAGE", message: "'language' must be a 2-3 letter lowercase code such as 'en' or 'ar'." };
    }
    language = lang;
  }

  let planCaption = null;
  if (typeof raw.plan_caption === "string" && raw.plan_caption.trim()) {
    const pc = raw.plan_caption.trim().replace(/\s+/g, " ");
    if (pc.length > MAX_PLAN_CAPTION_CHARS || MARKER_RE.test(pc)) {
      return { ok: false, code: "INVALID_PLAN_CAPTION", message: `'plan_caption' must be <= ${MAX_PLAN_CAPTION_CHARS} chars without model markers.` };
    }
    planCaption = pc;
  }
  const planCaptionPrompt = raw.plan_caption_prompt === true;
  if (planCaptionPrompt && !planCaption) {
    return { ok: false, code: "INVALID_PLAN_CAPTION", message: "'plan_caption_prompt' requires 'plan_caption'." };
  }

  const bpm = raw.bpm !== undefined && raw.bpm !== null && raw.bpm !== "" ? Number(raw.bpm) : null;
  if (bpm !== null && (!Number.isFinite(bpm) || bpm < 0.08 || bpm > 300)) {
    return { ok: false, code: "INVALID_BPM", message: "'bpm' must be between 0.08 and 300." };
  }

  const cfgScale = raw.cfg_scale !== undefined && raw.cfg_scale !== null && raw.cfg_scale !== "" ? Number(raw.cfg_scale) : null;
  if (cfgScale !== null && (!Number.isFinite(cfgScale) || cfgScale < 1 || cfgScale > 20)) {
    return { ok: false, code: "INVALID_CFG", message: "'cfg_scale' must be between 1 and 20." };
  }

  let redo = null;
  if (raw.redo !== undefined && raw.redo !== null && raw.redo !== "") {
    const r = Number(raw.redo);
    if (!Number.isInteger(r) || !ALLOWED_REDO.has(r)) {
      return { ok: false, code: "INVALID_REDO", message: "'redo' must be 12, 16, or 32." };
    }
    redo = r;
  }

  let hissyfilter = null;
  if (raw.hissyfilter !== undefined && raw.hissyfilter !== null && raw.hissyfilter !== "" && raw.hissyfilter !== false) {
    const hf = Number(raw.hissyfilter);
    if (!Number.isFinite(hf) || hf < 0 || hf > 1) {
      return { ok: false, code: "INVALID_HISSYFILTER", message: "'hissyfilter' must be between 0 and 1." };
    }
    hissyfilter = hf;
  }

  let score = null;
  let scoreOctaves = 0;
  let scoreSemitones = 0;
  if (typeof raw.score === "string" && raw.score.trim()) {
    score = raw.score.trim();
    if (raw.score_octaves !== undefined && raw.score_octaves !== null && raw.score_octaves !== "") {
      const oct = Number(raw.score_octaves);
      if (!Number.isInteger(oct) || oct < -2 || oct > 2) {
        return { ok: false, code: "INVALID_SCORE_SHIFT", message: "'score_octaves' must be an integer between -2 and 2." };
      }
      scoreOctaves = oct;
    }
    if (raw.score_semitones !== undefined && raw.score_semitones !== null && raw.score_semitones !== "") {
      const semi = Number(raw.score_semitones);
      if (!Number.isInteger(semi) || semi < -12 || semi > 12) {
        return { ok: false, code: "INVALID_SCORE_SHIFT", message: "'score_semitones' must be an integer between -12 and 12." };
      }
      scoreSemitones = semi;
    }
  }

  // Optional sampling overrides (normalized to avoid huge arbitrary objects)
  let sampling = null;
  if (raw.sampling && typeof raw.sampling === "object" && !Array.isArray(raw.sampling)) {
    const outSampling = {};
    for (const stage of ["plan", "abc", "music"]) {
      const src = raw.sampling[stage];
      if (!src || typeof src !== "object" || Array.isArray(src)) continue;
      const cleanStage = {};
      for (const field of ["temperature", "top_k", "top_p", "penalty", "window"]) {
        if (src[field] !== undefined && src[field] !== null && src[field] !== "") {
          const n = Number(src[field]);
          if (!Number.isFinite(n)) {
            return { ok: false, code: "INVALID_SAMPLING", message: `'sampling.${stage}.${field}' must be finite.` };
          }
          cleanStage[field] = n;
        }
      }
      if (Object.keys(cleanStage).length > 0) outSampling[stage] = cleanStage;
    }
    if (Object.keys(outSampling).length > 0) sampling = outSampling;
  }

  const options = {
    abc: Boolean(raw.abc ?? false),
    music: raw.music === undefined ? true : Boolean(raw.music),
    bpm,
    keyscale: keyRes.value,
    timesignature: meterRes.value,
    language,
    cfg_scale: cfgScale,
    // Whole-song rendering is enforced on ZeroGPU for peak efficiency.
    streaming: false,
  };
  if (maxDuration !== null) options.max_duration = maxDuration;
  if (redo !== null) options.redo = redo;
  if (hissyfilter !== null && hissyfilter > 0) options.hissyfilter = hissyfilter;
  if (planCaption !== null) {
    options.plan_caption = planCaption;
    if (planCaptionPrompt) options.plan_caption_prompt = true;
  }
  if (score !== null) {
    options.score = score;
    if (scoreOctaves !== 0) options.score_octaves = scoreOctaves;
    if (scoreSemitones !== 0) options.score_semitones = scoreSemitones;
  }
  if (sampling !== null) options.sampling = sampling;
  if (typeof raw.workspace === "string" && raw.workspace.trim()) {
    options.workspace = raw.workspace.trim().slice(0, 64);
  }
  if (typeof raw.title === "string" && raw.title.trim()) {
    options.title = raw.title.trim().slice(0, 120);
  }

  // Canonical representation for content-based duplicate-job prevention
  const canonical = JSON.stringify({
    prompt,
    lyrics: lyrics.trim(),
    duration_sec: durationSec,
    seed,
    sampler,
    steps,
    output_format: outputFormat,
    options,
  });
  const requestHash = await sha256Hex(canonical);

  return {
    ok: true,
    value: {
      prompt,
      lyrics,
      duration_sec: durationSec,
      seed,
      sampler,
      steps,
      output_format: outputFormat,
      options,
      options_json: JSON.stringify(options),
      idempotency_key: idempotencyKey,
      request_hash: requestHash,
    },
  };
}
