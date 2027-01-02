//! The first-party WorldState API against what the apps expect.
//!
//! The API (`apps/wfhub-api`) parses the game's raw state, which is recorded for every platform in `tests/fixtures`. Here the answers
//! of every section for every platform are fed to the readers the apps use (`parse_activity`, `parse_cycle`, `parse_home`): if the API
//! changes a shape the apps rely on, this fails. Moving the apps to the first-party provider (`WorldStateProvider::WfHub`) is only done
//! while these tests pass: CI runs them on every change (`bun run test`).

use serde_json::Value;
use std::fs;
use std::path::PathBuf;
use wfhub_api::worldstate::{Names, PLATFORMS, SECTIONS, parse_section, shards_needed};
use wfhub_core::{
  FIRST_PARTY_SECTIONS, FIRST_PARTY_UNSUPPORTED, HomeResponse, activity_route, activity_sections, cycle_routes, first_party_supports, parse_activity, parse_nightwave,
  parse_cycle, parse_home,
};

fn api() -> PathBuf {
  PathBuf::from(env!("CARGO_MANIFEST_DIR")).join("../../apps/wfhub-api")
}

fn raw(platform: &str) -> Value {
  let path = api().join(format!("tests/fixtures/worldstate-{platform}.json"));
  serde_json::from_str(&fs::read_to_string(&path).unwrap_or_else(|error| panic!("{}: {error}", path.display()))).unwrap()
}

fn names_for(raw: &Value) -> Names {
  let data = api().join("data/worldstate");
  let tables = fs::read_to_string(data.join("tables.json")).unwrap();
  let shards: Vec<String> = shards_needed(raw).iter().map(|shard| fs::read_to_string(data.join(format!("names/{shard}.json"))).unwrap()).collect();
  Names::new(&tables, &shards).unwrap()
}

/// The answer of one section of the first-party API, as text, for a platform's fixture.
fn answer(raw: &Value, names: &Names, section: &str) -> String {
  let now = raw["Time"].as_i64().unwrap() * 1000;
  parse_section(raw, section, now, names).unwrap_or_else(|| panic!("{section}")).to_string()
}

const CYCLES: [&str; 6] = ["cetusCycle", "vallisCycle", "cambionCycle", "zarimanCycle", "earthCycle", "duviriCycle"];

#[test]
fn the_supported_sections_are_the_ones_the_api_serves() {
  // Every section of the API is in one of the two lists, and the apps list nothing the API does not have.
  for section in SECTIONS {
    assert!(FIRST_PARTY_SECTIONS.contains(&section) != FIRST_PARTY_UNSUPPORTED.contains(&section), "{section}");
  }
  assert_eq!(FIRST_PARTY_SECTIONS.len() + FIRST_PARTY_UNSUPPORTED.len(), SECTIONS.len());
  for section in FIRST_PARTY_SECTIONS.iter().chain(FIRST_PARTY_UNSUPPORTED) {
    assert!(SECTIONS.contains(section), "{section} is not served by the API");
  }
  for route in activity_sections()
    .into_iter()
    .flat_map(|section| section.routes)
    .chain([activity_route("voidTrader".into(), String::new())])
    .chain(cycle_routes())
    .filter(|route| route.endpoint != "cycles")
  {
    assert!(SECTIONS.contains(&route.endpoint.as_str()), "the apps show {} but the API has no such section", route.endpoint);
  }
}

#[test]
fn every_section_of_every_platform_is_readable_by_the_apps() {
  assert_eq!(PLATFORMS.len(), 4);
  for platform in PLATFORMS {
    let raw = raw(platform);
    let names = names_for(&raw);
    for section in SECTIONS {
      let body = answer(&raw, &names, section);
      let context = format!("{platform}/{section}");
      if CYCLES.contains(&section) {
        let cycle = parse_cycle(body).unwrap_or_else(|error| panic!("{context}: {error}"));
        assert_ne!(cycle.state, "–", "{context}: no state");
        assert!(cycle.expiry.is_some_and(|expiry| expiry.ends_with('Z')), "{context}: no expiry");
      } else {
        let page = parse_activity(section.to_string(), body).unwrap_or_else(|error| panic!("{context}: {error}"));
        assert!(page.entries.iter().all(|entry| !entry.title.is_empty()), "{context}: an entry without a title");
      }
    }
  }
}

#[test]
fn sections_have_the_content_the_screens_need() {
  for platform in PLATFORMS {
    let raw = raw(platform);
    let names = names_for(&raw);
    let page = |section: &str| parse_activity(section.to_string(), answer(&raw, &names, section)).unwrap();
    let context = |what: &str| format!("{platform}: {what}");

    assert!(!page("fissures").entries.is_empty(), "{}", context("fissures"));
    assert_eq!(page("fissures").tiers.len(), 7);
    assert!(page("news").entries.windows(2).all(|pair| pair[0].title.len() + pair[1].title.len() > 0), "{}", context("news"));
    let wave = parse_nightwave(answer(&raw, &names, "nightwave"), String::new(), raw["Time"].as_i64().unwrap()).unwrap();
    assert!(wave.season.is_some() && wave.expiry.is_some() && !wave.challenges.is_empty(), "{}", context("nightwave"));
    assert_eq!(page("constructionProgress").progress.len(), 2, "{}", context("construction"));
    for section in ["sortie", "archonHunt", "voidTrader", "steelPath", "simaris", "sentientOutposts"] {
      assert_eq!(page(section).entries.len(), 1, "{}", context(section));
    }
  }
}

#[test]
fn the_home_screen_reads_the_first_party_answers() {
  for platform in PLATFORMS {
    let raw = raw(platform);
    let names = names_for(&raw);
    let responses: Vec<HomeResponse> = ["nightwave", "voidTrader", "events", "alerts", "news", "sortie", "archonHunt", "steelPath", "fissures"]
      .iter()
      .chain(CYCLES.iter())
      .map(|key| HomeResponse { key: (*key).into(), body: Some(answer(&raw, &names, key)), stale: false })
      .chain([HomeResponse { key: "banners".into(), body: Some("[]".into()), stale: false }])
      .collect();
    let home = parse_home(responses, "en".into());
    assert!(home.failed.is_empty(), "{platform}: {:?}", home.failed);
    assert!(home.nightwave.is_some_and(|nightwave| nightwave.season.is_some()), "{platform}");
    assert!(home.trader.is_some(), "{platform}");
    assert!(!home.news.is_empty(), "{platform}");
    assert!(home.sortie.is_some_and(|sortie| sortie.steps.len() == 3), "{platform}");
    assert!(home.archon_hunt.is_some_and(|hunt| hunt.steps.len() == 3 && hunt.shard.is_some()), "{platform}");
    assert!(home.steel_path.is_some() && home.circuit.is_some() && !home.fissures.is_empty(), "{platform}");
    assert_eq!(home.cycles.len(), 6, "{platform}");
  }
}

#[test]
fn arbitration_is_not_something_the_api_can_tell() {
  // The API only has the "unknown" placeholder (the schedule is not in the game's state), so the apps keep asking the legacy provider.
  assert!(!first_party_supports("arbitration".into()));
  for platform in PLATFORMS {
    let raw = raw(platform);
    let names = names_for(&raw);
    let body: Value = serde_json::from_str(&answer(&raw, &names, "arbitration")).unwrap();
    assert_eq!(body["type"], "Unknown");
    assert_eq!(body["active"], false);
    // It is still a readable answer, so nothing breaks should a client ask for it.
    assert!(parse_activity("arbitration".into(), body.to_string()).is_ok());
  }
}

#[test]
fn the_wrong_shape_is_refused_not_guessed() {
  // A cycle the API cannot compute (no anchor) answers a 503 (a `null` section in the whole-state answer), never a made-up phase: the apps see a failure.
  assert!(parse_cycle("null".into()).is_err());
  assert!(parse_activity("cetusCycle".into(), "null".into()).is_err());
}
