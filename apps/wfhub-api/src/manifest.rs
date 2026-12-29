//! The manifest of a generated dataset (`data/<dataset>/manifest.json`), written by its exporter, so clients can tell
//! versions apart: they compare `contentChecksum`, and the `sha256` of each file to fetch only what changed.
//!
//! `contentChecksum` is the SHA-256 of one `<sha256>  <path>\n` line per file, in path order. It depends on the exported
//! files only, not on `generatedAt` or `sourceRevision`.

use crate::routes::DATASETS;
use crate::worldstate::iso;
use serde::{Deserialize, Serialize};
use serde_json::Value;
use sha2::{Digest, Sha256};
use std::collections::BTreeMap;
use std::fs;
use std::path::Path;
use std::time::{SystemTime, UNIX_EPOCH};

pub const SCHEMA_VERSION: u32 = 1;
pub const FILE_NAME: &str = "manifest.json";

#[derive(Debug, PartialEq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", deny_unknown_fields)]
pub struct Manifest {
  pub schema_version: u32,
  pub dataset: String,
  /// UTC, `2026-11-15T08:00:00.000Z`.
  pub generated_at: String,
  /// Upstream repository -> the commit the files were made from; `null` when it was not recorded.
  pub source_revision: BTreeMap<String, Option<String>>,
  /// Catalogue: items per category. World state: `tables` and `names`.
  pub counts: BTreeMap<String, usize>,
  pub content_checksum: String,
  /// Every other `.json` file of the dataset, in path order.
  pub files: Vec<File>,
}

#[derive(Debug, PartialEq, Serialize, Deserialize)]
#[serde(deny_unknown_fields)]
pub struct File {
  /// Relative to the manifest, with `/`.
  pub path: String,
  pub bytes: u64,
  pub sha256: String,
}

/// The upstream repositories a dataset is made from.
fn sources(dataset: &str) -> &'static [&'static str] {
  match dataset {
    "worldstate" => &["warframe-items", "warframe-worldstate-data"],
    _ => &["warframe-items"],
  }
}

fn is_commit(text: &str) -> bool {
  text.len() == 40 && text.bytes().all(|b| matches!(b, b'0'..=b'9' | b'a'..=b'f'))
}

/// The commit `scripts/api/fetch-*.sh` downloaded, from `<folder>/REVISION`.
pub fn read_revision(folder: &Path) -> Result<String, String> {
  let file = folder.join("REVISION");
  let text = fs::read_to_string(&file).map_err(|error| format!("{}: {error} (run the fetch script again)", file.display()))?;
  let revision = text.trim();
  if is_commit(revision) { Ok(revision.into()) } else { Err(format!("{}: not a commit hash", file.display())) }
}

fn sha256(bytes: &[u8]) -> String {
  Sha256::digest(bytes).iter().map(|byte| format!("{byte:02x}")).collect()
}

/// The `.json` files below `folder` but the manifest, as path -> contents.
fn read_files(folder: &Path, prefix: &str, files: &mut BTreeMap<String, Vec<u8>>) -> Result<(), String> {
  let failed = |error| format!("{}: {error}", folder.display());
  for entry in fs::read_dir(folder).map_err(failed)? {
    let entry = entry.map_err(failed)?;
    let path = format!("{prefix}{}", entry.file_name().to_string_lossy());
    if entry.file_type().map_err(failed)?.is_dir() {
      read_files(&entry.path(), &format!("{path}/"), files)?;
    } else if path.ends_with(".json") && path != FILE_NAME {
      files.insert(path, fs::read(entry.path()).map_err(failed)?);
    }
  }
  Ok(())
}

fn counts(dataset: &str, files: &BTreeMap<String, Vec<u8>>) -> Result<BTreeMap<String, usize>, String> {
  let mut counts = BTreeMap::new();
  for (path, bytes) in files {
    let value: Value = serde_json::from_slice(bytes).map_err(|error| format!("{path}: {error}"))?;
    let (key, count) = match (dataset, path.split_once('/')) {
      // The buckets hold the same items as the list.
      ("catalogue", Some(_)) => continue,
      // The search index repeats the lists.
      ("catalogue", None) if path == crate::catalogue::SEARCH_INDEX => continue,
      ("catalogue", None) => (path.trim_end_matches(".json"), value.as_array().map(Vec::len)),
      ("worldstate", None) if path == "tables.json" => ("tables", value.as_object().map(|map| map.len())),
      ("worldstate", Some(("names", _))) => ("names", value.as_object().map(|map| map.len())),
      _ => return Err(format!("{path}: not a file of the {dataset} dataset")),
    };
    *counts.entry(key.to_string()).or_insert(0) += count.ok_or_else(|| format!("{path}: unexpected JSON type"))?;
  }
  Ok(counts)
}

/// Describes the files of `folder`.
fn build(folder: &Path, dataset: &str, generated_at: String, source_revision: BTreeMap<String, Option<String>>) -> Result<Manifest, String> {
  let mut contents = BTreeMap::new();
  read_files(folder, "", &mut contents)?;
  let files: Vec<File> = contents.iter().map(|(path, bytes)| File { path: path.clone(), bytes: bytes.len() as u64, sha256: sha256(bytes) }).collect();
  let lines: String = files.iter().map(|file| format!("{}  {}\n", file.sha256, file.path)).collect();
  Ok(Manifest {
    schema_version: SCHEMA_VERSION,
    dataset: dataset.into(),
    generated_at,
    source_revision,
    counts: counts(dataset, &contents)?,
    content_checksum: sha256(lines.as_bytes()),
    files,
  })
}

/// Writes `<folder>/manifest.json` for the files now in `folder`. `revisions` are in the order of the dataset's sources.
pub fn write(folder: &Path, dataset: &str, revisions: &[Option<String>]) -> Result<Manifest, String> {
  if !DATASETS.contains(&dataset) || revisions.len() != sources(dataset).len() {
    return Err(format!("unknown dataset or wrong number of revisions: {dataset}"));
  }
  let now = SystemTime::now().duration_since(UNIX_EPOCH).map_err(|error| error.to_string())?;
  let source_revision = sources(dataset).iter().map(|name| name.to_string()).zip(revisions.iter().cloned()).collect();
  let manifest = build(folder, dataset, iso(now.as_millis() as i64), source_revision)?;
  let text = serde_json::to_string_pretty(&manifest).map_err(|error| error.to_string())?;
  fs::write(folder.join(FILE_NAME), text + "\n").map_err(|error| error.to_string())?;
  Ok(manifest)
}

/// Checks `<folder>/manifest.json` against the schema and the files beside it.
pub fn verify(folder: &Path, dataset: &str) -> Result<Manifest, String> {
  let file = folder.join(FILE_NAME);
  let text = fs::read_to_string(&file).map_err(|error| format!("{}: {error}", file.display()))?;
  let manifest: Manifest = serde_json::from_str(&text).map_err(|error| format!("{}: {error}", file.display()))?;

  if manifest.schema_version != SCHEMA_VERSION {
    return Err(format!("unsupported schemaVersion {}", manifest.schema_version));
  }
  if manifest.dataset != dataset {
    return Err(format!("dataset is {:?}, expected {dataset:?}", manifest.dataset));
  }
  let shape: String = manifest.generated_at.chars().map(|c| if c.is_ascii_digit() { '0' } else { c }).collect();
  if shape != "0000-00-00T00:00:00.000Z" {
    return Err(format!("generatedAt is not a UTC time: {:?}", manifest.generated_at));
  }
  if !manifest.source_revision.keys().map(String::as_str).eq(sources(dataset).iter().copied())
    || !manifest.source_revision.values().flatten().all(|revision| is_commit(revision))
  {
    return Err("sourceRevision does not name a commit (or null) for each source".into());
  }

  let actual = build(folder, dataset, manifest.generated_at.clone(), manifest.source_revision.clone())?;
  if manifest.files != actual.files {
    let changed = actual.files.iter().find(|file| !manifest.files.contains(file)).map(|file| &file.path);
    let gone = manifest.files.iter().find(|file| !actual.files.contains(file)).map(|file| &file.path);
    return Err(format!("files do not match: {}", changed.or(gone).map_or("wrong order", String::as_str)));
  }
  if manifest.counts != actual.counts {
    return Err("counts do not match the files".into());
  }
  if manifest.content_checksum != actual.content_checksum {
    return Err("contentChecksum does not match the files".into());
  }
  Ok(manifest)
}
