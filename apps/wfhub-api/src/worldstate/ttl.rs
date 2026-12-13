//! How long a parsed answer can be reused. Cycles, fissures, alerts and the like are computed from the clock, so an answer is
//! only right until the next thing in it starts or ends: the cache must not outlive that moment.

use crate::status::parse_iso;
use serde_json::Value;

/// The longest an answer is reused, whatever it holds (some ids change every minute or half hour).
pub const MAX_REUSE_MS: i64 = 60_000;
/// The shortest, so a transition that is a moment away does not turn every request into a re-parse.
pub const MIN_REUSE_MS: i64 = 1_000;

fn earliest(value: &Value, now: i64, found: &mut i64) {
  match value {
    Value::Object(map) => {
      for (key, inner) in map {
        if matches!(key.as_str(), "expiry" | "activation")
          && let Some(at) = inner.as_str().and_then(parse_iso).map(|seconds| seconds * 1000)
          && at > now
          && at < *found
        {
          *found = at;
        }
        earliest(inner, now, found);
      }
    }
    Value::Array(items) => items.iter().for_each(|item| earliest(item, now, found)),
    _ => {}
  }
}

/// The moment (ms) the answer built at `now` stops being right: the earliest `expiry` or `activation` still ahead in it, and at
/// most [`MAX_REUSE_MS`] from now. An answer with nothing ahead (or one that is `null`) is reused for the maximum.
pub fn valid_until(answer: &Value, now: i64) -> i64 {
  let mut found = now + MAX_REUSE_MS;
  earliest(answer, now, &mut found);
  found.max(now + MIN_REUSE_MS)
}

/// Like [`valid_until`], for the answer of `section` (`None`: the whole state) built from `raw`: also not past the moment a cycle
/// really changes phase, which is not always the `expiry` it shows (that is rounded to the minute).
pub fn valid_until_for(raw: &Value, section: Option<&str>, answer: &Value, now: i64) -> i64 {
  let mut until = valid_until(answer, now);
  let sections: &[&str] = match section {
    Some(name) => &[name][..],
    None => &super::SECTIONS,
  };
  for name in sections {
    if let Some(flip) = super::cycles::next_flip(raw, name, now)
      && flip > now
    {
      until = until.min(flip.max(now + MIN_REUSE_MS));
    }
  }
  until
}

/// Whether a cached answer made at `made_at` and valid until `valid_until` can still be sent at `now`.
pub fn reusable(now: i64, made_at: i64, valid_until: i64) -> bool {
  now >= made_at && now < valid_until && now - made_at < MAX_REUSE_MS
}

/// Seconds a response may be cached for (HTTP `max-age`): the rest of its validity, rounded down, never negative.
pub fn max_age_seconds(now: i64, valid_until: i64) -> i64 {
  ((valid_until - now) / 1000).clamp(0, MAX_REUSE_MS / 1000)
}

/// Which of two stored snapshots of the same platform is kept: a newer game clock wins, and for the same game clock the later
/// fetch. An older refresh that finishes after a newer one must not take its place. Mirrors the `WHERE` of `upsert_worldstate.sql`.
pub fn snapshot_replaces(stored: Option<(i64, i64)>, state_time: i64, fetched_at: i64) -> bool {
  match stored {
    None => true,
    Some((stored_time, stored_fetched)) => state_time > stored_time || (state_time == stored_time && fetched_at >= stored_fetched),
  }
}
