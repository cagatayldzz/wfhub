//! Writes the Market to Codex mapping: `export-market-map <sources> <market items> <catalogue> <overrides> <mapping> <report>`.
//! `<sources>` holds the WFCD files and `<market items>` the answer of `GET /v2/items` (`scripts/api/fetch-catalogue.sh`),
//! `<catalogue>` is the published one.

use serde_json::Value;
use std::collections::BTreeMap;
use std::path::Path;
use std::{env, fs, process};
use wfhub_api::catalogue::{published_items, source_name};
use wfhub_api::market_map::{Codex, make};
use wfhub_api::routes::CATALOGUE_CATEGORIES;

fn read<T: serde::de::DeserializeOwned>(file: &Path) -> Result<T, String> {
  let text = fs::read_to_string(file).map_err(|error| format!("{}: {error} (run scripts/api/fetch-catalogue.sh)", file.display()))?;
  serde_json::from_str(&text).map_err(|error| format!("{}: {error}", file.display()))
}

fn run(sources: &Path, items: &Path, catalogue: &Path, overrides: &Path, mapping: &Path, report: &Path) -> Result<(), String> {
  let mut codex = Codex::default();
  for category in CATALOGUE_CATEGORIES {
    let published = published_items(&catalogue.join(category))?;
    let items: Vec<Value> = read(&sources.join(format!("{}.json", source_name(category))))?;
    codex.add(category, &published, &items);
  }
  let items: Value = read(items)?;
  let items = items["data"].as_array().filter(|items| !items.is_empty()).ok_or("the market answered no items")?;
  let overrides: BTreeMap<String, Vec<String>> = read(overrides)?;
  let map = make(&codex, items, &overrides)?;
  fs::write(mapping, map.to_json()).map_err(|error| error.to_string())?;
  fs::write(report, map.report()).map_err(|error| error.to_string())?;
  println!("linked: {}, ambiguous: {}, unmatched: {}", map.links.len(), map.ambiguous.len(), map.unmatched.len());
  Ok(())
}

fn main() {
  let args: Vec<String> = env::args().skip(1).collect();
  let [sources, items, catalogue, overrides, mapping, report] = args.as_slice() else {
    eprintln!("usage: export-market-map <sources> <market items> <catalogue> <overrides> <mapping> <report>");
    process::exit(2);
  };
  let path = Path::new;
  if let Err(message) = run(path(sources), path(items), path(catalogue), path(overrides), path(mapping), path(report)) {
    eprintln!("error: {message}");
    process::exit(1);
  }
}
