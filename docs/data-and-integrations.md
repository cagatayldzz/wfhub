# Data and integrations

WFHub displays live data from external services. Availability, response shape, and image content are controlled by those services; network failures can affect individual screens.

## Sources

| Content | Source | Use |
| --- | --- | --- |
| World state and activities | `https://api.warframestat.us/{platform}/` (legacy) or `https://wfhub.cagatayldzz.com/api/worldstate/{platform}/{section}.json` (first party) | Home and activity data, including alerts and cycles. Which one is used, and the fallback, is decided by `WorldStateRouter` (see below) |
| Codex catalogue and details | `https://wfhub.cagatayldzz.com/api/` | Category lists and item details; static files in `apps/wfhub-api/data`, made by `apps/wfhub-api` (see its [README](../apps/wfhub-api/README.md)) |
| Recent market orders and items | `https://api.warframe.market/v2/` | Recent buy/sell orders joined with item names and icons |
| Artwork and banners | `https://wfhub.cagatayldzz.com/public/` and `https://wfhub.cagatayldzz.com/api/events.json` | Home banners, activity icons, and Codex artwork |
| Market artwork and item pages | `https://warframe.market/` | Item icons and links to market listings |

The supported platform codes in the iOS app are `pc`, `xb1`, `swi`, and `ps4`. These codes are used to construct world-state URLs.

## Own endpoints

All WFHub endpoints live on `https://wfhub.cagatayldzz.com/`: `/api/{category}.json`, `/api/{category}/{slug}.json`, `/api/mastery/{category}.json`, `/api/events.json`, `POST /api/feedback`, the API docs at `/api/`, and the legal pages `/legal/contact`, `/legal/privacy-policy`, `/legal/privacy-choices` and `/legal/terms-of-service`. Changing a path or a JSON shape affects released app versions, so keep them compatible.

## Client behavior

Both clients fetch the addresses of the shared core (`crates/wfhub-core`, module `urls`) and hand the JSON text back to it. The iOS client uses `URLSession` and its own image cache; the Android client uses `HttpURLConnection` and Coil.

The iOS client stores preferences with `AppStorage`. Home, market, and activity screens periodically refresh while their tasks are active; data screens also provide pull-to-refresh.

The app should not assume that an optional API field or image is always present. When adding a screen, handle empty data and failed requests, and avoid displaying raw identifiers when a user-facing name is available.

## World state providers and rollout

The apps ask one of two providers for the world state; `crates/wfhub-core/src/provider.rs` decides which addresses to try, so iOS and Android behave the same.

- **Selection (opt-in).** `legacy` is the default: only api.warframestat.us is used (this is also the rollback). `wfhub` asks the first-party API first and the legacy API second. iOS: `WFHubWorldStateProvider` in `project.yml`/Info.plist; Android: `WFHUB_WORLDSTATE_PROVIDER` or `-Pwfhub.worldstate`. A device can be switched without a build (`worldStateProvider` in the app's preferences).
- **Sections the first party does not serve** stay on the legacy provider (`FIRST_PARTY_UNSUPPORTED`; today `arbitration`, whose schedule is not in the game's own state).
- **Bounded fallback.** At most one request per provider. Timeouts, network errors, 408, 429 and 5xx (and 404 from the first party) move on to the next provider; other 4xx stop. A provider that failed is left alone for a while (1 minute first party, 5 minutes legacy), so a community service is not hammered.
- **Freshness.** A first-party answer flagged `x-worldstate-stale` (copy older than 30 minutes) is kept, the legacy provider is asked, and only if that fails the stale answer is shown, with a "showing the last data that loaded" note.
- **The gate.** Before switching the default to `wfhub`: `bun run test` must pass. `crates/wfhub-core/tests/worldstate_compat.rs` feeds every section of every platform's recorded game state through the API's parser and then through the readers the apps use.

## Home screen refresh

`merge_home` (core) puts each refresh over what the screen shows, section by section: a section that failed keeps its last value and is listed in `stale`; a section that succeeded replaces it, even when empty; a platform change keeps nothing of the old platform.
