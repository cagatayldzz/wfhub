// The route handlers of `app/api`, called the way the framework calls them, against the real data files and the game-state fixtures.
import { expect, test } from "bun:test";
import { join } from "node:path";

process.env.WFHUB_DATA_DIR = join(import.meta.dir, "..", "data");
process.env.WFHUB_WORLDSTATE_FIXTURES = join(import.meta.dir, "fixtures");

const { GET: category } = await import("../app/api/[category]/route");
const { GET: item } = await import("../app/api/[category]/[slug]/route");
const { GET: mastery } = await import("../app/api/mastery/[name]/route");
const { GET: events } = await import("../app/api/events.json/route");
const { GET: health } = await import("../app/api/health/route");
const { GET: openapi } = await import("../app/api/swagger/openapi.json/route");
const { GET: docs } = await import("../app/api/route");
const { GET: platformAll } =
  await import("../app/api/worldstate/[platform]/route");
const { GET: platformSection } =
  await import("../app/api/worldstate/[platform]/[section]/route");
const { GET: status } = await import("../app/api/status/route");
const { POST: feedback } = await import("../app/api/feedback/route");
const { CATALOGUE_CATEGORIES, MASTERY_CATEGORIES, bucketName, itemReply } =
  await import("../server/routes");

const req = (path = "/") => new Request(`https://wfhub.test${path}`);
const call = (
  handler: (...a: never[]) => unknown,
  params: Record<string, string> = {},
  path?: string
) =>
  (
    handler as (
      r: Request,
      c: { params: Promise<Record<string, string>> }
    ) => Promise<Response>
  )(req(path), { params: Promise.resolve(params) });

test("the catalogue, mastery, events and health routes", async () => {
  const warframes = await call(category, { category: "warframes.json" });
  expect(warframes.status).toBe(200);
  expect(warframes.headers.get("access-control-allow-origin")).toBe("*");
  expect(warframes.headers.get("cache-control")).toBe(
    "public, max-age=300, stale-while-revalidate=3600"
  );
  expect(Array.isArray(await warframes.json())).toBe(true);

  const excalibur = await call(item, {
    category: "warframes",
    slug: "excalibur.json",
  });
  expect(excalibur.status).toBe(200);
  expect((await excalibur.json()).slug).toBe("excalibur");

  expect((await call(mastery, { name: "k-drive.json" })).status).toBe(200);
  expect(Array.isArray(await (await call(events)).json())).toBe(true);
  expect(await (await call(health)).json()).toBe("ok");
  expect((await call(openapi)).status).toBe(200);
  expect((await call(docs)).status).toBe(308);
});

test("refuses what is not a route", async () => {
  for (const params of [
    { category: "nothing.json" },
    { category: "warframes" }, // no .json
    { category: "mastery.json" },
  ])
    expect((await call(category, params)).status).toBe(404);
  for (const params of [
    { category: "warframes", slug: "Excalibur.json" },
    { category: "warframes", slug: "..%2Fx.json" },
    { category: "nothing", slug: "excalibur.json" },
    { category: "warframes", slug: "excalibur" },
    { category: "warframes", slug: "no-such-warframe.json" },
  ])
    expect((await call(item, params)).status).toBe(404);
  expect((await call(mastery, { name: "nothing.json" })).status).toBe(404);
});

test("worldstate routes, aliases and the age header", async () => {
  const all = await call(platformAll, { platform: "pc.json" });
  expect(all.status).toBe(200);
  expect(all.headers.get("x-worldstate-age")).not.toBeNull();
  expect(Object.keys(await all.json())).toContain("fissures");

  const sortie = await call(platformSection, {
    platform: "ps5",
    section: "sortie.json",
  });
  expect(sortie.status).toBe(200);
  expect((await call(platformAll, { platform: "ps5.json" })).status).toBe(200);

  for (const [platform, section] of [
    ["ps3", "fissures.json"],
    ["pc", "nope.json"],
    ["pc", "fissures"],
  ])
    expect((await call(platformSection, { platform, section })).status).toBe(
      404
    );
  expect((await call(platformAll, { platform: ".json" })).status).toBe(404);
  expect((await call(platformAll, { platform: "pc" })).status).toBe(404);
});

test("without a database the status and feedback answer 503, not an error", async () => {
  expect((await call(status)).status).toBe(503);
  const post = await (feedback as (r: Request) => Promise<Response>)(
    new Request("https://wfhub.test/api/feedback", {
      method: "POST",
      headers: {
        "content-type": "application/json",
        "cf-connecting-ip": "203.0.113.5",
      },
      body: JSON.stringify({
        title: "Title",
        category: "bug",
        message: "long enough message",
      }),
    })
  );
  expect(post.status).toBe(503);
  const wrongType = await (feedback as (r: Request) => Promise<Response>)(
    new Request("https://wfhub.test/api/feedback", {
      method: "POST",
      body: "x",
    })
  );
  expect(wrongType.status).toBe(415);
});

test("categories are distinct and item buckets are named by the first character", () => {
  for (const list of [CATALOGUE_CATEGORIES, MASTERY_CATEGORIES])
    expect(new Set(list).size).toBe(list.length);
  expect(bucketName("excalibur")).toBe("e");
  expect(bucketName("9x")).toBe("9");
  expect(bucketName("-x")).toBeUndefined();
  const bucket = '{"ember":{"name":"Ember"},"equinox":{"name":"Equinox"}}';
  expect(itemReply(bucket, "ember").body).toBe('{"name":"Ember"}');
  expect(itemReply(bucket, "excalibur").status).toBe(404);
  expect(itemReply(null, "ember").status).toBe(404);
});
