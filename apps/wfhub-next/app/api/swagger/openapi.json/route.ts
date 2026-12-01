import { json, respond } from "../../../../server/http";
import openapi from "../../../../server/openapi.json";

export const dynamic = "force-dynamic";

export function GET() {
  return respond(json(200, JSON.stringify(openapi), "no-cache"));
}
