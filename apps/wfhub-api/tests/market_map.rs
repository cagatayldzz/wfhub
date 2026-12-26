//! The rules of the Market to Codex mapping.

use serde_json::{Value, json};
use std::collections::BTreeMap;
use wfhub_api::market_map::{Codex, make};

fn codex() -> Codex {
  let mut codex = Codex::default();
  let item = |unique: &str, name: &str| json!({ "uniqueName": unique, "name": name });
  let list = |slugs: &[&str]| slugs.iter().map(|slug| json!({ "slug": slug })).collect::<Vec<Value>>();
  codex.add("warframes", &list(&["frost-prime"]), &[item("/frost", "Frost Prime")]);
  codex.add(
    "mods",
    &list(&["seeker", "twin", "other-twin"]),
    &[item("/seeker/beginner", "Seeker"), item("/twins", "Twin"), item("/twins", "Other Twin")],
  );
  codex.add("enemy", &list(&["seeker"]), &[item("/enemy", "Seeker")]);
  codex.add("relics", &list(&["lith-a1-intact", "lith-a1-radiant"]), &[item("/aPlatinum", "Lith A1 Radiant"), item("/aBronze", "Lith A1 Intact")]);
  codex
}

fn market(slug: &str, name: &str, game_ref: &str, tags: &[&str]) -> Value {
  json!({ "id": format!("id-{slug}"), "slug": slug, "gameRef": game_ref, "tags": tags, "i18n": { "en": { "name": name } } })
}

fn linked(items: &[Value]) -> BTreeMap<String, Vec<String>> {
  let map = make(&codex(), items, &BTreeMap::new()).unwrap();
  map.links.into_iter().map(|link| (link.market, link.codex)).collect()
}

#[test]
fn links_by_identity_and_by_name() {
  let links = linked(&[
    market("frost_prime_set", "Frost Prime Set", "/frost", &["set"]),
    market("seeker", "Seeker", "/seeker", &["mod"]),
    market("lith_a1_relic", "Lith A1 Relic", "/a", &["relic"]),
  ]);
  assert_eq!(links["frost_prime_set"], ["warframes/frost-prime"]);
  assert_eq!(links["seeker"], ["mods/seeker"], "the enemy of the same name is not a mod");
  assert_eq!(links["lith_a1_relic"], ["relics/lith-a1-intact", "relics/lith-a1-radiant"]);
}

#[test]
fn does_not_link_what_is_ambiguous_and_reports_the_rest() {
  let items = [
    market("twin", "Twins", "/twins", &["mod"]),
    market("frost_prime", "Frost Prime", "/frost", &[]),
    market("frost_prime_set", "Frost Prime Set", "/frost", &["set"]),
    market("blade", "Frost Blade", "/blade", &["component"]),
    // A name alone does not link a kind of item that has no category of its own.
    market("seeker_part", "Seeker", "/part", &["component"]),
  ];
  let map = make(&codex(), &items, &BTreeMap::new()).unwrap();
  assert!(map.links.is_empty());
  assert_eq!(map.ambiguous.keys().collect::<Vec<_>>(), ["frost_prime", "frost_prime_set", "twin"]);
  assert_eq!(map.unmatched.keys().collect::<Vec<_>>(), ["blade", "seeker_part"]);
  assert!(map.report().contains("- `blade` (Frost Blade)"));
  assert_eq!(map.unlinked_codex["warframes"], 1);
}

#[test]
fn an_override_settles_a_case_and_must_name_what_exists() {
  let items = [market("frost_prime", "Frost Prime", "/frost", &[]), market("frost_prime_set", "Frost Prime Set", "/frost", &["set"])];
  let skip = BTreeMap::from([("frost_prime".to_string(), Vec::new())]);
  let map = make(&codex(), &items, &skip).unwrap();
  assert_eq!(map.links.len(), 1);
  assert_eq!(map.links[0].market, "frost_prime_set");

  for (market, entry) in [("frost_prime", "warframes/gone"), ("gone", "warframes/frost-prime")] {
    assert!(make(&codex(), &items, &BTreeMap::from([(market.to_string(), vec![entry.to_string()])])).is_err());
  }
}
