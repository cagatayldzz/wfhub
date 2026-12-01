import { errorReply, respond } from "../../../server/http";
import { report } from "../../../server/status";

export const dynamic = "force-dynamic";

export async function GET() {
  try {
    return respond(await report());
  } catch {
    return respond(errorReply(503, "Service unavailable"));
  }
}
