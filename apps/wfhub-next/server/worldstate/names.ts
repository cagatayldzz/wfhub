// The names the raw state needs: nodes, mission types, factions (`tables.json`) and the names of paths (items, texts,
// challenges), split into shards by the hash of the path so a request loads only the shards it needs.
// Port of src/worldstate/names.rs.
import type { J } from "./value";

export const SHARDS = 32;

const lowerAscii = (s: string) => s.replace(/[A-Z]/g, (c) => c.toLowerCase());
const upperAscii = (s: string) => s.replace(/[a-z]/g, (c) => c.toUpperCase());

/** The key under which a path is stored: lowercase, and without `/StoreItems`. */
export function normalize(path: string): string {
  const lower = lowerAscii(path);
  return lower.startsWith("/lotus/storeitems/")
    ? `/lotus/${lower.slice("/lotus/storeitems/".length)}`
    : lower;
}

/** The shard (FNV-1a) of a normalised path. */
export function shardOf(normalized: string): number {
  let hash = 0x811c9dc5;
  for (const byte of new TextEncoder().encode(normalized)) {
    hash = (hash ^ byte) >>> 0;
    hash = Math.imul(hash, 0x01000193) >>> 0;
  }
  return hash % SHARDS;
}

const descKey = (normalized: string) => `${normalized}|desc`;

function walk(value: J, found: Set<string>) {
  if (typeof value === "string") {
    if (value.startsWith("/Lotus/")) found.add(normalize(value));
  } else if (Array.isArray(value)) value.forEach((v) => walk(v, found));
  else if (value && typeof value === "object")
    Object.values(value).forEach((v) => walk(v, found));
}

/** All the `/Lotus/...` paths of a raw state, normalised. */
function collectPaths(raw: J): Set<string> {
  const found = new Set<string>();
  walk(raw, found);
  return found;
}

/** The shards a raw state needs. */
export function shardsNeeded(raw: J): number[] {
  return [...new Set([...collectPaths(raw)].map(shardOf))].sort(
    (a, b) => a - b
  );
}

/**
 * `SORTIE_BOSS_KELA` -> `Sortie Boss Kela`, `Research7Target` -> `Research 7
 * Target`.
 */
export function title(value: string): string {
  return value
    .split(/[_ ]/)
    .filter((word) => word !== "")
    .map((word) => {
      const lower = lowerAscii(word);
      const [first = "", ...rest] = [...lower];
      return upperAscii(first) + rest.join("");
    })
    .join(" ");
}

/**
 * The last part of a path as words: `WeaponRecoilModExpert` -> `Weapon Recoil
 * Mod Expert`.
 */
export function humanize(path: string): string {
  const last = path.slice(path.lastIndexOf("/") + 1);
  let out = "";
  let previous: string | undefined;
  for (const c of last) {
    if (previous !== undefined) {
      const upper = /[A-Z]/.test(c);
      const digit = /[0-9]/.test(c);
      if (
        (upper && (/[a-z]/.test(previous) || /[0-9]/.test(previous))) ||
        (digit && /[A-Za-z]/.test(previous))
      )
        out += " ";
    }
    out += c === "_" ? " " : c;
    previous = c;
  }
  return out;
}

export class Names {
  readonly names = new Map<string, string>();
  constructor(
    readonly tables: J,
    shards: J[]
  ) {
    for (const shard of shards) {
      if (!shard || typeof shard !== "object" || Array.isArray(shard))
        throw new Error("names: not an object");
      for (const [key, value] of Object.entries(shard))
        if (typeof value === "string") this.names.set(key, value);
    }
  }

  entry(table: string, key: string): J {
    return this.tables?.[table]?.[key];
  }
  private value(table: string, key: string): string | undefined {
    const v = this.entry(table, key)?.value;
    return typeof v === "string" ? v : undefined;
  }
  /** The name of a solar node (`Galatea (Neptune)`), or its code. */
  node(code: string): string {
    return this.value("solNodes", code) ?? code;
  }
  nodeEnemy(code: string): string | undefined {
    const v = this.entry("solNodes", code)?.enemy;
    return typeof v === "string" ? v : undefined;
  }
  nodeType(code: string): string | undefined {
    const v = this.entry("solNodes", code)?.type;
    return typeof v === "string" ? v : undefined;
  }
  /** `MT_EXCAVATE` -> `Excavation`. */
  missionType(key: string): string {
    return (
      this.value("missionTypes", key) ??
      title(key.startsWith("MT_") ? key.slice(3) : key)
    );
  }
  /** `FC_GRINEER` -> `Grineer`. */
  faction(key: string): string {
    return (
      this.value("factionsData", key) ??
      title(key.startsWith("FC_") ? key.slice(3) : key)
    );
  }
  /**
   * The name of a path (an item, a language key, a challenge), or its last part
   * made readable.
   */
  text(path: string): string {
    return this.names.get(normalize(path)) ?? humanize(path);
  }
  lookup(path: string): string | undefined {
    return this.names.get(normalize(path));
  }
  desc(path: string): string | undefined {
    return this.names.get(descKey(normalize(path)));
  }
  sortieText(table: string, key: string): string | undefined {
    const v = this.tables?.sortieData?.[table]?.[key];
    return typeof v === "string" ? v : undefined;
  }
  boss(key: string): [string, string] | undefined {
    const boss = this.tables?.sortieData?.bosses?.[key];
    if (typeof boss?.name !== "string") return undefined;
    return [boss.name, typeof boss.faction === "string" ? boss.faction : ""];
  }
}
