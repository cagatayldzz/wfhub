// The Worker in front of the site: `/api/*` goes to the API (the vinext build with `WFHUB_TARGET=api`); everything else is a static
// file that Cloudflare serves itself (`assets.run_worker_first` in wrangler.jsonc), so the pages never wake this Worker up.
// It also has the cron trigger: it keeps the game state fresh and runs the status checks.
import vinext from "vinext/server/fetch-handler";

import { runScheduled } from "../server/cron";

export default {
  ...vinext,
  async scheduled(
    event: { scheduledTime: number },
    _env: unknown,
    ctx: { waitUntil(work: Promise<unknown>): void }
  ) {
    ctx.waitUntil(runScheduled(event.scheduledTime));
  },
};
