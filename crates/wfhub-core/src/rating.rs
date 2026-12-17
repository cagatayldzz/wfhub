//! When the stars window ("Enjoying WFHub?") asks. The clients draw it and store one text (`rating_encode`); the rules are here so both
//! apps ask at the same time: after some launches over some days, a few times at most with weeks in between, and never after a rating.

/// Launches before the first ask.
const FIRST_AFTER_LAUNCHES: u32 = 5;
/// Days between the first launch and the first ask.
const FIRST_AFTER_DAYS: i32 = 3;
/// Days between two asks that were closed with Cancel.
const WAIT_DAYS: i32 = 60;
/// The most times the window comes up by itself.
const MAX_ASKS: u32 = 3;

/// What was done so far. Days are day numbers (days since 1970-01-01, UTC).
#[derive(Clone, Debug, Default, PartialEq, Eq, uniffi::Record)]
pub struct RatingState {
  pub launches: u32,
  pub first_day: Option<i32>,
  pub asks: u32,
  pub last_asked_day: Option<i32>,
  pub rated: bool,
}

/// The state after one more launch on `today`.
#[uniffi::export]
pub fn rating_after_launch(state: RatingState, today: i32) -> RatingState {
  RatingState { launches: state.launches.saturating_add(1), first_day: state.first_day.or(Some(today)), ..state }
}

/// Whether the window should come up now.
#[uniffi::export]
pub fn rating_is_due(state: RatingState, today: i32) -> bool {
  if state.rated || state.asks >= MAX_ASKS || state.launches < FIRST_AFTER_LAUNCHES {
    return false;
  }
  if state.first_day.is_none_or(|first| today - first < FIRST_AFTER_DAYS) {
    return false;
  }
  state.last_asked_day.is_none_or(|last| today - last >= WAIT_DAYS)
}

/// The window came up and was closed with Cancel.
#[uniffi::export]
pub fn rating_after_cancel(state: RatingState, today: i32) -> RatingState {
  RatingState { asks: state.asks.saturating_add(1), last_asked_day: Some(today), ..state }
}

/// The player gave stars.
#[uniffi::export]
pub fn rating_after_stars(state: RatingState, today: i32) -> RatingState {
  RatingState { rated: true, ..rating_after_cancel(state, today) }
}

/// The state as one text to store (`launches|first_day|asks|last_asked_day|rated`).
#[uniffi::export]
pub fn rating_encode(state: RatingState) -> String {
  let day = |day: Option<i32>| day.map(|day| day.to_string()).unwrap_or_default();
  format!("{}|{}|{}|{}|{}", state.launches, day(state.first_day), state.asks, day(state.last_asked_day), u8::from(state.rated))
}

/// The state of a stored text; an unreadable or missing one starts over.
#[uniffi::export]
pub fn rating_decode(text: String) -> RatingState {
  let parts: Vec<&str> = text.split('|').collect();
  if parts.len() != 5 {
    return RatingState::default();
  }
  RatingState {
    launches: parts[0].parse().unwrap_or(0),
    first_day: parts[1].parse().ok(),
    asks: parts[2].parse().unwrap_or(0),
    last_asked_day: parts[3].parse().ok(),
    rated: parts[4] == "1",
  }
}

/// Where the player writes a review: the page of the app in the App Store (`ios`) or in Google Play (anything else).
#[uniffi::export]
pub fn rating_review_url(platform: String) -> String {
  if platform == "ios" {
    "https://apps.apple.com/app/id6738619973?action=write-review".into()
  } else {
    "https://play.google.com/store/apps/details?id=com.wfhub.cagatayldzz".into()
  }
}

#[cfg(test)]
mod tests {
  use super::*;

  fn launched(times: u32, first: i32) -> RatingState {
    RatingState { launches: times, first_day: Some(first), ..RatingState::default() }
  }

  #[test]
  fn asks_only_after_enough_launches_and_days() {
    assert!(!rating_is_due(launched(4, 100), 200));
    assert!(!rating_is_due(launched(5, 100), 102));
    assert!(rating_is_due(launched(5, 100), 103));
    assert!(!rating_is_due(RatingState::default(), 1_000));
  }

  #[test]
  fn a_cancelled_ask_waits_and_the_asks_are_capped() {
    let state = rating_after_cancel(launched(9, 100), 110);
    assert!(!rating_is_due(state.clone(), 110 + WAIT_DAYS - 1));
    assert!(rating_is_due(state, 110 + WAIT_DAYS));
    let mut tired = launched(50, 100);
    for _ in 0..MAX_ASKS {
      tired = rating_after_cancel(tired, 110);
    }
    assert!(!rating_is_due(tired, 100_000));
  }

  #[test]
  fn never_asks_again_after_stars() {
    assert!(!rating_is_due(rating_after_stars(launched(50, 100), 120), 100_000));
  }

  #[test]
  fn a_launch_counts_and_remembers_the_first_day() {
    let first = rating_after_launch(RatingState::default(), 500);
    assert_eq!((first.launches, first.first_day), (1, Some(500)));
    let second = rating_after_launch(first, 600);
    assert_eq!((second.launches, second.first_day), (2, Some(500)));
  }

  #[test]
  fn the_state_survives_being_stored_and_a_bad_text_starts_over() {
    let state = rating_after_stars(launched(7, 100), 130);
    assert_eq!(rating_decode(rating_encode(state.clone())), state);
    assert_eq!(rating_decode(rating_encode(RatingState::default())), RatingState::default());
    assert_eq!(rating_decode("garbage".into()), RatingState::default());
  }

  #[test]
  fn review_pages_are_per_store() {
    assert!(rating_review_url("ios".into()).contains("id6738619973"));
    assert!(rating_review_url("android".into()).contains("com.wfhub.cagatayldzz"));
  }
}
