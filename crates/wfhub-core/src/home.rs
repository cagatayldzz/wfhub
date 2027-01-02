use crate::routes::capitalized;
use crate::urls::news_picture;
use crate::{public_url, ActivityEntry, CoreError, Json, cycle_routes, expiry_unix, is_web_link, num_of, parse, parse_activity, str_of};

/// The answer of one `HomeRequest`; `body` is `None` when the request failed.
#[derive(Clone, Debug, uniffi::Record)]
pub struct HomeResponse {
  pub key: String,
  pub body: Option<String>,
  /// The answer is an old copy of the game state (`Answer.stale` of the clients' `WorldState`).
  pub stale: bool,
}

#[derive(Clone, Debug, uniffi::Record)]
pub struct NightwaveSummary {
  pub season: Option<i64>,
  pub expiry: Option<String>,
}

#[derive(Clone, Debug, uniffi::Record)]
pub struct TraderSummary {
  pub location: Option<String>,
  pub arrives: Option<String>,
  pub expiry: Option<String>,
}

#[derive(Clone, Debug, uniffi::Record)]
pub struct EventCard {
  pub title: String,
  pub node: String,
  /// 0...100
  pub progress: Option<f64>,
  pub expiry: Option<String>,
}

/// One mission of the Sortie or of the Archon Hunt.
#[derive(Clone, Debug, uniffi::Record)]
pub struct HomeStep {
  pub mission_type: String,
  pub node: String,
  /// Only the Sortie has one.
  pub modifier: Option<String>,
}

/// The Sortie or the Archon Hunt.
#[derive(Clone, Debug, uniffi::Record)]
pub struct HomeHunt {
  pub boss: String,
  pub faction: String,
  pub expiry: Option<String>,
  pub steps: Vec<HomeStep>,
  /// The Archon Shard of this week's Archon: crimson (Amar), amber (Nira) or azure (Boreal). `None` for the Sortie.
  pub shard: Option<String>,
}

/// What Teshin sells for Steel Essence this week.
#[derive(Clone, Debug, uniffi::Record)]
pub struct HomeHonor {
  pub reward: String,
  pub cost: i64,
  pub expiry: Option<String>,
}

/// This week's choices of the Duviri Circuit.
#[derive(Clone, Debug, uniffi::Record)]
pub struct HomeCircuit {
  pub warframes: Vec<String>,
  /// Steel Path: the weapons that can get an Incarnon Genesis adapter.
  pub weapons: Vec<String>,
}

#[derive(Clone, Debug, uniffi::Record)]
pub struct HomeFissure {
  pub tier: String,
  /// Steel Path.
  pub hard: bool,
  /// Void Storm (Railjack).
  pub storm: bool,
  pub expiry: Option<String>,
}

#[derive(Clone, Debug, uniffi::Record)]
pub struct TierCount {
  pub tier: String,
  pub count: u32,
}

/// One open world and what it is like now; the title is that of `cycle_routes`.
#[derive(Clone, Debug, uniffi::Record)]
pub struct HomeCycle {
  pub endpoint: String,
  pub title: String,
  /// Capitalised, translate it with `translate_data`.
  pub state: String,
  pub activation: Option<String>,
  pub expiry: Option<String>,
}

#[derive(Clone, Debug, uniffi::Record)]
pub struct NewsCard {
  pub title: String,
  pub image: Option<String>,
  pub date: Option<String>,
  pub link: Option<String>,
}

#[derive(Clone, Debug, uniffi::Record)]
pub struct HomeBanner {
  pub title: String,
  pub link: String,
  pub image: Option<String>,
}

/// Everything the Home screen shows. `failed` lists the keys that could not be loaded in the last refresh (the screen offers a retry).
/// `stale` lists the keys whose value is old, so the screen says so: the provider could only give an old copy of the game state, or the
/// refresh failed and [`merge_home`] kept the value of an earlier one (then the key is in `failed` too).
#[derive(Clone, Debug, Default, uniffi::Record)]
pub struct HomeState {
  pub nightwave: Option<NightwaveSummary>,
  pub trader: Option<TraderSummary>,
  pub events: Vec<EventCard>,
  pub alerts: Vec<ActivityEntry>,
  pub news: Vec<NewsCard>,
  pub banners: Vec<HomeBanner>,
  pub sortie: Option<HomeHunt>,
  pub archon_hunt: Option<HomeHunt>,
  pub steel_path: Option<HomeHonor>,
  pub circuit: Option<HomeCircuit>,
  pub fissures: Vec<HomeFissure>,
  /// In the order of `cycle_routes`.
  pub cycles: Vec<HomeCycle>,
  pub failed: Vec<String>,
  pub stale: Vec<String>,
}

fn owned(value: &Json, key: &str) -> Option<String> {
  str_of(value, key).map(str::to_string)
}

fn objects(body: &str) -> Result<Vec<Json>, CoreError> {
  match parse(body)? {
    Json::Array(items) => Ok(items),
    _ => Err(CoreError::Shape),
  }
}

fn object(body: &str) -> Result<Json, CoreError> {
  match parse(body)? {
    value @ Json::Object(_) => Ok(value),
    _ => Err(CoreError::Shape),
  }
}

fn event_progress(event: &Json) -> Option<f64> {
  if let (Some(current), Some(maximum)) = (event.get("currentScore").and_then(Json::as_f64), event.get("maximumScore").and_then(Json::as_f64))
    && maximum > 0.0
  {
    return Some((100.0 - current / maximum * 100.0).clamp(0.0, 100.0));
  }
  event.get("health").and_then(Json::as_f64).map(|health| health.clamp(0.0, 100.0))
}

fn texts(value: Option<&Json>) -> Vec<String> {
  value.and_then(Json::as_array).into_iter().flatten().filter_map(Json::as_str).map(str::to_string).collect()
}

/// An answer without a boss (the API's `{}` while nothing runs) is no hunt.
fn hunt(value: &Json) -> Option<HomeHunt> {
  let boss = owned(value, "boss")?;
  // The Sortie lists `variants`, the Archon Hunt `missions` (the first-party API repeats them as `variants`).
  let list = |key: &str| value.get(key).and_then(Json::as_array).filter(|list| !list.is_empty());
  let steps = list("missions")
    .or_else(|| list("variants"))
    .into_iter()
    .flatten()
    .map(|step| HomeStep {
      mission_type: owned(step, "missionType").or_else(|| owned(step, "type")).unwrap_or_else(|| "Mission".into()),
      node: owned(step, "node").unwrap_or_else(|| "–".into()),
      modifier: owned(step, "modifier"),
    })
    .collect();
  let shard =
    [("Amar", "crimson"), ("Boreal", "azure"), ("Nira", "amber")].iter().find(|(name, _)| boss.contains(name)).map(|(_, shard)| shard.to_string());
  Some(HomeHunt { faction: owned(value, "faction").unwrap_or_default(), expiry: owned(value, "expiry"), steps, shard, boss })
}

fn honor(value: &Json) -> Option<HomeHonor> {
  let reward = value.get("currentReward")?;
  Some(HomeHonor { reward: owned(reward, "name")?, cost: num_of(reward, "cost").map_or(0, |n| n as i64), expiry: owned(value, "expiry") })
}

fn circuit(value: &Json) -> Option<HomeCircuit> {
  let choices = value.get("choices")?.as_array()?;
  let of = |key: &str| texts(choices.iter().find(|c| str_of(c, "categoryKey") == Some(key)).and_then(|c| c.get("choices")));
  let circuit = HomeCircuit { warframes: of("EXC_NORMAL"), weapons: of("EXC_HARD") };
  (!circuit.warframes.is_empty() || !circuit.weapons.is_empty()).then_some(circuit)
}

fn fissure(value: &Json) -> HomeFissure {
  let flag = |key: &str| value.get(key).and_then(Json::as_bool) == Some(true);
  HomeFissure { tier: owned(value, "tier").unwrap_or_default(), hard: flag("isHard"), storm: flag("isStorm"), expiry: owned(value, "expiry") }
}

/// The open fissures of the normal star chart or of the Steel Path, counted by relic tier; every tier is listed, also an empty one.
/// Void Storms are counted in neither.
#[uniffi::export]
pub fn fissure_tally(fissures: Vec<HomeFissure>, hard: bool, now_unix: i64) -> Vec<TierCount> {
  let open: Vec<_> =
    fissures.iter().filter(|f| f.hard == hard && !f.storm && f.expiry.clone().and_then(expiry_unix).is_none_or(|end| end > now_unix)).collect();
  ["Lith", "Meso", "Neo", "Axi", "Requiem", "Omnia"]
    .iter()
    .map(|tier| TierCount { tier: (*tier).into(), count: open.iter().filter(|f| f.tier.eq_ignore_ascii_case(tier)).count() as u32 })
    .collect()
}

/// What a tile of the Activities tab says about its screen right now.
#[derive(Clone, Debug, PartialEq, uniffi::Record)]
pub struct ActivityStatus {
  /// How many are open; `None` for a screen that is not counted and while there is nothing.
  pub count: Option<u32>,
  /// A boss, a reward or a state; pass it through `translate_data`.
  pub detail: Option<String>,
  pub expiry: Option<String>,
}

/// The status of one screen of the Activities tab, from what `parse_home` read. `None` when there is nothing to say.
#[uniffi::export]
pub fn activity_status(home: HomeState, endpoint: String, now_unix: i64) -> Option<ActivityStatus> {
  let open = |expiry: &Option<String>| expiry.clone().and_then(expiry_unix).is_none_or(|end| end > now_unix);
  let counted = |count: usize| (count > 0).then_some(ActivityStatus { count: Some(count as u32), detail: None, expiry: None });
  let timed = |detail: Option<String>, expiry: Option<String>| {
    // What is over says nothing; the next refresh brings the new one.
    open(&expiry).then_some(ActivityStatus { count: None, detail, expiry })
  };
  match endpoint.as_str() {
    "fissures" => counted(home.fissures.iter().filter(|f| open(&f.expiry)).count()),
    "alerts" => counted(home.alerts.iter().filter(|a| open(&a.expiry)).count()),
    "events" => counted(home.events.iter().filter(|e| open(&e.expiry)).count()),
    "sortie" => home.sortie.and_then(|hunt| timed(Some(hunt.boss), hunt.expiry)),
    "archonHunt" => home.archon_hunt.and_then(|hunt| timed(Some(hunt.boss), hunt.expiry)),
    "steelPath" => home.steel_path.and_then(|honor| timed(Some(honor.reward), honor.expiry)),
    "nightwave" => home.nightwave.and_then(|wave| wave.expiry).and_then(|expiry| timed(None, Some(expiry))),
    // Counts down to the arrival, then to the departure. Without an end the visit is unknown.
    "voidTrader" => home.trader.filter(|t| t.expiry.is_some()).and_then(|trader| {
      let coming = trader.arrives.clone().and_then(expiry_unix).is_some_and(|start| start > now_unix);
      open(&trader.expiry).then(|| ActivityStatus { count: None, detail: trader.location, expiry: if coming { trader.arrives } else { trader.expiry } })
    }),
    // The Plains of Eidolon: the first of the Cycles screen.
    "cycles" => home.cycles.into_iter().next().and_then(|cycle| timed(Some(cycle.state), cycle.expiry)),
    _ => None,
  }
}

fn news_card(item: &Json, language: &str) -> NewsCard {
  let translations = item.get("translations");
  let translated = |code: &str| translations.and_then(|t| str_of(t, code));
  let title = translated(language).or_else(|| translated("en")).or_else(|| str_of(item, "message")).unwrap_or("News");
  NewsCard {
    title: title.to_string(),
    image: owned(item, "imageLink").map(|link| news_picture(&link).unwrap_or_else(|| public_url("sections/news.jpg".into()))),
    date: owned(item, "date"),
    link: owned(item, "link").filter(|l| is_web_link(l.clone())),
  }
}

fn banner(item: &Json, language: &str) -> Option<HomeBanner> {
  let title = owned(item, "title")?;
  let link = owned(item, "link")?.replace("{lang}", language);
  is_web_link(link.clone()).then(|| HomeBanner { title, link, image: owned(item, "imageLink") })
}

/// Reads the answers of `home_requests`. A key that is missing, failed or has an unexpected shape lands in `failed`.
#[uniffi::export]
pub fn parse_home(responses: Vec<HomeResponse>, language: String) -> HomeState {
  let mut state = HomeState::default();
  let cycles = cycle_routes();
  for key in PLATFORM_KEYS.iter().copied().chain(["banners"]) {
    let response = responses.iter().find(|r| r.key == key);
    let body = response.and_then(|r| r.body.as_deref());
    let read = body.map(|body| -> Result<(), CoreError> {
      match key {
        "nightwave" => {
          let value = object(body)?;
          state.nightwave = Some(NightwaveSummary { season: num_of(&value, "season").map(|s| s as i64), expiry: owned(&value, "expiry") });
        }
        "voidTrader" => {
          let value = object(body)?;
          state.trader =
            Some(TraderSummary { location: owned(&value, "location"), arrives: owned(&value, "activation"), expiry: owned(&value, "expiry") });
        }
        "events" => {
          state.events = objects(body)?
            .iter()
            .map(|event| EventCard {
              title: owned(event, "description").unwrap_or_else(|| "Event".into()),
              node: owned(event, "node").or_else(|| owned(event, "victimNode")).unwrap_or_else(|| "–".into()),
              progress: event_progress(event),
              expiry: owned(event, "expiry"),
            })
            .collect()
        }
        "alerts" => state.alerts = parse_activity(key.to_string(), body.to_string())?.entries,
        "sortie" => state.sortie = hunt(&object(body)?),
        "archonHunt" => state.archon_hunt = hunt(&object(body)?),
        "steelPath" => state.steel_path = honor(&object(body)?),
        "fissures" => state.fissures = objects(body)?.iter().map(fissure).collect(),
        "news" => {
          let mut items = objects(body)?;
          items.sort_by(|a, b| str_of(b, "date").unwrap_or("").cmp(str_of(a, "date").unwrap_or("")));
          state.news = items.iter().take(6).map(|item| news_card(item, &language)).collect();
        }
        "banners" => state.banners = objects(body)?.iter().filter_map(|item| banner(item, &language)).collect(),
        _ => {
          let value = object(body)?;
          let route = cycles.iter().find(|route| route.endpoint == key).ok_or(CoreError::Shape)?;
          if key == "duviriCycle" {
            state.circuit = circuit(&value);
          }
          state.cycles.push(HomeCycle {
            endpoint: key.to_string(),
            title: route.title.clone(),
            state: capitalized(str_of(&value, "state").ok_or(CoreError::Shape)?),
            activation: owned(&value, "activation"),
            expiry: owned(&value, "expiry"),
          });
        }
      }
      Ok(())
    });
    if !matches!(read, Some(Ok(()))) {
      state.failed.push(key.to_string());
    } else if response.is_some_and(|r| r.stale) {
      state.stale.push(key.to_string());
    }
  }
  state
}

/// The keys whose answer depends on the platform (the site's banners do not).
pub(crate) const PLATFORM_KEYS: [&str; 15] = [
  "nightwave",
  "voidTrader",
  "events",
  "alerts",
  "news",
  "sortie",
  "archonHunt",
  "steelPath",
  "fissures",
  "cetusCycle",
  "vallisCycle",
  "cambionCycle",
  "zarimanCycle",
  "earthCycle",
  "duviriCycle",
];

/// Puts the result of a refresh over what the screen shows, section by section. A section that failed keeps the value of the earlier
/// refresh (and is listed in `stale`) instead of disappearing; a section that succeeded replaces it, even when it is empty (nothing is
/// running right now is an answer); and nothing of another platform is kept: after a platform change only the new refresh counts.
#[uniffi::export]
pub fn merge_home(previous: HomeState, refreshed: HomeState, previous_platform: String, platform: String) -> HomeState {
  let mut merged = refreshed.clone();
  for key in &refreshed.failed {
    let platform_bound = PLATFORM_KEYS.contains(&key.as_str());
    if platform_bound && previous_platform != platform {
      continue;
    }
    let kept = match key.as_str() {
      "nightwave" => previous.nightwave.clone().map(|value| merged.nightwave = Some(value)).is_some(),
      "voidTrader" => previous.trader.clone().map(|value| merged.trader = Some(value)).is_some(),
      "events" => keep(&previous.events, &mut merged.events),
      "alerts" => keep(&previous.alerts, &mut merged.alerts),
      "news" => keep(&previous.news, &mut merged.news),
      "banners" => keep(&previous.banners, &mut merged.banners),
      "sortie" => previous.sortie.clone().map(|value| merged.sortie = Some(value)).is_some(),
      "archonHunt" => previous.archon_hunt.clone().map(|value| merged.archon_hunt = Some(value)).is_some(),
      "steelPath" => previous.steel_path.clone().map(|value| merged.steel_path = Some(value)).is_some(),
      "fissures" => keep(&previous.fissures, &mut merged.fissures),
      endpoint => {
        if endpoint == "duviriCycle" {
          merged.circuit = previous.circuit.clone();
        }
        previous.cycles.iter().find(|cycle| cycle.endpoint == endpoint).cloned().map(|value| merged.cycles.push(value)).is_some()
      }
    };
    if kept {
      merged.stale.push(key.clone());
    }
  }
  let order = cycle_routes();
  merged.cycles.sort_by_key(|cycle| order.iter().position(|route| route.endpoint == cycle.endpoint));
  merged
}

/// Copies `from` into `to` when there is something to keep.
fn keep<T: Clone>(from: &[T], to: &mut Vec<T>) -> bool {
  if from.is_empty() {
    return false;
  }
  *to = from.to_vec();
  true
}

#[cfg(test)]
mod tests {
  use super::*;

  fn response(key: &str, body: &str) -> HomeResponse {
    HomeResponse { key: key.into(), body: Some(body.into()), stale: false }
  }

  #[test]
  fn reads_home() {
    let state = parse_home(
      vec![
        response("nightwave", r#"{"season":4,"expiry":"2030-01-01T00:00:00.000Z"}"#),
        response("events", r#"[{"description":"Op","currentScore":25,"maximumScore":100,"victimNode":"Mars"}]"#),
        response("alerts", r#"[{"tag":"LotusGift","mission":{"node":"X","reward":{"countedItems":[{"count":3,"type":"Credits"}]}}}]"#),
        response("news", r#"[{"date":"2024","message":"old"},{"date":"2025","message":"new","translations":{"tr":"yeni"},"link":"javascript:1"}]"#),
        response("banners", r#"[{"title":"Site","link":"https://x.y/{lang}/"},{"title":"Bad","link":"ftp://x"}]"#),
        HomeResponse { key: "voidTrader".into(), body: None, stale: false },
      ],
      "tr".into(),
    );
    assert_eq!(state.nightwave.unwrap().season, Some(4));
    assert_eq!(state.events[0].progress, Some(75.0));
    assert_eq!(state.events[0].node, "Mars");
    assert_eq!(state.alerts[0].alert.as_ref().unwrap().variant, "gift");
    assert_eq!(state.news[0].title, "yeni");
    assert_eq!(state.news[0].link, None);
    assert_eq!(state.banners.len(), 1);
    assert_eq!(state.banners[0].link, "https://x.y/tr/");
    assert!(state.failed.contains(&"voidTrader".to_string()) && !state.failed.contains(&"news".to_string()));
  }

  #[test]
  fn tells_the_status_of_an_activity() {
    let state = parse_home(
      vec![
        response("fissures", r#"[{"tier":"Lith","expiry":"2030-01-01T00:00:00Z"},{"tier":"Axi","expiry":"2000-01-01T00:00:00Z"}]"#),
        response("sortie", r#"{"boss":"Phorid","expiry":"2000-01-01T00:00:00Z"}"#),
        response("cetusCycle", r#"{"state":"day","expiry":"2030-01-01T00:00:00Z"}"#),
      ],
      "en".into(),
    );
    let status = |endpoint: &str| activity_status(state.clone(), endpoint.into(), 1_700_000_000);
    assert_eq!(status("fissures").unwrap().count, Some(1));
    assert_eq!(status("cycles").unwrap().detail.as_deref(), Some("Day"));
    assert_eq!(status("sortie"), None);
    assert_eq!(status("alerts"), None);
    assert_eq!(status("voidTrader"), None);
  }

  #[test]
  fn counts_down_to_baro_and_then_to_the_departure() {
    let body = r#"{"location":"Orcus Relay","activation":"2027-01-08T13:00:00Z","expiry":"2027-01-10T13:00:00Z"}"#;
    let state = parse_home(vec![response("voidTrader", body)], "en".into());
    let status = |now: &str| activity_status(state.clone(), "voidTrader".into(), expiry_unix(now.into()).unwrap());
    let coming = status("2027-01-02T00:00:00Z").unwrap();
    assert_eq!((coming.detail.as_deref(), coming.expiry.as_deref()), (Some("Orcus Relay"), Some("2027-01-08T13:00:00Z")));
    assert_eq!(status("2027-01-09T00:00:00Z").unwrap().expiry.as_deref(), Some("2027-01-10T13:00:00Z"));
    assert_eq!(status("2027-01-11T00:00:00Z"), None);
  }

  #[test]
  fn reads_the_weekly_and_world_sections() {
    let state = parse_home(
      vec![
        response("sortie", r#"{"boss":"Phorid","faction":"Infestation","variants":[{"missionType":"Rescue","node":"A","modifier":"M"}]}"#),
        response("archonHunt", r#"{"boss":"Archon Nira","variants":[],"missions":[{"type":"Rescue","node":"B"}]}"#),
        response("steelPath", r#"{"currentReward":{"name":"Umbra Forma Blueprint","cost":150}}"#),
        response(
          "fissures",
          r#"[{"tier":"Lith","expiry":"2030-01-01T00:00:00Z"},{"tier":"Lith","isHard":true},{"tier":"Axi","isStorm":true},
              {"tier":"Axi","expiry":"2000-01-01T00:00:00Z"}]"#,
        ),
        response(
          "duviriCycle",
          r#"{"state":"sorrow","choices":[{"categoryKey":"EXC_NORMAL","choices":["Nekros"]},{"categoryKey":"EXC_HARD","choices":["Stug"]}]}"#,
        ),
        response("cetusCycle", r#"{"state":"day","expiry":"2030-01-01T00:00:00Z"}"#),
      ],
      "en".into(),
    );
    assert_eq!(state.sortie.unwrap().steps[0].modifier.as_deref(), Some("M"));
    let archon = state.archon_hunt.unwrap();
    assert_eq!((archon.shard.as_deref(), archon.steps[0].mission_type.as_str()), (Some("amber"), "Rescue"));
    assert_eq!(state.steel_path.unwrap().cost, 150);
    assert_eq!(state.circuit.unwrap().weapons, ["Stug"]);
    let normal: Vec<u32> = fissure_tally(state.fissures.clone(), false, 1_800_000_000).iter().map(|t| t.count).collect();
    assert_eq!(normal, [1, 0, 0, 0, 0, 0]);
    assert_eq!(fissure_tally(state.fissures, true, 1_800_000_000)[0].count, 1);
    // In the order of the Cycles screen, whatever order the answers came in.
    assert_eq!(state.cycles.iter().map(|c| c.state.as_str()).collect::<Vec<_>>(), ["Day", "Sorrow"]);
  }

  #[test]
  fn a_failed_cycle_keeps_its_place() {
    let cycle = |key: &str, state: &str| response(key, &format!(r#"{{"state":"{state}"}}"#));
    let first = parse_home(vec![cycle("cetusCycle", "day"), cycle("vallisCycle", "cold")], "en".into());
    let second = parse_home(vec![cycle("vallisCycle", "warm")], "en".into());
    let merged = merge_home(first, second, "pc".into(), "pc".into());
    assert_eq!(merged.cycles.iter().map(|c| c.state.as_str()).collect::<Vec<_>>(), ["Day", "Warm"]);
  }

  /// A readable, unremarkable answer of each section the merge tests do not look at.
  fn quiet(key: &str) -> HomeResponse {
    let body = match key {
      "events" | "alerts" | "news" | "banners" | "fissures" => "[]",
      "nightwave" | "voidTrader" => r#"{"season":9}"#,
      key if key.ends_with("Cycle") => r#"{"state":"day"}"#,
      _ => "{}",
    };
    response(key, body)
  }

  fn keys() -> impl Iterator<Item = &'static str> {
    PLATFORM_KEYS.iter().copied().chain(["banners"])
  }

  fn loaded(platform_marker: &str) -> HomeState {
    let responses = keys().map(|key| match key {
      "nightwave" => response(key, &format!(r#"{{"season":{platform_marker},"expiry":"2030-01-01T00:00:00.000Z"}}"#)),
      "voidTrader" => response(key, r#"{"location":"Kronia Relay","expiry":"2030-01-01T00:00:00.000Z"}"#),
      "events" => response(key, r#"[{"description":"Op","node":"Mars"}]"#),
      "alerts" => response(key, r#"[{"mission":{"node":"X","reward":{"items":["Forma"]}}}]"#),
      "news" => response(key, r#"[{"date":"2025","message":"new"}]"#),
      "banners" => response(key, r#"[{"title":"Site","link":"https://x.y/"}]"#),
      _ => quiet(key),
    });
    parse_home(responses.collect(), "en".into())
  }

  fn failing(failed: &[&str], empty: &[&str]) -> HomeState {
    let responses = keys().map(|key| {
      if failed.contains(&key) {
        HomeResponse { key: key.into(), body: None, stale: false }
      } else if empty.contains(&key) {
        response(key, if matches!(key, "nightwave" | "voidTrader") { "{}" } else { "[]" })
      } else {
        quiet(key)
      }
    });
    parse_home(responses.collect(), "en".into())
  }

  #[test]
  fn an_old_copy_from_the_provider_is_labelled() {
    let mut old = response("events", r#"[{"description":"Op","node":"Mars"}]"#);
    old.stale = true;
    let mut broken = response("alerts", "not JSON");
    broken.stale = true;
    let answered = ["events", "alerts", "banners", "nightwave", "voidTrader"];
    let mut responses = vec![old, broken];
    responses.extend(keys().filter(|key| !answered.contains(key)).map(quiet));
    let state = parse_home(responses, "en".into());
    assert_eq!(state.stale, ["events"], "only a value that is shown can be old");
    // The label survives the merge, next to the values of earlier refreshes that are kept.
    let merged = merge_home(loaded("4"), state, "pc".into(), "pc".into());
    let mut stale = merged.stale.clone();
    stale.sort();
    assert_eq!(stale, ["alerts", "banners", "events", "nightwave", "voidTrader"]);
    assert!(!merged.failed.contains(&"events".to_string()), "old is not failed");
  }

  #[test]
  fn a_failed_section_keeps_its_value_and_says_so() {
    let first = loaded("4");
    assert!(first.failed.is_empty() && first.stale.is_empty());
    let merged = merge_home(first.clone(), failing(&["events", "nightwave"], &[]), "pc".into(), "pc".into());
    assert_eq!(merged.events.len(), 1, "events keep the last good value");
    assert_eq!(merged.nightwave.as_ref().unwrap().season, Some(4));
    let mut stale = merged.stale.clone();
    stale.sort();
    assert_eq!(stale, ["events", "nightwave"]);
    assert_eq!(merged.failed.len(), 2, "the screen still offers a retry");
    // The sections that did refresh are the new ones.
    assert_eq!(merged.trader.as_ref().unwrap().location, None);
    assert!(merged.alerts.is_empty());
  }

  #[test]
  fn an_empty_success_clears_and_is_not_stale() {
    let merged = merge_home(loaded("4"), failing(&[], &["events", "alerts", "news", "banners", "voidTrader"]), "pc".into(), "pc".into());
    assert!(merged.events.is_empty() && merged.alerts.is_empty() && merged.news.is_empty() && merged.banners.is_empty());
    assert!(merged.failed.is_empty() && merged.stale.is_empty());
  }

  #[test]
  fn nothing_of_another_platform_is_kept() {
    let merged =
      merge_home(loaded("4"), failing(&["events", "alerts", "nightwave", "voidTrader", "news", "banners"], &[]), "pc".into(), "xb1".into());
    assert!(merged.events.is_empty() && merged.alerts.is_empty() && merged.news.is_empty());
    assert!(merged.nightwave.is_none() && merged.trader.is_none());
    // The banners come from the site and do not depend on the platform.
    assert_eq!(merged.banners.len(), 1);
    assert_eq!(merged.stale, ["banners"]);
    assert_eq!(merged.failed.len(), 6);
  }

  #[test]
  fn a_section_that_never_loaded_is_not_stale() {
    let merged = merge_home(HomeState::default(), failing(&["events"], &[]), "pc".into(), "pc".into());
    assert!(merged.events.is_empty() && merged.stale.is_empty());
    assert_eq!(merged.failed, ["events"]);
    // A kept value survives a second failed refresh.
    let first = merge_home(loaded("4"), failing(&["events"], &[]), "pc".into(), "pc".into());
    let second = merge_home(first, failing(&["events"], &[]), "pc".into(), "pc".into());
    assert_eq!(second.events.len(), 1);
    assert_eq!(second.stale, ["events"]);
    // And a later success replaces it and clears the mark.
    let third = merge_home(second, loaded("5"), "pc".into(), "pc".into());
    assert!(third.stale.is_empty() && third.failed.is_empty());
    assert_eq!(third.nightwave.unwrap().season, Some(5));
  }
}
