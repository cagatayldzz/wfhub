//! What the home screen widgets of the apps need on top of the screens: where Baro Ki'Teer is at a given moment, and when a widget asks
//! for fresh game state again.

use crate::{CoreError, expiry_unix, parse, str_of};

/// A widget asks again no sooner than this (seconds), however close the next end is.
const MIN_REFRESH: i64 = 60;
/// When an answer is behind (something in it has ended already), it is asked again after this: the system gives a widget a limited number
/// of refreshes a day.
const RETRY: i64 = 5 * 60;
/// ... and no later than this, so a changed date or a new visit is not missed for long.
const MAX_REFRESH: i64 = 60 * 60;
/// How long after a countdown ends the provider is expected to have the next state.
const SETTLE: i64 = 30;

#[derive(Clone, Debug, PartialEq, uniffi::Record)]
pub struct TraderState {
  pub location: Option<String>,
  /// Baro Ki'Teer is in a relay now.
  pub here: bool,
  /// When that changes (Unix seconds): he leaves, or he arrives. `None` when the answer does not say (an old copy of an ended visit).
  pub until_unix: Option<i64>,
}

/// Reads the `voidTrader` section as it is at `now`, so one answer stays right after the arrival it announces.
#[uniffi::export]
pub fn widget_trader(body: String, now_unix: i64) -> Result<TraderState, CoreError> {
  let value = parse(&body)?;
  if !value.is_object() {
    return Err(CoreError::Shape);
  }
  let date = |key: &str| str_of(&value, key).and_then(|text| expiry_unix(text.to_string()));
  let (arrives, leaves) = (date("activation"), date("expiry"));
  let here = arrives.is_some_and(|at| at <= now_unix) && leaves.is_some_and(|at| at > now_unix);
  let until_unix = if here { leaves } else { arrives.filter(|at| *at > now_unix) };
  Ok(TraderState { location: str_of(&value, "location").map(str::to_string), here, until_unix })
}

/// When to fetch again (Unix seconds): just after the first of `ends` that is still to come, sooner than the longest wait when one of
/// them has passed already, within the limits above.
#[uniffi::export]
pub fn widget_refresh_unix(ends: Vec<i64>, now_unix: i64) -> i64 {
  let behind = ends.iter().any(|end| *end <= now_unix);
  let next = ends.into_iter().filter(|end| *end > now_unix).min().map_or(i64::MAX, |end| end.saturating_add(SETTLE));
  let next = if behind { next.min(now_unix + RETRY) } else { next };
  next.clamp(now_unix + MIN_REFRESH, now_unix + MAX_REFRESH)
}

#[cfg(test)]
mod tests {
  use super::*;

  fn at(date: &str) -> i64 {
    expiry_unix(date.into()).unwrap()
  }

  #[test]
  fn the_trader_arrives_and_leaves() {
    let body = r#"{"location":"Kronia Relay","activation":"2027-01-08T13:00:00Z","expiry":"2027-01-10T13:00:00Z"}"#;
    let state = |now: &str| widget_trader(body.into(), at(now)).unwrap();
    let before = state("2027-01-02T00:00:00Z");
    assert_eq!((before.here, before.until_unix), (false, Some(at("2027-01-08T13:00:00Z"))));
    let during = state("2027-01-08T13:00:00Z");
    assert_eq!((during.here, during.until_unix), (true, Some(at("2027-01-10T13:00:00Z"))));
    let after = state("2027-01-10T13:00:00Z");
    assert_eq!((after.here, after.until_unix), (false, None));
    assert_eq!(after.location.as_deref(), Some("Kronia Relay"));
    assert!(widget_trader("[]".into(), 0).is_err());
    assert!(widget_trader("nope".into(), 0).is_err());
  }

  #[test]
  fn refreshes_after_the_first_end_within_limits() {
    assert_eq!(widget_refresh_unix(vec![3_000, 1_000], 0), 1_030);
    assert_eq!(widget_refresh_unix(vec![10], 0), MIN_REFRESH);
    assert_eq!(widget_refresh_unix(vec![100_000], 0), MAX_REFRESH);
    assert_eq!(widget_refresh_unix(vec![], 50), 50 + MAX_REFRESH);
    // The answer is behind: asked again soon, or at an end that comes before that.
    assert_eq!(widget_refresh_unix(vec![5], 50), 50 + RETRY);
    assert_eq!(widget_refresh_unix(vec![5, 200], 50), 230);
  }
}
