//! Makes the static Codex catalogue from the WFCD `warframe-items` files (`catalogue/fetch.sh` downloads them):
//! for each category a list file and the items in bucket files named by the first character of the slug, so the Worker
//! never has to read more than a small file.
//!
//! ```text
//! catalogue/{category}.json        [{"name","imageName","slug"}, ...]
//! catalogue/{category}/{c}.json    {"<slug>": {...item...}, ...}   (slugs that start with c)
//! ```
//!
//! An item is identified by its WFCD `uniqueName`, not by its name: names repeat and change. A slug that was published for
//! a `uniqueName` stays with it, so links keep working after a rename. A new item gets the slug of its name, or, when that
//! is taken, the slug followed by a hash of its `uniqueName`.

use crate::routes::{CATALOGUE_CATEGORIES, bucket_name};
use serde_json::{Map, Value, json};
use sha2::{Digest, Sha256};
use std::collections::{BTreeMap, HashSet};
use std::fs;
use std::io::ErrorKind;
use std::path::Path;
use unicode_normalization::UnicodeNormalization;

/// Where WFCD keeps its images; `imageName` of an item is a link into it.
pub const IMAGE_BASE: &str = "https://raw.githubusercontent.com/WFCD/warframe-items/master/data/img/";

/// What a field may hold. A value of another kind is left out of the item and reported.
#[derive(Clone, Copy)]
enum Kind {
  Text,
  Number,
  Flag,
  List,
  Object,
  TextOrList,
}

impl Kind {
  fn accepts(self, value: &Value) -> bool {
    match self {
      Self::Text => value.is_string(),
      Self::Number => value.is_number(),
      Self::Flag => value.is_boolean(),
      Self::List => value.is_array(),
      Self::Object => value.is_object(),
      Self::TextOrList => value.is_string() || value.is_array(),
    }
  }
}

type Schema = &'static [(&'static str, Kind)];

/// The fields every item may have. All of them are optional: a field the item does not have is left out, never `null`.
const COMMON: Schema = &[
  ("uniqueName", Kind::Text),
  ("name", Kind::Text),
  ("description", Kind::Text),
  ("health", Kind::Number),
  ("shield", Kind::Number),
  ("armor", Kind::Number),
  ("stamina", Kind::Number),
  ("power", Kind::Number),
  ("masteryReq", Kind::Number),
  ("sprintSpeed", Kind::Number),
  ("abilities", Kind::List),
  ("sprint", Kind::Number),
  ("wikiaUrl", Kind::Text),
  ("releaseDate", Kind::Text),
];

const WEAPON: Schema = &[
  ("damage", Kind::Object),
  ("totalDamage", Kind::Number),
  ("criticalChance", Kind::Number),
  ("criticalMultiplier", Kind::Number),
  ("procChance", Kind::Number),
  ("fireRate", Kind::Number),
  ("accuracy", Kind::Number),
  ("multishot", Kind::Number),
  ("magazineSize", Kind::Number),
  ("reloadTime", Kind::Number),
  ("trigger", Kind::Text),
  ("noise", Kind::Text),
  ("slot", Kind::Number),
  ("disposition", Kind::Number),
  ("attacks", Kind::List),
  ("polarities", Kind::List),
  ("stancePolarity", Kind::Text),
  ("exilusPolarity", Kind::Text),
  ("range", Kind::Number),
  ("blockingAngle", Kind::Number),
  ("comboDuration", Kind::Number),
  ("followThrough", Kind::Number),
  ("slamAttack", Kind::Number),
  ("slideAttack", Kind::Number),
  ("heavyAttackDamage", Kind::Number),
  ("heavySlamAttack", Kind::Number),
  ("windUp", Kind::Number),
];

const FRAME: Schema = &[("passiveDescription", Kind::Text), ("aura", Kind::TextOrList), ("polarities", Kind::List), ("exilusPolarity", Kind::Text)];

const MOD: Schema = &[
  ("type", Kind::Text),
  ("polarity", Kind::Text),
  ("rarity", Kind::Text),
  ("baseDrain", Kind::Number),
  ("fusionLimit", Kind::Number),
  ("compatName", Kind::Text),
  ("levelStats", Kind::List),
  ("isAugment", Kind::Flag),
];

const RELIC: Schema = &[("rewards", Kind::List), ("vaulted", Kind::Flag)];

const RESOURCE: Schema = &[("type", Kind::Text), ("tradable", Kind::Flag)];

/// The fields a category has on top of `COMMON`. Weapons are also among the pets and the miscellaneous items.
fn category_schema(category: &str) -> Schema {
  match category {
    "arch-gun" | "arch-melee" | "melee" | "misc" | "pets" | "primary" | "railjack" | "secondary" | "sentinelweapons" => WEAPON,
    "archwing" | "sentinels" | "warframes" => FRAME,
    "arcanes" | "mods" => MOD,
    "relics" => RELIC,
    "fish" | "resources" => RESOURCE,
    _ => &[],
  }
}

/// Rounds the noise of the upstream's single precision numbers away (`7.9200001` -> `7.92`).
fn tidy(value: &Value) -> Value {
  match value {
    Value::Number(number) if number.is_f64() => {
      let rounded = (number.as_f64().unwrap_or_default() * 10_000.0).round() / 10_000.0;
      if rounded.fract() == 0.0 { json!(rounded as i64) } else { json!(rounded) }
    }
    Value::Array(list) => Value::Array(list.iter().map(tidy).collect()),
    Value::Object(object) => Value::Object(object.iter().map(|(key, value)| (key.clone(), tidy(value))).collect()),
    other => other.clone(),
  }
}

pub struct Catalogue {
  pub list: Vec<Value>,
  /// First character of the slug -> slug -> item.
  pub buckets: BTreeMap<char, Map<String, Value>>,
  /// Items that could not have the slug of their name because another item has it.
  pub collisions: Vec<Collision>,
  /// Items left out: what names them, and why.
  pub skipped: Vec<(String, &'static str)>,
  /// Fields left out because their value is not of the kind of the schema: the item's `uniqueName` and the field.
  pub invalid: Vec<(String, &'static str)>,
}

pub struct Collision {
  pub id: String,
  pub name: String,
  pub slug: String,
}

/// `uniqueName` -> the slug it was published with.
pub type Published = BTreeMap<String, String>;

/// `Héllo Wörld!` -> `hello-world`.
pub fn slug(name: &str) -> String {
  let plain: String = name.nfkd().filter(|c| !('\u{300}'..='\u{36f}').contains(c)).collect::<String>().to_lowercase();
  plain.split(|c: char| !(c.is_ascii_lowercase() || c.is_ascii_digit())).filter(|part| !part.is_empty()).collect::<Vec<_>>().join("-")
}

/// Like JavaScript's `encodeURIComponent`.
fn encode_component(text: &str) -> String {
  let mut out = String::new();
  for byte in text.bytes() {
    if byte.is_ascii_alphanumeric() || b"-_.!~*'()".contains(&byte) {
      out.push(byte as char);
    } else {
      out.push_str(&format!("%{byte:02X}"));
    }
  }
  out
}

/// The link to the image of an item, empty when it has none.
pub fn image_url(item: &Value) -> String {
  match item.get("imageName").and_then(Value::as_str) {
    Some(image) if !image.is_empty() => format!("{IMAGE_BASE}{}", encode_component(image)),
    _ => String::new(),
  }
}

/// The WFCD file name of a category (`arch-gun` -> `Arch-Gun`, `sentinelweapons` -> `SentinelWeapons`).
pub fn source_name(category: &str) -> String {
  match category {
    "sentinelweapons" => "SentinelWeapons".into(),
    _ => category.split('-').map(|part| part[..1].to_uppercase() + &part[1..]).collect::<Vec<_>>().join("-"),
  }
}

fn unique_name(item: &Value) -> Option<&str> {
  item.get("uniqueName").and_then(Value::as_str).filter(|id| !id.is_empty())
}

/// The slugs of the published items of one category, out of the bucket files in `folder` (none when there is no folder).
pub fn published_items(folder: &Path) -> Result<Vec<Value>, String> {
  let failed = |error: std::io::Error| format!("{}: {error}", folder.display());
  let entries = match fs::read_dir(folder) {
    Ok(entries) => entries,
    Err(error) if error.kind() == ErrorKind::NotFound => return Ok(Vec::new()),
    Err(error) => return Err(failed(error)),
  };
  let mut items = Vec::new();
  for entry in entries {
    let path = entry.map_err(failed)?.path();
    if path.extension().is_some_and(|extension| extension == "json") {
      let text = fs::read_to_string(&path).map_err(failed)?;
      let bucket: Map<String, Value> = serde_json::from_str(&text).map_err(|error| format!("{}: {error}", path.display()))?;
      items.extend(bucket.into_iter().map(|(_, item)| item));
    }
  }
  Ok(items)
}

/// Which `uniqueName` each of the published items has its slug for.
pub fn published_slugs(items: &[Value]) -> Published {
  items.iter().filter_map(|item| Some((unique_name(item)?.to_string(), item.get("slug")?.as_str()?.to_string()))).collect()
}

fn with_hash(base: &str, id: &str, taken: &HashSet<String>) -> String {
  let hash: String = Sha256::digest(id.as_bytes()).iter().map(|byte| format!("{byte:02x}")).collect();
  let mut length = 8;
  loop {
    let slug = format!("{base}-{}", &hash[..length]);
    if length == hash.len() || !taken.contains(&slug) {
      return slug;
    }
    length += 8;
  }
}

/// The slug of each of the items of one category, in their order, or why an item has none.
pub fn assign_slugs(items: &[Value], published: &Published) -> Vec<Result<String, &'static str>> {
  let mut slugs: Vec<Result<String, &'static str>> = Vec::with_capacity(items.len());
  let mut taken = HashSet::new();
  let mut listed = HashSet::new();
  // First, what was published keeps its slug, so no new item can take it.
  for item in items {
    let name = item.get("name").and_then(Value::as_str);
    let base = name.map(slug).unwrap_or_default();
    slugs.push(if name.is_none() {
      Err("no name")
    } else if bucket_name(&base).is_none() {
      Err("the name has no letters or digits for a slug")
    } else if unique_name(item).is_some_and(|id| !listed.insert((id, base.clone()))) {
      Err("listed twice")
    } else {
      let kept = unique_name(item).and_then(|id| published.get(id)).filter(|kept| bucket_name(kept).is_some());
      Ok(kept.filter(|kept| taken.insert((*kept).clone())).cloned().unwrap_or_default())
    });
  }
  // Then the others, the first of a name before the next ones.
  for (item, assigned) in items.iter().zip(&mut slugs) {
    let Ok(current) = assigned else { continue };
    if !current.is_empty() {
      continue;
    }
    let base = slug(item.get("name").and_then(Value::as_str).unwrap_or_default());
    if !taken.contains(&base) {
      *current = base;
    } else if let Some(id) = unique_name(item) {
      *current = with_hash(&base, id, &taken);
    } else {
      *assigned = Err("same name as another item and no uniqueName");
      continue;
    }
    taken.insert(current.clone());
  }
  slugs
}

/// A relic reward with what identifies it: a relic bucket holds hundreds of relics, and the Worker reads all of it.
fn reward(reward: &Value) -> Value {
  let pick =
    |from: &Value, keys: &[&str]| -> Map<String, Value> { keys.iter().filter_map(|key| Some((key.to_string(), from.get(key)?.clone()))).collect() };
  let mut kept = pick(reward, &["rarity", "chance"]);
  if let Some(item) = reward.get("item") {
    kept.insert("item".into(), Value::Object(pick(item, &["name", "uniqueName"])));
  }
  Value::Object(kept)
}

/// Builds the catalogue of one category out of its WFCD items.
pub fn make(category: &str, items: &[Value], published: &Published) -> Catalogue {
  let mut catalogue = Catalogue { list: Vec::new(), buckets: BTreeMap::new(), collisions: Vec::new(), skipped: Vec::new(), invalid: Vec::new() };
  for (item, assigned) in items.iter().zip(assign_slugs(items, published)) {
    let name = item.get("name").and_then(Value::as_str).unwrap_or_default();
    let id = unique_name(item).unwrap_or_default();
    let item_slug = match assigned {
      Ok(assigned) => assigned,
      Err(reason) => {
        catalogue.skipped.push((if id.is_empty() { name } else { id }.to_string(), reason));
        continue;
      }
    };
    let Some(bucket) = bucket_name(&item_slug) else { continue };
    if item_slug.starts_with(&format!("{}-", slug(name))) {
      catalogue.collisions.push(Collision { id: id.into(), name: name.into(), slug: item_slug.clone() });
    }
    let image = image_url(item);
    let mut detail = Map::new();
    for &(field, kind) in COMMON.iter().chain(category_schema(category)) {
      let Some(value) = item.get(field).filter(|value| !value.is_null()) else { continue };
      if !kind.accepts(value) {
        catalogue.invalid.push((if id.is_empty() { name } else { id }.to_string(), field));
        continue;
      }
      let mut value = tidy(value);
      // A weapon lists every damage type, most of them with 0: those it does not deal are left out.
      if let (true, Some(types)) = (field == "damage", value.as_object_mut()) {
        types.retain(|_, amount| amount.as_f64() != Some(0.0));
        if types.is_empty() {
          continue;
        }
      }
      if field == "rewards" {
        value = Value::Array(value.as_array().into_iter().flatten().map(reward).collect());
      }
      detail.insert(field.into(), value);
    }
    // Released apps expect the list, also when it is empty.
    detail.entry("abilities").or_insert_with(|| json!([]));
    detail.insert("imageName".into(), json!(image));
    detail.insert("slug".into(), json!(item_slug));
    catalogue.list.push(json!({ "name": name, "imageName": image, "slug": item_slug }));
    catalogue.buckets.entry(bucket).or_default().insert(item_slug, Value::Object(detail));
  }
  catalogue
}

/// The file of the global search index, beside the category lists.
pub const SEARCH_INDEX: &str = "search.json";

/// The global search index of the published catalogue in `folder`: `{"<category>": [["<slug>", "<name>", "<image>"], ...]}`,
/// only what a search result shows, made from the category lists. `<image>` is a file below [`IMAGE_BASE`], or an address.
pub fn search_index(folder: &Path) -> Result<String, String> {
  let mut index = serde_json::Map::new();
  for category in CATALOGUE_CATEGORIES {
    let file = folder.join(format!("{category}.json"));
    let text = fs::read_to_string(&file).map_err(|error| format!("{}: {error}", file.display()))?;
    let list: Vec<Value> = serde_json::from_str(&text).map_err(|error| format!("{}: {error}", file.display()))?;
    let rows: Vec<Value> = list
      .iter()
      // Images of the WFCD repository are stored as their file name (already encoded): the address is the same for all.
      .map(|item| json!([item["slug"], item["name"], item["imageName"].as_str().map(|image| image.strip_prefix(IMAGE_BASE).unwrap_or(image))]))
      .collect();
    index.insert(category.into(), Value::Array(rows));
  }
  Ok(Value::Object(index).to_string())
}
