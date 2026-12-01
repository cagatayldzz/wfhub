// The status page: every 5 minutes the cron checks three things and stores the result in D1 (`status_checks`); `GET /api/status`
// reads it back for `/status`. Port of worker/src/status.rs.
//
// - `api`: this API itself: the answer of `/api/worldstate/pc.json` must have game data (open fissures) and come from a fresh copy.
// - `warframestat`: `https://api.warframestat.us/pc`, the community API the apps used before, with the same rule.
// - `compare`: the two answers hold the same news, events, alerts, sortie and so on.
import { differences } from "./compare";
import { gameState, STALE_AFTER_SECONDS } from "./game";
import { json, type Reply } from "./http";
import { type Env, getEnv, nowSeconds } from "./runtime";

const SERVICES: [string, string][] = [
  ["api", "WFHub API"],
  ["warframestat", "Warframe Status API"],
  ["compare", "Same data in both APIs"],
];

const WARFRAMESTAT_URL = "https://api.warframestat.us/pc";
const TIMEOUT_MS = 10_000;
const KEEP_DAYS = 90;

// biome-ignore lint: parsed answers are untyped JSON
type State = any;

/**
 * Fissures are always open in the game, so a state without any means the data
 * is missing or broken.
 */
function hasData(state: State): void {
  if (!Array.isArray(state?.fissures))
    throw new Error("the data has no fissures");
  if (state.fissures.length === 0) throw new Error("no fissures in the data");
}

async function checkApi(): Promise<State> {
  const { reply, age } = await gameState("pc", undefined, false);
  if (reply.status !== 200)
    throw new Error(`worldstate answered ${reply.status}`);
  let state: State;
  try {
    state = JSON.parse(reply.body);
  } catch {
    throw new Error("worldstate is not JSON");
  }
  hasData(state);
  if (age !== undefined && age > STALE_AFTER_SECONDS)
    throw new Error(`the game data is ${Math.trunc(age / 60)} min old`);
  return state;
}

/**
 * Api.warframestat.us must answer with game data; the whole request, body
 * included, must take less than `TIMEOUT_MS`.
 */
async function checkWarframestat(): Promise<State> {
  const controller = new AbortController();
  const timer = setTimeout(() => controller.abort(), TIMEOUT_MS);
  try {
    const response = await fetch(WARFRAMESTAT_URL, {
      signal: controller.signal,
    });
    if (response.status < 200 || response.status > 299)
      throw new Error(`HTTP ${response.status}`);
    let state: State;
    try {
      state = await response.json();
    } catch (error) {
      if (controller.signal.aborted) throw error;
      throw new Error("the answer is not JSON");
    }
    hasData(state);
    return state;
  } catch (error) {
    if (controller.signal.aborted)
      throw new Error(`no answer in ${TIMEOUT_MS / 1000} s`);
    throw error;
  } finally {
    clearTimeout(timer);
  }
}

type Outcome<T> = { ok: true; value: T } | { ok: false; reason: string };
async function attempt<T>(work: () => Promise<T>): Promise<Outcome<T>> {
  try {
    return { ok: true, value: await work() };
  } catch (error) {
    return {
      ok: false,
      reason: error instanceof Error ? error.message : String(error),
    };
  }
}

async function record(
  db: NonNullable<Env["DB"]>,
  service: string,
  at: number,
  result: Outcome<unknown> | string | null,
  latencyMs: number
) {
  const reason =
    result === null
      ? null
      : typeof result === "string"
        ? result
        : result.ok
          ? null
          : result.reason;
  await db
    .prepare(
      "INSERT INTO status_checks (service, checked_at, ok, latency_ms, detail) VALUES (?1, ?2, ?3, ?4, ?5)"
    )
    .bind(
      service,
      at,
      reason === null ? 1 : 0,
      latencyMs,
      reason === null ? null : [...reason].slice(0, 300).join("")
    )
    .run();
}

/**
 * The cron: checks every service, stores the results, and drops what is older
 * than `KEEP_DAYS`.
 */
export async function runChecks(): Promise<void> {
  const env = await getEnv();
  const db = env.DB;
  if (!db) throw new Error("no database");
  // The first answer may have to be made (parsing the state), which no user waits for: the time shown is that of the next one, from the cache.
  const api = await attempt(checkApi);
  let start = Date.now();
  await gameState("pc", undefined, false).catch(() => {});
  const apiMs = Date.now() - start;
  start = Date.now();
  const warframestat = await attempt(checkWarframestat);
  const warframestatMs = Date.now() - start;

  let compared: string | null;
  if (api.ok && warframestat.ok) {
    const found = differences(api.value, warframestat.value, nowSeconds());
    compared = found.length === 0 ? null : found.join("; ");
  } else if (!api.ok) compared = "cannot compare: the WFHub API has no data";
  else compared = "cannot compare: the Warframe Status API has no data";

  const at = nowSeconds();
  await record(db, "api", at, api, apiMs);
  await record(db, "warframestat", at, warframestat, warframestatMs);
  await record(db, "compare", at, compared, 0);
  await db
    .prepare("DELETE FROM status_checks WHERE checked_at < ?1")
    .bind(at - KEEP_DAYS * 86_400)
    .run();
}

const round2 = (n: number) => Math.round(n * 100) / 100;

/**
 * `GET /api/status`: for each service the last check, the uptime and average
 * latency of the last 90 days, and the uptime and failed checks of each day
 * (UTC), oldest first.
 */
export async function report(): Promise<Reply> {
  const env = await getEnv();
  const db = env.DB;
  if (!db) throw new Error("no database");
  const since = nowSeconds() - KEEP_DAYS * 86_400;
  const { results: days } = await db
    .prepare(
      `SELECT service, date(checked_at, 'unixepoch') AS day, COUNT(*) AS checks, SUM(ok) AS up, CAST(AVG(latency_ms) AS INTEGER) AS latency_ms
       FROM status_checks WHERE checked_at >= ?1 GROUP BY service, day ORDER BY day`
    )
    .bind(since)
    .all();
  const { results: last } = await db
    .prepare(
      `SELECT service, checked_at, ok, latency_ms, detail FROM status_checks
       WHERE id IN (SELECT MAX(id) FROM status_checks GROUP BY service)`
    )
    .all();
  const services = SERVICES.map(([id, name]) => {
    const mine = (days as State[]).filter((row) => row.service === id);
    const checks = mine.reduce((sum, d) => sum + (d.checks ?? 0), 0);
    const up = mine.reduce((sum, d) => sum + (d.up ?? 0), 0);
    const latency = mine.reduce(
      (sum, d) => sum + (d.latency_ms ?? 0) * (d.checks ?? 0),
      0
    );
    const row = (last as State[]).find((r) => r.service === id);
    return {
      id,
      name,
      status: row ? (row.ok === 1 ? "up" : "down") : null,
      checkedAt: row ? row.checked_at : null,
      latencyMs: row ? row.latency_ms : null,
      detail: row ? row.detail : null,
      uptime: checks > 0 ? round2((up / checks) * 100) : null,
      averageLatencyMs: checks > 0 ? Math.trunc(latency / checks) : null,
      days: mine.map((d) => ({
        date: d.day,
        uptime: round2(((d.up ?? 0) / (d.checks || 1)) * 100),
        downChecks: (d.checks ?? 0) - (d.up ?? 0),
      })),
    };
  });
  return json(200, JSON.stringify({ services }), "public, max-age=60");
}
