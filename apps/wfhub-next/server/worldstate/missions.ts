// Missions: fissures, sortie, archon hunt, alerts, invasions, arbitration and sentient outposts. Port of missions.rs.
import { type Names, title } from "./names";
import {
  array,
  bool,
  iso,
  type J,
  ms,
  number,
  oid,
  percent,
  reward,
  text,
  timed,
} from "./value";

export function fissures(raw: J, now: number, names: Names): J {
  const tiers = (key: string): [string, number] => {
    const entry = names.entry("fissureModifiers", key);
    return [
      typeof entry?.value === "string" ? entry.value : key,
      Number.isInteger(entry?.num) ? entry.num : 0,
    ];
  };
  const list: J[] = [];
  for (const [key, storm] of [
    ["ActiveMissions", false],
    ["VoidStorms", true],
  ] as const) {
    for (const mission of array(raw, key)) {
      const activation = ms(mission.Activation);
      const expiry = ms(mission.Expiry);
      if (expiry !== undefined && expiry < now) continue;
      const node = text(mission, "Node");
      const [tier, tierNum] = tiers(
        storm ? text(mission, "ActiveMissionTier") : text(mission, "Modifier")
      );
      const missionKey = storm ? "MT_VOID_FLOOD" : text(mission, "MissionType");
      const map = timed(oid(mission), activation, expiry);
      map.node = names.node(node);
      map.nodeKey = node;
      map.missionType = storm ? "Void Storm" : names.missionType(missionKey);
      map.missionKey = missionKey;
      map.enemy = names.nodeEnemy(node) ?? "";
      map.tier = tier;
      map.tierNum = tierNum;
      map.isStorm = storm;
      map.isHard = bool(mission, "Hard");
      list.push(map);
    }
  }
  const byBytes = (a: string, b: string) => (a < b ? -1 : a > b ? 1 : 0);
  list.sort(
    (a, b) => a.tierNum - b.tierNum || byBytes(a.expiry ?? "", b.expiry ?? "")
  );
  return list;
}

function bossInfo(names: Names, key: string): [string, string] {
  return (
    names.boss(key) ?? [
      title(
        key.startsWith("SORTIE_BOSS_") ? key.slice("SORTIE_BOSS_".length) : key
      ),
      "",
    ]
  );
}
export function sortie(raw: J, names: Names): J {
  const sortie = array(raw, "Sorties")[0];
  if (!sortie) return {};
  const map = timed(oid(sortie), ms(sortie.Activation), ms(sortie.Expiry));
  const [boss, faction] = bossInfo(names, text(sortie, "Boss"));
  const variants = (Array.isArray(sortie.Variants) ? sortie.Variants : []).map(
    (variant: J) => {
      const node = text(variant, "node");
      const modifier = text(variant, "modifierType");
      return {
        node: names.node(node),
        nodeKey: node,
        missionType: names.missionType(text(variant, "missionType")),
        modifier:
          names.sortieText("modifierTypes", modifier) ??
          title(
            modifier.startsWith("SORTIE_MODIFIER_")
              ? modifier.slice("SORTIE_MODIFIER_".length)
              : modifier
          ),
        modifierDescription:
          names.sortieText("modifierDescriptions", modifier) ?? "",
      };
    }
  );
  map.rewardPool = "Sortie Rewards";
  map.boss = boss;
  map.faction = faction;
  map.variants = variants;
  return map;
}

export function archonHunt(raw: J, names: Names): J {
  const hunt = array(raw, "LiteSorties")[0];
  if (!hunt) return {};
  const map = timed(oid(hunt), ms(hunt.Activation), ms(hunt.Expiry));
  const [boss, faction] = bossInfo(names, text(hunt, "Boss"));
  const missions = (Array.isArray(hunt.Missions) ? hunt.Missions : []).map(
    (mission: J) => {
      const node = text(mission, "node");
      return {
        type: names.missionType(text(mission, "missionType")),
        missionType: names.missionType(text(mission, "missionType")),
        node: names.node(node),
        nodeKey: node,
      };
    }
  );
  map.rewardPool = "Archon Hunt Rewards";
  map.boss = boss;
  map.faction = faction;
  map.variants = missions;
  map.missions = missions;
  return map;
}

export function alerts(raw: J, now: number, names: Names): J {
  const list: J[] = [];
  for (const alert of array(raw, "Alerts")) {
    const activation = ms(alert.Activation);
    const expiry = ms(alert.Expiry);
    if (expiry !== undefined && expiry < now) continue;
    const info = alert.MissionInfo;
    if (info === undefined || info === null) continue;
    const node = text(info, "location");
    const map = timed(oid(alert), activation, expiry);
    map.mission = {
      description: names.lookup(text(info, "descText")) ?? "",
      node: names.node(node),
      nodeKey: node,
      type: names.missionType(text(info, "missionType")),
      typeKey: text(info, "missionType"),
      faction: names.faction(text(info, "faction")),
      factionKey: text(info, "faction"),
      reward: reward(info.missionReward ?? null, names),
      minEnemyLevel: number(info, "minEnemyLevel"),
      maxEnemyLevel: number(info, "maxEnemyLevel"),
      maxWaveNum: number(info, "maxWaveNum"),
      nightmare: bool(info, "nightmare"),
      archwingRequired: bool(info, "archwingRequired"),
    };
    map.tag = text(alert, "Tag");
    map.forceUnlock = bool(alert, "ForceUnlock");
    list.push(map);
  }
  return list;
}

export function invasions(raw: J, names: Names): J {
  return array(raw, "Invasions")
    .filter((invasion) => !bool(invasion, "Completed"))
    .map((invasion) => {
      const node = text(invasion, "Node");
      const attacker = text(invasion, "Faction");
      const defender = text(invasion, "DefenderFaction");
      const count = number(invasion, "Count");
      const goal = Math.max(number(invasion, "Goal"), 1);
      const versusInfestation = attacker === "FC_INFESTATION";
      const completion = versusInfestation
        ? (Math.max(count, 0) / goal) * 100
        : (1 + count / goal) * 50;
      const map = timed(oid(invasion), ms(invasion.Activation), undefined);
      map.node = names.node(node);
      map.nodeKey = node;
      map.desc = names.lookup(text(invasion, "LocTag")) ?? "";
      map.attackingFaction = names.faction(attacker);
      map.defendingFaction = names.faction(defender);
      map.attacker = {
        faction: names.faction(attacker),
        factionKey: attacker,
        reward: reward(invasion.AttackerReward ?? null, names),
      };
      map.defender = {
        faction: names.faction(defender),
        factionKey: defender,
        reward: reward(invasion.DefenderReward ?? null, names),
      };
      map.vsInfestation = versusInfestation;
      map.count = count;
      map.requiredRuns = goal;
      map.completion = percent(Math.min(Math.max(completion, 0), 100));
      map.completed = false;
      return map;
    });
}

/**
 * The arbitration is not in the raw state (WFCD reads a separate schedule): the
 * "unknown" placeholder warframe-status also answers.
 */
export function arbitration(): J {
  return {
    id: "SolNode000",
    node: "SolNode000",
    nodeKey: "SolNode000",
    activation: iso(0),
    expiry: iso(8_640_000_000_000_000),
    enemy: "Tenno",
    type: "Unknown",
    typeKey: "Unknown",
    archwing: false,
    sharkwing: false,
    active: false,
    expired: true,
  };
}

export function sentientOutposts(raw: J, now: number, names: Names): J {
  let tmp: J = null;
  try {
    tmp = typeof raw?.Tmp === "string" ? JSON.parse(raw.Tmp) : null;
  } catch {
    tmp = null;
  }
  const sfn = tmp?.sfn;
  const id = Number.isInteger(sfn)
    ? sfn
    : typeof sfn === "string" && /^-?\d+$/.test(sfn)
      ? Number(sfn)
      : undefined;
  const map = timed(`sentientoutposts${Math.trunc(now / 1_800_000)}`);
  if (id !== undefined) {
    const code = `CrewBattleNode${id}`;
    map.active = true;
    map.mission = {
      node: names.node(code),
      nodeKey: code,
      faction: "Sentient",
      type: names.nodeType(code) ?? "",
    };
  } else {
    map.active = false;
    map.mission = null;
  }
  return map;
}
