use std::collections::HashMap;
use std::sync::Mutex;

use crate::crosslink::market_slug;
use crate::search::fold;
use crate::{category_image_url, public_url, CodexRef, CoreError, Json, codex_for_market_item, market_page, parse, percent_encode_path, str_of};

const CATALOGUE_TTL: i64 = 3600;
const ROWS_PER_TYPE: usize = 35;
const SEARCH_LIMIT: usize = 40;
const FAVORITE_LIMIT: usize = 20;

#[derive(Clone, Debug, uniffi::Record)]
pub struct OrderRow {
  pub name: String,
  /// warframe.market page of the item.
  pub link: Option<String>,
  /// The Codex entry of the item, when the mapping has one.
  pub codex: Option<CodexRef>,
  pub icon: Option<String>,
  pub user: String,
  pub quantity: i64,
  pub platinum: i64,
  /// Opens the item in the app (`MarketBook::item`).
  pub slug: Option<String>,
  /// The rank or refinement the order is for, e.g. `R10` or `Radiant`.
  pub variant: Option<String>,
  /// The chat line to paste in the game to answer the order.
  pub whisper: String,
}

/// An item of the market, as search finds it and its page shows it.
#[derive(Clone, Debug, uniffi::Record)]
pub struct MarketItem {
  pub slug: String,
  pub name: String,
  pub icon: Option<String>,
  /// The item on warframe.market.
  pub link: String,
  pub codex: Option<CodexRef>,
  /// The ranks or refinements with their own prices; empty when there is one price. The first one is shown first.
  pub variants: Vec<MarketVariant>,
}

#[derive(Clone, Debug, PartialEq, Eq, uniffi::Record)]
pub struct MarketVariant {
  pub label: String,
  /// For `market_top_url`.
  pub query: String,
}

#[derive(Clone, Debug, Default, uniffi::Record)]
pub struct MarketRows {
  pub sell: Vec<OrderRow>,
  pub buy: Vec<OrderRow>,
}

/// A set and what it is built from.
#[derive(Clone, Debug, uniffi::Record)]
pub struct MarketSet {
  pub set: MarketItem,
  pub parts: Vec<MarketPart>,
}

#[derive(Clone, Debug, uniffi::Record)]
pub struct MarketPart {
  pub item: MarketItem,
  pub quantity: i64,
}

/// The cheapest seller and the highest paying buyer.
#[derive(Clone, Copy, Debug, Default, PartialEq, Eq, uniffi::Record)]
pub struct BestPrices {
  pub sell: Option<i64>,
  pub buy: Option<i64>,
}

#[uniffi::export]
pub fn best_prices(rows: MarketRows) -> BestPrices {
  BestPrices { sell: rows.sell.iter().map(|row| row.platinum).min(), buy: rows.buy.iter().map(|row| row.platinum).max() }
}

/// What buying every part costs; `None` while a part has no price.
#[uniffi::export]
pub fn parts_total(parts: Vec<MarketPart>, prices: HashMap<String, BestPrices>) -> Option<i64> {
  parts.iter().map(|part| Some(prices.get(&part.item.slug)?.sell? * part.quantity)).sum()
}

/// The favorite market items as the apps store them: slugs, the newest first, comma separated.
#[uniffi::export]
pub fn favorite_slugs(stored: String) -> Vec<String> {
  stored.split(',').filter(|slug| !slug.is_empty()).map(String::from).collect()
}

/// Adds `slug` in front, or takes it out. The oldest favorite makes room when the list is full.
#[uniffi::export]
pub fn toggle_favorite(stored: String, slug: String) -> String {
  let mut slugs = favorite_slugs(stored);
  match slugs.iter().position(|favorite| *favorite == slug) {
    Some(index) => {
      slugs.remove(index);
    }
    None => slugs.insert(0, slug),
  }
  slugs.truncate(FAVORITE_LIMIT);
  slugs.join(",")
}

#[derive(Clone)]
struct Item {
  slug: String,
  name: String,
  icon: Option<String>,
  max_rank: i64,
  subtypes: Vec<String>,
}

#[derive(Default)]
struct Catalogue {
  items: HashMap<String, Item>,
  loaded_at: Option<i64>,
}

/// Recent market orders joined with the item catalogue. The catalogue is big and rarely changes, so it is kept here and the clients
/// download it again only when `needs_catalogue` says so.
#[derive(uniffi::Object, Default)]
pub struct MarketBook {
  catalogue: Mutex<Catalogue>,
}

#[uniffi::export]
impl MarketBook {
  #[uniffi::constructor]
  pub fn new() -> Self {
    Self::default()
  }

  pub fn needs_catalogue(&self, now_unix: i64) -> bool {
    self.catalogue.lock().map(|c| c.loaded_at.is_none_or(|at| now_unix - at >= CATALOGUE_TTL)).unwrap_or(true)
  }

  /// Reads the answer of `market_items_url`.
  pub fn set_catalogue(&self, body: String, now_unix: i64) -> Result<(), CoreError> {
    let parsed = parse(&body)?;
    let items: HashMap<String, Item> = data(&parsed)?
      .iter()
      .filter_map(|item| {
        let id = str_of(item, "id")?.to_string();
        let english = item.pointer("/i18n/en");
        let name = english.and_then(|e| str_of(e, "name")).unwrap_or("Item").to_string();
        // The market's own picture of the item; the picture of its category when it has none.
        let icon = english.and_then(|e| str_of(e, "icon")).filter(|icon| !icon.is_empty()).map(|icon| format!("https://warframe.market/static/assets/{icon}"));
        let icon = icon.or_else(|| Some(codex_for_market_item(id.clone()).map_or_else(|| public_url("codex/item.png".into()), |entry| category_image_url(entry.category))));
        let max_rank = item.get("maxRank").and_then(Json::as_i64).unwrap_or(0);
        let subtypes = item.get("subtypes").and_then(Json::as_array).into_iter().flatten().filter_map(Json::as_str).map(String::from).collect();
        Some((id, Item { slug: str_of(item, "slug").unwrap_or("").to_string(), name, icon, max_rank, subtypes }))
      })
      .collect();
    let mut catalogue = self.catalogue.lock().map_err(|_| CoreError::Shape)?;
    *catalogue = Catalogue { items, loaded_at: Some(now_unix) };
    Ok(())
  }

  /// Reads the answer of `market_orders_url`: the first 35 sell and 35 buy orders.
  pub fn rows(&self, orders_body: String) -> Result<MarketRows, CoreError> {
    let parsed = parse(&orders_body)?;
    let orders = data(&parsed)?;
    let catalogue = self.catalogue.lock().map_err(|_| CoreError::Shape)?;
    let rows_of = |kind: &str| -> Vec<OrderRow> {
      orders
        .iter()
        .filter(|order| str_of(order, "type") == Some(kind))
        .take(ROWS_PER_TYPE)
        .map(|order| row(order, str_of(order, "itemId").and_then(|id| catalogue.items.get(id))))
        .collect()
    };
    Ok(MarketRows { sell: rows_of("sell"), buy: rows_of("buy") })
  }

  /// Reads the answer of `market_top_url` for the item `slug`: the best orders of players who are online.
  pub fn top_rows(&self, slug: String, top_body: String) -> Result<MarketRows, CoreError> {
    let parsed = parse(&top_body)?;
    let top = parsed.get("data").ok_or(CoreError::Shape)?;
    let catalogue = self.catalogue.lock().map_err(|_| CoreError::Shape)?;
    let item = catalogue.items.values().find(|item| item.slug == slug);
    let rows_of = |kind: &str| -> Result<Vec<OrderRow>, CoreError> {
      Ok(top.get(kind).and_then(Json::as_array).ok_or(CoreError::Shape)?.iter().map(|order| row(order, item)).collect())
    };
    Ok(MarketRows { sell: rows_of("sell")?, buy: rows_of("buy")? })
  }

  /// The items whose name has every word of `query`, names that start with it first. Needs the catalogue.
  pub fn search(&self, query: String) -> Vec<MarketItem> {
    let query = fold(&query);
    if query.is_empty() {
      return Vec::new();
    }
    let Ok(catalogue) = self.catalogue.lock() else { return Vec::new() };
    let mut hits: Vec<(bool, String, &String, &Item)> = catalogue
      .items
      .iter()
      .filter(|(_, item)| !item.slug.is_empty())
      .filter_map(|(id, item)| {
        let name = fold(&item.name);
        query.split(' ').all(|word| name.contains(word)).then(|| (!name.starts_with(&query), name, id, item))
      })
      .collect();
    hits.sort_by(|a, b| (a.0, &a.1).cmp(&(b.0, &b.1)));
    hits.into_iter().take(SEARCH_LIMIT).map(|(_, _, id, item)| market_item(id, item)).collect()
  }

  /// `None` before the catalogue is there, or for an item it does not know.
  pub fn item(&self, slug: String) -> Option<MarketItem> {
    let catalogue = self.catalogue.lock().ok()?;
    catalogue.items.iter().find(|(_, item)| item.slug == slug).map(|(id, item)| market_item(id, item))
  }

  /// The market item of a Codex entry, when the mapping has one and the catalogue is there.
  pub fn item_for_codex(&self, category: String, slug: String) -> Option<MarketItem> {
    self.item(market_slug(&category, &slug)?.to_string())
  }

  /// Reads the answer of `market_set_url`; `None` for an item that is in no set.
  pub fn set_of(&self, body: String) -> Result<Option<MarketSet>, CoreError> {
    let parsed = parse(&body)?;
    let items = parsed.pointer("/data/items").and_then(Json::as_array).ok_or(CoreError::Shape)?;
    let catalogue = self.catalogue.lock().map_err(|_| CoreError::Shape)?;
    let mut set = None;
    let mut parts = Vec::new();
    for entry in items {
      let Some((id, item)) = str_of(entry, "id").and_then(|id| Some((id, catalogue.items.get(id)?))) else { continue };
      if entry.get("setRoot").and_then(Json::as_bool) == Some(true) {
        set = Some(market_item(id, item));
      } else {
        let quantity = entry.get("quantityInSet").and_then(Json::as_i64).unwrap_or(1);
        parts.push(MarketPart { item: market_item(id, item), quantity });
      }
    }
    parts.sort_by(|a, b| a.item.name.cmp(&b.item.name));
    Ok(set.filter(|_| !parts.is_empty()).map(|set| MarketSet { set, parts }))
  }
}

fn market_item(id: &str, item: &Item) -> MarketItem {
  let variants = if item.max_rank > 0 {
    [0, item.max_rank].iter().map(|rank| MarketVariant { label: format!("R{rank}"), query: format!("rank={rank}") }).collect()
  } else {
    item.subtypes.iter().map(|kind| MarketVariant { label: title_case(kind), query: format!("subtype={}", percent_encode_path(kind)) }).collect()
  };
  MarketItem {
    slug: item.slug.clone(),
    name: item.name.clone(),
    icon: item.icon.clone(),
    link: market_page(&item.slug),
    codex: codex_for_market_item(id.into()),
    variants,
  }
}

fn row(order: &Json, item: Option<&Item>) -> OrderRow {
  let name = item.map(|i| i.name.clone()).unwrap_or_else(|| "Item".into());
  let user = order.pointer("/user/ingameName").and_then(Json::as_str).unwrap_or("–").to_string();
  let platinum = order.get("platinum").and_then(Json::as_i64).unwrap_or(0);
  let rank = order.get("rank").and_then(Json::as_i64);
  let subtype = str_of(order, "subtype").map(title_case);
  // The line warframe.market itself copies; it stays English, the language players trade in.
  let detail = rank.map(|rank| format!("rank {rank}")).or_else(|| subtype.clone());
  let wanted = detail.map_or_else(|| name.clone(), |detail| format!("{name} ({detail})"));
  let verb = if str_of(order, "type") == Some("buy") { "sell" } else { "buy" };
  OrderRow {
    whisper: format!("/w {user} Hi! I want to {verb}: \"{wanted}\" for {platinum} platinum. (warframe.market)"),
    link: item.filter(|i| !i.slug.is_empty()).map(|i| market_page(&i.slug)),
    codex: str_of(order, "itemId").and_then(|id| codex_for_market_item(id.into())),
    icon: item.and_then(|i| i.icon.clone()),
    slug: item.filter(|i| !i.slug.is_empty()).map(|i| i.slug.clone()),
    variant: rank.map(|rank| format!("R{rank}")).or(subtype),
    quantity: order.get("quantity").and_then(Json::as_i64).unwrap_or(0),
    name,
    user,
    platinum,
  }
}

fn title_case(value: &str) -> String {
  let mut chars = value.chars();
  chars.next().map(|first| first.to_uppercase().chain(chars).collect()).unwrap_or_default()
}

fn data(value: &Json) -> Result<&Vec<Json>, CoreError> {
  value.get("data").and_then(Json::as_array).ok_or(CoreError::Shape)
}

#[cfg(test)]
mod tests {
  use super::*;

  #[test]
  fn joins_orders_with_the_catalogue() {
    let book = MarketBook::new();
    assert!(book.needs_catalogue(0));
    book.set_catalogue(r#"{"data":[{"id":"a","slug":"ash_prime","i18n":{"en":{"name":"Ash Prime","icon":"i/a.png"}}}]}"#.into(), 100).unwrap();
    assert!(!book.needs_catalogue(200));
    assert!(book.needs_catalogue(100 + CATALOGUE_TTL));
    let rows = book
      .rows(r#"{"data":[{"type":"sell","itemId":"a","platinum":10,"quantity":2,"user":{"ingameName":"X"}},{"type":"buy","itemId":"zz"}]}"#.into())
      .unwrap();
    assert_eq!(rows.sell[0].name, "Ash Prime");
    assert_eq!(rows.sell[0].icon.as_deref(), Some("https://warframe.market/static/assets/i/a.png"));
    assert_eq!(rows.sell[0].link.as_deref(), Some("https://warframe.market/items/ash_prime"));
    assert_eq!((rows.sell[0].platinum, rows.sell[0].quantity), (10, 2));
    assert_eq!(rows.buy[0].codex, None);
    assert_eq!((rows.buy[0].name.as_str(), rows.buy[0].user.as_str()), ("Item", "–"));
  }

  #[test]
  fn searches_and_reads_the_best_orders() {
    let book = MarketBook::new();
    book
      .set_catalogue(
        r#"{"data":[{"id":"a","slug":"serration","maxRank":10,"i18n":{"en":{"name":"Serration"}}},
          {"id":"b","slug":"primed_serration","i18n":{"en":{"name":"Primed Serration"}}},
          {"id":"c","slug":"lith_a1_relic","subtypes":["intact","radiant"],"i18n":{"en":{"name":"Lith A1 Relic"}}}]}"#
          .into(),
        0,
      )
      .unwrap();
    let found: Vec<String> = book.search("serra".into()).into_iter().map(|item| item.slug).collect();
    assert_eq!(found, ["serration", "primed_serration"]);
    assert!(book.search("  ".into()).is_empty());
    assert_eq!(book.item("serration".into()).unwrap().variants[1], MarketVariant { label: "R10".into(), query: "rank=10".into() });
    assert_eq!(book.item("lith_a1_relic".into()).unwrap().variants[0], MarketVariant { label: "Intact".into(), query: "subtype=intact".into() });

    let rows = book
      .top_rows(
        "serration".into(),
        r#"{"data":{"sell":[{"type":"sell","platinum":9,"rank":10,"user":{"ingameName":"X"}}],"buy":[{"type":"buy","platinum":5,"user":{"ingameName":"Y"}}]}}"#.into(),
      )
      .unwrap();
    assert_eq!(rows.sell[0].whisper, "/w X Hi! I want to buy: \"Serration (rank 10)\" for 9 platinum. (warframe.market)");
    assert_eq!(rows.sell[0].variant.as_deref(), Some("R10"));
    assert_eq!(rows.buy[0].whisper, "/w Y Hi! I want to sell: \"Serration\" for 5 platinum. (warframe.market)");
  }

  #[test]
  fn reads_a_set_and_adds_up_its_parts() {
    let book = MarketBook::new();
    book
      .set_catalogue(r#"{"data":[{"id":"s","slug":"frost_prime_set"},{"id":"a","slug":"frost_prime_blueprint"},{"id":"b","slug":"link"}]}"#.into(), 0)
      .unwrap();
    assert_eq!(book.item_for_codex("warframes".into(), "frost-prime".into()).unwrap().slug, "frost_prime_set");
    let set = book
      .set_of(r#"{"data":{"items":[{"id":"s","setRoot":true},{"id":"a","setRoot":false,"quantityInSet":2},{"id":"b"}]}}"#.into())
      .unwrap()
      .unwrap();
    assert_eq!((set.set.slug.as_str(), set.parts.len()), ("frost_prime_set", 2));
    let mut prices: HashMap<String, BestPrices> = [("frost_prime_blueprint".to_string(), BestPrices { sell: Some(10), buy: None })].into();
    assert_eq!(parts_total(set.parts.clone(), prices.clone()), None);
    prices.insert("link".into(), BestPrices { sell: Some(5), buy: Some(3) });
    assert_eq!(parts_total(set.parts, prices), Some(25));
    assert!(book.set_of(r#"{"data":{"items":[{"id":"b"}]}}"#.into()).unwrap().is_none());
  }

  #[test]
  fn keeps_favorites() {
    assert_eq!(toggle_favorite(String::new(), "a".into()), "a");
    assert_eq!(toggle_favorite("a".into(), "b".into()), "b,a");
    assert_eq!(toggle_favorite("b,a".into(), "b".into()), "a");
    let full = (0..FAVORITE_LIMIT).map(|n| n.to_string()).collect::<Vec<_>>().join(",");
    assert_eq!(favorite_slugs(toggle_favorite(full, "new".into())).len(), FAVORITE_LIMIT);
  }

  #[test]
  fn rejects_wrong_shapes() {
    assert!(MarketBook::new().rows("{}".into()).is_err());
  }
}
