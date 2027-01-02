use std::collections::HashMap;

use crate::text::title_of;
use crate::{CoreError, Json, field_label, item_image_url, parse, public_url, show, str_of};

#[derive(Clone, Debug, uniffi::Record)]
pub struct CodexCard {
  pub slug: String,
  pub title: String,
  pub image: Option<String>,
}

#[derive(Clone, Debug, uniffi::Record)]
pub struct Ability {
  pub name: String,
  pub description: Option<String>,
  pub image: Option<String>,
}

/// A line of a nested block: a header (`value` is `None`) or `label: value`, indented by `depth`.
#[derive(Clone, Debug, uniffi::Record)]
pub struct DetailLine {
  pub label: String,
  pub value: Option<String>,
  pub depth: u32,
}

#[derive(Clone, Debug, uniffi::Record)]
pub struct CodexItem {
  pub title: String,
  pub image: Option<String>,
  pub description: Option<String>,
  pub stats: Vec<DetailLine>,
  pub abilities: Vec<Ability>,
  pub damage: Vec<DetailLine>,
}

/// How the number of a stat is written.
#[derive(Clone, Copy)]
enum Unit {
  Plain,
  /// `0.12` -> `12%`.
  Percent,
  Times,
  Seconds,
}

/// The stats of an item, in the order they are shown. An item has only some of them.
const STATS: [(&str, &str, Unit); 16] = [
  ("health", "Health", Unit::Plain),
  ("shield", "Shield", Unit::Plain),
  ("armor", "Armor", Unit::Plain),
  ("stamina", "Stamina", Unit::Plain),
  ("power", "Power", Unit::Plain),
  ("sprintSpeed", "Sprint Speed", Unit::Plain),
  ("masteryReq", "Mastery Requirement", Unit::Plain),
  ("criticalChance", "Critical Chance", Unit::Percent),
  ("criticalMultiplier", "Critical Multiplier", Unit::Times),
  ("procChance", "Status Chance", Unit::Percent),
  ("fireRate", "Fire Rate", Unit::Plain),
  ("accuracy", "Accuracy", Unit::Plain),
  ("multishot", "Multishot", Unit::Plain),
  ("magazineSize", "Magazine Size", Unit::Plain),
  ("reloadTime", "Reload Time", Unit::Seconds),
  ("trigger", "Trigger", Unit::Plain),
];

/// The value of a stat as shown, `None` when the item has none.
fn stat(value: &Json, unit: Unit) -> Option<String> {
  let Some(number) = value.as_f64() else { return show(value).filter(|text| !text.is_empty()) };
  // At most two decimals: the upstream's numbers have the noise of single precision.
  let rounded = |number: f64| ((number * 100.0).round() / 100.0).to_string();
  Some(match unit {
    Unit::Plain => rounded(number),
    Unit::Percent => format!("{}%", rounded(number * 100.0)),
    Unit::Times => format!("{}x", rounded(number)),
    Unit::Seconds => format!("{} s", rounded(number)),
  })
}

/// The list of a category (`category_url`). Entries without a slug can not be opened and are left out.
#[uniffi::export]
pub fn parse_category(category: String, body: String) -> Result<Vec<CodexCard>, CoreError> {
  let Json::Array(items) = parse(&body)? else { return Err(CoreError::Shape) };
  Ok(
    items
      .iter()
      .filter_map(|item| {
        Some(CodexCard {
          slug: str_of(item, "slug")?.to_string(),
          title: title_of(item),
          image: Some(item_image_url(category.clone(), str_of(item, "imageName").unwrap_or_default().into())),
        })
      })
      .collect(),
  )
}

#[uniffi::export]
pub fn filter_tiles(tiles: Vec<CodexCard>, query: String) -> Vec<CodexCard> {
  let query = query.to_lowercase();
  tiles.into_iter().filter(|tile| query.is_empty() || tile.title.to_lowercase().contains(&query)).collect()
}

/// How many entries each category has, from the catalogue manifest (`codex_manifest_url`).
#[uniffi::export]
pub fn parse_codex_counts(body: String) -> Result<HashMap<String, u32>, CoreError> {
  let manifest = parse(&body)?;
  let Some(counts) = manifest.get("counts").and_then(Json::as_object) else { return Err(CoreError::Shape) };
  Ok(counts.iter().filter_map(|(category, count)| Some((category.clone(), u32::try_from(count.as_u64()?).ok()?))).collect())
}

/// The detail of one item (`item_url`).
#[uniffi::export]
pub fn parse_item(category: String, body: String) -> Result<CodexItem, CoreError> {
  let item = parse(&body)?;
  if !item.is_object() {
    return Err(CoreError::Shape);
  }
  // The fire rate of a melee weapon is how fast it swings.
  let melee = ["blockingAngle", "comboDuration"].iter().any(|key| item.get(*key).is_some_and(Json::is_number));
  let stats = STATS
    .iter()
    .filter_map(|&(key, label, unit)| {
      let label = if melee && key == "fireRate" { "Attack Speed" } else { label };
      Some(DetailLine { label: label.into(), value: Some(stat(item.get(key)?, unit)?), depth: 0 })
    })
    .collect();
  let abilities = item
    .get("abilities")
    .and_then(Json::as_array)
    .map(|list| {
      list
        .iter()
        .map(|a| Ability {
          name: str_of(a, "name").unwrap_or("Ability").into(),
          description: str_of(a, "description").map(Into::into),
          image: Some(str_of(a, "imageName").map_or_else(|| public_url("codex/ability.png".into()), |n| item_image_url(category.clone(), n.into()))),
        })
        .collect()
    })
    .unwrap_or_default();
  let mut damage = Vec::new();
  if let Some(object) = item.get("damage").filter(|d| d.as_object().is_some_and(|o| !o.is_empty())) {
    lines(object, 0, &mut damage);
  }
  Ok(CodexItem {
    title: title_of(&item),
    image: Some(item_image_url(category, str_of(&item, "imageName").unwrap_or_default().into())),
    description: str_of(&item, "description").filter(|d| !d.is_empty()).map(Into::into),
    stats,
    abilities,
    damage,
  })
}

/// Flattens a nested object into indented lines, up to three levels deep. Keys are sorted; links and ids are skipped.
fn lines(value: &Json, depth: u32, out: &mut Vec<DetailLine>) {
  let Some(object) = value.as_object() else { return };
  let mut keys: Vec<&String> = object.keys().collect();
  keys.sort();
  for key in keys {
    let label = field_label(key.clone());
    let child = &object[key];
    let line = |value: String| DetailLine { label: label.clone(), value: Some(value), depth };
    let header = || DetailLine { label: label.clone(), value: None, depth };
    match child {
      Json::String(text) if !text.is_empty() && key != "link" && !key.ends_with("Key") && !key.ends_with("Id") => out.push(line(text.clone())),
      // A damage type the weapon does not deal is listed with 0.
      Json::Number(number) if number.as_f64() != Some(0.0) => out.push(line(stat(child, Unit::Plain).unwrap_or_else(|| number.to_string()))),
      Json::Object(inner) if !inner.is_empty() && depth < 3 => {
        out.push(header());
        lines(child, depth + 1, out);
      }
      Json::Array(list) if !list.is_empty() && list.iter().all(Json::is_string) => {
        out.push(line(list.iter().filter_map(Json::as_str).collect::<Vec<_>>().join(", ")))
      }
      Json::Array(list) if !list.is_empty() && depth < 3 && list.iter().all(Json::is_object) => {
        out.push(header());
        for object in list {
          lines(object, depth + 1, out);
        }
      }
      _ => {}
    }
  }
}

#[cfg(test)]
mod tests {
  use super::*;

  #[test]
  fn reads_category_and_item() {
    let tiles = parse_category("warframes".into(), r#"[{"slug":"ash","name":"Ash","imageName":"ash.png"},{"name":"No slug"}]"#.into()).unwrap();
    assert_eq!(tiles.len(), 1);
    assert!(tiles[0].image.as_deref().unwrap().ends_with("data/img/ash.png"));
    assert_eq!(filter_tiles(tiles, "xyz".into()).len(), 0);

    let item = parse_item("primary".into(), 
      r#"{"name":"Serration","health":100,"description":"Hi","abilities":[{"name":"Slash"}],"damage":{"total":5,"types":{"slash":3,"tag":"x"},"ownId":"1","link":"u"}}"#.into(),
    )
    .unwrap();
    assert_eq!(item.title, "Serration");
    assert_eq!(item.stats[0].value.as_deref(), Some("100"));
    assert_eq!(item.abilities[0].name, "Slash");
    let labels: Vec<_> = item.damage.iter().map(|l| (l.label.as_str(), l.depth)).collect();
    assert_eq!(labels, [("Total", 0), ("Types", 0), ("Slash", 1), ("Tag", 1)]);
  }

  #[test]
  fn reads_the_counts_of_the_manifest() {
    let counts = parse_codex_counts(r#"{"counts":{"mods":1543,"relics":"x"}}"#.into()).unwrap();
    assert_eq!(counts.get("mods"), Some(&1543));
    assert_eq!(counts.len(), 1);
    assert!(parse_codex_counts("{}".into()).is_err());
  }

  #[test]
  fn shows_weapon_stats_and_leaves_missing_ones_out() {
    let item = parse_item("primary".into(), 
      r#"{"name":"Braton","health":null,"masteryReq":0,"criticalChance":0.12,"criticalMultiplier":1.6,"procChance":0.060000002,
        "fireRate":8.75,"reloadTime":2,"trigger":"Auto","damage":{"total":24,"slash":8.1599998,"heat":0}}"#
        .into(),
    )
    .unwrap();
    let shown = |lines: &[DetailLine]| lines.iter().map(|l| format!("{}: {}", l.label, l.value.as_deref().unwrap_or(""))).collect::<Vec<_>>();
    assert_eq!(
      shown(&item.stats),
      [
        "Mastery Requirement: 0",
        "Critical Chance: 12%",
        "Critical Multiplier: 1.6x",
        "Status Chance: 6%",
        "Fire Rate: 8.75",
        "Reload Time: 2 s",
        "Trigger: Auto"
      ]
    );
    assert_eq!(shown(&item.damage), ["Slash: 8.16", "Total: 24"]);

    let melee = parse_item("primary".into(), r#"{"name":"Skana","fireRate":0.833,"blockingAngle":55}"#.into()).unwrap();
    assert_eq!(shown(&melee.stats), ["Attack Speed: 0.83"]);
  }
}
