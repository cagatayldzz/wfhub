# Data and integrations

WFHub displays live data from external services. Availability, response shape, and image content are controlled by those services; network failures can affect individual screens.

## Sources

| Content | Source | Use |
| --- | --- | --- |
| World state and activities | `https://api.warframestat.us/{platform}/` (legacy) or `https://wfhub.cagatayldzz.com/api/worldstate/{platform}/{section}.json` (first party) | Home and activity data, including alerts and cycles. Which one is used, and the fallback, is decided by `WorldStateRouter` (see below) |
| Codex catalogue and details | `https://wfhub.cagatayldzz.com/api/` | Category lists and item details; static files in `apps/wfhub-api/data`, made by `apps/wfhub-api` (see its [README](../apps/wfhub-api/README.md)) |
| Crafting recipes | `https://wfhub.cagatayldzz.com/api/recipes…` | Components and quantities; static files made from WFCD `warframe-items` (MIT), provenance in `/api/recipes.json` |
| Market orders and items | `https://api.warframe.market/v2/` | Recent buy/sell orders, and the best orders of an item from online players, joined with item names and icons; sends the chosen platform, crossplay on |
| Artwork and banners | `https://wfhub.cagatayldzz.com/public/` and `https://wfhub.cagatayldzz.com/api/events.json` | Home banners, activity icons, and Codex artwork |
| Market artwork and item pages | `https://warframe.market/` | Item icons and links to market listings |

The supported platform codes in the iOS app are `pc`, `xb1`, `swi`, and `ps4`. These codes are used to construct world-state URLs.

## Own endpoints

All WFHub endpoints live on `https://wfhub.cagatayldzz.com/`: `/api/{category}.json`, `/api/{category}/{slug}.json`, `/api/search.json`, `/api/mastery/{category}.json`, `/api/events.json`, `POST /api/feedback`, the API docs at `/api/`, and the legal pages `/legal/contact`, `/legal/privacy-policy`, `/legal/privacy-choices` and `/legal/terms-of-service`. Changing a path or a JSON shape affects released app versions, so keep them compatible.

## Client behavior

Both clients fetch the addresses of the shared core (`crates/wfhub-core`, module `urls`) and hand the JSON text back to it. The iOS client uses `URLSession` and its own image cache; the Android client uses `HttpURLConnection` and Coil.

The iOS client stores preferences with `AppStorage`. Home, market, and activity screens periodically refresh while their tasks are active; data screens also provide pull-to-refresh.

The app should not assume that an optional API field or image is always present. When adding a screen, handle empty data and failed requests, and avoid displaying raw identifiers when a user-facing name is available.

## World state providers and rollout

The apps ask one of two providers for the world state; `crates/wfhub-core/src/provider.rs` decides which addresses to try, so iOS and Android behave the same.

- **Selection.** The player chooses on the welcome screens or in Settings ("WFHub API" or "Warframe Status"); the choice is kept in the app's preferences (`worldStateProvider`). While nothing was chosen the build's default applies: `legacy` (iOS: `WFHubWorldStateProvider` in `project.yml`/Info.plist; Android: `WFHUB_WORLDSTATE_PROVIDER` or `-Pwfhub.worldstate`). `legacy` uses only api.warframestat.us; `wfhub` asks the first-party API first and the legacy API second.
- **Offer to switch.** When a game state section of the Home screen fails with `legacy`, the screen offers the WFHub API (`alternative_provider`); choosing it loads the screen again.
- **Sections the first party does not serve** stay on the legacy provider (`FIRST_PARTY_UNSUPPORTED`; today `arbitration`, whose schedule is not in the game's own state).
- **Bounded fallback.** At most one request per provider. Timeouts, network errors, 408, 429 and 5xx (and 404 from the first party) move on to the next provider; other 4xx stop. A provider that failed is left alone for a while (1 minute first party, 5 minutes legacy), so a community service is not hammered.
- **Freshness.** A first-party answer flagged `x-worldstate-stale` (copy older than 30 minutes) is kept, the legacy provider is asked, and only if that fails (for any reason) the stale answer is shown, with a "showing the last data that loaded" note, on the Home screen too.
- **The gate.** Before switching the default to `wfhub`: `bun run test` must pass. `crates/wfhub-core/tests/worldstate_compat.rs` feeds every section of every platform's recorded game state through the API's parser and then through the readers the apps use.

## Failed requests

A client reports what it saw (`TransportFailure`: an HTTP status, a `URLError` code, the exception's classes, or an unreadable answer) and the core names it (`crates/wfhub-core/src/failure.rs`): timeout, offline, HTTP, decoding, or stale. Screens show only the translated text of the category, never the error's own message. A cancellation has no category and is not shown. `tests/fixtures/network_failures.json` holds each failure as both clients see it; add a row when a new one is mapped.

## Daily checklist

The objectives on the Home screen are ticked by the player: nothing is read from or sent to a game account, and the marks are not synced between devices by the app. `crates/wfhub-core/src/objectives.rs` owns the built-in list and the resets: daily at 00:00 UTC, weekly on Monday at 00:00 UTC, the Sortie at 12:00 Eastern Time (16:00 UTC in US daylight saving time, 17:00 otherwise). A mark counts only in the period it was made in. Each app keeps one text (`objectives`) in its preferences, which the device's own backup may include.

## Home screen refresh

`merge_home` (core) puts each refresh over what the screen shows, section by section: a section that failed keeps its last value and is listed in `stale`, as is one the provider could only answer with an old copy; a section that succeeded replaces it, even when empty; a platform change keeps nothing of the old platform.
