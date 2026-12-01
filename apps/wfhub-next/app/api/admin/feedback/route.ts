// The owner's list of feedback (Cloudflare Access). Not open to other websites: no CORS header.
import { errorReply, respond } from "../../../../server/http";
import { list } from "../../../../server/feedback";

export const dynamic = "force-dynamic";

export async function GET(request: Request) {
  try {
    return respond(await list(request), false);
  } catch {
    return respond(errorReply(503, "Service unavailable"), false);
  }
}
