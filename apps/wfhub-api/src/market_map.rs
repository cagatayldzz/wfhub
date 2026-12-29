//! Maps warframe.market items to Codex entries (`<category>/<slug>`), so each side can link to the other. The result is
//! compiled into `wfhub-core`; the report lists what was not linked and why.
//!
//! In this order, an item is linked by:
//! 1. a reviewed override (`market-overrides.json`: market slug -> entries, empty for "do not link");
//! 2. identity: its `gameRef` is the `uniqueName` of a WFCD item (for a relic, of each refinement);
//! 3. alias: its name, for the kinds of item whose Codex category the market tags name.
//!
//! What has several candidates, or shares an entry with another market item, is not linked at all.

use crate::catalogue::{assign_slugs, published_slugs, slug};
use serde_json::{Value, json};
use std::collections::{BTreeMap, BTreeSet};

/// Relic refinements, as `uniqueName` suffixes. The first one is the page a market relic opens.
const REFINEMENTS: [&str; 4] = ["Bronze", "Silver", "Gold", "Platinum"];

/// Market tag -> the only category a match by name may be in.
const NAME_CATEGORIES: [(&str, &str); 3] = [("mod", "mods"), ("arcane_enhancement", "arcanes"), ("fish", "fish")];

/// The Codex as published, and every `uniqueName` behind its entries.
#[derive(Default)]
pub struct Codex {
  entries: BTreeSet<String>,
  by_unique_name: BTreeMap<String, BTreeSet<String>>,
}

impl Codex {
  /// Adds a category: its published items (`slug`, and `uniqueName` to keep it by) and its WFCD items.
  pub fn add(&mut self, category: &str, published: &[Value], sources: &[Value]) {
    let slugs = assign_slugs(sources, &published_slugs(published));
    let published: BTreeSet<&str> = published.iter().filter_map(|entry| entry["slug"].as_str()).collect();
    self.entries.extend(published.iter().map(|slug| format!("{category}/{slug}")));
    for (item, slug) in sources.iter().zip(slugs) {
      let (Some(unique), Ok(slug)) = (item["uniqueName"].as_str(), slug) else { continue };
      if published.contains(slug.as_str()) {
        self.by_unique_name.entry(unique.into()).or_default().insert(format!("{category}/{slug}"));
      }
    }
  }
}

pub struct Link {
  pub id: String,
  pub market: String,
  /// The first entry is the one a market item opens; all of them lead back to it.
  pub codex: Vec<String>,
}

#[derive(Default)]
pub struct MarketMap {
  /// Sorted by market slug.
  pub links: Vec<Link>,
  /// Market slug -> the entries it could be.
  pub ambiguous: BTreeMap<String, Vec<String>>,
  /// Market slug -> name.
  pub unmatched: BTreeMap<String, String>,
  /// Category -> number of Codex entries without a market item.
  pub unlinked_codex: BTreeMap<String, usize>,
}

impl MarketMap {
  /// The mapping, one item a line so that a change can be reviewed.
  pub fn to_json(&self) -> String {
    let lines: Vec<String> = self.links.iter().map(|l| json!({ "id": l.id, "market": l.market, "codex": l.codex }).to_string()).collect();
    format!("[\n{}\n]\n", lines.join(",\n"))
  }

  pub fn report(&self) -> String {
    let mut out = format!(
      "# Market to Codex mapping\n\nMade by `bun run market:export`. {} market items are linked, {} are ambiguous, {} are unmatched.\n",
      self.links.len(),
      self.ambiguous.len(),
      self.unmatched.len()
    );
    out.push_str("\n## Ambiguous (not linked)\n\nSettle one in `market-overrides.json`.\n\n");
    for (market, candidates) in &self.ambiguous {
      out.push_str(&format!("- `{market}`: {}\n", candidates.join(", ")));
    }
    out.push_str("\n## Unmatched market items\n\n");
    for (market, name) in &self.unmatched {
      out.push_str(&format!("- `{market}` ({name})\n"));
    }
    out.push_str("\n## Codex entries without a market item\n\n| Category | Entries |\n| --- | --- |\n");
    for (category, count) in &self.unlinked_codex {
      out.push_str(&format!("| {category} | {count} |\n"));
    }
    out
  }
}

/// The entries `item` (of `GET /v2/items`) could be, the page to open first.
fn candidates(codex: &Codex, item: &Value) -> Vec<String> {
  let tags: Vec<&str> = item["tags"].as_array().into_iter().flatten().filter_map(Value::as_str).collect();
  let name = item["i18n"]["en"]["name"].as_str().unwrap_or("");
  let name = if tags.contains(&"set") { name.strip_suffix(" Set").unwrap_or(name) } else { name };
  let game_ref = item["gameRef"].as_str().filter(|game_ref| !game_ref.is_empty());
  let at = |unique: &str| codex.by_unique_name.get(unique).into_iter().flatten().cloned();

  if let Some(game_ref) = game_ref {
    if tags.contains(&"relic") {
      let refinements: Vec<String> = REFINEMENTS.iter().flat_map(|suffix| at(&format!("{game_ref}{suffix}"))).collect();
      if !refinements.is_empty() {
        return refinements;
      }
    }
    let mut found: Vec<String> = at(game_ref).collect();
    if found.len() > 1 {
      let wanted = slug(name);
      if found.iter().any(|entry| entry.ends_with(&format!("/{wanted}"))) {
        found.retain(|entry| entry.ends_with(&format!("/{wanted}")));
      }
    }
    if !found.is_empty() {
      return found;
    }
  }
  NAME_CATEGORIES
    .iter()
    .filter(|(tag, _)| tags.contains(tag))
    .map(|(_, category)| format!("{category}/{}", slug(name)))
    .filter(|entry| codex.entries.contains(entry))
    .collect()
}

/// Links `items` (`data` of `GET /v2/items`). An override that names an unknown market item or entry is an error.
pub fn make(codex: &Codex, items: &[Value], overrides: &BTreeMap<String, Vec<String>>) -> Result<MarketMap, String> {
  let mut map = MarketMap::default();
  let mut unused: BTreeSet<&str> = overrides.keys().map(String::as_str).collect();
  let mut found = Vec::new();
  for item in items {
    let (Some(id), Some(market)) = (item["id"].as_str(), item["slug"].as_str()) else { continue };
    let name = item["i18n"]["en"]["name"].as_str().unwrap_or(market);
    let reviewed = overrides.get(market);
    unused.remove(market);
    let entries = match reviewed {
      Some(entries) => {
        if let Some(unknown) = entries.iter().find(|entry| !codex.entries.contains(*entry)) {
          return Err(format!("override of {market}: there is no {unknown}"));
        }
        entries.clone()
      }
      None => candidates(codex, item),
    };
    let relic = item["tags"].as_array().is_some_and(|tags| tags.iter().any(|tag| tag == "relic"));
    if entries.is_empty() {
      map.unmatched.insert(market.into(), name.into());
    } else if reviewed.is_none() && !relic && entries.len() > 1 {
      map.ambiguous.insert(market.into(), entries);
    } else {
      found.push(Link { id: id.into(), market: market.into(), codex: entries });
    }
  }
  if let Some(market) = unused.first() {
    return Err(format!("override of {market}: there is no such market item"));
  }

  let mut claims: BTreeMap<String, usize> = BTreeMap::new();
  for entry in found.iter().flat_map(|link| &link.codex) {
    *claims.entry(entry.clone()).or_default() += 1;
  }
  for link in found {
    if link.codex.iter().any(|entry| claims[entry] > 1) {
      map.ambiguous.insert(link.market, link.codex);
    } else {
      map.links.push(link);
    }
  }
  map.links.sort_by(|a, b| a.market.cmp(&b.market));

  let linked: BTreeSet<&String> = map.links.iter().flat_map(|link| &link.codex).collect();
  for entry in codex.entries.iter().filter(|entry| !linked.contains(entry)) {
    let category = entry.split('/').next().unwrap_or(entry);
    *map.unlinked_codex.entry(category.into()).or_default() += 1;
  }
  Ok(map)
}
