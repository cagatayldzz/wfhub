//! The recipe maker, on small samples of the WFCD files.

use serde_json::{Value, json};
use std::collections::BTreeMap;
use wfhub_api::catalogue::Published;
use wfhub_api::recipes::{Dataset, make};

fn part(id: &str, count: u64) -> Value {
  json!({ "uniqueName": id, "itemCount": count })
}

fn item(id: &str, name: &str, components: &[Value]) -> Value {
  json!({ "uniqueName": id, "name": name, "components": components })
}

fn recipe<'a>(dataset: &'a Dataset, category: &str, slug: &str) -> &'a Value {
  &dataset.categories[category].buckets[&slug.chars().next().unwrap()][slug]
}

#[test]
fn components_and_quantities_are_resolved() {
  let mut akbolto = item("/akbolto", "Akbolto", &[part("/blueprint", 1), part("/bolto", 1), part("/bolto", 1)]);
  akbolto["masteryReq"] = json!(8);
  let secondary = vec![akbolto, item("/bolto", "Bolto", &[part("/cell", 3)])];
  let components = [json!({ "uniqueName": "/blueprint", "name": "Blueprint" })];
  let resources = vec![json!({ "uniqueName": "/cell", "name": "Orokin Cell" })];
  let dataset = make(&[("resources", resources), ("secondary", secondary)], &components, &BTreeMap::new());

  let akbolto = recipe(&dataset, "secondary", "akbolto");
  assert_eq!(akbolto["masteryReq"], 8);
  assert_eq!(akbolto["components"][0]["name"], "Blueprint");
  assert_eq!(akbolto["components"][0]["recipe"], Value::Null);
  assert_eq!(akbolto["components"][1]["id"], "/bolto");
  assert_eq!(akbolto["components"][1]["quantity"], 2);
  assert_eq!(akbolto["components"][1]["recipe"], "secondary/bolto");
  assert_eq!(akbolto["components"].as_array().unwrap().len(), 2);
  assert_eq!(recipe(&dataset, "secondary", "bolto")["components"][0]["name"], "Orokin Cell");
  assert!(dataset.categories["resources"].list.is_empty());
  assert!(dataset.issues.is_empty(), "{:?}", dataset.issues);
}

#[test]
fn missing_references_and_bad_quantities_are_flagged() {
  let items = vec![item("/a", "A", &[part("/nowhere", 1), part("/a-part", 0)])];
  let dataset = make(&[("gear", items)], &[json!({ "uniqueName": "/a-part", "name": "Part" })], &BTreeMap::new());
  assert_eq!(recipe(&dataset, "gear", "a")["flags"], json!(["invalid-quantity", "missing-reference"]));
  assert_eq!(recipe(&dataset, "gear", "a")["components"][0]["name"], Value::Null);
  assert_eq!(
    dataset.issues,
    [
      json!({ "type": "missing-reference", "recipe": "/a", "component": "/nowhere" }),
      json!({ "type": "invalid-quantity", "recipe": "/a", "component": "/a-part" }),
    ]
  );
}

#[test]
fn cycles_are_flagged_once() {
  let items = vec![
    item("/a", "A", &[part("/b", 1)]),
    item("/b", "B", &[part("/a", 1)]),
    item("/self", "Self", &[part("/self", 1)]),
    item("/above", "Above", &[part("/a", 1)]),
  ];
  let dataset = make(&[("gear", items)], &[], &BTreeMap::new());
  assert_eq!(dataset.issues, [json!({ "type": "cycle", "ids": ["/a", "/b"] }), json!({ "type": "cycle", "ids": ["/self"] })]);
  assert_eq!(recipe(&dataset, "gear", "a")["flags"], json!(["cycle"]));
  assert_eq!(recipe(&dataset, "gear", "above")["flags"], json!([]));
}

#[test]
fn recipes_of_the_same_name_have_the_slugs_of_the_codex() {
  let items = vec![item("/forma", "Forma", &[part("/x", 1)]), item("/other", "Forma", &[part("/x", 1)])];
  let components = [json!({ "uniqueName": "/x", "name": "X" })];
  // The published catalogue gave the plain slug to the second one.
  let published = BTreeMap::from([("misc".to_string(), Published::from([("/other".to_string(), "forma".to_string())]))]);
  let dataset = make(&[("misc", items)], &components, &published);
  assert_eq!(recipe(&dataset, "misc", "forma")["id"], "/other");
  let slugs: Vec<&str> = dataset.categories["misc"].list.iter().filter_map(|entry| entry["slug"].as_str()).collect();
  assert_eq!(slugs.len(), 2);
  assert!(slugs[0].starts_with("forma-"), "{slugs:?}");
  assert!(dataset.issues.is_empty(), "{:?}", dataset.issues);
}
