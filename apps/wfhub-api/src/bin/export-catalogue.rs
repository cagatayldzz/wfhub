//! Writes the static catalogue: `export-catalogue <sources> <output> <report>` reads `<sources>/<Category>.json` (WFCD files, see
//! `scripts/fetch-catalogue.sh`) and writes `<output>/<category>.json`, `<output>/<category>/<c>.json` and `<output>/manifest.json`.
//! The items already in `<output>` keep their slugs; `<report>` lists the name collisions and what was left out.

use serde_json::Value;
use std::path::Path;
use std::{env, fs, process};
use wfhub_api::catalogue::{SEARCH_INDEX, make, published_items, published_slugs, search_index, source_name};
use wfhub_api::manifest;
use wfhub_api::routes::CATALOGUE_CATEGORIES;

fn run(sources: &Path, output: &Path, report: &Path) -> Result<(), String> {
  let revision = manifest::read_revision(sources)?;
  // A run that fails halfway must not leave the old manifest behind.
  let _ = fs::remove_file(output.join(manifest::FILE_NAME));
  let mut details = String::from(
    "# Catalogue export\n\nMade by `bun run catalogue:export`. An item whose name is taken has a hash of its `uniqueName` in its slug.\n",
  );
  for category in CATALOGUE_CATEGORIES {
    let file = sources.join(format!("{}.json", source_name(category)));
    let text = fs::read_to_string(&file).map_err(|error| format!("{}: {error} (run scripts/fetch-catalogue.sh)", file.display()))?;
    let items: Vec<Value> = serde_json::from_str(&text).map_err(|error| format!("{}: {error}", file.display()))?;
    let folder = output.join(category);
    let catalogue = make(category, &items, &published_slugs(&published_items(&folder)?));
    let _ = fs::remove_dir_all(&folder);
    fs::create_dir_all(&folder).map_err(|error| error.to_string())?;
    fs::write(output.join(format!("{category}.json")), Value::Array(catalogue.list.clone()).to_string()).map_err(|error| error.to_string())?;
    for (bucket, items) in &catalogue.buckets {
      fs::write(folder.join(format!("{bucket}.json")), Value::Object(items.clone()).to_string()).map_err(|error| error.to_string())?;
    }
    let (collisions, skipped) = (catalogue.collisions.len(), catalogue.skipped.len());
    println!("{category}: {} items, {collisions} with a taken name, {skipped} skipped", catalogue.list.len());
    if !catalogue.invalid.is_empty() {
      println!("{category}: {} fields of an unexpected kind left out", catalogue.invalid.len());
      details.push_str(&format!("\n## {category}: fields of an unexpected kind, left out\n\n"));
      for (item, field) in &catalogue.invalid {
        details.push_str(&format!("- `{item}`: {field}\n"));
      }
    }
    if collisions + skipped > 0 {
      details.push_str(&format!("\n## {category}: {collisions} with a taken name, {skipped} skipped\n\n"));
      for collision in &catalogue.collisions {
        details.push_str(&format!("- `{}`: {} (`{}`)\n", collision.slug, collision.name, collision.id));
      }
      for (item, reason) in &catalogue.skipped {
        details.push_str(&format!("- skipped `{item}`: {reason}\n"));
      }
    }
  }
  fs::write(output.join(SEARCH_INDEX), search_index(output)?).map_err(|error| error.to_string())?;
  fs::write(report, details).map_err(|error| format!("{}: {error}", report.display()))?;
  let written = manifest::write(output, "catalogue", &[Some(revision)])?;
  println!("content checksum {}", written.content_checksum);
  Ok(())
}

fn main() {
  let args: Vec<String> = env::args().skip(1).collect();
  let [sources, output, report] = args.as_slice() else {
    eprintln!("usage: export-catalogue <sources> <output> <report>");
    process::exit(2);
  };
  if let Err(message) = run(Path::new(sources), Path::new(output), Path::new(report)) {
    eprintln!("error: {message}");
    process::exit(1);
  }
}
