// The live game state. The API fetches it itself when a copy is older than 5 minutes: the game's server answers 403 to Cloudflare's
// addresses, so the request may go through a proxy (secret `WORLDSTATE_PROXY`, `http://user:password@host:port`) that `tunnel.js`
// reaches with a CONNECT tunnel. The raw state is kept in D1 (table `worldstate`), so all data centres share one fetch, and in the
// cache (5 minutes) in front of it. When the proxy or the game fails the last copy is still answered, flagged by `x-worldstate-stale`.
// The parsed answer is cached too (1 minute); `x-worldstate-age` says how old the copy it comes from is. Port of worker/src/worldstate.rs.
import { json, notFound, type Reply } from "./http";
import {
  asset,
  cache,
  type Env,
  getEnv,
  nowSeconds,
  runInBackground,
} from "./runtime";
import { fetch_via_proxy } from "./tunnel.js";
import {
  Names,
  parseAll,
  parseSection,
  type Platform,
  PLATFORMS,
  shardsNeeded,
} from "./worldstate";

/** How long a copy is used before the game is asked again. */
const FRESH_SECONDS = 300;
/** How long a parsed answer is reused. */
const ANSWER_SECONDS = 60;
/**
 * A copy older than this is flagged as stale (and is not answered while the
 * game is asked: the answer waits for it).
 */
export const STALE_AFTER_SECONDS = 30 * 60;
/**
 * How long a parsed answer is kept in the cache: after `ANSWER_SECONDS` it is
 * answered once more and made again in the background.
 */
const ANSWER_KEEP_SECONDS = 300;
/**
 * How long a refresh in the background blocks another one in the same data
 * centre.
 */
const GUARD_SECONDS = 20;

const HOSTS: Record<Platform, string> = {
  pc: "api",
  xb1: "api-xb1",
  ps4: "api-ps4",
  swi: "api-swi",
};

const stateKey = (platform: string) => `https://worldstate.invalid/${platform}`;
const answerKey = (platform: string, section?: string) =>
  `https://worldstate.invalid/answer/${platform}/${section ?? "all"}`;

type Answer = { reply: Reply; age?: number };

/** The last copy per platform when there is no database (local runs). */
const memoryStates = new Map<string, { at: number; body: string }>();

async function cacheCopy(platform: string, at: number, body: string) {
  await cache.put(
    stateKey(platform),
    `${at}\n${body}`,
    FRESH_SECONDS - (nowSeconds() - at)
  );
}

/**
 * The text of the game's state: a fixture (tests, local runs), a raw socket
 * (Worker), or plain fetch (elsewhere).
 */
async function download(env: Env, platform: Platform): Promise<string> {
  const fixtures = process.env.WFHUB_WORLDSTATE_FIXTURES;
  if (fixtures) {
    const fsSpecifier = "node:fs/promises";
    const { readFile } = await import(/* @vite-ignore */ fsSpecifier);
    return readFile(`${fixtures}/worldstate-${platform}.json`, "utf8");
  }
  const host = `${HOSTS[platform]}.warframe.com`;
  if (env.ASSETS || env.WORLDSTATE_PROXY)
    return fetch_via_proxy(
      String(env.WORLDSTATE_PROXY ?? ""),
      host,
      "/cdn/worldState.php"
    );
  const response = await fetch(`https://${host}/cdn/worldState.php`);
  if (response.status !== 200)
    throw new Error(`game answered ${response.status}`);
  return response.text();
}

/** Asks the game for the raw state of a platform and keeps it in D1. */
async function refresh(
  env: Env,
  platform: Platform
): Promise<[number, string]> {
  const text = await download(env, platform);
  let state: { Time?: unknown };
  try {
    state = JSON.parse(text);
  } catch {
    throw new Error("the game's answer is not JSON");
  }
  if (!Number.isInteger(state?.Time))
    throw new Error("the game's answer is not a worldState");
  // Stored compact (one line), which also keeps the cached copy's `{at}\n{body}` format unambiguous.
  const body = JSON.stringify(state);
  const at = nowSeconds();
  if (env.DB) {
    await env.DB.prepare(
      `INSERT INTO worldstate (platform, state_time, fetched_at, body) VALUES (?1, ?2, ?3, ?4)
       ON CONFLICT(platform) DO UPDATE SET state_time = excluded.state_time, fetched_at = excluded.fetched_at, body = excluded.body`
    )
      .bind(platform, state.Time, at, body)
      .run();
  } else memoryStates.set(platform, { at, body });
  return [at, body];
}

/**
 * Only one request per data centre refreshes something at a time: others keep
 * answering what they have.
 */
async function takeGuard(key: string): Promise<boolean> {
  const guard = `https://worldstate.invalid/refreshing/${key.replace("https://worldstate.invalid/", "")}`;
  if ((await cache.get(guard)) !== null) return false;
  await cache.put(guard, "1", GUARD_SECONDS);
  return true;
}

async function lastCopy(
  env: Env,
  platform: Platform
): Promise<{ at: number; body: string } | undefined> {
  if (!env.DB) return memoryStates.get(platform);
  const row = await env.DB.prepare(
    "SELECT fetched_at, body FROM worldstate WHERE platform = ?1"
  )
    .bind(platform)
    .first();
  return row
    ? { at: Number(row.fetched_at ?? 0), body: String(row.body ?? "") }
    : undefined;
}

/**
 * The raw state of a platform and when it was fetched: from the cache, else
 * from D1 when it is fresh, else from the game. A copy that is only a little
 * old is answered at once while the game is asked in the background
 * (`background`), so nobody waits for the game; with none (or a very old one)
 * the game is asked here, and if it cannot be reached the last copy is
 * returned.
 */
async function storedState(
  env: Env,
  platform: Platform,
  background: boolean
): Promise<[number, string]> {
  const hit = await cache.get(stateKey(platform));
  if (hit !== null) {
    const split = hit.indexOf("\n");
    const at = Number(hit.slice(0, split));
    if (split > 0 && Number.isInteger(at)) return [at, hit.slice(split + 1)];
  }
  const last = await lastCopy(env, platform);
  if (last && nowSeconds() - last.at < FRESH_SECONDS) {
    await cacheCopy(platform, last.at, last.body);
    return [last.at, last.body];
  }
  if (last && background && nowSeconds() - last.at < STALE_AFTER_SECONDS) {
    if (await takeGuard(stateKey(platform))) {
      await runInBackground(
        refresh(env, platform).then(
          ([at, body]) => cacheCopy(platform, at, body),
          (error) =>
            console.error(`worldstate refresh failed (${platform}): ${error}`)
        )
      );
    }
    return [last.at, last.body];
  }
  try {
    const [at, body] = await refresh(env, platform);
    await cacheCopy(platform, at, body);
    return [at, body];
  } catch (error) {
    console.error(`worldstate refresh failed (${platform}): ${error}`);
    if (last) return [last.at, last.body];
    throw error;
  }
}

/**
 * The cron (every minute): asks the game again when the copy of a platform is
 * `maxAge` seconds old. Only `pc` and platforms that have been asked for are
 * kept.
 */
export async function keepFresh(maxAge: number): Promise<void> {
  const env = await getEnv();
  for (const platform of PLATFORMS) {
    const last = await lastCopy(env, platform);
    if (
      (!last && platform !== "pc") ||
      (last && nowSeconds() - last.at < maxAge)
    )
      continue;
    try {
      const [at, body] = await refresh(env, platform);
      await cacheCopy(platform, at, body);
    } catch (error) {
      console.error(`worldstate refresh failed (${platform}): ${error}`);
    }
  }
}

export const unavailable = (reason: string): Answer => ({
  reply: json(
    503,
    JSON.stringify({ error: "Game state unavailable", reason }),
    "no-store"
  ),
});

const answerCacheControl = (age: number) =>
  age > STALE_AFTER_SECONDS
    ? "public, max-age=10"
    : "public, max-age=60, stale-while-revalidate=240";

/** The name tables are the same for every request: parsed once per isolate. */
let tablesCache: unknown;
const shardCache = new Map<number, unknown>();

async function loadNames(raw: unknown): Promise<Names | string> {
  if (tablesCache === undefined) {
    const text = await asset("/data/worldstate/tables.json");
    if (text === null) return "name tables are missing";
    try {
      tablesCache = JSON.parse(text);
    } catch {
      return "name tables are not valid";
    }
  }
  const shards: unknown[] = [];
  for (const shard of shardsNeeded(raw)) {
    if (!shardCache.has(shard)) {
      const text = await asset(`/data/worldstate/names/${shard}.json`);
      if (text === null) continue;
      try {
        shardCache.set(shard, JSON.parse(text));
      } catch {
        return "name tables are not valid";
      }
    }
    shards.push(shardCache.get(shard));
  }
  try {
    return new Names(tablesCache, shards);
  } catch {
    return "name tables are not valid";
  }
}

/** Parses the state into the answer for a route, and keeps it in the cache. */
async function makeAnswer(
  env: Env,
  platform: Platform,
  section: string | undefined,
  background: boolean
): Promise<Answer> {
  const now = nowSeconds();
  let fetchedAt: number;
  let text: string;
  try {
    [fetchedAt, text] = await storedState(env, platform, background);
  } catch (error) {
    return unavailable(error instanceof Error ? error.message : String(error));
  }
  let state: unknown;
  try {
    state = JSON.parse(text);
  } catch {
    return unavailable("stored state is not JSON");
  }
  const names = await loadNames(state);
  if (typeof names === "string") return unavailable(names);
  const parsed =
    section === undefined
      ? parseAll(state, now * 1000, names)
      : parseSection(state, section, now * 1000, names);
  if (parsed === undefined) return { reply: notFound() };
  const age = Math.max(now - fetchedAt, 0);
  const body = JSON.stringify(parsed);
  await cache.put(
    answerKey(platform, section),
    `${fetchedAt} ${now}\n${body}`,
    ANSWER_KEEP_SECONDS
  );
  return { reply: json(200, body, answerCacheControl(age)), age };
}

/**
 * `GET /api/worldstate/{platform}[/{section}].json`: the parsed state and the
 * age of the copy it comes from (seconds). An answer older than
 * `ANSWER_SECONDS` is still sent at once (with `background`) and made again
 * behind it, so only the first request after a quiet time
 * (`ANSWER_KEEP_SECONDS`) waits for the parsing.
 */
export async function gameState(
  platform: Platform,
  section?: string,
  background = true
): Promise<Answer> {
  const env = await getEnv();
  const now = nowSeconds();
  const key = answerKey(platform, section);
  const hit = await cache.get(key);
  if (hit !== null) {
    const split = hit.indexOf("\n");
    const [fetchedAt, madeAt = 0] = hit.slice(0, split).split(" ").map(Number);
    if (split > 0 && Number.isInteger(fetchedAt)) {
      const age = Math.max(now - fetchedAt, 0);
      const answer: Answer = {
        reply: json(200, hit.slice(split + 1), answerCacheControl(age)),
        age,
      };
      if (now - madeAt < ANSWER_SECONDS) return answer;
      if (background) {
        if (await takeGuard(key)) {
          await runInBackground(
            makeAnswer(env, platform, section, false).catch((error) =>
              console.error(`worldstate answer failed (${platform}): ${error}`)
            )
          );
        }
        return answer;
      }
    }
  }
  return makeAnswer(env, platform, section, background);
}
