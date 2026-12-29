//! Checks the static files of the site that the API serves.

use serde_json::Value;
use std::fs;
use std::path::PathBuf;
use wfhub_api::catalogue::slug;
use wfhub_api::routes::{CATALOGUE_CATEGORIES, MASTERY_CATEGORIES, bucket_name};

fn api() -> PathBuf {
  PathBuf::from(env!("CARGO_MANIFEST_DIR"))
}

fn json(path: PathBuf) -> Value {
  serde_json::from_str(&fs::read_to_string(&path).unwrap_or_else(|error| panic!("{}: {error}", path.display())))
    .unwrap_or_else(|error| panic!("{}: {error}", path.display()))
}

#[test]
fn slugs_match_the_published_ones() {
  assert_eq!(slug("Excalibur Prime"), "excalibur-prime");
  assert_eq!(slug("Héllo, Wörld!"), "hello-world");
  assert_eq!(slug("  --A  B-- "), "a-b");
  assert_eq!(slug("!!!"), "");
}

#[test]
fn events_and_openapi_are_json() {
  assert!(json(api().join("data/events.json")).is_array());
  assert!(json(api().join("swagger/openapi.json")).get("paths").is_some());
}

#[test]
fn every_mastery_file_exists() {
  for name in MASTERY_CATEGORIES {
    json(api().join(format!("data/mastery/{name}.json")));
  }
}

/// The apps save a mark under the `id` of an entry, else the slug of its name: two entries must not share one.
#[test]
fn mastery_entries_have_their_own_marks() {
  for name in MASTERY_CATEGORIES.iter().filter(|name| **name != "updated") {
    let list = json(api().join(format!("data/mastery/{name}.json")));
    let mut seen = std::collections::BTreeSet::new();
    for entry in list.as_array().unwrap_or_else(|| panic!("{name} is not a list")) {
      let mark = entry["id"].as_str().map_or_else(|| slug(entry["name"].as_str().unwrap()), str::to_string);
      assert!(!mark.is_empty() && seen.insert(mark.clone()), "{name}: {mark}");
    }
  }
}

#[test]
fn the_catalogue_lists_match_their_buckets() {
  for category in CATALOGUE_CATEGORIES {
    let list = json(api().join(format!("data/catalogue/{category}.json")));
    let list = list.as_array().unwrap_or_else(|| panic!("{category} is not a list"));
    assert!(!list.is_empty(), "{category} is empty");
    for entry in list {
      let slug = entry["slug"].as_str().unwrap();
      let bucket = json(api().join(format!("data/catalogue/{category}/{}.json", bucket_name(slug).unwrap())));
      assert_eq!(bucket[slug]["slug"], slug, "{category}/{slug}");
    }
  }
}

#[test]
fn the_search_index_holds_every_listed_item() {
  let published = fs::read_to_string(api().join("data/catalogue/search.json")).unwrap();
  let made = wfhub_api::catalogue::search_index(&api().join("data/catalogue")).unwrap();
  assert_eq!(published, made, "the search index is out of date: run `bun run catalogue:export`");
}

#[test]
fn the_recipes_have_provenance_and_resolved_components() {
  let index = json(api().join("data/recipes/index.json"));
  for field in ["source", "repository", "commit", "license", "fetchedAt"] {
    assert!(index["provenance"][field].as_str().is_some_and(|text| !text.is_empty()), "provenance.{field}");
  }
  for category in CATALOGUE_CATEGORIES {
    let list = json(api().join(format!("data/recipes/{category}.json")));
    let list = list.as_array().unwrap_or_else(|| panic!("{category} is not a list"));
    assert_eq!(index["categories"][category], list.len());
    for entry in list {
      let slug = entry["slug"].as_str().unwrap();
      let bucket = json(api().join(format!("data/recipes/{category}/{}.json", bucket_name(slug).unwrap())));
      let recipe = &bucket[slug];
      assert_eq!(recipe["slug"], slug, "{category}/{slug}");
      for component in recipe["components"].as_array().unwrap() {
        // What cannot be resolved must be flagged.
        let resolved = component["name"].is_string() && component["quantity"].as_u64().is_some_and(|count| count > 0);
        assert!(resolved || !recipe["flags"].as_array().unwrap().is_empty(), "{category}/{slug}: {component}");
      }
    }
  }
}

#[test]
fn the_market_links_lead_to_published_entries() {
  let links = json(api().join("../../crates/wfhub-core/data/market-codex.json"));
  let mut seen = std::collections::BTreeSet::new();
  for link in links.as_array().expect("a list of links") {
    for entry in link["codex"].as_array().expect("a list of entries") {
      let entry = entry.as_str().unwrap();
      assert!(seen.insert(entry.to_string()), "{entry} is linked twice");
      let (category, slug) = entry.split_once('/').unwrap();
      let bucket = json(api().join(format!("data/catalogue/{category}/{}.json", bucket_name(slug).unwrap())));
      assert_eq!(bucket[slug]["slug"], slug, "{entry} is not published: run `bun run market:export`");
    }
  }
}
