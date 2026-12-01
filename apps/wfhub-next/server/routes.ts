// The catalogue of the API and what a static-file route answers. Port of the tables and `item_reply` of routes.rs.
import { json, JSON_TYPE, notFound, type Reply, SHORT } from "./http";
import { asset } from "./runtime";

/** The Codex categories (the lowercase names of the WFCD files). */
export const CATALOGUE_CATEGORIES = [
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

/** The mastery snapshots (`data/mastery/{name}.json`). */
export const MASTERY_CATEGORIES = [
  "warframes",
  "primary",
  "secondary",
  "melee",
  "kitgun",
  "zaw",
  "amp",
  "sentinel",
  "moa",
  "hound",
  "beast",
  "robotic",
  "archwing",
  "archgun",
  "archmelee",
  "necramech",
  "railjack",
  "k-drive",
  "railjack-intrinsic",
  "drifter-intrinsic",
  "starchart",
  "steel-path",
  "founders",
  "china-founders",
  "updated",
];

/**
 * The first character of a slug names the file its item is in:
 * `data/catalogue/{category}/{character}.json`.
 */
export const bucketName = (slug: string): string | undefined =>
  /^[a-z0-9]/.test(slug) ? slug[0] : undefined;
export const isSlug = (text: string) => /^[a-z0-9-]+$/.test(text);

/** `warframes.json` -> `warframes` (`undefined` without the `.json`). */
export const stripJson = (segment: string): string | undefined =>
  segment.endsWith(".json") ? segment.slice(0, -5) : undefined;

/** A static data file, answered as it is. */
export async function dataFile(path: string): Promise<Reply> {
  const body = await asset(path);
  return body === null ? notFound() : json(200, body, SHORT);
}

/**
 * The answer for one item: `bucket` is the text of the bucket file (an object
 * of slug to item).
 */
export function itemReply(bucket: string | null, slug: string): Reply {
  let parsed: unknown;
  try {
    parsed = bucket === null ? undefined : JSON.parse(bucket);
  } catch {
    parsed = undefined;
  }
  if (
    parsed === null ||
    typeof parsed !== "object" ||
    !Object.hasOwn(parsed, slug)
  )
    return notFound();
  return {
    status: 200,
    body: JSON.stringify((parsed as Record<string, unknown>)[slug]),
    cache: SHORT,
    contentType: JSON_TYPE,
  };
}

export async function catalogueItem(
  category: string,
  slug: string
): Promise<Reply> {
  const bucket = bucketName(slug);
  if (bucket === undefined) return notFound();
  return itemReply(
    await asset(`/data/catalogue/${category}/${bucket}.json`),
    slug
  );
}
