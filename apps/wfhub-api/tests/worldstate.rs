//! The worldState parser on real states of every platform (`tests/fixtures`) and the name files of `data/worldstate`.

use serde_json::Value;
use std::fs;
use std::path::PathBuf;
use wfhub_api::worldstate::{
  Names, PLATFORMS, SECTIONS, SHARDS, collect_paths, eta, humanize, iso, ms, normalize, parse_all, parse_section, platform, shard_of, shards_needed,
};

fn api() -> PathBuf {
  PathBuf::from(env!("CARGO_MANIFEST_DIR"))
}

fn raw(platform: &str) -> Value {
  let path = api().join(format!("tests/fixtures/worldstate-{platform}.json"));
  serde_json::from_str(&fs::read_to_string(&path).unwrap_or_else(|error| panic!("{}: {error}", path.display()))).unwrap()
}

/// The names a state needs, loaded the way the Worker does.
fn names_for(raw: &Value) -> Names {
  let data = api().join("data/worldstate");
  let tables = fs::read_to_string(data.join("tables.json")).unwrap();
  let shards: Vec<String> = shards_needed(raw).iter().map(|shard| fs::read_to_string(data.join(format!("names/{shard}.json"))).unwrap()).collect();
  Names::new(&tables, &shards).unwrap()
}

fn now(raw: &Value) -> i64 {
  raw["Time"].as_i64().unwrap() * 1000
}

#[test]
fn platforms_and_aliases() {
  assert_eq!(PLATFORMS.len(), 4);
  assert_eq!(platform("ps5"), Some("ps4"));
  assert_eq!(platform("mob"), Some("pc"));
  assert_eq!(platform("pc"), Some("pc"));
  assert!(platform("../x").is_none());
  assert!(platform("PC").is_none());
}

#[test]
fn time_helpers() {
  assert_eq!(iso(1_794_730_453_000), "2026-11-15T08:14:13.000Z");
  assert_eq!(iso(0), "1970-01-01T00:00:00.000Z");
  assert_eq!(eta(3_725_000), "1h 2m 5s");
  assert_eq!(eta(-61_000), "-1m 1s");
  assert_eq!(ms(&serde_json::json!({"$date": {"$numberLong": "1794675600000"}})), Some(1_794_675_600_000));
  assert_eq!(humanize("/Lotus/Upgrades/Mods/WeaponRecoilModExpert"), "Weapon Recoil Mod Expert");
  assert_eq!(normalize("/Lotus/StoreItems/Upgrades/Mods/X"), "/lotus/upgrades/mods/x");
  assert!(shard_of("/lotus/x") < SHARDS);
}

#[test]
fn every_platform_parses_every_section() {
  for platform in PLATFORMS {
    let raw = raw(platform);
    let names = names_for(&raw);
    let now = now(&raw);
    for section in SECTIONS {
      let value = parse_section(&raw, section, now, &names).unwrap_or_else(|| panic!("{platform}/{section}"));
      assert!(!value.is_null(), "{platform}/{section}");
    }
    assert!(parse_section(&raw, "nope", now, &names).is_none());
    let all = parse_all(&raw, now, &names);
    assert_eq!(all.as_object().unwrap().len(), SECTIONS.len() + 2);
    assert!(all["timestamp"].as_str().unwrap().ends_with('Z'));
    assert!(!all["buildLabel"].as_str().unwrap().is_empty());
  }
}

#[test]
fn names_are_resolved() {
  let raw = raw("pc");
  let names = names_for(&raw);
  let now = now(&raw);

  let fissures = parse_section(&raw, "fissures", now, &names).unwrap();
  let fissures = fissures.as_array().unwrap();
  assert!(!fissures.is_empty());
  for fissure in fissures {
    assert!(!fissure["node"].as_str().unwrap().starts_with("SolNode"), "{fissure}");
    assert!(["Lith", "Meso", "Neo", "Axi", "Requiem", "Omnia"].contains(&fissure["tier"].as_str().unwrap()), "{fissure}");
    assert!(fissure["expiry"].as_str().unwrap().ends_with('Z'));
  }

  let sortie = parse_section(&raw, "sortie", now, &names).unwrap();
  assert_eq!(sortie["boss"], "Jackal");
  assert_eq!(sortie["variants"].as_array().unwrap().len(), 3);
  assert!(!sortie["variants"][0]["modifier"].as_str().unwrap().starts_with("SORTIE"));

  let baro = parse_section(&raw, "voidTrader", now, &names).unwrap();
  assert_eq!(baro["character"], "Baro Ki'Teer");
  assert!(baro["inventory"].as_array().unwrap().iter().all(|item| !item["item"].as_str().unwrap().starts_with("/Lotus")));

  let nightwave = parse_section(&raw, "nightwave", now, &names).unwrap();
  assert!(nightwave["activeChallenges"].as_array().unwrap().iter().all(|c| !c["title"].as_str().unwrap().is_empty()));

  let construction = parse_section(&raw, "constructionProgress", now, &names).unwrap();
  assert_eq!(construction["fomorianProgress"], "26.63");
}

#[test]
fn cycles_are_consistent() {
  let raw = raw("pc");
  let names = names_for(&raw);
  let now = now(&raw);
  let cycle = |name: &str| parse_section(&raw, name, now, &names).unwrap();
  let (cetus, cambion) = (cycle("cetusCycle"), cycle("cambionCycle"));
  assert_eq!(cetus["expiry"], cambion["expiry"]);
  assert_eq!(cetus["isDay"].as_bool().unwrap(), cambion["state"] == "fass");
  for name in ["cetusCycle", "cambionCycle", "vallisCycle", "earthCycle", "zarimanCycle", "duviriCycle"] {
    let value = cycle(name);
    assert!(value["state"].is_string(), "{name}");
    assert!(value.get("expired").is_none() && value.get("eta").is_none() && value.get("timeLeft").is_none(), "{name}");
  }
  let earth = cycle("earthCycle");
  assert!(["day", "night"].contains(&earth["state"].as_str().unwrap()));
}

#[test]
fn collected_paths_cover_the_shards() {
  let raw = raw("pc");
  assert!(collect_paths(&raw).len() > 100);
  assert!(shards_needed(&raw).iter().all(|shard| *shard < SHARDS));
}

#[test]
fn name_files_are_complete() {
  let data = api().join("data/worldstate");
  let tables: Value = serde_json::from_str(&fs::read_to_string(data.join("tables.json")).unwrap()).unwrap();
  for table in ["solNodes", "missionTypes", "factionsData", "fissureModifiers", "sortieData", "syndicatesData", "upgradeTypes", "steelPath"] {
    assert!(!tables[table].is_null(), "{table}");
  }
  for shard in 0..SHARDS {
    let names: Value = serde_json::from_str(&fs::read_to_string(data.join(format!("names/{shard}.json"))).unwrap()).unwrap();
    for key in names.as_object().unwrap().keys() {
      assert_eq!(shard_of(key.strip_suffix("|desc").unwrap_or(key)), shard, "{key}");
    }
  }
}

#[test]
fn status_comparison_finds_what_differs() {
  use wfhub_api::status::{differences, parse_iso};
  assert_eq!(parse_iso("2026-11-23T10:35:13.000Z"), Some(1_795_430_113));
  let now = 1_795_430_113;
  let mine = serde_json::json!({
    "timestamp": "2026-11-23T10:35:13.000Z",
    "news": [{ "id": "a" }, { "id": "b" }], "events": [], "alerts": [{ "id": "x", "expiry": "2026-11-23T10:36:00.000Z" }],
    "sortie": { "id": "s1" }, "archonHunt": { "id": "h" }, "voidTrader": { "id": "v" }, "nightwave": { "id": "n" },
    "invasions": [{ "id": "i1" }], "fissures": [{ "id": "f1" }],
  });
  assert!(differences(&mine, &mine, now).is_empty());
  let mut theirs = mine.clone();
  // An alert that ends right now is not held against either side.
  theirs["alerts"] = serde_json::json!([]);
  assert!(differences(&mine, &theirs, now).is_empty());
  theirs["news"] = serde_json::json!([{ "id": "a" }]);
  theirs["sortie"] = serde_json::json!({ "id": "s2" });
  theirs["fissures"] = serde_json::Value::Null;
  let found = differences(&mine, &theirs, now);
  assert_eq!(
    found,
    [
      "news: 1 only in WFHub, 0 only in Warframe Status",
      "sortie: 1 only in WFHub, 1 only in Warframe Status",
      "fissures: missing in Warframe Status"
    ]
  );
  theirs["timestamp"] = serde_json::json!("2026-11-23T09:00:00.000Z");
  assert_eq!(differences(&mine, &theirs, now), ["timestamp: 95 min apart, Warframe Status is behind"]);
  assert!(!wfhub_api::status::clocks_agree(&mine, &theirs));
  assert!(wfhub_api::status::clocks_agree(&mine, &mine));
}

#[test]
fn status_comparison_ignores_what_just_ended_or_just_came_out() {
  use wfhub_api::status::differences;
  let now = 1_795_430_113; // 2026-11-23T10:35:13Z
  let mine = serde_json::json!({
    "timestamp": "2026-11-23T10:35:13.000Z", "news": [], "events": [], "alerts": [], "sortie": {}, "archonHunt": {}, "voidTrader": {},
    "nightwave": {}, "invasions": [], "fissures": [],
  });
  let mut theirs = mine.clone();
  // A fissure that ended 12 minutes ago (api.warframestat.us keeps it a while) and a news item from 5 minutes ago.
  theirs["fissures"] = serde_json::json!([{ "id": "old", "expiry": "2026-11-23T10:23:00.000Z" }]);
  theirs["news"] = serde_json::json!([{ "id": "new", "date": "2026-11-23T10:30:00.000Z" }]);
  assert!(differences(&mine, &theirs, now).is_empty());
  // The same news a day later is held against the side that lacks it.
  theirs["news"] = serde_json::json!([{ "id": "new", "date": "2026-11-22T10:30:00.000Z" }]);
  assert_eq!(differences(&mine, &theirs, now), ["news: 0 only in WFHub, 1 only in Warframe Status"]);
}

#[test]
fn status_comparison_ignores_how_the_two_write_the_same_thing() {
  use wfhub_api::status::{COMPARED, differences};
  let now = 1_795_430_113;
  let state = |nightwave: &str, invasions: serde_json::Value| {
    let mut state = serde_json::json!({ "timestamp": "2026-11-23T10:35:13.000Z" });
    for name in COMPARED {
      state[name] = serde_json::json!([]);
    }
    state["nightwave"] = serde_json::json!({ "id": nightwave, "activation": "2026-08-12T15:30:00.000Z" });
    state["invasions"] = invasions;
    state
  };
  // The same season under two ids, and an invasion that is over only in one of them.
  let mine = state("nightwave18", serde_json::json!([{ "id": "i1" }]));
  let theirs = state("nightwave1804464000000", serde_json::json!([{ "id": "i1" }, { "id": "i2", "completed": true }]));
  assert_eq!(differences(&mine, &theirs, now), Vec::<String>::new());
  // A running invasion that is missing is still found.
  let theirs = state("nightwave1804464000000", serde_json::json!([{ "id": "i1" }, { "id": "i3", "completed": false }]));
  assert_eq!(differences(&mine, &theirs, now), ["invasions: 0 only in WFHub, 1 only in Warframe Status"]);
}

const CYCLES: [&str; 6] = ["cetusCycle", "cambionCycle", "vallisCycle", "earthCycle", "duviriCycle", "zarimanCycle"];

#[test]
fn cycle_answers_are_valid_until_their_next_transition() {
  use wfhub_api::worldstate::{MAX_REUSE_MS, valid_until_for};
  let raw = raw("pc");
  let names = names_for(&raw);
  let start = now(&raw);
  for name in CYCLES {
    let mut at = start;
    let mut flips = 0;
    let mut state = parse_section(&raw, name, at, &names).unwrap()["state"].as_str().unwrap().to_string();
    while at < start + 12 * 3_600_000 {
      let answer = parse_section(&raw, name, at, &names).unwrap();
      let horizon = valid_until_for(&raw, Some(name), &answer, at);
      assert!(horizon > at && horizon <= at + MAX_REUSE_MS, "{name} at {at}: {horizon}");
      assert_eq!(answer["state"].as_str().unwrap(), state, "{name}: the phase changed before the previous answer said it would ({at})");
      // The cached answer would be sent until the horizon: up to (a second before) it, nothing may have changed.
      let before = parse_section(&raw, name, horizon - 1500, &names).unwrap_or_default();
      assert_eq!(before["state"].as_str().unwrap(), state, "{name}: wrong phase inside the validity ({at} -> {horizon})");
      at = horizon;
      let next = parse_section(&raw, name, at, &names).unwrap();
      if next["state"].as_str().unwrap() != state {
        flips += 1;
        state = next["state"].as_str().unwrap().to_string();
      }
    }
    assert!(flips >= 2, "{name} changed phase {flips} times in 12 hours");
  }
}

#[test]
fn a_cycle_flips_exactly_at_its_horizon() {
  use wfhub_api::worldstate::valid_until_for;
  let raw = raw("pc");
  let names = names_for(&raw);
  // These need no anchor from the state: a phase is right until the horizon (to the millisecond) and the next one starts there.
  for name in ["earthCycle", "vallisCycle", "duviriCycle"] {
    for offset in [0, 1_234_567, 3_600_000, 7_199_999] {
      let at = now(&raw) + offset;
      let answer = parse_section(&raw, name, at, &names).unwrap();
      let horizon = valid_until_for(&raw, Some(name), &answer, at);
      if horizon - at >= 60_000 {
        continue; // the maximum reuse was reached before the transition
      }
      let (before, after) = (parse_section(&raw, name, horizon - 1, &names).unwrap(), parse_section(&raw, name, horizon, &names).unwrap());
      assert_eq!(before["state"], answer["state"], "{name} at {at}");
      assert_ne!(after["state"], answer["state"], "{name} at {at}");
    }
  }
}

#[test]
fn the_zariman_cycle_ends_with_the_bounties() {
  let raw = raw("pc");
  let names = names_for(&raw);
  let now = now(&raw);
  let at = |now: i64| parse_section(&raw, "zarimanCycle", now, &names).unwrap();
  let bounties = raw["SyndicateMissions"].as_array().unwrap().iter().find(|mission| mission["Tag"] == "CetusSyndicate").unwrap();
  let end = ms(&bounties["Expiry"]).unwrap();
  // Where the bounties end (to the minute), however late it is asked.
  let first = at(now);
  assert!((ms_of(&first["expiry"]) - end).abs() <= 60_000, "{first}");
  assert_eq!(at(now + 3_600_000), first);
  // From a state whose bounties are over, the next faction runs for another 150 minutes.
  let next = at(end + 60_000);
  assert_ne!(next["state"], first["state"]);
  assert_eq!(ms_of(&next["expiry"]) - ms_of(&first["expiry"]), 9_000_000);
}

fn ms_of(time: &Value) -> i64 {
  wfhub_api::status::parse_iso(time.as_str().unwrap()).unwrap() * 1000
}

#[test]
fn missing_anchors_do_not_make_up_a_cycle() {
  let mut raw = raw("pc");
  let names = names_for(&raw);
  let now = now(&raw);
  raw["SyndicateMissions"] = serde_json::json!([]);
  for name in ["cetusCycle", "cambionCycle", "zarimanCycle"] {
    assert!(parse_section(&raw, name, now, &names).unwrap().is_null(), "{name}");
  }
  // A zero or negative Expiry is as good as none.
  raw["SyndicateMissions"] = serde_json::json!([{ "Tag": "CetusSyndicate", "Expiry": { "$date": { "$numberLong": "0" } } }]);
  assert!(parse_section(&raw, "cetusCycle", now, &names).unwrap().is_null());
  // Cycles that need no anchor still answer.
  for name in ["earthCycle", "vallisCycle", "duviriCycle"] {
    assert!(parse_section(&raw, name, now, &names).unwrap()["state"].is_string(), "{name}");
  }
  let all = parse_all(&raw, now, &names);
  assert!(all["cetusCycle"].is_null());
  assert!(all["fissures"].is_array());
}

#[test]
fn reuse_is_bounded_by_the_next_transition() {
  use wfhub_api::worldstate::{MAX_REUSE_MS, MIN_REUSE_MS, max_age_seconds, reusable, valid_until};
  let now = 1_794_730_453_000;
  let answer = |expiry: i64| serde_json::json!([{ "expiry": wfhub_api::worldstate::iso(expiry) }]);
  assert_eq!(valid_until(&answer(now + 20_000), now), now + 20_000);
  assert_eq!(valid_until(&answer(now + 600_000), now), now + MAX_REUSE_MS);
  assert_eq!(valid_until(&answer(now - 5_000), now), now + MAX_REUSE_MS, "a past expiry is not a horizon");
  assert_eq!(valid_until(&answer(now + 1000), now), now + MIN_REUSE_MS);
  assert_eq!(valid_until(&serde_json::Value::Null, now), now + MAX_REUSE_MS);
  // The earliest nested activation or expiry wins.
  let nested = serde_json::json!({ "a": [{ "activation": wfhub_api::worldstate::iso(now + 40_000) }], "b": { "expiry": wfhub_api::worldstate::iso(now + 15_000) } });
  assert_eq!(valid_until(&nested, now), now + 15_000);

  assert!(reusable(now + 10_000, now, now + 20_000));
  assert!(!reusable(now + 20_000, now, now + 20_000), "not past the transition");
  assert!(!reusable(now + MAX_REUSE_MS, now, now + 120_000), "not past the maximum");
  assert!(!reusable(now - 1, now, now + 20_000), "not from the future");
  assert_eq!(max_age_seconds(now, now + 20_500), 20);
  assert_eq!(max_age_seconds(now, now + 600_000), 60);
  assert_eq!(max_age_seconds(now + 5, now), 0);
}

#[test]
fn an_older_refresh_cannot_replace_a_newer_snapshot() {
  use wfhub_api::worldstate::snapshot_replaces;
  assert!(snapshot_replaces(None, 100, 1000));
  assert!(snapshot_replaces(Some((100, 1000)), 101, 900), "newer game clock wins even if fetched earlier");
  assert!(!snapshot_replaces(Some((100, 1000)), 99, 2000), "an older game clock never wins, however late it finished");
  assert!(snapshot_replaces(Some((100, 1000)), 100, 1000));
  assert!(snapshot_replaces(Some((100, 1000)), 100, 1001), "the same state fetched later refreshes the age");
  assert!(!snapshot_replaces(Some((100, 1000)), 100, 999));
}
