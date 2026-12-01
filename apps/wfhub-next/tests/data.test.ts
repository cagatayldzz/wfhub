// The static data files the API serves (`data/`): they must be valid and agree with each other.
import { expect, test } from "bun:test";
import { readFileSync } from "node:fs";
import { join } from "node:path";
import openapi from "../server/openapi.json";
import { bucketName, CATALOGUE_CATEGORIES, MASTERY_CATEGORIES } from "../server/routes";

const data = join(import.meta.dir, "..", "data");
const json = (path: string) => JSON.parse(readFileSync(join(data, path), "utf8"));

test("events and the OpenAPI description are JSON", () => {
  expect(Array.isArray(json("events.json"))).toBe(true);
  expect(openapi.paths).toBeDefined();
});

test("every mastery file exists", () => {
  for (const name of MASTERY_CATEGORIES) expect(() => json(`mastery/${name}.json`), name).not.toThrow();
});

test("the catalogue lists match their buckets", () => {
  for (const category of CATALOGUE_CATEGORIES) {
    const list = json(`catalogue/${category}.json`);
    expect(Array.isArray(list), `${category} is a list`).toBe(true);
    expect(list.length, `${category} is not empty`).toBeGreaterThan(0);
    for (const entry of list) {
      const bucket = json(`catalogue/${category}/${bucketName(entry.slug)}.json`);
      expect(bucket[entry.slug]?.slug, `${category}/${entry.slug}`).toBe(entry.slug);
    }
  }
});

test("the name tables are all there", () => {
  expect(json("worldstate/tables.json")).toBeDefined();
  for (let shard = 0; shard < 32; shard++) expect(() => json(`worldstate/names/${shard}.json`), `shard ${shard}`).not.toThrow();
});
