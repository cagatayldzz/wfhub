//! The Codex search across all categories, over the index the API publishes (`/api/search.json`).

use crate::urls::SITE;
use crate::{CoreError, Json, category_routes, parse};
use std::sync::Arc;

/// Where the images of the index are when it only names the file.
const IMAGE_BASE: &str = "https://raw.githubusercontent.com/WFCD/warframe-items/master/data/img/";

#[uniffi::export]
pub fn search_index_url() -> String {
  format!("{SITE}/api/search.json")
}

/// One item found: `category` and `slug` open it (`item_url`).
#[derive(Clone, Debug, PartialEq, Eq, uniffi::Record)]
pub struct SearchHit {
  pub category: String,
  /// The title of the category, to show and translate.
  pub category_title: String,
  pub slug: String,
  pub title: String,
  pub image: Option<String>,
}

struct Entry {
  folded: String,
  hit: SearchHit,
}

/// The parsed index. Parsing it takes longer than a search, so a screen keeps one.
#[derive(uniffi::Object)]
pub struct SearchIndex {
  entries: Vec<Entry>,
}

/// What names are compared as: lower case, without accents and apostrophes, other punctuation as single spaces, so
/// "kiteer" finds "Ki'Teer" and "mk1 braton" finds "MK1-Braton".
pub(crate) fn fold(text: &str) -> String {
  let mut out = String::new();
  let mut gap = false;
  for c in text.chars().flat_map(char::to_lowercase) {
    let c = match c {
      // Apostrophes and the dot a lower cased "İ" leaves behind.
      '\'' | '’' | '\u{307}' => continue,
      'à' | 'á' | 'â' | 'ã' | 'ä' | 'å' => 'a',
      'ç' => 'c',
      'è' | 'é' | 'ê' | 'ë' => 'e',
      'ì' | 'í' | 'î' | 'ï' | 'ı' => 'i',
      'ñ' => 'n',
      'ò' | 'ó' | 'ô' | 'õ' | 'ö' => 'o',
      'ù' | 'ú' | 'û' | 'ü' => 'u',
      'ğ' => 'g',
      'ş' => 's',
      c => c,
    };
    if c.is_alphanumeric() {
      if gap && !out.is_empty() {
        out.push(' ');
      }
      gap = false;
      out.push(c);
    } else {
      gap = true;
    }
  }
  out
}

/// How well a name matches, lower is better: the whole name, its start, the start of a word, anywhere, all words somewhere.
fn rank(name: &str, query: &str) -> Option<u8> {
  if name == query {
    Some(0)
  } else if name.starts_with(query) {
    Some(1)
  } else if name.contains(&format!(" {query}")) {
    Some(2)
  } else if name.contains(query) {
    Some(3)
  } else {
    query.split(' ').all(|word| name.contains(word)).then_some(4)
  }
}

#[uniffi::export]
impl SearchIndex {
  /// Reads the answer of `search_index_url`.
  #[uniffi::constructor]
  pub fn new(body: String) -> Result<Arc<Self>, CoreError> {
    let Json::Object(categories) = parse(&body)? else { return Err(CoreError::Shape) };
    let routes = category_routes();
    let mut entries = Vec::new();
    for (category, rows) in &categories {
      // A category this version of the app does not know can not be named: it is left out.
      let Some(route) = routes.iter().find(|route| route.endpoint == *category) else { continue };
      let Some(rows) = rows.as_array() else { return Err(CoreError::Shape) };
      for row in rows {
        let text = |index: usize| row.get(index).and_then(Json::as_str).filter(|text| !text.is_empty());
        let (Some(slug), Some(name)) = (text(0), text(1)) else { continue };
        let image = text(2).map(|image| if image.contains("://") { image.to_string() } else { format!("{IMAGE_BASE}{image}") });
        let hit = SearchHit { category: category.clone(), category_title: route.title.clone(), slug: slug.into(), title: name.into(), image };
        entries.push(Entry { folded: fold(name), hit });
      }
    }
    Ok(Arc::new(Self { entries }))
  }

  /// The best `limit` matches, in `category` only when one is given. Equal matches are ordered by name, category and slug. A
  /// query without letters or digits finds nothing.
  pub fn search(&self, query: String, category: Option<String>, limit: u32) -> Vec<SearchHit> {
    let query = fold(&query);
    if query.is_empty() {
      return Vec::new();
    }
    let mut found: Vec<(u8, &Entry)> = self
      .entries
      .iter()
      .filter(|entry| category.as_deref().is_none_or(|category| entry.hit.category == category))
      .filter_map(|entry| Some((rank(&entry.folded, &query)?, entry)))
      .collect();
    found.sort_by_key(|&(rank, entry)| (rank, &entry.folded, &entry.hit.category, &entry.hit.slug));
    found.into_iter().take(limit as usize).map(|(_, entry)| entry.hit.clone()).collect()
  }
}

#[cfg(test)]
mod tests {
  use super::*;

  const INDEX: &str = r#"{
    "warframes": [["ash","Ash","ash.png"],["ash-prime","Ash Prime",null]],
    "mods": [["flash","Flash","https://x.y/f.png"],["primed-ash","Primed Ash",""]],
    "relics": [["ash","Ash",null]],
    "unknown": [["ash","Ash",null]]
  }"#;

  fn found(query: &str, category: Option<&str>) -> Vec<String> {
    let index = SearchIndex::new(INDEX.into()).unwrap();
    index.search(query.into(), category.map(Into::into), 10).iter().map(|hit| format!("{}/{}", hit.category, hit.slug)).collect()
  }

  #[test]
  fn ranks_across_categories() {
    assert_eq!(found("ASH", None), ["relics/ash", "warframes/ash", "warframes/ash-prime", "mods/primed-ash", "mods/flash"]);
    assert_eq!(found("prime ash", None), ["warframes/ash-prime", "mods/primed-ash"]);
    assert_eq!(found("ash", Some("mods")), ["mods/primed-ash", "mods/flash"]);
    assert!(found(" - ", None).is_empty());
    assert!(found("zzz", None).is_empty());
  }

  #[test]
  fn folds_names() {
    assert_eq!(fold("Baro Ki'Teer"), "baro kiteer");
    assert_eq!(fold("MK1-Braton"), "mk1 braton");
    assert_eq!(fold("İGNİS  Wraith"), "ignis wraith");
  }

  #[test]
  fn builds_images_and_refuses_the_wrong_shape() {
    let index = SearchIndex::new(INDEX.into()).unwrap();
    let hit = &index.search("ash".into(), Some("warframes".into()), 1)[0];
    assert_eq!(hit.image.as_deref(), Some(format!("{IMAGE_BASE}ash.png").as_str()));
    assert!(SearchIndex::new("[]".into()).is_err());
    assert!(SearchIndex::new("x".into()).is_err());
  }

  /// The committed index: every category has a title here, and items of different categories are found.
  #[test]
  fn reads_the_published_index() {
    let path = concat!(env!("CARGO_MANIFEST_DIR"), "/../../apps/wfhub-api/data/catalogue/search.json");
    let body = std::fs::read_to_string(path).unwrap();
    let published = parse(&body).unwrap();
    let count: usize = published.as_object().unwrap().values().map(|rows| rows.as_array().unwrap().len()).sum();
    let index = SearchIndex::new(body).unwrap();
    assert_eq!(index.entries.len(), count);
    for (query, category) in [("excalibur", "warframes"), ("braton", "primary"), ("serration", "mods"), ("skana", "melee")] {
      assert!(index.search(query.into(), None, 20).iter().any(|hit| hit.category == category), "{query}");
    }
  }
}
