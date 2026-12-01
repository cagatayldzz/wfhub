import { respond } from "../../../server/http";
import { dataFile } from "../../../server/routes";

export const dynamic = "force-dynamic";

export async function GET() {
  return respond(await dataFile("/data/events.json"));
}
