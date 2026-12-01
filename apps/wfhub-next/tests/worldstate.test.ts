// The TypeScript parser must give what the Rust one gave: `tests/golden/*` are the Rust answers for the four platform fixtures
// (made with `parse_all` at the game's own clock, and 7h 12s later so the clock-dependent parts are compared too).
import { expect, test } from "bun:test";
import { readFileSync } from "node:fs";
import { join } from "node:path";

import {
  iso,
  Names,
  normalize,
  parseAll,
  parseSection,
  platform,
  PLATFORMS,
  SECTIONS,
  shardOf,
  SHARDS,
  shardsNeeded,
} from "../server/worldstate";

const root = join(import.meta.dir, "..");
const read = (path: string) => readFileSync(join(root, path), "utf8");
const data = join(root, "data", "worldstate");

function namesFor(raw: unknown) {
  const shards = shardsNeeded(raw).map((s) =>
    JSON.parse(readFileSync(join(data, "names", `${s}.json`), "utf8"))
  );
  return new Names(
    JSON.parse(readFileSync(join(data, "tables.json"), "utf8")),
    shards
  );
}

for (const name of PLATFORMS) {
  const raw = JSON.parse(
    readFileSync(
      join(root, "tests", "fixtures", `worldstate-${name}.json`),
      "utf8"
    )
  );
  const now = raw.Time * 1000;

  test(`${name}: needs the same name shards`, () => {
    expect(shardsNeeded(raw)).toEqual(
      JSON.parse(read(`tests/golden/${name}-shards.json`))
    );
  });
  test(`${name}: every section matches the Rust answer`, () => {
    const all = parseAll(raw, now, namesFor(raw));
    const golden = JSON.parse(read(`tests/golden/${name}-all.json`));
    for (const key of Object.keys(golden))
      expect(all[key], `${name}/${key}`).toEqual(golden[key]);
    expect(Object.keys(all)).toEqual(Object.keys(golden));
  });
  test(`${name}: later in time matches the Rust answer`, () => {
    const all = parseAll(raw, now + 7 * 3_600_000 + 12_345, namesFor(raw));
    const golden = JSON.parse(read(`tests/golden/${name}-later.json`));
    for (const key of Object.keys(golden))
      expect(all[key], `${name}/${key}`).toEqual(golden[key]);
  });
}

test("platforms, helpers and sections", () => {
  expect(platform("ps5")).toBe("ps4");
  expect(platform("mob")).toBe("pc");
  expect(platform("PC")).toBeUndefined();
  expect(platform("../x")).toBeUndefined();
  expect(iso(1_794_730_453_000)).toBe("2026-11-15T08:14:13.000Z");
  expect(iso(0)).toBe("1970-01-01T00:00:00.000Z");
  expect(iso(8_640_000_000_000_000)).toBe("275760-09-13T00:00:00.000Z");
  expect(normalize("/Lotus/StoreItems/Upgrades/Mods/X")).toBe(
    "/lotus/upgrades/mods/x"
  );
  expect(shardOf("/lotus/x")).toBeLessThan(SHARDS);
  expect(SECTIONS.length).toBe(22);
  expect(parseSection({}, "nope", 0, new Names({}, []))).toBeUndefined();
});
