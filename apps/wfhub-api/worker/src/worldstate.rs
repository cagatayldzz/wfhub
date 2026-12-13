//! The live game state. The Worker fetches it itself when a copy is older than 5 minutes: the game's server answers 403 to
//! Cloudflare's addresses, so the request goes through a proxy (secret `WORLDSTATE_PROXY`, `http://user:password@host:port`)
//! that `tunnel.js` reaches with a CONNECT tunnel. The raw state is kept in D1 (table `worldstate`), so all data centres share
//! one fetch, and in the Cache API (5 minutes) in front of it. When the proxy or the game fails the last copy is still
//! answered, flagged by `x-worldstate-stale`. The state is parsed with `wfhub_api::worldstate` and the names of
//! `/data/worldstate`. Some of an answer depends on the clock (the cycles' phases, which fissures and alerts are still running), so the
//! parsed answer is cached for at most a minute and never past the next moment something in it starts or ends
//! (`wfhub_api::worldstate::valid_until_for`); the `x-worldstate-age` header says how old the copy it comes from is.
//!
//! A refresh only replaces the stored state when it is not older than it (`upsert_worldstate.sql`), so refreshes that finish out of order
//! cannot go back in time, and a failed refresh leaves the last good copy as it was.

use wfhub_api::routes::Reply;
use wfhub_api::worldstate::{self, Names, PLATFORMS};
use worker::wasm_bindgen::{self, JsValue, prelude::wasm_bindgen};
use worker::*;

/// How long a copy is used before the game is asked again.
const FRESH_SECONDS: i64 = 300;
/// A copy older than this is flagged as stale (and is not answered while the game is asked: the answer waits for it).
pub const STALE_AFTER_SECONDS: i64 = 30 * 60;
/// How long a parsed answer is kept in the cache. It is only *sent* while it is valid (see `reusable`).
const ANSWER_KEEP_SECONDS: i64 = 300;
/// The conditional write of a refreshed state (see the file).
const UPSERT: &str = include_str!("upsert_worldstate.sql");
/// How long a refresh in the background blocks another one in the same data centre.
const GUARD_SECONDS: i64 = 20;

#[wasm_bindgen(module = "/src/tunnel.js")]
extern "C" {
  #[wasm_bindgen(catch)]
  async fn fetch_via_proxy(proxy: &str, host: &str, path: &str) -> std::result::Result<JsValue, JsValue>;
}

fn cache_key(platform: &str) -> String {
  format!("https://worldstate.invalid/{platform}")
}

#[wasm_bindgen]
extern "C" {
  #[wasm_bindgen(js_namespace = crypto, js_name = randomUUID)]
  fn random_uuid() -> String;
}

type StateResult<T> = std::result::Result<T, &'static str>;

fn now() -> i64 {
  (Date::now().as_millis() / 1000) as i64
}

/// A stored game state: when it was fetched and the game's own clock at that time (both seconds), and the raw state.
#[derive(Clone)]
struct Snapshot {
  fetched_at: i64,
  state_time: i64,
  body: String,
}

/// The game's clock of the copy in the cache of this data centre (`None` when there is none).
async fn cached_state_time(platform: &str) -> Option<i64> {
  let mut response = Cache::default().get(cache_key(platform), false).await.ok().flatten()?;
  let text = response.text().await.ok()?;
  let (head, _) = text.split_once('\n')?;
  head.split(' ').nth(1)?.parse().ok()
}

/// Keeps a copy in the cache, unless the cache holds a newer state already (a refresh that was slow must not put an old state back).
async fn cache_copy(platform: &str, snapshot: &Snapshot) {
  let left = FRESH_SECONDS - (now() - snapshot.fetched_at);
  if left <= 0 {
    return;
  }
  if cached_state_time(platform).await.is_some_and(|cached| cached > snapshot.state_time) {
    return;
  }
  if let Ok(response) = Response::ok(format!("{} {}\n{}", snapshot.fetched_at, snapshot.state_time, snapshot.body))
    && response.headers().set("cache-control", &format!("public, max-age={left}")).is_ok()
  {
    let _ = Cache::default().put(cache_key(platform), response).await;
  }
}

/// The state stored in D1 for a platform.
async fn read_snapshot(env: &Env, platform: &str) -> StateResult<Option<Snapshot>> {
  let db = env.d1("DB").map_err(|_| "worldstate database binding unavailable")?;
  let row = db
    .prepare("SELECT fetched_at, state_time, body FROM worldstate WHERE platform = ?1")
    .bind(&[JsValue::from_str(platform)])
    .map_err(|_| "worldstate select bind failed")?
    .first::<serde_json::Value>(None)
    .await
    .map_err(|_| "worldstate select failed")?;
  Ok(row.map(|row| Snapshot {
    fetched_at: row["fetched_at"].as_i64().unwrap_or(0),
    state_time: row["state_time"].as_i64().unwrap_or(0),
    body: row["body"].as_str().unwrap_or_default().to_string(),
  }))
}

/// Asks the game (through the proxy) for the raw state of a platform and keeps it in D1, unless D1 holds a newer one: the snapshot
/// that is accepted (the new one, or the newer one that was already there) is returned.
async fn refresh(env: &Env, platform: &str) -> StateResult<Snapshot> {
  // Optional: the game answers a raw socket directly; the proxy is the fallback.
  let proxy = env.secret("WORLDSTATE_PROXY").map(|secret| secret.to_string()).unwrap_or_default();
  let host = match platform {
    "pc" => "api",
    "xb1" => "api-xb1",
    "ps4" => "api-ps4",
    "swi" => "api-swi",
    _ => return Err("unknown platform"),
  };
  let text = fetch_via_proxy(&proxy, &format!("{host}.warframe.com"), "/cdn/worldState.php")
    .await
    .map_err(|_| "game transport failed")?
    .as_string()
    .unwrap_or_default();
  let state = serde_json::from_str::<serde_json::Value>(&text).map_err(|_| "the game's answer is not JSON")?;
  let state_time = state.get("Time").and_then(serde_json::Value::as_i64).ok_or("the game's answer is not a worldState")?;
  // Stored compact (one line), which also keeps the cached copy's `{at} {state_time}\n{body}` format unambiguous.
  let snapshot = Snapshot { fetched_at: now(), state_time, body: state.to_string() };
  let db = env.d1("DB").map_err(|_| "worldstate database binding unavailable")?;
  let number = |value: i64| JsValue::from_f64(value as f64);
  let result = db
    .prepare(UPSERT)
    .bind(&[JsValue::from_str(platform), number(snapshot.state_time), number(snapshot.fetched_at), JsValue::from_str(&snapshot.body)])
    .map_err(|_| "worldstate upsert bind failed")?
    .run()
    .await
    .map_err(|_| "worldstate upsert failed")?;
  // No row changed: a newer state is stored (another refresh finished first). That one is what is answered and cached.
  let changed = result.meta().ok().flatten().and_then(|meta| meta.changes).unwrap_or(1);
  if changed == 0 {
    console_log!("worldstate refresh ({platform}) is older than the stored state: kept the stored one");
    return Ok(read_snapshot(env, platform).await?.unwrap_or(snapshot));
  }
  Ok(snapshot)
}

/// Only one request per data centre refreshes something at a time: others keep answering what they have.
async fn take_guard(key: &str) -> bool {
  let key = format!("https://worldstate.invalid/refreshing/{}", key.trim_start_matches("https://worldstate.invalid/"));
  let cache = Cache::default();
  if cache.get(key.clone(), false).await.ok().flatten().is_some() {
    return false;
  }
  if let Ok(response) = Response::ok("1")
    && response.headers().set("cache-control", &format!("public, max-age={GUARD_SECONDS}")).is_ok()
  {
    let _ = cache.put(key, response).await;
  }
  true
}

/// The raw state of a platform: from the cache, else from D1 when it is fresh, else from the game. A copy that is only a little old
/// (and `ctx` to run it after the answer) is answered at once while the game is asked in the background, so nobody waits for the
/// game; with none (or a very old one) the game is asked here, and if it cannot be reached the last copy is returned: the error only
/// when there is none.
async fn stored_state(env: &Env, platform: &'static str, ctx: Option<&Context>) -> StateResult<Snapshot> {
  if let Some(mut response) = Cache::default().get(cache_key(platform), false).await.ok().flatten()
    && let Ok(text) = response.text().await
    && let Some((head, body)) = text.split_once('\n')
    && let mut times = head.split(' ')
    && let Some(Ok(fetched_at)) = times.next().map(str::parse::<i64>)
  {
    let state_time = times.next().and_then(|time| time.parse().ok()).unwrap_or(0);
    return Ok(Snapshot { fetched_at, state_time, body: body.to_string() });
  }
  let last = read_snapshot(env, platform).await?;
  if let Some(snapshot) = &last
    && now() - snapshot.fetched_at < FRESH_SECONDS
  {
    cache_copy(platform, snapshot).await;
    return Ok(snapshot.clone());
  }
  if let (Some(snapshot), Some(ctx)) = (&last, ctx)
    && now() - snapshot.fetched_at < STALE_AFTER_SECONDS
  {
    if take_guard(&cache_key(platform)).await {
      let env = env.clone();
      ctx.wait_until(async move {
        match refresh(&env, platform).await {
          Ok(snapshot) => cache_copy(platform, &snapshot).await,
          Err(reason) => console_error!("worldstate refresh failed ({platform}): {reason}"),
        }
      });
    }
    return Ok(snapshot.clone());
  }
  match refresh(env, platform).await {
    Ok(snapshot) => {
      cache_copy(platform, &snapshot).await;
      Ok(snapshot)
    }
    Err(reason) => {
      if last.is_some() {
        console_error!("worldstate refresh failed ({platform}): {reason}");
      }
      last.ok_or(reason)
    }
  }
}

/// When the copy of a platform was fetched (`None` when there is none).
async fn fetched_at(env: &Env, platform: &str) -> Option<i64> {
  let db = env.d1("DB").ok()?;
  let statement = db.prepare("SELECT fetched_at FROM worldstate WHERE platform = ?1").bind(&[JsValue::from_str(platform)]).ok()?;
  let row = statement.first::<serde_json::Value>(None).await.ok()??;
  row["fetched_at"].as_i64()
}

/// The cron (every minute): asks the game again when the copy of a platform is `max_age` seconds old, so requests find a fresh one.
/// Only `pc` and platforms that have been asked for are kept.
pub async fn keep_fresh(env: &Env, max_age: i64) {
  for platform in PLATFORMS {
    let at = fetched_at(env, platform).await;
    if (at.is_none() && platform != "pc") || at.is_some_and(|at| now() - at < max_age) {
      continue;
    }
    match refresh(env, platform).await {
      Ok(snapshot) => cache_copy(platform, &snapshot).await,
      Err(reason) => console_error!("worldstate refresh failed ({platform}): {reason}"),
    }
  }
}

/// Make a public error response and log only the fixed diagnostic from the failing operation.
pub fn unavailable(platform: &str, section: Option<&str>, reason: &'static str) -> (Reply, String) {
  let request_id = random_uuid();
  let section = section.unwrap_or("all");
  console_error!("worldstate failed platform={platform} section={section} request_id={request_id}: {reason}");
  let body = serde_json::json!({
    "error": "Game state unavailable",
    "code": "worldstate_unavailable",
    "requestId": request_id,
  });
  (Reply::json(503, body.to_string(), "no-store"), request_id)
}

fn answer_key(platform: &str, section: Option<&str>) -> String {
  format!("https://worldstate.invalid/answer/{platform}/{}", section.unwrap_or("all"))
}

/// What a request is answered with. `max_age` is the seconds the answer may be cached by others (never past the next moment
/// something in it changes).
pub struct Answered {
  pub reply: Reply,
  /// Seconds since the game state was fetched (`None` for a 404).
  pub age: Option<i64>,
  pub max_age: i64,
}

/// A parsed answer from the cache: when the copy it comes from was fetched, when it was made, until when it is valid (ms), and the text.
struct CachedAnswer {
  fetched_at: i64,
  made_at: i64,
  valid_until: i64,
  body: String,
}

async fn cached_answer(key: &str) -> Option<CachedAnswer> {
  let mut response = Cache::default().get(key.to_string(), false).await.ok().flatten()?;
  let text = response.text().await.ok()?;
  let (head, body) = text.split_once('\n')?;
  let mut times = head.split(' ').map(str::parse::<i64>);
  Some(CachedAnswer { fetched_at: times.next()?.ok()?, made_at: times.next()?.ok()?, valid_until: times.next()?.ok()?, body: body.to_string() })
}

fn reply(body: String, age: i64, max_age: i64) -> Answered {
  // A copy of the game state that is too old is only worth a few seconds: the next request tries the game again.
  let max_age = if age > STALE_AFTER_SECONDS { max_age.min(10) } else { max_age };
  Answered { reply: Reply::json(200, body, "no-store") /* the real value is set from `max_age` */, age: Some(age), max_age }
}

/// Parses the state into the answer for a route, and keeps it in the cache.
async fn make_answer(env: &Env, platform: &'static str, section: Option<&'static str>, ctx: Option<&Context>) -> StateResult<Answered> {
  let now_ms = Date::now().as_millis() as i64;
  let snapshot = stored_state(env, platform, ctx).await?;
  let state = serde_json::from_str::<serde_json::Value>(&snapshot.body).map_err(|_| "stored state is not JSON")?;
  let tables = crate::asset(env, "/data/worldstate/tables.json").await.map_err(|_| "name tables fetch failed")?.ok_or("name tables are missing")?;
  let mut shards = Vec::new();
  for shard in worldstate::shards_needed(&state) {
    if let Some(text) = crate::asset(env, &format!("/data/worldstate/names/{shard}.json")).await.map_err(|_| "name shard fetch failed")? {
      shards.push(text);
    }
  }
  let names = Names::new(&tables, &shards).map_err(|_| "name tables are not valid")?;
  let value = match section {
    Some(section) => worldstate::parse_section(&state, section, now_ms, &names),
    None => Some(worldstate::parse_all(&state, now_ms, &names)),
  };
  let Some(value) = value else { return Ok(Answered { reply: wfhub_api::routes::not_found(), age: None, max_age: 0 }) };
  // A cycle the state has no anchor for is `null`: no phase is made up for it, the request fails (clients fall back) instead.
  if section.is_some() && value.is_null() {
    return Err("the state has no anchor for this cycle");
  }
  let age = (now_ms / 1000 - snapshot.fetched_at).max(0);
  let valid_until = worldstate::valid_until_for(&state, section, &value, now_ms);
  let body = value.to_string();
  if let Ok(response) = Response::ok(format!("{} {now_ms} {valid_until}\n{body}", snapshot.fetched_at))
    && response.headers().set("cache-control", &format!("public, max-age={ANSWER_KEEP_SECONDS}")).is_ok()
  {
    let _ = Cache::default().put(answer_key(platform, section), response).await;
  }
  Ok(reply(body, age, worldstate::max_age_seconds(now_ms, valid_until)))
}

/// `GET /api/worldstate/{platform}[/{section}].json`: the parsed state and the age of the copy it comes from (seconds).
/// A cached answer is sent only while it is valid: up to a minute after it was made and not past the next moment a cycle changes
/// phase or something in it starts or ends (a phase from a minute ago would be wrong). Past that it is made again before answering.
pub async fn game_state(env: &Env, platform: &'static str, section: Option<&'static str>, ctx: Option<&Context>) -> StateResult<Answered> {
  let now_ms = Date::now().as_millis() as i64;
  if let Some(cached) = cached_answer(&answer_key(platform, section)).await
    && worldstate::reusable(now_ms, cached.made_at, cached.valid_until)
  {
    let age = (now_ms / 1000 - cached.fetched_at).max(0);
    return Ok(reply(cached.body, age, worldstate::max_age_seconds(now_ms, cached.valid_until)));
  }
  make_answer(env, platform, section, ctx).await
}
