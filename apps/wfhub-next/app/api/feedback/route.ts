import { errorReply, respond } from "../../../server/http";
import { submit } from "../../../server/feedback";

export const dynamic = "force-dynamic";

export async function POST(request: Request) {
  try {
    return respond(await submit(request));
  } catch {
    return respond(errorReply(503, "Service unavailable"));
  }
}
