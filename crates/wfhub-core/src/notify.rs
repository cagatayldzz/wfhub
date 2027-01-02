//! Which local notifications the apps have pending: Baro Ki'Teer's arrival, a while before Cetus night and Orb Vallis warm, and the daily
//! and weekly reset. The clients fetch the sections of `notify_endpoints`, hand their bodies to `notify_plan` and book what comes out.

use std::collections::HashMap;

use chrono::{DateTime, Datelike, Weekday};

use crate::objectives::{ResetRule, period};
use crate::{expiry_unix, parse_cycle, translate, translate_format, widget_trader};

/// A cycle of two phases with fixed lengths (seconds), and the phase that is announced.
struct Cycle {
  endpoint: &'static str,
  /// The announced phase and the other one, as `parse_cycle` writes them.
  target: &'static str,
  other: &'static str,
  target_seconds: i64,
  other_seconds: i64,
  title_key: &'static str,
}

const CETUS: Cycle =
  Cycle { endpoint: "cetusCycle", target: "Night", other: "Day", target_seconds: 3_000, other_seconds: 6_000, title_key: "notifyCetusTitle" };
const VALLIS: Cycle =
  Cycle { endpoint: "vallisCycle", target: "Warm", other: "Cold", target_seconds: 400, other_seconds: 1_200, title_key: "notifyVallisTitle" };

#[derive(Clone, Debug, uniffi::Record)]
pub struct NotifyPrefs {
  pub baro: bool,
  pub cetus: bool,
  pub vallis: bool,
  pub daily: bool,
  pub weekly: bool,
  /// How long before a cycle changes it is announced.
  pub lead_minutes: u32,
}

#[derive(Clone, Copy, Debug, PartialEq, Eq, uniffi::Enum)]
pub enum NotifyRepeat {
  Never,
  /// Every day at the same UTC time.
  Daily,
  /// Every week on the same UTC day and time.
  Weekly,
}

#[derive(Clone, Debug, uniffi::Record)]
pub struct PlannedNotification {
  /// The same for the same event, so booking it again replaces it.
  pub id: String,
  pub at_unix: i64,
  pub repeats: NotifyRepeat,
  pub title: String,
  pub body: String,
  /// The screen a tap opens: `cycles`, `baro` or `checklist`.
  pub screen: String,
}

/// The lead times the player chooses from, in minutes.
#[uniffi::export]
pub fn notify_lead_choices() -> Vec<u32> {
  vec![1, 3, 5, 10, 15]
}

/// The sections of the game state `notify_plan` needs for these choices.
#[uniffi::export]
pub fn notify_endpoints(prefs: NotifyPrefs) -> Vec<String> {
  [(prefs.baro, "voidTrader"), (prefs.cetus, CETUS.endpoint), (prefs.vallis, VALLIS.endpoint)]
    .into_iter()
    .filter(|(on, _)| *on)
    .map(|(_, endpoint)| endpoint.to_string())
    .collect()
}

/// At most `limit` notifications after `now`, the soonest first. Baro and the resets are always in; the cycles fill what is left. An old
/// answer of a cycle is as good as a new one, because the phases have fixed lengths.
#[uniffi::export]
pub fn notify_plan(
  prefs: NotifyPrefs,
  bodies: HashMap<String, String>,
  language: String,
  now_unix: i64,
  limit: u32,
) -> Vec<PlannedNotification> {
  let limit = limit as usize;
  let text = |key: &str| translate(language.clone(), key.to_string());
  let mut plan = Vec::new();

  if prefs.baro
    && let Some(state) = bodies.get("voidTrader").and_then(|body| widget_trader(body.clone(), now_unix).ok())
    && !state.here
    && let Some(at) = state.until_unix
  {
    plan.push(PlannedNotification {
      id: "baro".into(),
      at_unix: at,
      repeats: NotifyRepeat::Never,
      title: text("notifyBaroTitle"),
      body: translate_format(language.clone(), "notifyBaroBody".into(), vec![state.location.unwrap_or_else(|| "–".into())]),
      screen: "baro".into(),
    });
  }

  let reset = |id: String, at: i64, repeats: NotifyRepeat, kind: &str| PlannedNotification {
    id,
    at_unix: at,
    repeats,
    title: text(&format!("notify{kind}Title")),
    body: text(&format!("notify{kind}Body")),
    screen: "checklist".into(),
  };
  if prefs.weekly
    && let Some((_, next)) = period(ResetRule::Weekly, now_unix)
  {
    plan.push(reset("weekly".into(), next, NotifyRepeat::Weekly, "Weekly"));
  }
  if prefs.daily
    && let Some((_, next)) = period(ResetRule::Daily, now_unix)
  {
    if prefs.weekly {
      // Monday's is the weekly one: the other six days repeat week by week.
      for at in (0..7).map(|day| next + day * 86_400) {
        let Some(day) = DateTime::from_timestamp(at, 0).map(|date| date.weekday()) else { continue };
        if day != Weekday::Mon {
          plan.push(reset(format!("daily-{}", day.number_from_monday()), at, NotifyRepeat::Weekly, "Daily"));
        }
      }
    } else {
      plan.push(reset("daily".into(), next, NotifyRepeat::Daily, "Daily"));
    }
  }

  let mut cycles = Vec::new();
  let lead = i64::from(prefs.lead_minutes) * 60;
  for (on, cycle) in [(prefs.cetus, CETUS), (prefs.vallis, VALLIS)] {
    if !on {
      continue;
    }
    let Some(state) = bodies.get(cycle.endpoint).and_then(|body| parse_cycle(body.clone()).ok()) else { continue };
    let Some(ends) = state.expiry.and_then(expiry_unix) else { continue };
    // One start of the announced phase; all others are whole periods away.
    let start = if state.state == cycle.other {
      ends
    } else if state.state == cycle.target {
      ends + cycle.other_seconds
    } else {
      continue;
    };
    let period = cycle.target_seconds + cycle.other_seconds;
    let first = start + ((now_unix + lead - start).div_euclid(period) + 1) * period;
    let title = translate_format(language.clone(), cycle.title_key.into(), vec![prefs.lead_minutes.to_string()]);
    cycles.extend((0..limit as i64).map(|index| {
      let begins = first + index * period;
      PlannedNotification {
        id: format!("{}-{begins}", cycle.endpoint),
        at_unix: begins - lead,
        repeats: NotifyRepeat::Never,
        title: title.clone(),
        body: String::new(),
        screen: "cycles".into(),
      }
    }));
  }
  cycles.sort_by_key(|entry| entry.at_unix);
  cycles.truncate(limit.saturating_sub(plan.len()));
  plan.extend(cycles);
  plan.sort_by_key(|entry| entry.at_unix);
  plan.truncate(limit);
  plan
}

#[cfg(test)]
mod tests {
  use super::*;

  fn at(date: &str) -> i64 {
    expiry_unix(date.into()).unwrap()
  }

  fn prefs() -> NotifyPrefs {
    NotifyPrefs { baro: false, cetus: false, vallis: false, daily: false, weekly: false, lead_minutes: 5 }
  }

  fn plan(prefs: NotifyPrefs, bodies: &[(&str, &str)], now: &str, limit: u32) -> Vec<PlannedNotification> {
    let bodies = bodies.iter().map(|(key, body)| (key.to_string(), body.to_string())).collect();
    notify_plan(prefs, bodies, "en".into(), at(now), limit)
  }

  fn times(plan: &[PlannedNotification]) -> Vec<i64> {
    plan.iter().map(|entry| entry.at_unix).collect()
  }

  #[test]
  fn nothing_is_planned_while_all_is_off() {
    assert!(plan(prefs(), &[], "2027-01-02T00:00:00Z", 60).is_empty());
    assert!(notify_endpoints(prefs()).is_empty());
  }

  #[test]
  fn cycles_are_projected_from_either_phase() {
    let cetus = NotifyPrefs { cetus: true, ..prefs() };
    let day = [("cetusCycle", r#"{"state":"day","expiry":"2027-01-02T01:00:00Z"}"#)];
    let first = at("2027-01-02T00:55:00Z");
    assert_eq!(times(&plan(cetus.clone(), &day, "2027-01-02T00:00:00Z", 2)), [first, first + 9_000]);
    // The moment has passed: the next night, also from an old answer.
    assert_eq!(times(&plan(cetus.clone(), &day, "2027-01-02T00:55:00Z", 1)), [first + 9_000]);
    let night = [("cetusCycle", r#"{"state":"night","expiry":"2027-01-02T01:00:00Z"}"#)];
    assert_eq!(times(&plan(cetus, &night, "2027-01-02T00:20:00Z", 1)), [at("2027-01-02T02:35:00Z")]);
  }

  #[test]
  fn resets_do_not_double_on_monday() {
    let both = NotifyPrefs { daily: true, weekly: true, ..prefs() };
    let planned = plan(both, &[], "2027-01-02T12:00:00Z", 60);
    assert_eq!(planned.len(), 7);
    assert_eq!(planned.iter().filter(|entry| entry.at_unix == at("2027-01-04T00:00:00Z")).count(), 1);
    let daily = plan(NotifyPrefs { daily: true, ..prefs() }, &[], "2027-01-02T12:00:00Z", 60);
    assert_eq!((daily.len(), daily[0].repeats, daily[0].at_unix), (1, NotifyRepeat::Daily, at("2027-01-03T00:00:00Z")));
  }

  #[test]
  fn the_trader_is_announced_once_before_arrival() {
    let baro = NotifyPrefs { baro: true, ..prefs() };
    let body = [("voidTrader", r#"{"location":"Kronia Relay","activation":"2027-01-08T13:00:00Z","expiry":"2027-01-10T13:00:00Z"}"#)];
    assert_eq!(times(&plan(baro.clone(), &body, "2027-01-02T00:00:00Z", 60)), [at("2027-01-08T13:00:00Z")]);
    assert!(plan(baro, &body, "2027-01-09T00:00:00Z", 60).is_empty());
  }
}
