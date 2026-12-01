import openapi from "../../../../server/openapi.json";
import { json, respond } from "../../../../server/http";

export const dynamic = "force-dynamic";

export function GET() {
  return respond(json(200, JSON.stringify(openapi), "no-cache"));
}
