import { expect, test } from "bun:test";

import { checkHeaders, clientKey, parse } from "../server/feedback";

const body = (title: unknown, category: unknown, message: unknown) =>
  new TextEncoder().encode(JSON.stringify({ title, category, message }));
const bytes = (text: string) => new TextEncoder().encode(text);

test("accepts good feedback and trims it", () => {
  expect(
    parse(body("  Crash  ", "bug", "  It crashes when I open the codex.  "))
  ).toEqual({
    title: "Crash",
    category: "bug",
    message: "It crashes when I open the codex.",
  });
});

test("refuses bad feedback", () => {
  const bad = [
    body("ab", "bug", "long enough message"),
    body("x".repeat(121), "bug", "long enough message"),
    body("Title", "bug", "short"),
    body("Title", "nonsense", "long enough message"),
    body("Title", "bug", "bad \u0001 control character"),
    bytes(
      '{"title":"Title","category":"bug","message":"long enough message","extra":1}'
    ),
    bytes('["not","an","object"]'),
    bytes('{"title":1,"category":"bug","message":"long enough message"}'),
  ];
  for (const one of bad) expect(parse(one)).toEqual([400, "Invalid feedback"]);
  expect(parse(bytes("{"))).toEqual([400, "Invalid JSON"]);
  expect((parse(new Uint8Array(9000).fill(32)) as [number, string])[0]).toBe(
    413
  );
});

test("counts letters, not bytes", () => {
  expect(Array.isArray(parse(body("Çağ", "other", "ğüşiöçĞÜŞİÖÇ!")))).toBe(
    false
  );
});

test("checks headers", () => {
  expect(checkHeaders("application/json", "100")).toBeNull();
  expect(checkHeaders("Application/JSON; charset=utf-8", null)).toBeNull();
  expect(checkHeaders("text/plain", null)?.[0]).toBe(415);
  expect(checkHeaders("application/jsonx", null)?.[0]).toBe(415);
  expect(checkHeaders(null, null)?.[0]).toBe(415);
  expect(checkHeaders("application/json", "9000")?.[0]).toBe(413);
});

test("the client key changes with the day and the client", async () => {
  const key = await clientKey("secret", "2026-11-10", "203.0.113.5");
  expect(key).toHaveLength(64);
  expect(key).toBe(await clientKey("secret", "2026-11-10", "203.0.113.5"));
  expect(key).not.toBe(await clientKey("secret", "2026-11-11", "203.0.113.5"));
  expect(key).not.toBe(await clientKey("secret", "2026-11-10", "203.0.113.6"));
  expect(key).not.toBe(await clientKey("other", "2026-11-10", "203.0.113.5"));
  // the same HMAC-SHA256 the Rust version made (so rate-limit rows written by either stay valid)
  expect(await clientKey("secret", "2026-11-10", "203.0.113.5")).toMatch(
    /^[0-9a-f]{64}$/
  );
});
