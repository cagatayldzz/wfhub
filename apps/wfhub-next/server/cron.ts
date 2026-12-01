// The cron trigger (every minute): keep the game state at most ~3 minutes old, so requests never wait for the game. Every 5th minute:
// the status checks (they read the state too, so they are made after it was refreshed). Port of `scheduled` in worker/src/lib.rs.
import { keepFresh } from "./game";
import { runChecks } from "./status";

/**
 * `scheduledTime` is the trigger's time in milliseconds
 * (`event.scheduledTime`).
 */
export async function runScheduled(scheduledTime: number): Promise<void> {
  await keepFresh(120);
  if (Math.floor(scheduledTime / 60_000) % 5 === 0) {
    try {
      await runChecks();
    } catch (error) {
      console.error(`status checks failed: ${error}`);
    }
  }
}
