// Anonymous feedback: what is accepted (`parse`) and the keyed, daily-changing hash that rate limits a client without keeping its
// address (`clientKey`); saving it to D1 and listing it for the owner. Port of src/feedback.rs and worker/src/feedback.rs.
import { isAuthorized } from "./access";
import { errorReply, json, type Reply } from "./http";
import { type Env, getEnv, nowSeconds } from "./runtime";

const MAX_BODY_BYTES = 8192;
/** At most `RATE_LIMIT` submissions per client in this many seconds. */
const RATE_WINDOW_SECONDS = 60 * 60;
const RATE_LIMIT = 5;
/** Rate-limit rows older than this are deleted. */
const RATE_RETENTION_SECONDS = 48 * 60 * 60;

const CATEGORIES = ["bug", "suggestion", "other"];
const FIELDS = ["title", "category", "message"];

export type Feedback = { title: string; category: string; message: string };
/** A refusal: the HTTP status and the message sent back. */
type Refusal = [number, string];

export function checkHeaders(
  contentType: string | null,
  contentLength: string | null
): Refusal | null {
  const type = (contentType ?? "").toLowerCase();
  const isJson =
    type.startsWith("application/json") &&
    (type.length === "application/json".length ||
      type.slice("application/json".length).trimStart().startsWith(";"));
  if (!isJson) return [415, "Unsupported content type"];
  const length = Number.parseInt((contentLength ?? "").trim(), 10);
  if ((Number.isNaN(length) ? 0 : length) > MAX_BODY_BYTES)
    return [413, "Request too large"];
  return null;
}

const isControl = (c: string) =>
  /[\u0000-\u0008\u000b\u000c\u000e-\u001f\u007f]/.test(c);

/** Reads and validates a request body. */
export function parse(body: Uint8Array): Feedback | Refusal {
  if (body.length > MAX_BODY_BYTES) return [413, "Request too large"];
  let value: unknown;
  try {
    value = JSON.parse(new TextDecoder("utf-8", { fatal: true }).decode(body));
  } catch {
    return [400, "Invalid JSON"];
  }
  const INVALID: Refusal = [400, "Invalid feedback"];
  if (value === null || typeof value !== "object" || Array.isArray(value))
    return INVALID;
  const object = value as Record<string, unknown>;
  if (Object.keys(object).some((key) => !FIELDS.includes(key))) return INVALID;
  const { title, message, category } = object;
  if (
    typeof title !== "string" ||
    typeof message !== "string" ||
    typeof category !== "string"
  )
    return INVALID;
  const [t, m] = [title.trim(), message.trim()];
  if (!CATEGORIES.includes(category)) return INVALID;
  const [titleLength, messageLength] = [[...t].length, [...m].length];
  if (
    titleLength < 3 ||
    titleLength > 120 ||
    messageLength < 10 ||
    messageLength > 4000 ||
    isControl(t) ||
    isControl(m)
  )
    return INVALID;
  return { title: t, category, message: m };
}

/**
 * The rate-limit key of a client: HMAC-SHA256 of `day:ip`, in hex. It changes
 * every day, so no address is kept.
 */
export async function clientKey(
  secret: string,
  day: string,
  ip: string
): Promise<string> {
  const key = await crypto.subtle.importKey(
    "raw",
    new TextEncoder().encode(secret),
    { name: "HMAC", hash: "SHA-256" },
    false,
    ["sign"]
  );
  const mac = await crypto.subtle.sign(
    "HMAC",
    key,
    new TextEncoder().encode(`${day}:${ip}`)
  );
  return [...new Uint8Array(mac)]
    .map((b) => b.toString(16).padStart(2, "0"))
    .join("");
}

const unavailable = () => errorReply(503, "Service unavailable");

/** Rate limit: `true` when this one is let through. */
async function consumeRateLimit(
  db: NonNullable<Env["DB"]>,
  key: string,
  now: number
): Promise<boolean> {
  const windowStart = now - RATE_WINDOW_SECONDS;
  const row = await db
    .prepare(
      `INSERT INTO feedback_rate_limits (client_key, window_start, count) VALUES (?, ?, 1)
       ON CONFLICT(client_key) DO UPDATE SET
         count = CASE WHEN window_start <= ? THEN 1 ELSE count + 1 END,
         window_start = CASE WHEN window_start <= ? THEN excluded.window_start ELSE window_start END
       WHERE window_start <= ? OR count < ?
       RETURNING count`
    )
    .bind(key, now, windowStart, windowStart, windowStart, RATE_LIMIT)
    .first();
  return row !== null && row !== undefined;
}

/** `POST /api/feedback`. */
export async function submit(req: Request): Promise<Reply> {
  const refused = checkHeaders(
    req.headers.get("content-type"),
    req.headers.get("content-length")
  );
  if (refused) return errorReply(...refused);
  const ip = req.headers.get("cf-connecting-ip");
  if (!ip) return errorReply(403, "Request unavailable");
  const parsed = parse(new Uint8Array(await req.arrayBuffer()));
  if (Array.isArray(parsed)) return errorReply(...(parsed as Refusal));
  const feedback = parsed as Feedback;
  const env = await getEnv();
  if (!env.FEEDBACK_RATE_LIMIT_SECRET || !env.DB) return unavailable();
  try {
    const now = nowSeconds();
    const key = await clientKey(
      String(env.FEEDBACK_RATE_LIMIT_SECRET),
      new Date().toISOString().slice(0, 10),
      ip
    );
    if (!(await consumeRateLimit(env.DB, key, now)))
      return errorReply(429, "Too many requests");
    await env.DB.prepare(
      "INSERT INTO feedback (id, category, title, message) VALUES (lower(hex(randomblob(16))), ?, ?, ?)"
    )
      .bind(feedback.category, feedback.title, feedback.message)
      .run();
    // A cleanup failure must not report a saved submission as failed.
    await env.DB.prepare(
      "DELETE FROM feedback_rate_limits WHERE window_start < ?"
    )
      .bind(now - RATE_RETENTION_SECONDS)
      .run()
      .catch(() => {});
    return json(201, '{"ok":true}', "no-store");
  } catch (error) {
    console.error(`feedback failed: ${error}`);
    return unavailable();
  }
}

/**
 * `GET /api/admin/feedback`: the saved feedback, newest first. Only for the
 * owner (Cloudflare Access).
 */
export async function list(req: Request): Promise<Reply> {
  const env = await getEnv();
  if (!(await isAuthorized(req, env)))
    return {
      status: 403,
      body: "Forbidden\n",
      cache: "no-store",
      contentType: "text/plain; charset=utf-8",
    };
  if (!env.DB) return unavailable();
  try {
    const { results } = await env.DB.prepare(
      "SELECT id, category, title, message, created_at FROM feedback ORDER BY created_at DESC LIMIT 500"
    ).all();
    return json(200, JSON.stringify(results), "no-store");
  } catch (error) {
    console.error(`feedback list failed: ${error}`);
    return unavailable();
  }
}
