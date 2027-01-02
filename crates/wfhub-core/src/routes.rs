/// A screen the user can open: `title` is English display text (translate it with `translate_data`), `endpoint` the API name.
#[derive(Clone, Debug, PartialEq, uniffi::Record)]
pub struct Route {
  pub title: String,
  pub endpoint: String,
}

fn route(title: &str, endpoint: &str) -> Route {
  Route { title: title.into(), endpoint: endpoint.into() }
}

/// Every world state route the app knows.
const ACTIVITIES: &[(&str, &str)] = &[
  ("Alerts", "alerts"),
  ("Baro Ki'Teer", "voidTrader"),
  ("Fissures", "fissures"),
  ("Nightwave", "nightwave"),
  ("Events", "events"),
  ("Invasions", "invasions"),
  ("Arbitration", "arbitration"),
  ("Archon Hunt", "archonHunt"),
  ("Steel Path", "steelPath"),
  ("Sentient Outposts", "sentientOutposts"),
  ("Simaris", "simaris"),
  ("Construction Progress", "constructionProgress"),
  ("News", "news"),
  ("Market", "flashSales"),
  ("Sortie", "sortie"),
  ("Daily Deals", "dailyDeals"),
  ("Earth Cycle", "earthCycle"),
  ("Cetus Cycle", "cetusCycle"),
  ("Vallis Cycle", "vallisCycle"),
  ("Cambion Cycle", "cambionCycle"),
  ("Duviri Cycle", "duviriCycle"),
  ("Zariman Cycle", "zarimanCycle"),
];

const CATEGORIES: &[&str] = &[
  "arcanes",
  "arch-gun",
  "arch-melee",
  "archwing",
  "enemy",
  "fish",
  "gear",
  "glyphs",
  "melee",
  "misc",
  "mods",
  "node",
  "pets",
  "primary",
  "quests",
  "railjack",
  "relics",
  "resources",
  "secondary",
  "sentinels",
  "sentinelweapons",
  "sigils",
  "skins",
  "warframes",
];

/// A group of screens on the Activities tab. `title_key` is a translation key.
#[derive(Clone, Debug, PartialEq, uniffi::Record)]
pub struct ActivitySection {
  pub title_key: String,
  pub routes: Vec<Route>,
}

/// The Activities tab below Baro Ki'Teer, who leads it as a large card of its own. `cycles` is the one entry that is a screen of its
/// own instead of an endpoint.
const ACTIVITY_SECTIONS: &[(&str, &[&str])] = &[
  ("homeToday", &["fissures", "alerts", "sortie", "archonHunt", "steelPath", "invasions", "arbitration"]),
  ("activitiesWorld", &["cycles", "events", "news", "sentientOutposts", "constructionProgress"]),
  ("activitiesVendors", &["nightwave", "dailyDeals", "flashSales", "simaris"]),
];

const CYCLES: &[(&str, &str)] = &[
  ("Plains of Eidolon", "cetusCycle"),
  ("Orb Vallis", "vallisCycle"),
  ("Cambion Drift", "cambionCycle"),
  ("Zariman Ten Zero", "zarimanCycle"),
  ("Earth Forests", "earthCycle"),
  ("Duviri", "duviriCycle"),
];

/// Looks an activity route up by its endpoint; unknown endpoints get `fallback` as title.
#[uniffi::export]
pub fn activity_route(endpoint: String, fallback: String) -> Route {
  ACTIVITIES.iter().find(|(_, e)| *e == endpoint).map(|(t, e)| route(t, e)).unwrap_or(Route { title: fallback, endpoint })
}

/// The sections of the Activities tab, in display order.
#[uniffi::export]
pub fn activity_sections() -> Vec<ActivitySection> {
  ACTIVITY_SECTIONS
    .iter()
    .map(|(title_key, endpoints)| ActivitySection {
      title_key: (*title_key).into(),
      routes: endpoints
        .iter()
        .filter_map(|endpoint| {
          if *endpoint == "cycles" {
            Some(route("Cycles", "cycles"))
          } else {
            ACTIVITIES.iter().find(|(_, e)| e == endpoint).map(|(t, e)| route(t, e))
          }
        })
        .collect(),
    })
    .collect()
}

/// The six cycles of the Cycles screen.
#[uniffi::export]
pub fn cycle_routes() -> Vec<Route> {
  CYCLES.iter().map(|(t, e)| route(t, e)).collect()
}

/// Codex categories, sorted by title.
#[uniffi::export]
pub fn category_routes() -> Vec<Route> {
  let mut routes: Vec<Route> = CATEGORIES.iter().map(|c| Route { title: capitalized(&c.replace('-', " ")), endpoint: (*c).into() }).collect();
  routes.sort_by_key(|r| r.title.to_lowercase());
  routes
}

/// A group of categories on the Codex screen. `title_key` is a translation key.
#[derive(Clone, Debug, PartialEq, uniffi::Record)]
pub struct CodexSection {
  pub title_key: String,
  pub categories: Vec<Route>,
}

/// The Codex screen, in display order; every category is in exactly one section. `warframes` leads the first one: the apps
/// draw it as the large card on top.
const SECTIONS: &[(&str, &[&str])] = &[
  ("codexArsenal", &["warframes", "primary", "secondary", "melee"]),
  ("codexUpgrades", &["mods", "arcanes", "relics"]),
  ("codexCompanions", &["pets", "sentinels", "sentinelweapons", "archwing", "arch-gun", "arch-melee", "railjack"]),
  ("codexUniverse", &["enemy", "quests", "node", "resources", "fish"]),
  ("codexCollection", &["skins", "glyphs", "sigils", "gear", "misc"]),
];

#[uniffi::export]
pub fn codex_sections() -> Vec<CodexSection> {
  let routes = category_routes();
  SECTIONS
    .iter()
    .map(|(title_key, endpoints)| CodexSection {
      title_key: (*title_key).into(),
      categories: endpoints.iter().filter_map(|endpoint| routes.iter().find(|route| route.endpoint == *endpoint).cloned()).collect(),
    })
    .collect()
}

/// "arch gun" -> "Arch Gun" (every word starts upper case, the rest is lower case).
pub(crate) fn capitalized(text: &str) -> String {
  text
    .split(' ')
    .map(|word| {
      let mut chars = word.chars();
      chars.next().map(|first| first.to_uppercase().chain(chars.flat_map(char::to_lowercase)).collect::<String>()).unwrap_or_default()
    })
    .collect::<Vec<_>>()
    .join(" ")
}

#[cfg(test)]
mod tests {
  use super::*;

  #[test]
  fn activity_sections_hold_every_screen_once() {
    let endpoints: Vec<String> = activity_sections().into_iter().flat_map(|s| s.routes).map(|r| r.endpoint).collect();
    assert_eq!(endpoints.len(), ACTIVITY_SECTIONS.iter().map(|(_, list)| list.len()).sum::<usize>());
    let unique: std::collections::HashSet<_> = endpoints.iter().collect();
    assert_eq!(unique.len(), endpoints.len());
    assert!(!endpoints.contains(&"voidTrader".to_string()));
  }

  #[test]
  fn codex_sections_hold_every_category_once() {
    let mut endpoints: Vec<String> = codex_sections().into_iter().flat_map(|s| s.categories).map(|r| r.endpoint).collect();
    assert_eq!(endpoints[0], "warframes");
    endpoints.sort();
    let mut all = CATEGORIES.to_vec();
    all.sort();
    assert_eq!(endpoints, all);
  }

  #[test]
  fn categories_are_sorted_and_titled() {
    let routes = category_routes();
    assert_eq!(routes.len(), 24);
    assert!(routes.iter().any(|r| r.title == "Arch Gun" && r.endpoint == "arch-gun"));
    assert!(routes.windows(2).all(|w| w[0].title.to_lowercase() <= w[1].title.to_lowercase()));
  }
}
