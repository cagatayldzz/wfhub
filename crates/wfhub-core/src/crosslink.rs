//! Cross-links between warframe.market and the Codex, from the mapping `bun run market:export` makes
//! (`data/market-codex.json`). Only reviewed, unambiguous matches are in it; anything else has no link.

use std::collections::HashMap;
use std::sync::OnceLock;

use serde::Deserialize;

/// A Codex entry: what `item_url` takes.
#[derive(Clone, Debug, PartialEq, uniffi::Record)]
pub struct CodexRef {
  pub category: String,
  pub slug: String,
}

#[derive(Deserialize)]
struct Link {
  id: String,
  market: String,
  codex: Vec<String>,
}

#[derive(Default)]
struct Links {
  /// Market item id and market slug -> entry.
  codex: HashMap<String, CodexRef>,
  /// `<category>/<slug>` -> market slug.
  market: HashMap<String, String>,
}

fn links() -> &'static Links {
  static LINKS: OnceLock<Links> = OnceLock::new();
  LINKS.get_or_init(|| {
    let mut links = Links::default();
    // The file is part of the build and a test reads it, so it parses.
    for link in serde_json::from_str::<Vec<Link>>(include_str!("../data/market-codex.json")).unwrap_or_default() {
      if let Some((category, slug)) = link.codex.first().and_then(|entry| entry.split_once('/')) {
        let entry = CodexRef { category: category.into(), slug: slug.into() };
        links.codex.insert(link.id, entry.clone());
        links.codex.insert(link.market.clone(), entry);
      }
      for entry in link.codex {
        links.market.insert(entry, link.market.clone());
      }
    }
    links
  })
}

pub(crate) fn market_page(slug: &str) -> String {
  format!("https://warframe.market/items/{slug}")
}

/// The Codex entry of a market item, given by its id or slug.
#[uniffi::export]
pub fn codex_for_market_item(item: String) -> Option<CodexRef> {
  links().codex.get(&item).cloned()
}

/// The market slug of a Codex entry.
pub(crate) fn market_slug(category: &str, slug: &str) -> Option<&'static str> {
  links().market.get(&format!("{category}/{slug}")).map(String::as_str)
}

/// The warframe.market page of a Codex entry.
#[uniffi::export]
pub fn market_url_for_codex_item(category: String, slug: String) -> Option<String> {
  links().market.get(&format!("{category}/{slug}")).map(|market| market_page(market))
}

#[cfg(test)]
mod tests {
  use super::*;

  fn entry(category: &str, slug: &str) -> Option<CodexRef> {
    Some(CodexRef { category: category.into(), slug: slug.into() })
  }

  fn page(category: &str, slug: &str) -> Option<String> {
    market_url_for_codex_item(category.into(), slug.into())
  }

  #[test]
  fn known_matches_resolve_both_ways() {
    assert_eq!(codex_for_market_item("frost_prime_set".into()), entry("warframes", "frost-prime"));
    assert_eq!(codex_for_market_item("54aae292e7798909064f1575".into()), entry("secondary", "secura-dual-cestra"));
    assert_eq!(page("warframes", "frost-prime"), Some(market_page("frost_prime_set")));
    assert_eq!(codex_for_market_item("lith_a1_relic".into()), entry("relics", "lith-a1-intact"));
    assert_eq!(page("relics", "lith-a1-radiant"), Some(market_page("lith_a1_relic")));
  }

  #[test]
  fn what_is_not_mapped_has_no_link() {
    assert_eq!(codex_for_market_item("prisma_shade_set".into()), None);
    assert_eq!(codex_for_market_item("no_such_item".into()), None);
    assert_eq!(page("warframes", "no-such-item"), None);
  }

  #[test]
  fn every_link_leads_back() {
    let all: Vec<Link> = serde_json::from_str(include_str!("../data/market-codex.json")).unwrap();
    assert!(!all.is_empty());
    for link in all {
      let first = codex_for_market_item(link.id.clone()).unwrap();
      assert_eq!(format!("{}/{}", first.category, first.slug), link.codex[0], "{}", link.market);
      for target in &link.codex {
        let (category, slug) = target.split_once('/').unwrap();
        assert_eq!(page(category, slug), Some(market_page(&link.market)), "{target}");
      }
    }
  }
}
