-- Stores a refreshed game state only when it is not older than the one already stored: a slow refresh that finishes after a newer one
-- (two data centres, the cron and a request) must not take its place. The game's own clock (`state_time`) decides, and for the same
-- state the later fetch (it only makes the copy younger). `changes` is 0 when the stored state was kept.
INSERT INTO worldstate (platform, state_time, fetched_at, body) VALUES (?1, ?2, ?3, ?4)
ON CONFLICT(platform) DO UPDATE SET state_time = excluded.state_time, fetched_at = excluded.fetched_at, body = excluded.body
WHERE excluded.state_time > worldstate.state_time
   OR (excluded.state_time = worldstate.state_time AND excluded.fetched_at >= worldstate.fetched_at)
