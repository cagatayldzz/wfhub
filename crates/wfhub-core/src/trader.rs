//! The Baro Ki'Teer screen: where his visit stands and what he sells, grouped by kind.

use crate::{CoreError, Json, expiry_unix, parse, str_of};

/// The kinds of goods, in the order they are shown. Each one is also the translation key of its name.
const CATEGORIES: [&str; 5] = ["baroMods", "baroWeapons", "baroCosmetics", "baroDecorations", "baroOther"];

#[derive(Clone, Copy, Debug, PartialEq, uniffi::Enum)]
pub enum TraderPhase {
  /// Announced, not in a relay yet.
  Coming,
  /// In a relay now.
  Here,
  /// The visit in the answer is over and the next one is not announced in it.
  Gone,
  /// The answer names no visit.
  Unknown,
}

#[derive(Clone, Debug, uniffi::Record)]
pub struct TraderItem {
  pub name: String,
  pub category: String,
  pub ducats: i64,
  pub credits: i64,
}

#[derive(Clone, Debug, uniffi::Record)]
pub struct TraderPage {
  pub phase: TraderPhase,
  pub location: Option<String>,
  pub arrives: Option<String>,
  pub leaves: Option<String>,
  /// Grouped by category; the order of the answer is kept inside one.
  pub items: Vec<TraderItem>,
  /// The categories that have items.
  pub categories: Vec<String>,
}

/// By the game's path of the item; an answer without one (`uniqueName`) puts everything under "other".
fn category(path: &str) -> &'static str {
  let has = |parts: &[&str]| parts.iter().any(|part| path.contains(part));
  // Weapon skins live under `/Skins/Weapons/`, so cosmetics are decided before weapons.
  if has(&["/Mods/"]) {
    CATEGORIES[0]
  } else if has(&["/Skins/", "/AvatarImages/", "/Sigils/", "/Emblems/"]) {
    CATEGORIES[2]
  } else if has(&["/Weapons/"]) {
    CATEGORIES[1]
  } else if has(&["/ShipDecos/"]) {
    CATEGORIES[3]
  } else {
    CATEGORIES[4]
  }
}

/// Reads the `voidTrader` answer as it is at `now`.
#[uniffi::export]
pub fn parse_trader(body: String, now_unix: i64) -> Result<TraderPage, CoreError> {
  let value = parse(&body)?;
  if !value.is_object() {
    return Err(CoreError::Shape);
  }
  let text = |key: &str| str_of(&value, key).filter(|text| !text.is_empty()).map(str::to_string);
  let (arrives, leaves) = (text("activation"), text("expiry"));
  let at = |date: &Option<String>| date.clone().and_then(expiry_unix);
  let phase = match (at(&arrives), at(&leaves)) {
    (_, Some(end)) if end <= now_unix => TraderPhase::Gone,
    (Some(start), _) if start > now_unix => TraderPhase::Coming,
    (Some(_), Some(_)) => TraderPhase::Here,
    _ => TraderPhase::Unknown,
  };
  let mut items: Vec<TraderItem> = value
    .get("inventory")
    .and_then(Json::as_array)
    .into_iter()
    .flatten()
    .filter(|_| phase == TraderPhase::Here)
    .map(|entry| TraderItem {
      name: str_of(entry, "item").unwrap_or("Item").to_string(),
      category: category(str_of(entry, "uniqueName").unwrap_or("")).to_string(),
      ducats: entry.get("ducats").and_then(Json::as_i64).unwrap_or(0),
      credits: entry.get("credits").and_then(Json::as_i64).unwrap_or(0),
    })
    .collect();
  items.sort_by_key(|item| CATEGORIES.iter().position(|key| *key == item.category));
  let categories = CATEGORIES.iter().filter(|key| items.iter().any(|item| item.category == **key)).map(|key| key.to_string()).collect();
  Ok(TraderPage { phase, location: text("location"), arrives, leaves, items, categories })
}

/// Applies the search text and the chosen category (empty keeps every category).
#[uniffi::export]
pub fn filter_trader_items(items: Vec<TraderItem>, query: String, category: String) -> Vec<TraderItem> {
  let query = query.to_lowercase();
  items.into_iter().filter(|item| (category.is_empty() || item.category == category) && item.name.to_lowercase().contains(&query)).collect()
}

#[cfg(test)]
mod tests {
  use super::*;

  const BODY: &str = r#"{"location":"Orcus Relay (Pluto)","activation":"2027-01-08T14:00:00Z","expiry":"2027-01-10T14:00:00Z","inventory":[
    {"item":"Glyph","uniqueName":"/Lotus/StoreItems/Types/StoreItems/AvatarImages/Factions/GlyphFactionOrokin","ducats":60,"credits":75000},
    {"item":"Glaive Skin","uniqueName":"/Lotus/StoreItems/Upgrades/Skins/Weapons/Glaives/XorisExilisSkin"},
    {"item":"Prisma Grakata","uniqueName":"/Lotus/StoreItems/Weapons/VoidTrader/PrismaGrakata","ducats":610},
    {"item":"Primed Flow","uniqueName":"/Lotus/StoreItems/Upgrades/Mods/Warframe/Expert/AvatarPowerMaxModExpert","ducats":350},
    {"item":"Bobblehead","uniqueName":"/Lotus/StoreItems/Types/Items/ShipDecos/ErraBobbleHead"},
    {"item":"Unnamed"}]}"#;

  fn at(date: &str) -> i64 {
    expiry_unix(date.into()).unwrap()
  }

  #[test]
  fn phases_follow_the_clock() {
    let phase = |now: &str| parse_trader(BODY.into(), at(now)).unwrap().phase;
    assert_eq!(phase("2027-01-02T00:00:00Z"), TraderPhase::Coming);
    assert_eq!(phase("2027-01-08T14:00:00Z"), TraderPhase::Here);
    assert_eq!(phase("2027-01-10T14:00:00Z"), TraderPhase::Gone);
    assert_eq!(parse_trader("{}".into(), 0).unwrap().phase, TraderPhase::Unknown);
    assert!(parse_trader("[]".into(), 0).is_err());
  }

  #[test]
  fn the_inventory_is_grouped_and_filtered() {
    let page = parse_trader(BODY.into(), at("2027-01-09T00:00:00Z")).unwrap();
    assert_eq!(page.categories, CATEGORIES);
    assert_eq!(
      page.items.iter().map(|item| item.name.as_str()).collect::<Vec<_>>(),
      ["Primed Flow", "Prisma Grakata", "Glyph", "Glaive Skin", "Bobblehead", "Unnamed"]
    );
    assert_eq!(filter_trader_items(page.items.clone(), "GL".into(), String::new()).len(), 2);
    assert_eq!(filter_trader_items(page.items, String::new(), "baroMods".into()).len(), 1);
    assert!(parse_trader(BODY.into(), 0).unwrap().items.is_empty());
  }
}
