//! The Mastery Rank checklist: its categories, addresses, items, mark ids and totals. The apps only fetch, draw and keep the marks.
//!
//! Marks are stored on the devices (and in iCloud) under the ids made here, so an id must never change for an item that keeps its
//! `id`, or its name when it has none: a change loses what the player has ticked.

use std::collections::HashSet;

use unicode_normalization::{UnicodeNormalization, char::is_combining_mark};

use crate::urls::{SITE, mastery_url_on};
use crate::{item_image_url, CoreError, Json, parse, str_of};

/// The category whose mark ids have no `category:` in front (it was the only one once).
const BARE: &str = "warframes";

/// Every category: its key (in addresses and mark ids) and its English title, in the order shown.
const CATEGORIES: &[(&str, &str)] = &[
  (BARE, "Warframes"),
  ("primary", "Primary"),
  ("secondary", "Secondary"),
  ("melee", "Melee"),
  ("kitgun", "Kitgun"),
  ("zaw", "Zaw"),
  ("amp", "Amp"),
  ("sentinel", "Sentinel"),
  ("moa", "MOA"),
  ("hound", "Hound"),
  ("beast", "Beast"),
  ("robotic", "Robotic"),
  ("archwing", "Archwing"),
  ("archgun", "Archgun"),
  ("archmelee", "Archmelee"),
  ("necramech", "Necramech"),
  ("railjack", "Railjack"),
  ("k-drive", "K-Drive"),
  ("railjack-intrinsic", "Railjack Intrinsic"),
  ("drifter-intrinsic", "Drifter Intrinsic"),
  ("starchart", "Starchart"),
  ("steel-path", "The Steel Path"),
  ("founders", "Founders Pack"),
  ("china-founders", "China Founders Pack"),
];

#[derive(Clone, Debug, PartialEq, uniffi::Record)]
pub struct MasteryCategory {
  pub key: String,
  /// English; the apps translate it.
  pub title: String,
}

#[derive(Clone, Debug, PartialEq, uniffi::Record)]
pub struct MasteryEntry {
  /// What a mark is stored under.
  pub id: String,
  pub name: String,
  pub image: Option<String>,
  pub level: Option<i64>,
  /// The mastery points the item gives.
  pub mastery: i64,
  pub group: Option<String>,
}

#[derive(Clone, Debug, PartialEq, uniffi::Record)]
pub struct MasteryProgress {
  pub completed: u32,
  pub total: u32,
  /// Mastery points of the completed items.
  pub points: i64,
}

#[uniffi::export]
pub fn mastery_categories() -> Vec<MasteryCategory> {
  CATEGORIES.iter().map(|(key, title)| MasteryCategory { key: (*key).into(), title: (*title).into() }).collect()
}

fn is_category(category: &str) -> bool {
  CATEGORIES.iter().any(|(key, _)| *key == category)
}

/// The checklist of a category; `None` for an unknown one.
#[uniffi::export]
pub fn mastery_url(category: String) -> Option<String> {
  is_category(&category).then(|| mastery_url_on(SITE, &category))
}

/// When the checklists were last checked (read with `mastery_updated_at`).
#[uniffi::export]
pub fn mastery_updated_url() -> String {
  mastery_url_on(SITE, "updated")
}

#[uniffi::export]
pub fn mastery_updated_at(body: String) -> Option<String> {
  text(&parse(&body).ok()?, "updatedAt")
}

/// The category a mark id belongs to (the apps group the marks they sync by it).
#[uniffi::export]
pub fn mastery_mark_category(id: String) -> String {
  id.split_once(':').map_or(BARE, |(category, _)| category).to_string()
}

fn text(row: &Json, key: &str) -> Option<String> {
  str_of(row, key).filter(|value| !value.trim().is_empty()).map(str::to_string)
}

/// The id of an item without one of its own: its name without accents, in lower case, the rest joined by `-`.
fn name_key(name: &str) -> String {
  let folded = name.nfkd().filter(|c| !is_combining_mark(*c)).collect::<String>().to_lowercase();
  folded.split(|c: char| !c.is_ascii_lowercase() && !c.is_ascii_digit()).filter(|part| !part.is_empty()).collect::<Vec<_>>().join("-")
}

/// Reads the checklist of a category. An item listed twice is kept once.
#[uniffi::export]
pub fn parse_mastery(category: String, body: String) -> Result<Vec<MasteryEntry>, CoreError> {
  if !is_category(&category) {
    return Err(CoreError::Shape);
  }
  let json = parse(&body)?;
  let mut seen = HashSet::new();
  let mut entries = Vec::new();
  for row in json.as_array().ok_or(CoreError::Shape)? {
    let name = str_of(row, "name").ok_or(CoreError::Shape)?.to_string();
    let mastery = row.get("mastery").and_then(Json::as_i64).ok_or(CoreError::Shape)?;
    let key = text(row, "id").unwrap_or_else(|| name_key(&name));
    let id = if category == BARE { key } else { format!("{category}:{key}") };
    if seen.insert(id.clone()) {
      let level = row.get("level").and_then(Json::as_i64);
      entries.push(MasteryEntry { id, name, image: Some(item_image_url(category.clone(), text(row, "image").unwrap_or_default())), level, mastery, group: text(row, "group") });
    }
  }
  Ok(entries)
}

/// How much of `entries` is marked. Marks of items that are not among them do not count.
#[uniffi::export]
pub fn mastery_progress(entries: Vec<MasteryEntry>, marked: Vec<String>) -> MasteryProgress {
  let marked: HashSet<String> = marked.into_iter().collect();
  let done = entries.iter().filter(|entry| marked.contains(&entry.id));
  let (completed, points) = done.fold((0, 0), |(count, points), entry| (count + 1, points + entry.mastery));
  MasteryProgress { completed, total: entries.len() as u32, points }
}

#[cfg(test)]
mod tests {
  use super::*;

  fn read(category: &str, body: &str) -> Vec<MasteryEntry> {
    parse_mastery(category.into(), body.into()).unwrap()
  }

  /// These ids are what released apps stored marks under.
  #[test]
  fn mark_ids_stay_what_released_apps_stored() {
    let rows = r#"[{"name":"Mk1-Braton","mastery":3000},{"name":"Dual Toxocyst","mastery":3000},{"name":" Vaykor Héliocor ","mastery":3000},
      {"id":"intrinsic-tactical-1","name":"Tactical 1","mastery":1500,"level":1,"group":"Tactical"},{"id":" ","name":"Gara & Co.","mastery":1}]"#;
    let ids = |category| read(category, rows).into_iter().map(|entry| entry.id).collect::<Vec<_>>();
    assert_eq!(ids("warframes"), ["mk1-braton", "dual-toxocyst", "vaykor-heliocor", "intrinsic-tactical-1", "gara-co"]);
    assert_eq!(ids("melee")[0], "melee:mk1-braton");
    assert_eq!(mastery_mark_category("mk1-braton".into()), "warframes");
    assert_eq!(mastery_mark_category("k-drive:bad-baby".into()), "k-drive");
  }

  #[test]
  fn reads_and_totals_a_checklist() {
    let entries =
      read("primary", r#"[{"name":"A","mastery":3000,"level":null,"image":""},{"name":"B","mastery":4000,"level":40},{"name":"a","mastery":1}]"#);
    assert_eq!(entries.len(), 2);
    assert_eq!((entries[0].level, entries[1].level), (None, Some(40)));
    let progress = mastery_progress(entries, vec!["primary:b".into(), "primary:gone".into(), "a".into()]);
    assert_eq!(progress, MasteryProgress { completed: 1, total: 2, points: 4000 });
  }

  #[test]
  fn refuses_what_is_not_a_checklist() {
    for body in ["x", "{}", r#"[{"mastery":1}]"#, r#"[{"name":"A"}]"#] {
      assert!(parse_mastery("primary".into(), body.into()).is_err(), "{body}");
    }
    assert!(parse_mastery("../x".into(), "[]".into()).is_err());
    assert_eq!(mastery_url("../x".into()), None);
    assert_eq!(mastery_updated_at(r#"{"updatedAt":"2026-11-07"}"#.into()).as_deref(), Some("2026-11-07"));
  }

  /// Every checklist the API serves is readable and has a category here.
  #[test]
  fn reads_the_committed_checklists() {
    let folder = concat!(env!("CARGO_MANIFEST_DIR"), "/../../apps/wfhub-api/data/mastery");
    for (key, _) in CATEGORIES {
      let body = std::fs::read_to_string(format!("{folder}/{key}.json")).unwrap();
      assert!(!read(key, &body).is_empty(), "{key}");
    }
    assert_eq!(std::fs::read_dir(folder).unwrap().count(), CATEGORIES.len() + 1, "a category is missing (besides updated.json)");
  }
}
