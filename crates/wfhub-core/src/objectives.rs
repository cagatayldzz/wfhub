//! The daily and weekly objective checklist. The player ticks objectives by hand: nothing is read from, or sent to, a game account. The
//! clients store one text and hand it back; a mark counts only in the reset period it was made in, so it clears itself at the reset.

use std::collections::{BTreeMap, BTreeSet};

use chrono::{DateTime, Datelike, Days, NaiveDate, Weekday};
use serde::{Deserialize, Serialize};

use crate::translate;

/// Own objectives a player can have, and the longest title of one (in characters).
const MAX_CUSTOM: usize = 30;
const MAX_TITLE: usize = 60;

/// When an objective starts over. Checked against the recorded game state of the API's tests.
#[derive(Clone, Copy, Debug, PartialEq, Eq, Serialize, Deserialize, uniffi::Enum)]
#[serde(rename_all = "lowercase")]
pub enum ResetRule {
  /// 00:00 UTC.
  Daily,
  /// 12:00 Eastern Time: 16:00 UTC in US daylight saving time, 17:00 UTC otherwise.
  Sortie,
  /// Monday 00:00 UTC.
  Weekly,
}

/// The objectives every player starts with: the id (also in the stored text, so it never changes), the text key and the rule.
const BUILT_IN: [(&str, &str, ResetRule); 10] = [
  ("dailyTribute", "objectiveTribute", ResetRule::Daily),
  ("syndicateStanding", "objectiveStanding", ResetRule::Daily),
  ("dailyFocus", "objectiveFocus", ResetRule::Daily),
  ("sortie", "objectiveSortie", ResetRule::Sortie),
  ("steelPathIncursions", "objectiveSteelPath", ResetRule::Daily),
  ("nightwaveDaily", "objectiveNightwaveDaily", ResetRule::Daily),
  ("nightwaveWeekly", "objectiveNightwaveWeekly", ResetRule::Weekly),
  ("archonHunt", "archonHunt", ResetRule::Weekly),
  ("archimedea", "objectiveArchimedea", ResetRule::Weekly),
  ("circuit", "objectiveCircuit", ResetRule::Weekly),
];

#[derive(Default, Serialize, Deserialize)]
#[serde(default)]
struct Stored {
  /// When each ticked objective was ticked (Unix seconds).
  done: BTreeMap<String, i64>,
  hidden: BTreeSet<String>,
  custom: Vec<Custom>,
  /// Number of the next own objective, so an id is never used twice.
  next: u64,
}

#[derive(Serialize, Deserialize)]
struct Custom {
  id: String,
  title: String,
  rule: ResetRule,
}

#[derive(Clone, Debug, uniffi::Record)]
pub struct Objective {
  pub id: String,
  pub title: String,
  pub rule: ResetRule,
  /// Added by the player: it can be deleted. A built-in one can only be hidden.
  pub custom: bool,
  pub hidden: bool,
  pub done: bool,
  /// The next reset as an ISO 8601 date, for a countdown.
  pub resets_at: String,
}

#[derive(Clone, Debug, uniffi::Record)]
pub struct ObjectiveList {
  /// Built-in objectives first, then the player's own; hidden ones included.
  pub items: Vec<Objective>,
  /// Of the objectives that are not hidden: how many are ticked, and how many there are.
  pub done: u32,
  pub total: u32,
  /// Whether one more own objective can be added.
  pub can_add: bool,
}

/// The `n`th (from 1) Sunday of a month.
fn sunday(year: i32, month: u32, n: u8) -> Option<NaiveDate> {
  NaiveDate::from_weekday_of_month_opt(year, month, Weekday::Sun, n)
}

/// Unix seconds of the reset that falls on `date`, if the rule has one that day.
fn reset_on(rule: ResetRule, date: NaiveDate) -> Option<i64> {
  let hour = match rule {
    ResetRule::Daily => 0,
    ResetRule::Weekly if date.weekday() == Weekday::Mon => 0,
    ResetRule::Weekly => return None,
    // Daylight saving time starts and ends at 02:00, so it holds at noon from the second Sunday of March up to the first of November.
    ResetRule::Sortie if date >= sunday(date.year(), 3, 2)? && date < sunday(date.year(), 11, 1)? => 16,
    ResetRule::Sortie => 17,
  };
  Some(date.and_hms_opt(hour, 0, 0)?.and_utc().timestamp())
}

/// The last reset at or before `now` and the next one after it.
pub(crate) fn period(rule: ResetRule, now: i64) -> Option<(i64, i64)> {
  let today = DateTime::from_timestamp(now, 0)?.date_naive();
  let last = (0..=7).filter_map(|back| reset_on(rule, today.checked_sub_days(Days::new(back))?)).find(|at| *at <= now)?;
  let next = (0..=7).filter_map(|ahead| reset_on(rule, today.checked_add_days(Days::new(ahead))?)).find(|at| *at > now)?;
  Some((last, next))
}

fn load(stored: &str) -> Stored {
  serde_json::from_str(stored).unwrap_or_default()
}

fn save(state: &Stored) -> String {
  serde_json::to_string(state).unwrap_or_default()
}

fn rule_of(state: &Stored, id: &str) -> Option<ResetRule> {
  let built_in = BUILT_IN.iter().find(|(known, ..)| *known == id).map(|(.., rule)| *rule);
  built_in.or_else(|| state.custom.iter().find(|own| own.id == id).map(|own| own.rule))
}

/// The checklist at `now`, from the stored text (empty or unreadable: nothing ticked, nothing changed).
#[uniffi::export]
pub fn objective_list(stored: String, language: String, now_unix: i64) -> ObjectiveList {
  let state = load(&stored);
  let item = |id: &str, title: String, rule: ResetRule, custom: bool| {
    let (last, next) = period(rule, now_unix).unwrap_or((now_unix, now_unix));
    Objective {
      id: id.to_string(),
      title,
      rule,
      custom,
      hidden: state.hidden.contains(id),
      // A mark of a later period (the device clock was set back) does not count either.
      done: state.done.get(id).is_some_and(|at| (last..next).contains(at)),
      resets_at: DateTime::from_timestamp(next, 0).map(|date| date.to_rfc3339()).unwrap_or_default(),
    }
  };
  let items: Vec<Objective> = BUILT_IN
    .iter()
    .map(|(id, key, rule)| item(id, translate(language.clone(), (*key).to_string()), *rule, false))
    .chain(state.custom.iter().map(|own| item(&own.id, own.title.clone(), own.rule, true)))
    .collect();
  let shown = || items.iter().filter(|item| !item.hidden);
  ObjectiveList {
    done: shown().filter(|item| item.done).count() as u32,
    total: shown().count() as u32,
    can_add: state.custom.len() < MAX_CUSTOM,
    items,
  }
}

/// The stored text after ticking (`done`) or unticking an objective.
#[uniffi::export]
pub fn objective_set_done(stored: String, id: String, done: bool, now_unix: i64) -> String {
  let mut state = load(&stored);
  if done && rule_of(&state, &id).is_some() {
    state.done.insert(id, now_unix);
  } else {
    state.done.remove(&id);
  }
  save(&state)
}

/// The stored text after hiding an objective from the checklist, or showing it again.
#[uniffi::export]
pub fn objective_set_hidden(stored: String, id: String, hidden: bool) -> String {
  let mut state = load(&stored);
  if hidden && rule_of(&state, &id).is_some() {
    state.hidden.insert(id);
  } else {
    state.hidden.remove(&id);
  }
  save(&state)
}

/// The stored text with one more own objective; unchanged when the title is blank or there are too many already.
#[uniffi::export]
pub fn objective_add(stored: String, title: String, rule: ResetRule) -> String {
  let mut state = load(&stored);
  let title: String = title.trim().chars().take(MAX_TITLE).collect();
  if title.is_empty() || state.custom.len() >= MAX_CUSTOM {
    return stored;
  }
  state.next += 1;
  state.custom.push(Custom { id: format!("custom{}", state.next), title: title.trim_end().to_string(), rule });
  save(&state)
}

/// The stored text without one of the player's own objectives (a built-in one stays).
#[uniffi::export]
pub fn objective_remove(stored: String, id: String) -> String {
  let mut state = load(&stored);
  if !state.custom.iter().any(|own| own.id == id) {
    return stored;
  }
  state.custom.retain(|own| own.id != id);
  state.done.remove(&id);
  state.hidden.remove(&id);
  save(&state)
}

#[cfg(test)]
mod tests {
  use super::*;

  fn at(date: &str) -> i64 {
    DateTime::parse_from_rfc3339(date).unwrap().timestamp()
  }

  fn get(stored: &str, id: &str, now: &str) -> Objective {
    objective_list(stored.into(), "en".into(), at(now)).items.into_iter().find(|item| item.id == id).unwrap()
  }

  fn ticked(id: &str, now: &str) -> String {
    objective_set_done(String::new(), id.into(), true, at(now))
  }

  #[test]
  fn a_daily_mark_lasts_until_midnight_utc() {
    let stored = ticked("dailyTribute", "2026-11-14T00:00:00Z");
    assert!(get(&stored, "dailyTribute", "2026-11-14T23:59:59Z").done);
    assert!(!get(&stored, "dailyTribute", "2026-11-15T00:00:00Z").done);
    let before = ticked("dailyTribute", "2026-11-13T23:59:59Z");
    assert!(!get(&before, "dailyTribute", "2026-11-14T00:00:00Z").done);
    assert_eq!(at(&get("", "dailyTribute", "2026-11-14T00:00:00Z").resets_at), at("2026-11-15T00:00:00Z"));
  }

  #[test]
  fn a_weekly_mark_lasts_until_monday() {
    // 2026-11-09 and 2026-11-16 are Mondays.
    let stored = ticked("archonHunt", "2026-11-09T00:00:00Z");
    assert!(get(&stored, "archonHunt", "2026-11-15T23:59:59Z").done);
    assert!(!get(&stored, "archonHunt", "2026-11-16T00:00:00Z").done);
    assert_eq!(at(&get("", "archonHunt", "2026-11-15T23:59:59Z").resets_at), at("2026-11-16T00:00:00Z"));
    assert_eq!(at(&get("", "archonHunt", "2026-11-16T00:00:00Z").resets_at), at("2026-11-23T00:00:00Z"));
  }

  #[test]
  fn the_sortie_follows_eastern_time() {
    let next = |now: &str| at(&get("", "sortie", now).resets_at);
    // The sortie of the recorded game state: 2026-11-14 17:00 to 2026-11-15 17:00.
    assert_eq!(next("2026-11-14T17:00:00Z"), at("2026-11-15T17:00:00Z"));
    assert_eq!(next("2026-07-01T15:59:59Z"), at("2026-07-01T16:00:00Z"));
    // Daylight saving time of 2026: 8 March to 1 November.
    assert_eq!(next("2026-03-07T18:00:00Z"), at("2026-03-08T16:00:00Z"));
    assert_eq!(next("2026-10-31T17:00:00Z"), at("2026-11-01T17:00:00Z"));
    let stored = ticked("sortie", "2026-11-14T16:59:59Z");
    assert!(!get(&stored, "sortie", "2026-11-14T17:00:00Z").done);
  }

  #[test]
  fn a_mark_can_be_undone() {
    let now = at("2026-11-14T10:00:00Z");
    let stored = ticked("circuit", "2026-11-14T10:00:00Z");
    let undone = objective_set_done(stored, "circuit".into(), false, now);
    assert_eq!(objective_list(undone, "en".into(), now).done, 0);
  }

  #[test]
  fn a_clock_set_back_does_not_keep_a_mark() {
    let stored = ticked("dailyTribute", "2026-11-14T10:00:00Z");
    assert!(!get(&stored, "dailyTribute", "2026-11-13T10:00:00Z").done);
  }

  #[test]
  fn own_objectives_are_added_ticked_and_removed() {
    let now = at("2026-11-14T10:00:00Z");
    let stored = objective_add(String::new(), "  Kuva farm ".into(), ResetRule::Weekly);
    let stored = objective_set_done(stored, "custom1".into(), true, now);
    let own = get(&stored, "custom1", "2026-11-14T10:00:00Z");
    assert_eq!((own.title.as_str(), own.rule, own.custom, own.done), ("Kuva farm", ResetRule::Weekly, true, true));
    let removed = objective_remove(stored, "custom1".into());
    assert_eq!(objective_list(removed.clone(), "en".into(), now).total, BUILT_IN.len() as u32);
    // The id is not used again, so no old mark comes back.
    assert!(objective_add(removed, "Other".into(), ResetRule::Daily).contains("custom2"));
  }

  #[test]
  fn own_objectives_are_limited() {
    assert_eq!(objective_add(String::new(), "   ".into(), ResetRule::Daily), "");
    let mut stored = String::new();
    for _ in 0..MAX_CUSTOM + 5 {
      stored = objective_add(stored, "x".repeat(200), ResetRule::Daily);
    }
    let list = objective_list(stored, "en".into(), 0);
    assert_eq!(list.items.len(), BUILT_IN.len() + MAX_CUSTOM);
    assert_eq!(list.items.last().unwrap().title.chars().count(), MAX_TITLE);
    assert!(!list.can_add);
  }

  #[test]
  fn hidden_objectives_leave_the_count() {
    let now = at("2026-11-14T10:00:00Z");
    let stored = objective_set_hidden(ticked("sortie", "2026-11-14T10:00:00Z"), "sortie".into(), true);
    let list = objective_list(stored.clone(), "en".into(), now);
    assert_eq!((list.done, list.total), (0, BUILT_IN.len() as u32 - 1));
    let shown = objective_set_hidden(stored, "sortie".into(), false);
    assert_eq!(objective_list(shown, "en".into(), now).done, 1);
    assert!(!get(&objective_remove(String::new(), "sortie".into()), "sortie", "2026-11-14T10:00:00Z").custom);
  }

  #[test]
  fn an_unreadable_text_starts_over_and_every_title_is_translated() {
    let list = objective_list("garbage".into(), "en".into(), 0);
    assert_eq!(list.done, 0);
    for ((_, key, _), item) in BUILT_IN.iter().zip(&list.items) {
      assert_ne!(item.title, *key);
    }
  }
}
