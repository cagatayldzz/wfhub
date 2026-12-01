// Reads Warframe's `worldState.php` (the raw game state) and turns it into the JSON the WFHub app shows, in the shape of the WFCD
// `warframe-status` API. Everything here is a pure function of the raw state, the current time (`now`, ms) and a `Names` table.
// Port of src/worldstate/mod.rs.
import * as community from "./community";
import * as cycles from "./cycles";
import * as missions from "./missions";
import { Names } from "./names";
import * as store from "./store";
import { iso, type J } from "./value";

export { Names, normalize, SHARDS, shardOf, shardsNeeded } from "./names";
export { iso } from "./value";

export const PLATFORMS = ["pc", "xb1", "ps4", "swi"] as const;
export type Platform = (typeof PLATFORMS)[number];

/** The platform of a request path (`ps5` is `ps4`, `mob` is `pc`). */
export function platform(key: string): Platform | undefined {
  const mapped = key === "ps5" ? "ps4" : key === "mob" ? "pc" : key;
  return PLATFORMS.find((name) => name === mapped);
}

/** Every endpoint under `/api/worldstate/{platform}/`. */
export const SECTIONS = [
  "alerts",
  "arbitration",
  "archonHunt",
  "cambionCycle",
  "cetusCycle",
  "constructionProgress",
  "dailyDeals",
  "duviriCycle",
  "earthCycle",
  "events",
  "fissures",
  "flashSales",
  "invasions",
  "news",
  "nightwave",
  "sentientOutposts",
  "simaris",
  "sortie",
  "steelPath",
  "vallisCycle",
  "voidTrader",
  "zarimanCycle",
] as const;

export function parseSection(
  raw: J,
  section: string,
  now: number,
  names: Names
): J | undefined {
  switch (section) {
    case "alerts":
      return missions.alerts(raw, now, names);
    case "arbitration":
      return missions.arbitration();
    case "archonHunt":
      return missions.archonHunt(raw, names);
    case "cambionCycle":
      return cycles.cambion(raw, now);
    case "cetusCycle":
      return cycles.cetus(raw, now);
    case "constructionProgress":
      return community.construction(raw, now);
    case "dailyDeals":
      return store.dailyDeals(raw, names);
    case "duviriCycle":
      return cycles.duviri(raw, now);
    case "earthCycle":
      return cycles.earth(now);
    case "events":
      return community.events(raw, now, names);
    case "fissures":
      return missions.fissures(raw, now, names);
    case "flashSales":
      return store.flashSales(raw, now, names);
    case "invasions":
      return missions.invasions(raw, names);
    case "news":
      return community.news(raw, names);
    case "nightwave":
      return community.nightwave(raw, now, names);
    case "sentientOutposts":
      return missions.sentientOutposts(raw, now, names);
    case "simaris":
      return community.simaris(raw, names);
    case "sortie":
      return missions.sortie(raw, names);
    case "steelPath":
      return store.steelPath(now, names);
    case "vallisCycle":
      return cycles.vallis(now);
    case "voidTrader":
      return store.voidTrader(raw, now, names);
    case "zarimanCycle":
      return cycles.zariman(raw, now);
    default:
      return undefined;
  }
}

/**
 * All endpoints in one object, after `timestamp` and `buildLabel`, as
 * api.warframestat.us has them.
 */
export function parseAll(raw: J, now: number, names: Names): J {
  const all: J = {};
  if (Number.isInteger(raw?.Time)) all.timestamp = iso(raw.Time * 1000);
  all.buildLabel = typeof raw?.BuildLabel === "string" ? raw.BuildLabel : "";
  for (const section of SECTIONS) {
    const value = parseSection(raw, section, now, names);
    if (value !== undefined) all[section] = value;
  }
  return all;
}
