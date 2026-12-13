//! The cycles: Cetus, Cambion Drift, Earth, Orb Vallis, Zariman and Duviri.

use super::value::{array, ms, text, timed};
use serde_json::{Value, json};

/// When the bounties of a syndicate end: the anchor of the cycles that follow them. `None` when the state has none (or a
/// nonsensical one), so a cycle is never invented from a zero.
pub(super) fn bounty_end(raw: &Value, tag: &str) -> Option<i64> {
  array(raw, "SyndicateMissions")
    .iter()
    .find(|mission| text(mission, "Tag") == tag)
    .and_then(|mission| mission.get("Expiry"))
    .and_then(ms)
    .filter(|end| *end > 0)
}

/// Cetus: the bounties end with the night, a whole cycle is 150 minutes (100 of day, 50 of night).
fn cetus_phase(raw: &Value, now: i64) -> Option<(bool, i64)> {
  let end = bounty_end(raw, "CetusSyndicate")? / 60_000 * 60_000;
  let mut seconds = ((end - now) as f64 / 1000.0).round() as i64;
  seconds = seconds.rem_euclid(9000);
  if seconds == 0 {
    seconds = 9000;
  }
  let day = seconds > 3000;
  Some((day, if day { seconds - 3000 } else { seconds }))
}

pub(super) fn cetus_state(raw: &Value, now: i64) -> Option<(bool, i64, i64)> {
  let (day, remaining) = cetus_phase(raw, now)?;
  let expiry = ((now + remaining * 1000) as f64 / 60_000.0).round() as i64 * 60_000;
  let start = expiry - if day { 6_000_000 } else { 3_000_000 };
  Some((day, start, expiry))
}

/// The cycles that follow the Cetus bounties are `null` when the state has no anchor for them.
pub(super) fn cetus(raw: &Value, now: i64) -> Value {
  let Some((day, start, expiry)) = cetus_state(raw, now) else { return Value::Null };
  let mut map = timed(format!("cetusCycle{expiry}"), Some(start), Some(expiry));
  map.insert("isDay".into(), json!(day));
  map.insert("state".into(), json!(if day { "day" } else { "night" }));
  map.insert("isCetus".into(), json!(true));
  Value::Object(map)
}

pub(super) fn cambion(raw: &Value, now: i64) -> Value {
  let Some((day, start, expiry)) = cetus_state(raw, now) else { return Value::Null };
  let mut map = timed(format!("cambionCycle{expiry}"), Some(start), Some(expiry));
  map.insert("state".into(), json!(if day { "fass" } else { "vome" }));
  Value::Object(map)
}

/// Seconds of the current Earth day or night that are left, and whether it is day.
fn earth_phase(now: i64) -> (bool, i64) {
  let cycle = (now / 1000).rem_euclid(28_800);
  (cycle < 14_400, 14_400 - cycle % 14_400)
}

pub(super) fn earth(now: i64) -> Value {
  let (day, left) = earth_phase(now);
  let expiry = now + left * 1000;
  let rounded = (expiry as f64 / 60_000.0).round() as i64 * 60_000;
  let mut map = timed(format!("earthCycle{rounded}"), Some(expiry - 14_400_000), Some(expiry));
  map.insert("isDay".into(), json!(day));
  map.insert("state".into(), json!(if day { "day" } else { "night" }));
  Value::Object(map)
}

const VALLIS_START: i64 = 1_770_234_408_000; // 2026-02-04T19:46:48Z
const VALLIS_LOOP: i64 = 1_600_000;
const VALLIS_COLD: i64 = VALLIS_LOOP - 400_000;

/// `(warm, ms until it changes, ms until the loop ends)`.
fn vallis_phase(now: i64) -> (bool, i64, i64) {
  let to_full = VALLIS_LOOP - (now - VALLIS_START).rem_euclid(VALLIS_LOOP);
  let warm = to_full > VALLIS_COLD;
  (warm, if warm { to_full - VALLIS_COLD } else { to_full }, to_full)
}

pub(super) fn vallis(now: i64) -> Value {
  const LOOP: i64 = VALLIS_LOOP;
  const COLD: i64 = VALLIS_COLD;
  let (warm, to_next, to_full) = vallis_phase(now);
  let previous = (now + to_full - if warm { LOOP } else { COLD }) / 60_000 * 60_000;
  let mut map = timed(format!("vallisCycle{previous}"), Some(previous), Some(now + to_next));
  map.insert("isWarm".into(), json!(warm));
  map.insert("state".into(), json!(if warm { "warm" } else { "cold" }));
  Value::Object(map)
}

pub(super) fn zariman(raw: &Value, now: i64) -> Value {
  const CORPUS: i64 = 1_655_182_800_000;
  const FULL: i64 = 18_000_000;
  const HALF: i64 = 9_000_000;
  let Some(end) = bounty_end(raw, "CetusSyndicate").map(|end| end - 5000) else { return Value::Null };
  let elapsed = (end - CORPUS).rem_euclid(FULL);
  let left = FULL - elapsed;
  let corpus = left > HALF;
  // The state ends where the bounties' cycle does, but never earlier than now.
  let remaining = if corpus { left - HALF } else { left };
  let expiry = ((now + remaining.max(0)) as f64 / 60_000.0).round() as i64 * 60_000;
  let mut map = timed(format!("zarimanCycle{expiry}"), Some(expiry - HALF), Some(expiry));
  map.insert("isCorpus".into(), json!(corpus));
  map.insert("state".into(), json!(if corpus { "corpus" } else { "grineer" }));
  Value::Object(map)
}

const DUVIRI_STATE: i64 = 7200;

/// `(index of the state, seconds until the next one)`.
fn duviri_phase(now: i64) -> (usize, i64) {
  let delta = ((now / 1000) - 52).rem_euclid(5 * DUVIRI_STATE);
  ((delta / DUVIRI_STATE) as usize, DUVIRI_STATE - delta % DUVIRI_STATE)
}

pub(super) fn duviri(raw: &Value, now: i64) -> Value {
  const STATE: i64 = DUVIRI_STATE;
  const STATES: [&str; 5] = ["sorrow", "fear", "joy", "anger", "envy"];
  let (index, until) = duviri_phase(now);
  let expiry = (now + until * 1000) / 60_000 * 60_000;
  let activation = expiry - STATE * 1000;
  let mut map = timed(format!("duviriCycle{}{expiry}", STATES[index]), Some(activation), Some(expiry));
  map.insert("state".into(), json!(STATES[index]));
  let choices: Vec<Value> = array(raw, "EndlessXpSchedule")
    .first()
    .and_then(|schedule| schedule.get("CategoryChoices"))
    .and_then(Value::as_array)
    .into_iter()
    .flatten()
    .map(|choice| {
      let category = text(choice, "Category");
      json!({
        "title": if category == "EXC_HARD" { "Incarnon" } else { "Warframe" },
        "categoryKey": category,
        "choices": choice.get("Choices").cloned().unwrap_or_else(|| json!([])),
      })
    })
    .collect();
  map.insert("choices".into(), json!(choices));
  Value::Object(map)
}

/// The moment (ms) the phase a cycle section answers for `now` really ends, which can be up to a minute later than the `expiry`
/// the answer shows (that one is rounded to a whole minute). `None` for sections that are not cycles or have no anchor.
pub(super) fn next_flip(raw: &Value, section: &str, now: i64) -> Option<i64> {
  match section {
    "earthCycle" => Some((now / 1000 + earth_phase(now).1) * 1000),
    "vallisCycle" => Some(now + vallis_phase(now).1),
    "duviriCycle" => Some((now / 1000 + duviri_phase(now).1) * 1000),
    "cetusCycle" | "cambionCycle" => cetus_phase(raw, now).map(|(_, remaining)| now + remaining * 1000),
    _ => None,
  }
}
