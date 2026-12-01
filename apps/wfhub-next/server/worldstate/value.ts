// Reading the raw state (Mongo-style dates and ids) and the fields every timed thing has. Port of src/worldstate/value.rs.
// Integer maths follows Rust's i64 rules: `/` truncates, `rem_euclid`/`div_euclid` are the mathematical ones.
import type { Names } from "./names";

// biome-ignore lint: the raw game state is untyped JSON
export type J = any;

export const trunc = (n: number) => Math.trunc(n);
export const divEuclid = (a: number, b: number) => Math.floor(a / b);
export const remEuclid = (a: number, b: number) => ((a % b) + b) % b;
/** Rust's f64::round: halves go away from zero (Math.round sends them up). */
export const roundHalfAway = (n: number) => (n < 0 ? -Math.round(-n) : Math.round(n));

const isInt = (n: unknown): n is number => typeof n === "number" && Number.isInteger(n);

/** `{"$date":{"$numberLong":"1794675600000"}}` (or a plain number) -> milliseconds. */
export function ms(value: J): number | undefined {
  if (isInt(value)) return value;
  if (value && typeof value === "object" && !Array.isArray(value)) {
    const date = value.$date;
    if (isInt(date)) return date;
    if (date && typeof date === "object") {
      const long = date.$numberLong;
      if (typeof long === "string") return /^-?\d+$/.test(long) ? Number(long) : undefined;
      if (isInt(long)) return long;
    }
  }
  return undefined;
}

export const oid = (value: J): string => (typeof value?._id?.$oid === "string" ? value._id.$oid : "");

const pad = (n: number, width: number) => String(n).padStart(width, "0");

/** Milliseconds since the epoch as `2026-11-15T08:00:00.000Z` (also for years beyond 9999, like the Rust version). */
export function iso(milliseconds: number): string {
  const seconds = divEuclid(milliseconds, 1000);
  const millis = remEuclid(milliseconds, 1000);
  const days = divEuclid(seconds, 86_400);
  const rest = remEuclid(seconds, 86_400);
  // civil_from_days (Howard Hinnant)
  const z = days + 719_468;
  const era = divEuclid(z, 146_097);
  const doe = remEuclid(z, 146_097);
  const yoe = trunc((doe - trunc(doe / 1460) + trunc(doe / 36_524) - trunc(doe / 146_096)) / 365);
  const year = yoe + era * 400;
  const doy = doe - (365 * yoe + trunc(yoe / 4) - trunc(yoe / 100));
  const mp = trunc((5 * doy + 2) / 153);
  const day = doy - trunc((153 * mp + 2) / 5) + 1;
  const month = mp < 10 ? mp + 3 : mp - 9;
  const y = month <= 2 ? year + 1 : year;
  return `${pad(y, 4)}-${pad(month, 2)}-${pad(day, 2)}T${pad(trunc(rest / 3600), 2)}:${pad(trunc((rest % 3600) / 60), 2)}:${pad(rest % 60, 2)}.${pad(millis, 3)}Z`;
}

/** `3725000` -> `1h 2m 5s`; negative times get a `-`. */
export function eta(deltaMs: number): string {
  const sign = deltaMs < 0 ? "-" : "";
  let seconds = trunc(Math.abs(deltaMs) / 1000);
  const parts: string[] = [];
  for (const [unit, size] of [["d", 86_400], ["h", 3600], ["m", 60]] as const) {
    if (seconds >= size) {
      parts.push(`${trunc(seconds / size)}${unit}`);
      seconds %= size;
    }
  }
  parts.push(`${seconds}s`);
  return sign + parts.join(" ");
}

/** An object that starts with the fields every timed thing has. Nothing in it depends on the clock. */
export function timed(id: string, activation?: number, expiry?: number): Record<string, J> {
  const map: Record<string, J> = { id };
  if (activation !== undefined) map.activation = iso(activation);
  if (expiry !== undefined) map.expiry = iso(expiry);
  return map;
}

export const array = (raw: J, key: string): J[] => (Array.isArray(raw?.[key]) ? raw[key] : []);
export const text = (value: J, key: string): string => (typeof value?.[key] === "string" ? value[key] : "");
export const number = (value: J, key: string): number => (isInt(value?.[key]) ? value[key] : 0);
export const bool = (value: J, key: string): boolean => value?.[key] === true;
export const percent = (value: number): string => value.toFixed(2);

/** `{credits, items, countedItems}` of the raw state -> `{credits, items, countedItems, itemString, asString}`. */
export function reward(raw: J, names: Names): J {
  const credits = number(raw, "credits");
  const items: string[] = (Array.isArray(raw?.items) ? raw.items : []).filter((p: J) => typeof p === "string").map((p: string) => names.text(p));
  const counted = (Array.isArray(raw?.countedItems) ? raw.countedItems : []).map((entry: J) => ({
    count: number(entry, "ItemCount"),
    type: names.text(text(entry, "ItemType")),
    key: text(entry, "ItemType"),
  }));
  const shown = [...counted.map((entry: J) => `${entry.count} ${entry.type}`), ...items];
  const itemString = shown.join(" + ");
  const asString = credits > 0 ? (itemString === "" ? `${credits}cr` : `${credits}cr + ${itemString}`) : itemString;
  return { credits, items, countedItems: counted, itemString, asString };
}
