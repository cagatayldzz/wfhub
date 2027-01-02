//! Every address the clients call. Changing a path of the WFHub API breaks released apps, see `docs/data-and-integrations.md`.

use std::collections::HashMap;

/// The WFHub site and API. A build with `WFHUB_SITE` set (an origin, no trailing slash) talks to another deployment.
pub(crate) const SITE: &str = match option_env!("WFHUB_SITE") {
  Some(site) => site,
  None => "https://wfhub.cagatayldzz.com",
};
pub(crate) const WORLD_STATE: &str = "https://api.warframestat.us";
const MARKET: &str = "https://api.warframe.market/v2";

/// One request of the Home screen. `key` identifies the answer in `parse_home`.
#[derive(Clone, Debug, uniffi::Record)]
pub struct HomeRequest {
  pub key: String,
  /// The legacy address (kept so a client that does not route can still use it).
  pub url: String,
  /// The world state section this request is for; `None` for requests that are not (the site's banners). Fetch it with a
  /// `WorldStateRouter` (`plan`), which knows the first-party address and the fallback.
  pub endpoint: Option<String>,
}

/// Supported platform codes. Unknown codes fall back to `pc` so a stale preference can not build a broken address.
fn platform_code(platform: &str) -> &str {
  if PLATFORMS.iter().any(|(code, _)| *code == platform) { platform } else { "pc" }
}

pub(crate) const PLATFORMS: &[(&str, &str)] = &[("pc", "PC"), ("xb1", "Xbox"), ("swi", "Nintendo Switch"), ("ps4", "PlayStation")];

#[uniffi::export]
/// The legacy (api.warframestat.us) address of a section: what a rollback to the old provider uses. See `WorldStateRouter` for the
/// provider selection of the apps.
pub fn activity_url(platform: String, endpoint: String) -> String {
  format!("{WORLD_STATE}/{}/{endpoint}/", platform_code(&platform))
}

#[uniffi::export]
pub fn category_url(category: String) -> String {
  format!("{SITE}/api/{}.json", segment(&category))
}

/// The manifest of the catalogue, which counts the entries of each category (`parse_codex_counts`).
#[uniffi::export]
pub fn codex_manifest_url() -> String {
  format!("{SITE}/api/manifest/catalogue.json")
}

#[uniffi::export]
pub fn item_url(category: String, slug: String) -> String {
  format!("{SITE}/api/{}/{}.json", segment(&category), segment(&slug))
}

/// A value put into an address as one path segment: it can not add segments, climb up or start a query.
fn segment(value: &str) -> String {
  match value {
    "." | ".." => value.replace('.', "%2E"),
    _ => percent_encode_path(value).replace('/', "%2F"),
  }
}

pub(crate) fn mastery_url_on(site: &str, name: &str) -> String {
  format!("{site}/api/mastery/{}.json", segment(name))
}

#[uniffi::export]
pub fn privacy_policy_url() -> String {
  format!("{SITE}/legal/privacy-policy")
}

#[uniffi::export]
pub fn feedback_url() -> String {
  format!("{SITE}/api/feedback")
}

#[uniffi::export]
pub fn market_orders_url() -> String {
  format!("{MARKET}/orders/recent")
}

#[uniffi::export]
pub fn market_items_url() -> String {
  format!("{MARKET}/items")
}

/// The best orders of an item; `query` is that of a `MarketVariant`, or empty.
#[uniffi::export]
pub fn market_top_url(slug: String, query: String) -> String {
  let url = format!("{MARKET}/orders/item/{}/top", segment(&slug));
  if query.is_empty() { url } else { format!("{url}?{query}") }
}

/// The items of the set `slug` belongs to (`MarketBook::set_of`).
#[uniffi::export]
pub fn market_set_url(slug: String) -> String {
  format!("{MARKET}/item/{}/set", segment(&slug))
}

/// What every market request sends: without it the orders are those of PC players. `User-Agent` names the app, as the market asks.
#[uniffi::export]
pub fn market_headers(platform: String) -> HashMap<String, String> {
  let platform = match platform_code(&platform) {
    "xb1" => "xbox",
    "swi" => "switch",
    other => other,
  };
  [("Platform", platform), ("Crossplay", "true"), ("User-Agent", "WFHub")].map(|(key, value)| (key.to_string(), value.to_string())).into()
}

/// The requests the Home screen needs for `platform`.
#[uniffi::export]
pub fn home_requests(platform: String) -> Vec<HomeRequest> {
  crate::home::PLATFORM_KEYS
    .iter()
    .map(|key| HomeRequest { key: (*key).into(), url: activity_url(platform.clone(), (*key).into()), endpoint: Some((*key).into()) })
    .chain([HomeRequest { key: "banners".into(), url: format!("{SITE}/api/events.json"), endpoint: None }])
    .collect()
}

/// Artwork of a WFHub section, activity or codex category on the site.
#[uniffi::export]
pub fn public_url(path: String) -> String {
  format!("{SITE}/public/{}", percent_encode_path(&path))
}

/// Icon of an activity in the Activities list.
#[uniffi::export]
pub fn activity_image_url(endpoint: String) -> String {
  let name = match endpoint.as_str() {
    "voidTrader" => "baro-ki-teer",
    "dailyDeals" => "void-trader",
    "archonHunt" => "archon-hunt",
    "steelPath" => "steel-path",
    "sentientOutposts" => "sentient-outpost",
    "constructionProgress" => "construction-progress",
    "flashSales" => "market",
    other => other,
  };
  public_url(format!("activities/{name}.png"))
}

/// WFHub's own picture of a category, also the stand-in for an item without one (`item_image_url`). Takes the Codex categories
/// and the ones of the mastery checklist; never a picture from the game.
#[uniffi::export]
pub fn category_image_url(category: String) -> String {
  let name = match category.as_str() {
    "misc" => "gear",
    "kitgun" => "secondary",
    "zaw" => "melee",
    "amp" | "archgun" => "arch-gun",
    "archmelee" => "arch-melee",
    "sentinel" | "moa" | "hound" | "robotic" => "sentinels",
    "beast" => "pets",
    "necramech" | "drifter-intrinsic" => "warframes",
    "k-drive" => "archwing",
    "railjack-intrinsic" => "railjack",
    "starchart" | "steel-path" => "node",
    "founders" | "china-founders" => "skins",
    other => other,
  };
  public_url(format!("codex/{name}.png"))
}

/// The picture of one item: a full address stays, a bare file name lives in the WFCD image repository. An item without one gets
/// the picture of its category.
#[uniffi::export]
pub fn item_image_url(category: String, image: String) -> String {
  if image.is_empty() {
    category_image_url(category)
  } else if image.contains("://") {
    image
  } else {
    format!("https://raw.githubusercontent.com/WFCD/warframe-items/master/data/img/{}", percent_encode_path(&image))
  }
}

pub(crate) fn percent_encode_path(value: &str) -> String {
  let mut out = String::new();
  for byte in value.bytes() {
    match byte {
      b'A'..=b'Z'
      | b'a'..=b'z'
      | b'0'..=b'9'
      | b'-'
      | b'.'
      | b'_'
      | b'~'
      | b'/'
      | b'!'
      | b'$'
      | b'&'
      | b'\''
      | b'('
      | b')'
      | b'*'
      | b'+'
      | b','
      | b';'
      | b'='
      | b':'
      | b'@' => out.push(byte as char),
      _ => out.push_str(&format!("%{byte:02X}")),
    }
  }
  out
}

/// The game's own picture of a news item, over https. `None` for the stand-ins for "no picture" (one of them has been deleted and
/// shows an error picture) and for anything that is not a web address.
pub(crate) fn news_picture(link: &str) -> Option<String> {
  if !is_web_link(link.to_string()) || link.contains("5ZXFzOw") || link.contains("news-placeholder") {
    return None;
  }
  let (_, address) = link.split_once("://")?;
  Some(format!("https://{address}"))
}

/// Only web links are opened by the apps.
#[uniffi::export]
pub fn is_web_link(link: String) -> bool {
  let lower = link.to_ascii_lowercase();
  lower.starts_with("https://") || lower.starts_with("http://")
}

#[cfg(test)]
mod tests {
  use super::*;

  #[test]
  fn builds_addresses() {
    assert_eq!(activity_url("xb1".into(), "fissures".into()), "https://api.warframestat.us/xb1/fissures/");
    assert_eq!(activity_url("../x".into(), "alerts".into()), "https://api.warframestat.us/pc/alerts/");
    assert_eq!(item_url("mods".into(), "serration".into()), "https://wfhub.cagatayldzz.com/api/mods/serration.json");
    assert_eq!(home_requests("pc".into()).len(), 16);
  }

  #[test]
  fn builds_addresses_for_any_deployment_and_escapes_what_goes_into_them() {
    assert_eq!(mastery_url_on("https://wfhub.cagatayldzz.com", "k-drive"), "https://wfhub.cagatayldzz.com/api/mastery/k-drive.json");
    assert_eq!(mastery_url_on("https://staging.example", "primary"), "https://staging.example/api/mastery/primary.json");
    assert_eq!(item_url("mods".into(), "a/b?c".into()), format!("{SITE}/api/mods/a%2Fb%3Fc.json"));
    assert_eq!(category_url("..".into()), format!("{SITE}/api/%2E%2E.json"));
    assert_eq!(public_url("nightwave/a b?.png".into()), format!("{SITE}/public/nightwave/a%20b%3F.png"));
  }

  #[test]
  fn news_pictures() {
    assert_eq!(news_picture("http://www-static.warframe.com/a.png").as_deref(), Some("https://www-static.warframe.com/a.png"));
    assert_eq!(news_picture("https://i.imgur.com/5ZXFzOw.png"), None);
    assert_eq!(news_picture("https://cdn.warframestat.us/genesis/img/news-placeholder.png"), None);
    assert_eq!(news_picture("javascript:1"), None);
  }

  #[test]
  fn item_pictures() {
    assert_eq!(item_image_url("mods".into(), "https://x.y/a.png".into()), "https://x.y/a.png");
    assert!(item_image_url("mods".into(), "a b.png".into()).ends_with("data/img/a%20b.png"));
    assert_eq!(item_image_url("zaw".into(), String::new()), category_image_url("zaw".into()));
  }

  #[test]
  fn category_pictures() {
    assert_eq!(category_image_url("warframes".into()), format!("{SITE}/public/codex/warframes.png"));
    assert_eq!(category_image_url("zaw".into()), format!("{SITE}/public/codex/melee.png"));
  }
}
