// The conditional write of a refreshed state, run on SQLite (D1's engine) with the real migration and the real statement.
import assert from "node:assert/strict";
import { readFileSync } from "node:fs";
import { DatabaseSync } from "node:sqlite";
import test from "node:test";

const migration = readFileSync(new URL("../migrations/0004_worldstate.sql", import.meta.url), "utf8");
const upsert = readFileSync(new URL("../src/upsert_worldstate.sql", import.meta.url), "utf8");

function database() {
  const db = new DatabaseSync(":memory:");
  db.exec(migration);
  const write = (platform, stateTime, fetchedAt, body) => db.prepare(upsert).run(platform, stateTime, fetchedAt, body).changes;
  const read = (platform = "pc") => db.prepare("SELECT state_time, fetched_at, body FROM worldstate WHERE platform = ?").get(platform);
  return { write, read };
}

test("the first state is stored", () => {
  const { write, read } = database();
  assert.equal(write("pc", 100, 1000, "a"), 1);
  assert.deepEqual({ ...read() }, { state_time: 100, fetched_at: 1000, body: "a" });
});

test("a newer game clock replaces the stored state", () => {
  const { write, read } = database();
  write("pc", 100, 1000, "a");
  assert.equal(write("pc", 160, 1001, "b"), 1);
  assert.equal(read().body, "b");
});

test("an out-of-order refresh cannot regress the stored state", () => {
  const { write, read } = database();
  write("pc", 160, 1000, "newer");
  // A slower request that read the game earlier finishes later (even with a later fetched_at): rejected, nothing changed.
  assert.equal(write("pc", 100, 1005, "older"), 0);
  assert.deepEqual({ ...read() }, { state_time: 160, fetched_at: 1000, body: "newer" });
});

test("the same state fetched later only makes the copy younger; fetched earlier it is ignored", () => {
  const { write, read } = database();
  write("pc", 100, 1000, "a");
  assert.equal(write("pc", 100, 1060, "a"), 1);
  assert.equal(read().fetched_at, 1060);
  assert.equal(write("pc", 100, 1030, "a"), 0);
  assert.equal(read().fetched_at, 1060);
});

test("platforms do not affect each other", () => {
  const { write, read } = database();
  write("pc", 160, 1000, "pc");
  assert.equal(write("xb1", 100, 1000, "xb1"), 1);
  assert.equal(read("pc").body, "pc");
  assert.equal(read("xb1").body, "xb1");
});
