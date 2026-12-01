// What a route answers, and how it becomes a Response. Port of the `Reply` of routes.rs and `respond` of worker/src/lib.rs.

export type Reply = { status: number; body: string; cache: string; contentType: string };

export const JSON_TYPE = "application/json; charset=utf-8";
export const SHORT = "public, max-age=300, stale-while-revalidate=3600";

export const json = (status: number, body: string, cache: string): Reply => ({ status, body, cache, contentType: JSON_TYPE });
export const notFound = (): Reply => ({ status: 404, body: "Not found\n", cache: "no-store", contentType: "text/plain; charset=utf-8" });
export const methodNotAllowed = (): Reply => ({ status: 405, body: "Method not allowed\n", cache: "no-store", contentType: "text/plain; charset=utf-8" });
export const errorReply = (status: number, message: string): Reply => json(status, JSON.stringify({ error: message }), "no-store");

/** `isPublic` routes may be read from any website (CORS); the admin routes may not. */
export function respond(reply: Reply, isPublic = true, extra: Record<string, string> = {}): Response {
  const headers = new Headers({ "content-type": reply.contentType, "cache-control": reply.cache, "x-content-type-options": "nosniff", ...extra });
  if (isPublic) headers.set("access-control-allow-origin", "*");
  return new Response(reply.body, { status: reply.status, headers });
}
