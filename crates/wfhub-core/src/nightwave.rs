//! The Nightwave screen: the season, its open challenges and the ones the player ticked by hand. Nothing is read from, or sent to, a game
//! account. The clients store one text and hand it back; a mark is dropped once its challenge is over.

use std::collections::BTreeMap;

use crate::{expiry_unix, num_of, parse, public_url, str_of, CoreError, Json};

#[derive(Clone, Debug, uniffi::Record)]
pub struct NightwaveChallenge {
  pub id: String,
  pub title: String,
  pub desc: String,
  /// `Daily`, `Weekly` or `Elite Weekly`.
  pub kind: String,
  /// Standing the challenge gives.
  pub points: u32,
  pub expiry: Option<String>,
  pub image: String,
  pub done: bool,
}

#[derive(Clone, Debug, uniffi::Record)]
pub struct NightwavePage {
  pub season: Option<i64>,
  /// When the season ends.
  pub expiry: Option<String>,
  pub image: String,
  /// The challenges that are still open: daily, then weekly, then elite, each group by the one that ends first.
  pub challenges: Vec<NightwaveChallenge>,
  pub done: u32,
  pub points_done: u32,
  pub points_total: u32,
}

const KINDS: [&str; 3] = ["Daily", "Weekly", "Elite Weekly"];

/// The marks: challenge id to the moment the challenge ends (Unix seconds).
fn load(stored: &str) -> BTreeMap<String, i64> {
  serde_json::from_str(stored).unwrap_or_default()
}

fn challenge(value: &Json, marks: &BTreeMap<String, i64>) -> NightwaveChallenge {
  let text = |key: &str| str_of(value, key).unwrap_or_default().to_string();
  let flag = |key: &str| value.get(key).and_then(Json::as_bool) == Some(true);
  let title = str_of(value, "title").unwrap_or("Challenge").to_string();
  let kind = KINDS[if flag("isDaily") { 0 } else if flag("isElite") { 2 } else { 1 }];
  // An answer without ids still needs one that tells the challenges apart.
  let id = str_of(value, "id").map(str::to_string).unwrap_or_else(|| format!("{title}@{}", text("expiry")));
  NightwaveChallenge {
    done: marks.contains_key(&id),
    id,
    desc: text("desc"),
    kind: kind.to_string(),
    points: num_of(value, "reputation").map_or(0, |points| points as u32),
    expiry: str_of(value, "expiry").map(str::to_string),
    // One picture per kind, so that a new challenge needs none of its own.
    image: public_url(format!("nightwave/{}.png", kind.to_lowercase().replace(' ', "-"))),
    title,
  }
}

/// Reads the `nightwave` answer at `now`, with the marks of the stored text.
#[uniffi::export]
pub fn parse_nightwave(body: String, stored: String, now_unix: i64) -> Result<NightwavePage, CoreError> {
  let value = parse(&body)?;
  if !value.is_object() {
    return Err(CoreError::Shape);
  }
  let marks = load(&stored);
  let ends = |item: &NightwaveChallenge| item.expiry.clone().and_then(expiry_unix);
  let mut challenges: Vec<NightwaveChallenge> = value
    .get("activeChallenges")
    .and_then(Json::as_array)
    .into_iter()
    .flatten()
    .map(|item| challenge(item, &marks))
    .filter(|item| ends(item).is_none_or(|at| at > now_unix))
    .collect();
  challenges.sort_by_key(|item| (KINDS.iter().position(|kind| *kind == item.kind), ends(item).unwrap_or(i64::MAX)));
  let ticked = || challenges.iter().filter(|item| item.done);
  Ok(NightwavePage {
    season: num_of(&value, "season").map(|season| season as i64),
    expiry: str_of(&value, "expiry").map(str::to_string),
    image: public_url("sections/nightwave.jpg".into()),
    done: ticked().count() as u32,
    points_done: ticked().map(|item| item.points).sum(),
    points_total: challenges.iter().map(|item| item.points).sum(),
    challenges,
  })
}

/// Ticks or unticks a challenge and returns the text to store. Marks of challenges that are over are dropped on the way.
#[uniffi::export]
pub fn nightwave_set_done(stored: String, id: String, expiry: Option<String>, done: bool, now_unix: i64) -> String {
  let mut marks = load(&stored);
  marks.retain(|_, ends| *ends > now_unix);
  if done {
    marks.insert(id, expiry.and_then(expiry_unix).unwrap_or(i64::MAX));
  } else {
    marks.remove(&id);
  }
  serde_json::to_string(&marks).unwrap_or_default()
}

#[cfg(test)]
mod tests {
  use super::*;

  const NOW: i64 = 1_893_456_000; // 2030-01-01T00:00:00Z

  const BODY: &str = r#"{"season":18,"expiry":"2030-03-01T00:00:00.000Z","activeChallenges":[
    {"id":"elite","title":"Hard","isElite":true,"reputation":7000,"expiry":"2030-01-07T00:00:00.000Z"},
    {"id":"week","title":"Gorgon's Fury XX","reputation":4500,"expiry":"2030-01-07T00:00:00.000Z"},
    {"id":"day","title":"Slide","isDaily":true,"reputation":1000,"expiry":"2030-01-02T00:00:00.000Z"},
    {"id":"over","title":"Old","isDaily":true,"reputation":1000,"expiry":"2029-12-31T00:00:00.000Z"}]}"#;

  fn page(stored: &str) -> NightwavePage {
    parse_nightwave(BODY.into(), stored.into(), NOW).unwrap()
  }

  #[test]
  fn open_challenges_are_grouped_and_counted() {
    let page = page("");
    assert_eq!(page.season, Some(18));
    assert_eq!(page.challenges.iter().map(|item| item.id.as_str()).collect::<Vec<_>>(), ["day", "week", "elite"]);
    let images: Vec<_> = page.challenges.iter().map(|item| item.image.rsplit('/').next().unwrap()).collect();
    assert_eq!(images, ["daily.png", "weekly.png", "elite-weekly.png"]);
    assert_eq!((page.done, page.points_done, page.points_total), (0, 0, 12_500));
  }

  #[test]
  fn a_mark_counts_until_it_is_taken_back() {
    let stored = nightwave_set_done(String::new(), "week".into(), Some("2030-01-07T00:00:00.000Z".into()), true, NOW);
    assert_eq!((page(&stored).done, page(&stored).points_done), (1, 4500));
    let cleared = nightwave_set_done(stored, "week".into(), None, false, NOW);
    assert_eq!(page(&cleared).done, 0);
  }

  #[test]
  fn marks_of_finished_challenges_are_dropped() {
    let stored = nightwave_set_done(r#"{"gone":1}"#.into(), "day".into(), None, true, NOW);
    assert!(!stored.contains("gone") && stored.contains("day"));
  }

  #[test]
  fn unreadable_answers() {
    assert!(parse_nightwave("[]".into(), String::new(), NOW).is_err());
    assert!(parse_nightwave("no".into(), String::new(), NOW).is_err());
  }
}
