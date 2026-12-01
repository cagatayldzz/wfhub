// The static data files the API serves (`data/`): they must be valid and agree with each other.
import { expect, test } from "bun:test";
import { readFileSync } from "node:fs";
import { join } from "node:path";

import openapi from "../server/openapi.json";
import {
  bucketName,
  CATALOGUE_CATEGORIES,
  MASTERY_CATEGORIES,
} from "../server/routes";

const data = join(import.meta.dir, "..", "data");
const json = (path: string) =>
  JSON.parse(readFileSync(join(data, path), "utf8"));

test("events and the OpenAPI description are JSON", () => {
  expect(Array.isArray(json("events.json"))).toBe(true);
  expect(openapi.paths).toBeDefined();
});

test("every mastery file exists", () => {
  for (const name of MASTERY_CATEGORIES)
    expect(() => json(`mastery/${name}.json`), name).not.toThrow();
});

test("the catalogue lists match their buckets", () => {
  // Each bucket file is read once (it holds many items); reading it per item made this test slow on a slow disk.
  const buckets = new Map<string, Record<string, { slug?: string }>>();
  const bucketOf = (category: string, slug: string) => {
    const path = `catalogue/${category}/${bucketName(slug)}.json`;
    if (!buckets.has(path)) buckets.set(path, json(path));
    return buckets.get(path) as Record<string, { slug?: string }>;
  };
  for (const category of CATALOGUE_CATEGORIES) {
    const list = json(`catalogue/${category}.json`);
    expect(Array.isArray(list), `${category} is a list`).toBe(true);
    expect(list.length, `${category} is not empty`).toBeGreaterThan(0);
    for (const entry of list)
      expect(
        bucketOf(category, entry.slug)[entry.slug]?.slug,
        `${category}/${entry.slug}`
      ).toBe(entry.slug);
  }
}, 30_000);

test("the name tables are all there", () => {
  expect(json("worldstate/tables.json")).toBeDefined();
  for (let shard = 0; shard < 32; shard++)
    expect(
      () => json(`worldstate/names/${shard}.json`),
      `shard ${shard}`
    ).not.toThrow();
});
