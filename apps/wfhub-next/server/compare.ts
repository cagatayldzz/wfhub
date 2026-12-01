// Compares the game state of this API with api.warframestat.us: the same *things* (the `id` of each item), not how they are written.
// Port of src/status.rs.
import type { J } from "./worldstate/value";

/** The sections compared, those with an `id` per item (or one for the section). */
const COMPARED = [
  "news",
  "events",
  "alerts",
  "sortie",
  "archonHunt",
  "voidTrader",
  "nightwave",
  "invasions",
  "fissures",
];

/**
 * An item that starts or ends within this many seconds of now can be in one
 * copy and not in the other. Those are left out.
 */
const EDGE_SECONDS = 600;
/**
 * The game's own clocks (`timestamp`) of the two copies may differ by this
 * much.
 */
const MAX_CLOCK_GAP_SECONDS = 15 * 60;

/** Seconds since the epoch of `YYYY-MM-DDTHH:MM:SS...Z`. */
export function parseIso(text: string): number | undefined {
  const m = /^(\d{4})-(\d{2})-(\d{2})T(\d{2}):(\d{2}):(\d{2})/.exec(text);
  if (!m) return undefined;
  const [year, month, day, hour, minute, second] = m.slice(1).map(Number);
  return Date.UTC(year, month - 1, day, hour, minute, second) / 1000;
}

/**
 * What names an item: its `id`, except in `nightwave`, whose ids are written
 * differently in the two: the season is named by when it starts.
 */
const keyOf = (section: string, item: J): string | undefined => {
  const value = item?.[section === "nightwave" ? "activation" : "id"];
  return typeof value === "string" ? value : undefined;
};

function ids(name: string, section: J, now: number): Set<string> {
  const items: J[] = Array.isArray(section)
    ? section
    : section && typeof section === "object"
      ? [section]
      : [];
  const found = new Set<string>();
  for (const item of items) {
    // api.warframestat.us also lists the invasions that are over (`completed`); this API only the running ones.
    if (item?.completed === true) continue;
    const near = (key: string) => {
      const at =
        typeof item?.[key] === "string" ? parseIso(item[key]) : undefined;
      return at !== undefined && Math.abs(at - now) < EDGE_SECONDS;
    };
    if (near("activation") || near("expiry")) continue;
    const key = keyOf(name, item);
    if (key !== undefined) found.add(key);
  }
  return found;
}

/**
 * What differs between the two states, one line each (empty when they agree).
 * `now` is in seconds.
 */
export function differences(mine: J, theirs: J, now: number): string[] {
  const a =
    typeof mine?.timestamp === "string" ? parseIso(mine.timestamp) : undefined;
  const b =
    typeof theirs?.timestamp === "string"
      ? parseIso(theirs.timestamp)
      : undefined;
  if (
    a !== undefined &&
    b !== undefined &&
    Math.abs(a - b) > MAX_CLOCK_GAP_SECONDS
  ) {
    // One of the two copies is old: the items differ because of that, so only that is said (and who is behind).
    const behind = a < b ? "WFHub" : "Warframe Status";
    return [
      `timestamp: ${Math.trunc(Math.abs(a - b) / 60)} min apart, ${behind} is behind`,
    ];
  }
  const found: string[] = [];
  for (const section of COMPARED) {
    const [x, y] = [mine?.[section], theirs?.[section]];
    const nullish = (v: J) => v === null || v === undefined;
    if (nullish(x) || nullish(y)) {
      found.push(
        `${section}: missing in ${nullish(x) ? "WFHub" : "Warframe Status"}`
      );
      continue;
    }
    const [sa, sb] = [ids(section, x, now), ids(section, y, now)];
    const onlyA = [...sa].filter((id) => !sb.has(id)).length;
    const onlyB = [...sb].filter((id) => !sa.has(id)).length;
    if (onlyA + onlyB > 0)
      found.push(
        `${section}: ${onlyA} only in WFHub, ${onlyB} only in Warframe Status`
      );
  }
  return found;
}
