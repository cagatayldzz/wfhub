//! The Archon Hunt screen: this week's Archon with its shard, the three missions and what to bring.
//!
//! The answer only names the Archon and the missions. The rest is fixed game knowledge (wiki.warframe.com/w/Archon_Hunt).

use crate::{CoreError, Json, expiry_unix, parse, str_of};

/// In the order of the weekly rotation: key, name, shard colour.
const ARCHONS: [(&str, &str, &str); 3] = [("amar", "Archon Amar", "crimson"), ("nira", "Archon Nira", "amber"), ("boreal", "Archon Boreal", "azure")];

/// Enemy levels of the three missions.
const LEVELS: [&str; 3] = ["130–135", "135–140", "145–150"];

/// Damage types against Narmer, Archons included.
const WEAK: [&str; 2] = ["Slash", "Toxin"];
const RESISTS: [&str; 1] = ["Magnetic"];

/// The bonus reward of the last mission, in percent, most likely first.
const REWARDS: [(&str, f64); 17] = [
  ("Ayatan Anasa Sculpture", 28.0),
  ("8000 Endo", 12.1),
  ("12000 Kuva", 12.0),
  ("Melee Riven Mod", 8.14),
  ("Pistol Riven Mod", 7.61),
  ("Rifle Riven Mod", 6.79),
  ("Affinity Booster", 3.27),
  ("Mod Drop Chance Booster", 3.27),
  ("Resource Drop Chance Booster", 3.27),
  ("Orokin Catalyst Blueprint", 2.5),
  ("Orokin Reactor Blueprint", 2.5),
  ("Exilus Warframe Adapter", 2.5),
  ("3 × Forma", 2.5),
  ("Kitgun Riven Mod", 2.0),
  ("Zaw Riven Mod", 2.0),
  ("Shotgun Riven Mod", 1.36),
  ("Legendary Core", 0.18),
];

#[derive(Clone, Debug, uniffi::Record)]
pub struct HuntArchon {
  pub name: String,
  /// crimson, amber or azure: picks the colour and the name of the shard.
  pub shard: String,
}

#[derive(Clone, Debug, uniffi::Record)]
pub struct HuntMission {
  pub mission_type: String,
  pub node: String,
  pub planet: String,
  pub level: String,
  /// The last one, against the Archon.
  pub is_boss: bool,
}

#[derive(Clone, Debug, uniffi::Record)]
pub struct HuntReward {
  pub name: String,
  pub chance: f64,
}

#[derive(Clone, Debug, uniffi::Record)]
pub struct HuntPage {
  pub boss: String,
  pub faction: String,
  /// `None` for an Archon this version does not know; `next` is `None` then too.
  pub archon: Option<HuntArchon>,
  pub next: Option<HuntArchon>,
  pub rotation: Vec<HuntArchon>,
  pub missions: Vec<HuntMission>,
  pub expiry: Option<String>,
  /// The week in the answer is over: the new hunt is not in it yet.
  pub ended: bool,
  pub weak: Vec<String>,
  pub resists: Vec<String>,
  pub rewards: Vec<HuntReward>,
}

fn archon((_, name, shard): (&str, &str, &str)) -> HuntArchon {
  HuntArchon { name: name.into(), shard: shard.into() }
}

/// `"Io (Jupiter)"` is the node `Io` on `Jupiter`.
fn place(text: &str) -> (String, String) {
  match text.strip_suffix(')').and_then(|rest| rest.rsplit_once(" (")) {
    Some((node, planet)) => (node.into(), planet.into()),
    None => (text.into(), String::new()),
  }
}

/// Reads the `archonHunt` answer as it is at `now`.
#[uniffi::export]
pub fn parse_hunt(body: String, now_unix: i64) -> Result<HuntPage, CoreError> {
  let value = parse(&body)?;
  let Some(boss) = str_of(&value, "boss").filter(|boss| !boss.is_empty()) else {
    return Err(CoreError::Shape);
  };
  // Both providers send `missions`; `variants` is empty in the legacy one.
  let missions: Vec<HuntMission> = value
    .get("missions")
    .and_then(Json::as_array)
    .into_iter()
    .flatten()
    .enumerate()
    .map(|(index, mission)| {
      let (node, planet) = place(str_of(mission, "node").or_else(|| str_of(mission, "nodeKey")).unwrap_or("–"));
      HuntMission {
        mission_type: str_of(mission, "type").or_else(|| str_of(mission, "missionType")).unwrap_or_default().into(),
        node,
        planet,
        level: LEVELS.get(index).copied().unwrap_or_default().into(),
        is_boss: index == LEVELS.len() - 1,
      }
    })
    .collect();
  let lower = boss.to_lowercase();
  let week = ARCHONS.iter().position(|(key, ..)| lower.contains(key));
  let expiry = str_of(&value, "expiry").map(str::to_string);
  Ok(HuntPage {
    boss: boss.into(),
    faction: str_of(&value, "faction").unwrap_or_default().into(),
    archon: week.map(|at| archon(ARCHONS[at])),
    next: week.map(|at| archon(ARCHONS[(at + 1) % ARCHONS.len()])),
    rotation: ARCHONS.into_iter().map(archon).collect(),
    missions,
    ended: expiry.clone().and_then(expiry_unix).is_some_and(|end| end <= now_unix),
    expiry,
    weak: WEAK.map(String::from).to_vec(),
    resists: RESISTS.map(String::from).to_vec(),
    rewards: REWARDS.iter().map(|(name, chance)| HuntReward { name: (*name).into(), chance: *chance }).collect(),
  })
}

#[cfg(test)]
mod tests {
  use super::*;

  const BODY: &str = r#"{"boss":"Archon Nira","faction":"Narmer","expiry":"2027-01-04T00:00:00.000Z","variants":[],"missions":[
    {"node":"Elara (Jupiter)","type":"Rescue"},{"node":"Io (Jupiter)","type":"Interception"},{"node":"Themisto (Jupiter)","type":"Assassination"}]}"#;

  #[test]
  fn the_week_is_read() {
    let page = parse_hunt(BODY.into(), 0).unwrap();
    assert_eq!(page.archon.unwrap().shard, "amber");
    assert_eq!(page.next.unwrap().name, "Archon Boreal");
    assert_eq!(page.missions.len(), 3);
    assert_eq!((page.missions[0].node.as_str(), page.missions[0].planet.as_str(), page.missions[0].level.as_str()), ("Elara", "Jupiter", "130–135"));
    assert!(page.missions[2].is_boss && !page.missions[1].is_boss);
    assert!(!page.ended);
    assert!(parse_hunt(BODY.into(), expiry_unix("2027-01-04T00:00:00Z".into()).unwrap()).unwrap().ended);
  }

  #[test]
  fn unknown_and_empty_answers() {
    let page = parse_hunt(r#"{"boss":"Archon New"}"#.into(), 0).unwrap();
    assert!(page.archon.is_none() && page.next.is_none() && page.missions.is_empty());
    assert!(parse_hunt("{}".into(), 0).is_err());
  }
}
