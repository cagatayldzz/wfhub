import { expect, test } from "bun:test";

import { differences, parseIso } from "../server/compare";

const NOW = 1_794_730_453;
const iso = (offset: number) => new Date((NOW + offset) * 1000).toISOString();
const state = (extra: Record<string, unknown> = {}) => ({
  timestamp: iso(0),
  news: [{ id: "n1" }],
  events: [],
  alerts: [],
  sortie: { id: "s1" },
  archonHunt: { id: "a1" },
  voidTrader: { id: "v1" },
  nightwave: { activation: "2026-01-01T00:00:00.000Z" },
  invasions: [{ id: "i1" }, { id: "i2", completed: true }],
  fissures: [{ id: "f1" }],
  ...extra,
});

test("parses ISO times", () => {
  expect(parseIso("2026-11-15T08:14:13.000Z")).toBe(1_794_730_453);
  expect(parseIso("nope")).toBeUndefined();
});

test("equal states agree; finished invasions and items at the edge are left out", () => {
  expect(differences(state(), state(), NOW)).toEqual([]);
  expect(
    differences(state(), state({ invasions: [{ id: "i1" }] }), NOW)
  ).toEqual([]);
  expect(
    differences(
      state(),
      state({ fissures: [{ id: "f1" }, { id: "edge", expiry: iso(100) }] }),
      NOW
    )
  ).toEqual([]);
});

test("says what differs", () => {
  expect(
    differences(state(), state({ fissures: [{ id: "f1" }, { id: "f2" }] }), NOW)
  ).toEqual(["fissures: 0 only in WFHub, 1 only in Warframe Status"]);
  expect(differences(state({ sortie: null }), state(), NOW)).toEqual([
    "sortie: missing in WFHub",
  ]);
  expect(differences(state({ timestamp: iso(-3600) }), state(), NOW)).toEqual([
    "timestamp: 60 min apart, WFHub is behind",
  ]);
});
