//! How catalogue items are identified, and which fields they keep.

use serde_json::{Value, json};
use wfhub_api::catalogue::{Catalogue, Published, make, published_slugs};

fn item(id: &str, name: &str) -> Value {
  json!({ "uniqueName": id, "name": name })
}

/// `uniqueName` -> slug of what was made.
fn slugs(catalogue: &Catalogue) -> Published {
  let items: Vec<Value> = catalogue.buckets.values().flat_map(|bucket| bucket.values().cloned()).collect();
  published_slugs(&items)
}

#[test]
fn items_of_the_same_name_are_all_kept() {
  let catalogue = make("mods", &[item("/a", "Adaptation"), item("/b", "Adaptation")], &Published::new());
  assert_eq!(catalogue.list.len(), 2);
  assert_eq!(slugs(&catalogue)["/a"], "adaptation");
  assert!(slugs(&catalogue)["/b"].starts_with("adaptation-"));
  assert_eq!(catalogue.collisions.len(), 1);
  assert_eq!(catalogue.collisions[0].id, "/b");
  assert!(catalogue.skipped.is_empty());
}

#[test]
fn a_published_slug_stays_with_its_item_through_reorders_and_renames() {
  let first = make("mods", &[item("/a", "Adaptation"), item("/b", "Adaptation"), item("/c", "Old Name")], &Published::new());
  let next = make("mods", &[item("/new", "Adaptation"), item("/b", "Adaptation"), item("/c", "New Name"), item("/a", "Adaptation")], &slugs(&first));
  for id in ["/a", "/b", "/c"] {
    assert_eq!(slugs(&next)[id], slugs(&first)[id], "{id}");
  }
  assert!(slugs(&next)["/new"].starts_with("adaptation-"));
  assert_eq!(next.list.len(), 4);
}

#[test]
fn what_cannot_be_kept_is_counted_with_its_reason() {
  let items = [json!({ "uniqueName": "/nameless" }), item("/symbols", "!!!"), item("/a", "A"), item("/a", "A"), json!({ "name": "A" })];
  let catalogue = make("mods", &items, &Published::new());
  assert_eq!(catalogue.list.len(), 1);
  let reasons: Vec<&str> = catalogue.skipped.iter().map(|skipped| skipped.1).collect();
  assert_eq!(reasons, ["no name", "the name has no letters or digits for a slug", "listed twice", "same name as another item and no uniqueName"]);
}

/// The detail of the only item of a category.
fn detail(category: &str, item: Value) -> Value {
  let catalogue = make(category, &[item], &Published::new());
  catalogue.buckets.values().flat_map(|bucket| bucket.values()).next().cloned().unwrap()
}

#[test]
fn a_weapon_keeps_its_stats_without_nulls_and_zero_damage() {
  let braton = json!({ "uniqueName": "/braton", "name": "Braton", "damage": { "total": 24, "slash": 8.1599998, "heat": 0 },
    "criticalChance": 0.12, "procChance": 0.060000002, "fireRate": 8.75, "trigger": "Auto", "attacks": [{ "name": "Normal Attack" }] });
  assert_eq!(
    detail("primary", braton),
    json!({ "uniqueName": "/braton", "name": "Braton", "damage": { "total": 24, "slash": 8.16 }, "criticalChance": 0.12,
      "procChance": 0.06, "fireRate": 8.75, "trigger": "Auto", "attacks": [{ "name": "Normal Attack" }], "abilities": [],
      "imageName": "", "slug": "braton" })
  );
}

#[test]
fn each_category_keeps_its_own_fields() {
  for (category, field, value) in [
    ("warframes", "passiveDescription", json!("Passive")),
    ("warframes", "aura", json!("madurai")),
    ("mods", "levelStats", json!([{ "stats": ["+15% Damage"] }])),
    ("relics", "rewards", json!([{ "rarity": "Rare", "chance": 2, "item": { "name": "Part", "uniqueName": "/part" } }])),
    ("relics", "vaulted", json!(false)),
    ("resources", "tradable", json!(true)),
  ] {
    let item = json!({ "uniqueName": "/a", "name": "A", field: value.clone() });
    assert_eq!(detail(category, item.clone())[field], value, "{category}.{field}");
    assert!(detail("glyphs", item).get(field).is_none(), "{field}");
  }
}

#[test]
fn a_value_of_the_wrong_kind_is_left_out_and_reported() {
  let catalogue = make("primary", &[json!({ "uniqueName": "/a", "name": "A", "fireRate": "fast", "health": null })], &Published::new());
  let item = &catalogue.buckets[&'a']["a"];
  assert!(item.get("fireRate").is_none() && item.get("health").is_none());
  assert_eq!(catalogue.invalid, [("/a".to_string(), "fireRate")]);
}
