import { submit } from "../../../server/feedback";
import { errorReply, respond } from "../../../server/http";

export const dynamic = "force-dynamic";

export async function POST(request: Request) {
  try {
    return respond(await submit(request));
  } catch {
    return respond(errorReply(503, "Service unavailable"));
  }
}
