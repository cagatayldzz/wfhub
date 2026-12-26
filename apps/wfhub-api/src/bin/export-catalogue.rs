//! Writes the static catalogue: `export-catalogue <sources> <output>` reads `<sources>/<Category>.json` (WFCD files, see
//! `scripts/fetch-catalogue.sh`) and writes `<output>/<category>.json`, `<output>/<category>/<c>.json` and `<output>/manifest.json`.

use serde_json::Value;
use std::path::Path;
use std::{env, fs, process};
use wfhub_api::catalogue::{make, source_name};
use wfhub_api::manifest;
use wfhub_api::routes::CATALOGUE_CATEGORIES;

fn run(sources: &Path, output: &Path) -> Result<(), String> {
  let revision = manifest::read_revision(sources)?;
  // A run that fails halfway must not leave the old manifest behind.
  let _ = fs::remove_file(output.join(manifest::FILE_NAME));
  for category in CATALOGUE_CATEGORIES {
    let file = sources.join(format!("{}.json", source_name(category)));
    let text = fs::read_to_string(&file).map_err(|error| format!("{}: {error} (run scripts/fetch-catalogue.sh)", file.display()))?;
    let items: Vec<Value> = serde_json::from_str(&text).map_err(|error| format!("{}: {error}", file.display()))?;
    let catalogue = make(&items);
    let folder = output.join(category);
    let _ = fs::remove_dir_all(&folder);
    fs::create_dir_all(&folder).map_err(|error| error.to_string())?;
    fs::write(output.join(format!("{category}.json")), Value::Array(catalogue.list.clone()).to_string()).map_err(|error| error.to_string())?;
    for (bucket, items) in &catalogue.buckets {
      fs::write(folder.join(format!("{bucket}.json")), Value::Object(items.clone()).to_string()).map_err(|error| error.to_string())?;
    }
    println!("{category}: {} items", catalogue.list.len());
  }
  let written = manifest::write(output, "catalogue", &[Some(revision)])?;
  println!("content checksum {}", written.content_checksum);
  Ok(())
}

fn main() {
  let args: Vec<String> = env::args().skip(1).collect();
  let [sources, output] = args.as_slice() else {
    eprintln!("usage: export-catalogue <sources> <output>");
    process::exit(2);
  };
  if let Err(message) = run(Path::new(sources), Path::new(output)) {
    eprintln!("error: {message}");
    process::exit(1);
  }
}
