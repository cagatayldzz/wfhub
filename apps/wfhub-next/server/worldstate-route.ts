// `GET /api/worldstate/{platform}.json` (every section) and `/api/worldstate/{platform}/{section}.json` (one).
import { gameState, STALE_AFTER_SECONDS } from "./game";
import { notFound, respond } from "./http";
import { stripJson } from "./routes";
import { platform as platformOf, SECTIONS } from "./worldstate";

/**
 * `platform` and `section` are the path segments as they are in the URL (the
 * last one ends in `.json`).
 */
export async function worldstateResponse(
  platform: string,
  section?: string
): Promise<Response> {
  const name = platformOf(
    section === undefined ? (stripJson(platform) ?? "") : platform
  );
  if (name === undefined) return respond(notFound());
  let sectionName: string | undefined;
  if (section !== undefined) {
    const stripped = stripJson(section);
    sectionName = SECTIONS.find((candidate) => candidate === stripped);
    if (sectionName === undefined) return respond(notFound());
  }
  let answer: Awaited<ReturnType<typeof gameState>>;
  try {
    answer = await gameState(name, sectionName);
  } catch (error) {
    answer = {
      reply: {
        ...notFound(),
        status: 503,
        body: JSON.stringify({
          error: "Game state unavailable",
          reason: String(error),
        }),
        cache: "no-store",
        contentType: "application/json; charset=utf-8",
      },
    };
  }
  const extra: Record<string, string> = {};
  if (answer.age !== undefined) {
    extra["x-worldstate-age"] = String(answer.age);
    if (answer.age > STALE_AFTER_SECONDS) extra["x-worldstate-stale"] = "1";
  }
  return respond(answer.reply, true, extra);
}
