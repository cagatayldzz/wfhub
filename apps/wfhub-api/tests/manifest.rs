//! The dataset manifests: the committed ones match the files, the exporters write stable checksums, invalid ones are refused.

use serde_json::{Value, json};
use std::fs;
use std::path::{Path, PathBuf};
use std::process::Command;
use wfhub_api::manifest::{FILE_NAME, verify, write};
use wfhub_api::routes::{CATALOGUE_CATEGORIES, DATASETS, Route, route};

const REVISION: &str = "0123456789abcdef0123456789abcdef01234567";
const TABLES: [&str; 8] =
  ["solNodes", "missionTypes", "factionsData", "fissureModifiers", "sortieData", "syndicatesData", "upgradeTypes", "steelPath"];

/// An empty folder of this test run.
fn scratch(name: &str) -> PathBuf {
  let folder = Path::new(env!("CARGO_TARGET_TMPDIR")).join(format!("manifest-{name}"));
  let _ = fs::remove_dir_all(&folder);
  fs::create_dir_all(&folder).unwrap();
  folder
}

fn run(binary: &str, args: &[&Path]) {
  let output = Command::new(binary).args(args).output().unwrap();
  assert!(output.status.success(), "{}", String::from_utf8_lossy(&output.stderr));
}

/// Runs both exporters on small sources and returns the content checksums. `item` is the name of the one item.
fn export(name: &str, item: &str) -> [String; 2] {
  let root = scratch(name);
  let (items, worldstate) = (root.join("items"), root.join("worldstate-sources"));
  fs::create_dir_all(&items).unwrap();
  fs::create_dir_all(&worldstate).unwrap();
  for category in CATALOGUE_CATEGORIES {
    let file: String = match category {
      "sentinelweapons" => "SentinelWeapons".into(),
      _ => category.split('-').map(|part| part[..1].to_uppercase() + &part[1..]).collect::<Vec<_>>().join("-"),
    };
    fs::write(items.join(format!("{file}.json")), json!([{ "name": item, "uniqueName": "/Lotus/Item" }]).to_string()).unwrap();
  }
  for table in TABLES {
    fs::write(worldstate.join(format!("{table}.json")), "{}").unwrap();
  }
  fs::write(worldstate.join("languages.json"), json!({ "/Lotus/Text": { "value": "Text" } }).to_string()).unwrap();
  fs::write(items.join("REVISION"), format!("{REVISION}\n")).unwrap();
  fs::write(worldstate.join("REVISION"), format!("{REVISION}\n")).unwrap();

  let (catalogue, tables) = (root.join("catalogue"), root.join("worldstate"));
  run(env!("CARGO_BIN_EXE_export-catalogue"), &[&items, &catalogue, &root.join("report.md")]);
  run(env!("CARGO_BIN_EXE_export-worldstate"), &[&worldstate, &items, &tables]);
  [verify(&catalogue, "catalogue").unwrap().content_checksum, verify(&tables, "worldstate").unwrap().content_checksum]
}

#[test]
fn the_committed_manifests_match_the_data() {
  for dataset in DATASETS {
    let folder = Path::new(env!("CARGO_MANIFEST_DIR")).join("data").join(dataset);
    if let Err(error) = verify(&folder, dataset) {
      panic!("data/{dataset}: {error} (export the dataset again)");
    }
  }
}

#[test]
fn checksums_follow_the_content() {
  let first = export("first", "Braton");
  assert_eq!(first, export("again", "Braton"));
  let changed = export("changed", "Boltor");
  assert_ne!(first[0], changed[0]);
  assert_ne!(first[1], changed[1]);
}

#[test]
fn invalid_manifests_are_refused() {
  let folder = scratch("invalid");
  fs::write(folder.join("arcanes.json"), r#"[{"slug":"a"}]"#).unwrap();
  write(&folder, "catalogue", &[Some(REVISION.into())]).unwrap();
  let valid: Value = serde_json::from_str(&fs::read_to_string(folder.join(FILE_NAME)).unwrap()).unwrap();
  let check = |manifest: &Value| {
    fs::write(folder.join(FILE_NAME), manifest.to_string()).unwrap();
    verify(&folder, "catalogue")
  };
  check(&valid).unwrap();

  for (pointer, value) in [
    ("/schemaVersion", json!(2)),
    ("/dataset", json!("worldstate")),
    ("/generatedAt", json!("yesterday")),
    ("/sourceRevision", json!({})),
    ("/sourceRevision/warframe-items", json!("master")),
    ("/counts/arcanes", json!(2)),
    ("/contentChecksum", json!("0")),
    ("/files", json!([])),
    ("/files/0/bytes", json!(1)),
    ("/files/0/sha256", json!("0")),
  ] {
    let mut manifest = valid.clone();
    *manifest.pointer_mut(pointer).unwrap() = value;
    assert!(check(&manifest).is_err(), "{pointer}");
  }
  let mut extra = valid.clone();
  extra["unknown"] = json!(true);
  assert!(check(&extra).is_err(), "unknown field");

  // The manifest is as it was, the files are not.
  check(&valid).unwrap();
  fs::write(folder.join("arcanes.json"), r#"[{"slug":"b"}]"#).unwrap();
  assert!(verify(&folder, "catalogue").is_err(), "changed file");
  fs::write(folder.join("arcanes.json"), r#"[{"slug":"a"}]"#).unwrap();
  fs::write(folder.join("mods.json"), "[]").unwrap();
  assert!(verify(&folder, "catalogue").is_err(), "file that is not listed");
  fs::remove_file(folder.join("mods.json")).unwrap();
  fs::remove_file(folder.join("arcanes.json")).unwrap();
  assert!(verify(&folder, "catalogue").is_err(), "missing file");
}

#[test]
fn every_dataset_has_a_manifest_route() {
  for dataset in DATASETS {
    let expected = Route::File { path: format!("/data/{dataset}/manifest.json"), content_type: "application/json; charset=utf-8", cache: "no-cache" };
    assert_eq!(route("GET", &format!("/api/manifest/{dataset}.json")).unwrap(), expected);
  }
  assert_eq!(route("GET", "/api/manifest/mastery.json").unwrap_err().status, 404);
}
