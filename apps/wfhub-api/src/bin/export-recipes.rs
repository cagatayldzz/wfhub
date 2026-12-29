//! Writes the recipe dataset: `export-recipes <catalogue sources> <recipe sources> <catalogue> <output>` reads `<Category>.json` and
//! `Components.json` and `source.json` (the provenance), all downloaded by `scripts/api/fetch-catalogue.sh`.
//! `<catalogue>` is the published one, exported first: the recipes take its slugs.

use serde_json::{Map, Value, json};
use std::collections::BTreeMap;
use std::path::Path;
use std::{env, fs, process};
use wfhub_api::catalogue::{published_items, published_slugs, source_name};
use wfhub_api::recipes::make;
use wfhub_api::routes::CATALOGUE_CATEGORIES;

fn read<T: serde::de::DeserializeOwned>(path: &Path) -> Result<T, String> {
  let text = fs::read_to_string(path).map_err(|error| format!("{}: {error} (run scripts/api/fetch-catalogue.sh)", path.display()))?;
  serde_json::from_str(&text).map_err(|error| format!("{}: {error}", path.display()))
}

fn write(path: &Path, value: &Value) -> Result<(), String> {
  fs::write(path, value.to_string()).map_err(|error| format!("{}: {error}", path.display()))
}

fn run(catalogue: &Path, sources: &Path, published: &Path, output: &Path) -> Result<(), String> {
  let mut categories = Vec::new();
  let mut slugs = BTreeMap::new();
  for category in CATALOGUE_CATEGORIES {
    let items: Vec<Value> = read(&catalogue.join(format!("{}.json", source_name(category))))?;
    categories.push((category, items));
    slugs.insert(category.to_string(), published_slugs(&published_items(&published.join(category))?));
  }
  let components: Vec<Value> = read(&sources.join("Components.json"))?;
  let provenance: Value = read(&sources.join("source.json"))?;
  let dataset = make(&categories, &components, &slugs);

  let _ = fs::remove_dir_all(output);
  fs::create_dir_all(output).map_err(|error| error.to_string())?;
  let mut counts = Map::new();
  for (name, category) in dataset.categories {
    counts.insert(name.clone(), json!(category.list.len()));
    println!("{name}: {} recipes", category.list.len());
    write(&output.join(format!("{name}.json")), &Value::Array(category.list))?;
    let folder = output.join(name);
    fs::create_dir_all(&folder).map_err(|error| error.to_string())?;
    for (bucket, recipes) in category.buckets {
      write(&folder.join(format!("{bucket}.json")), &Value::Object(recipes))?;
    }
  }
  println!("{} issues", dataset.issues.len());
  write(&output.join("index.json"), &json!({ "provenance": provenance, "categories": counts, "issues": dataset.issues }))
}

fn main() {
  let args: Vec<String> = env::args().skip(1).collect();
  let [catalogue, sources, published, output] = args.as_slice() else {
    eprintln!("usage: export-recipes <catalogue sources> <recipe sources> <catalogue> <output>");
    process::exit(2);
  };
  if let Err(message) = run(Path::new(catalogue), Path::new(sources), Path::new(published), Path::new(output)) {
    eprintln!("error: {message}");
    process::exit(1);
  }
}
