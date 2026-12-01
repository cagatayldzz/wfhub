import { json, respond } from "../../../server/http";

export const dynamic = "force-dynamic";

export function GET() {
  return respond(json(200, '"ok"', "no-store"));
}
