# WFHub API

The API behind `https://wfhub.cagatayldzz.com/api`: the Warframe Codex catalogue, mastery checklists, event banners, the
**live game state** (fissures, cycles, Baro, ...) and a feedback endpoint. Swagger documentation: `/api/`.

- [How it works](#how-it-works)
- [Project layout](#project-layout)
- [Commands](#commands)
- [Routes](#routes)
- [World state](#world-state)
- [Codex catalogue](#codex-catalogue)
- [Crafting recipes](#crafting-recipes)
- [Dataset versions](#dataset-versions)
- [Mastery and events](#mastery-and-events)
- [Feedback](#feedback)
- [Deploying](#deploying)

## How it works

The site and the API are **one Cloudflare Worker** (`wrangler.jsonc` at the repository root). `/api` and `/api/*` go to the Worker, which is
Rust compiled to WASM; everything else is served from the static site (`apps/wfhub-web`, built with Vite).

- **Almost everything is a static file.** The catalogue, mastery lists, banners and name tables are files in `apps/wfhub-api/data`.
  `scripts/web/build-site.sh` copies them into the site (served at `/data`) and the Worker only reads them. To change the data you edit a file and deploy.
- **The live game state is the exception.** The Worker fetches it from Warframe's server (through a proxy), keeps it in D1 and parses it per request
  (see [World state](#world-state)).
- **Feedback** is the only thing users write (D1).
- **The compiled Worker is committed** (`worker/dist`): Cloudflare's build has no Rust. `cf:deploy` refuses to deploy a `dist` that does not match
  the Rust sources (`scripts/api/check-worker.sh`), so run `bun run api:build` and commit the result whenever `src/`, `worker/src/` (Rust or `tunnel.js`)
  or a `Cargo` file changes.

## Project layout

```text
src/                      the library: everything that can be tested without the Worker
  lib.rs
  routes.rs               the routes as plain functions (method + path -> what to answer)
  feedback.rs             which feedback is accepted
  catalogue.rs            makes the catalogue files (tool and tests only)
  manifest.rs             writes and checks the dataset manifests (tool and tests only)
  recipes.rs              makes the crafting recipe files (tool and tests only)
  worldstate/             the live game state parser (pure functions of the raw state and the names)
    mod.rs                platforms, sections, parse_section / parse_all
    names.rs              names of nodes, missions, items (tables + shards)
    value.rs              reading the raw state: dates, ids, rewards, the fields every timed thing has
    cycles.rs             Cetus, Cambion, Earth, Vallis, Zariman, Duviri
    missions.rs           fissures, sortie, archon hunt, alerts, invasions, arbitration, sentient outposts
    store.rs              Baro Ki'Teer, daily deals, flash sales, Steel Path
    community.rs          events, news, Nightwave, Simaris, construction
  bin/                    export-catalogue, export-recipes, export-worldstate: make the files in data/
worker/                   the Cloudflare Worker: glue between the site's files, D1, the game and the library
  src/lib.rs              the router
  src/worldstate.rs       fetch, store and cache the game state
  src/tunnel.js           HTTPS through an HTTP proxy (CONNECT tunnel), see World state
  src/feedback.rs         feedback in D1
  src/access.rs           Cloudflare Access check for the admin route
  migrations/             D1 migrations (feedback, worldstate)
  dist/                   the compiled Worker, committed
swagger/                  the API documentation: the Swagger UI page and openapi.json (copied to /swagger, answered at /api/)
status/                   the public status page (plain HTML, JavaScript and CSS; served at /status/, reads /api/status)
feedback/                 the owner's feedback list (served at /feedback/, reads /api/admin/feedback behind Cloudflare Access)
_headers                  the cache rules of data/, swagger/, status/ and feedback/; scripts/web/build-site.sh appends it to the site's own
data/                     what the Worker serves (copied to /data)
  events.json             the banners (by hand)
  mastery/<name>.json     mastery checklists (made by mastery:sync)
  catalogue/              made by catalogue:export: <category>.json, <category>/<first character of slug>.json and manifest.json
  recipes/                made by recipes:export: index.json, then like catalogue/
  worldstate/             made by worldstate:export: tables.json, names/<shard>.json and manifest.json
tests/                    routes, feedback, static data, manifests, the parser (fixtures/ has a real state of every platform)
.sources/                 downloaded WFCD sources, not committed (scripts/fetch-*.sh at the repository root)
```

The Swagger page and `openapi.json` are in `swagger/` (edited by hand); `scripts/web/build-site.sh` copies them into the site (served at `/swagger`), and the Worker answers `/api/` with them.

## Commands

Run from the repository root.

```sh
bun run web                 # the website and /api together on http://localhost:3000 (wrangler dev)
bun run api:test            # cargo test: routes, feedback, static files, the parser
bun run api:build           # compile the Worker into worker/dist (commit the result)
bun run format:rust
bun run catalogue:fetch     # download the WFCD item files
bun run catalogue:export    # write data/catalogue
bun run market:export       # map market items to the Codex
bun run recipes:export      # write data/recipes
bun run worldstate:fetch    # download warframe-worldstate-data (nodes, languages)
bun run worldstate:export   # write data/worldstate
bun run cf:deploy           # check dist, build the site, apply D1 migrations, deploy
```

## Routes

All under `/api`. Every answer carries `Access-Control-Allow-Origin: *`; anything else is `404`, a wrong method `405`.

| Route | Answer |
| --- | --- |
| `GET /api/` | Swagger UI (`/api/swagger/openapi.json` is the description) |
| `GET /api/health` | `"ok"` |
| `GET /api/{category}.json` | the items of a Codex category, e.g. `/api/warframes.json` |
| `GET /api/{category}/{slug}.json` | one item, e.g. `/api/warframes/excalibur.json` |
| `GET /api/recipes.json` | provenance, counts and flagged problems of the recipes |
| `GET /api/recipes/{category}.json` | the craftable items of a category |
| `GET /api/recipes/{category}/{slug}.json` | one recipe, e.g. `/api/recipes/secondary/akbolto.json` |
| `GET /api/manifest/{dataset}.json` | the [version](#dataset-versions) of `catalogue` or `worldstate` |
| `GET /api/search.json` | the global search index: every item as `[slug, name, image]` by category, made with the catalogue |
| `GET /api/events.json` | the banners (`data/events.json`) |
| `GET /api/mastery/{category}.json` | a mastery checklist; `/api/mastery/updated.json` says when each was made |
| `GET /api/worldstate/{platform}.json` | every section of the live game state. Platforms: `pc`, `xb1`, `ps4`, `swi` (`ps5` and `mob` are aliases) |
| `GET /api/worldstate/{platform}/{section}.json` | one section: alerts, arbitration, archonHunt, cambionCycle, cetusCycle, constructionProgress, dailyDeals, duviriCycle, earthCycle, events, fissures, flashSales, invasions, news, nightwave, sentientOutposts, simaris, sortie, steelPath, vallisCycle, voidTrader, zarimanCycle |
| `POST /api/feedback` | stores anonymous feedback |
| `GET /api/admin/feedback` | lists feedback (behind Cloudflare Access, not public) |

## World state

`/api/worldstate/...` replaces `api.warframestat.us`. The Worker parses Warframe's own `worldState.php`
(`api.warframe.com`, `api-xb1`, `api-ps4`, `api-swi`; all `https://{host}.warframe.com/cdn/worldState.php`, about 165 KB, 27 KB gzipped) into the
same JSON shapes as warframe-status. The parser is pure Rust (`src/worldstate/`, tested with real states in `tests/fixtures`).

### The path of a request

```text
request ─▶ 1. parsed answer in the Cache API (≤ 60 s, and         hit: answered, nothing is parsed
              │      never past the next transition)
              │ miss
              ▼
           2. raw state in the Cache API (5 min)            hit: parse it
              │ miss
              ▼
           3. raw state in D1, table `worldstate`           younger than 5 min: parse it
              │ older or missing                            (one copy shared by all data centres)
              ▼
           4. the game, through the proxy                   store it in D1 (only if not older than the stored
              │ proxy or game fails                         state) and in the cache, parse it
              ▼
           5. the last copy in D1, flagged `x-worldstate-stale`; `503` with a `reason` only when there is none
```

Headers: `x-worldstate-age` is the age of the copy (seconds since it was fetched from the game); `x-worldstate-stale: 1` means it is over 30 minutes old.

**Some of an answer depends on the clock**: the phase of a cycle, which fissures and alerts are still running. So a parsed answer is reused for at most a minute
**and never past the next moment something in it starts or ends** (`worldstate::valid_until_for`: the earliest `activation`/`expiry` ahead in the answer, and the
exact moment a cycle changes phase, which can be up to a minute after the rounded `expiry` it shows). `Cache-Control: max-age` of the response follows the same
bound, and there is no `stale-while-revalidate`: an answer past its transition is made again before it is sent. There is no `eta`, `timeLeft` or `expired` string:
the client counts down from `activation` and `expiry`.

A cycle that needs an anchor from the state (Cetus, Cambion, Zariman: the end of the Cetus bounties) is never made up when the state has none: the section
answers `503` (`null` in the whole-state answer), and the apps fall back to another provider.

**Refreshes cannot go back in time.** Two refreshes can finish out of order (the cron, two data centres). D1 only takes a state when its game clock (`Time`) is
newer, or equal with a later fetch (`worker/src/upsert_worldstate.sql`); when it keeps the stored one, that one is answered and cached. A failed refresh never touches
the stored state.

**The socket tunnel** (`worker/src/tunnel.js`) closes its sockets and releases its stream locks on every exit, including the timeout; it checks the HTTP framing
(status line, headers, chunked or `Content-Length`, truncated bodies) and bounds both the compressed (3 MB) and the decompressed (12 MB) size. Its tests:
`cd apps/wfhub-api/worker && node --import ./tests/register.mjs --test tests/` (also the conditional write, run on SQLite).

### The proxy

The game's server answers an empty `403` to Cloudflare's addresses (and to GitHub Actions, Azure, AWS), whatever the headers. So the Worker reaches
it through an HTTP proxy, [Webshare](https://dashboard.webshare.io/dashboard) (free plan: 10 shared proxies, 1 GB of traffic a month).

`fetch` cannot use a proxy, and workers-rs's `start_tls()` cannot say which host the certificate must match. So `worker/src/tunnel.js` does it with the
sockets API: connect to the proxy, `CONNECT {host}:443` with `Proxy-Authorization`, `startTls({ expectedServerHostname })`, `GET`, then decode chunked and gzip.
(Plain `http://` through the proxy does not work, the game redirects to https.)

Setup, once:

1. Sign in at <https://dashboard.webshare.io/dashboard>. **Proxy > Settings** shows the *Proxy Username* and *Proxy Password*. If they ever leak, change them
   there and update the secret.
2. The secret is the **rotating** address, so one value works whichever of the proxies the game accepts:
   `http://{username}-rotate:{password}@p.webshare.io:80/` (the username with `-rotate`, host `p.webshare.io`, port `80`).
3. Set it on the Worker. You type the value, it never goes into the repository:
   `bunx wrangler secret put WORLDSTATE_PROXY`, or Cloudflare dashboard > Workers > wfhub > Settings > Variables and Secrets.
4. Locally, put `WORLDSTATE_PROXY=...` in `.dev.vars` (gitignored), then `bun run web` (it applies the local D1 migrations).

Test a proxy by hand (should print `200`):

```sh
curl --proxy 'http://USERNAME-rotate:PASSWORD@p.webshare.io:80' -o /dev/null -w '%{http_code}\n' https://api.warframe.com/cdn/worldState.php
```

Traffic: a fetch is about 27 KB. A platform is fetched at most once in 5 minutes (the D1 copy is shared by all data centres), so four platforms requested around
the clock cost at most about 0.9 GB a month. The traffic left is in the Webshare dashboard. When it runs out the Worker keeps answering from the last copy.

### Names and constants

Names (nodes, mission types, items, challenges) come from `data/worldstate`: `tables.json` and 32 name shards (`names/{n}.json`, by hash of the path); a request loads only
the shards its state needs. Refresh them when the game adds content:

```sh
bun run catalogue:fetch      # warframe-items (item names)
bun run worldstate:fetch     # warframe-worldstate-data (nodes, languages)
bun run worldstate:export    # writes data/worldstate
```

Not in the raw state: `arbitration` answers the "unknown" placeholder (as warframe-status does without its extra source); the Vallis, Earth and Duviri constants are the
ones of the WFCD parser; Nightwave reputation is 1000 (daily), 4500 (weekly) and 7000 (elite). The raw state only has English names, so `news.translations` has `en` only.

## Codex catalogue

`bun run catalogue:fetch` downloads the category files of [WFCD / warframe-items](https://github.com/WFCD/warframe-items) and `bun run catalogue:export` turns each into
a list (`name`, `imageName`, `slug`) plus bucket files with the items, named by the first character of the slug, so the Worker never reads more than a small file.
An item keeps the fields of its category (`src/catalogue.rs`: weapons, Warframes, mods, relics and resources have their own).
A field it does not have is left out, never `null`, and one of an unexpected kind is left out and listed in the report.

An item is identified by its `uniqueName`. It keeps the slug it was published with, also after a rename, so the export
reads the files it is about to replace; do not delete them first. Items of the same name are all kept: the others get a hash
of their `uniqueName` in the slug. `catalogue-report.md` lists them and what was left out, with the reason. Run
`recipes:export` and `market:export` after it. Commit the result and deploy; the catalogue changes only when you run it again.

## Crafting recipes

`bun run catalogue:fetch` also downloads `Components.json` and notes the source commit; `bun run recipes:export` writes
`data/recipes` from the same files as the catalogue. Commit the result and deploy.

- **Recipe:** the crafted item (`id`, `category`, `slug` as in the catalogue), `masteryReq`, `buildPrice` (credits), `buildTime` (seconds),
  `skipBuildTimePrice` (platinum), `buildQuantity`, `consumeOnBuild`, `bpCost`, `marketCost` and `components` (`id`, `name`, `imageName`,
  `quantity`, `recipe`). Repeated components are added up.
- **Prerequisites:** a component with a `recipe` (`category/slug`) has to be crafted first.
- **Problems** are listed in `issues` of `recipes.json` and in the `flags` of the recipe: `missing-reference`, `invalid-quantity`, `cycle`.
  `unnamed-recipe` and `duplicate-slug` mean a recipe was left out.
- **Provenance:** `provenance` of `recipes.json`: [WFCD / warframe-items](https://github.com/WFCD/warframe-items) (MIT), the commit and when it was fetched.
- **Limit:** the source has no recipes for parts that are not items (a Warframe's Chassis, a weapon's barrel), so their ingredients are not listed.

## Dataset versions

Each export writes a `manifest.json` beside its files, answered at `/api/manifest/catalogue.json` and `/api/manifest/worldstate.json`:

| Field | Value |
| --- | --- |
| `schemaVersion` | `1`; goes up when the manifest or the layout of the files changes incompatibly |
| `dataset` | `catalogue` or `worldstate` |
| `generatedAt` | when the export ran (UTC) |
| `sourceRevision` | the WFCD commit of each source repository; `null` for data exported before this was recorded |
| `counts` | catalogue: items per category; world state: `tables` and `names` |
| `contentChecksum` | SHA-256 of one `<sha256>  <path>` line (two spaces, newline) per file, in path order |
| `files` | `path` (under `/data/{dataset}/`), `bytes` and `sha256` of each file |

The data changed when `contentChecksum` differs from the one a client kept; it does not depend on the time or the source revision. The files
are cached for up to an hour (`/data/`), so a file that does not match its `sha256` right after a deploy is an older copy: try again later.

`bun run api:test` fails when a committed manifest does not match its files. Do not edit the exported files by hand: export them again.

## Market cross-links

warframe.market and the Codex name items differently. After `bun run catalogue:fetch` (which also downloads the market's item list), `bun run market:export` writes
`crates/wfhub-core/data/market-codex.json`, which the apps' core is built with, and [`market-map-report.md`](market-map-report.md): what is ambiguous, what is unmatched
and how many Codex entries have no market item. An item is linked by its `gameRef` (the `uniqueName` of the Codex item; a relic leads to its Intact page, and every
refinement leads back), or by name for mods, arcanes and fish. Ambiguous matches are not linked. Review the diff of both files before committing; to decide a case by
hand, add it to `market-overrides.json` (market slug to a list of `<category>/<slug>`, empty for "do not link"). Run it again after `catalogue:export`.

## Mastery and events

`GET /api/mastery/warframes.json` returns the main Warframe checklist as an array of `{ "name", "image", "level", "mastery" }`. The lists are made from the
[Warframe Wiki checklist](https://wiki.warframe.com/w/Mastery_Rank_Checklist) by `scripts/api/sync-mastery.mjs`; do not edit them by hand, except for an `id` (below).
Founder exclusives are in their own lists. Image URLs point to the thumbnails shown in the wiki checklist.

```sh
bun run mastery:check   # what is new on the wiki; writes nothing, exits 2 when something differs
bun run mastery:sync    # writes data/mastery and updated.json
```

The [Mastery sync](../../.github/workflows/mastery-sync.yml) workflow runs the sync every day. When the wiki has something new, it opens (or updates) a pull request
that names it; merging the pull request deploys it. The run fails, and writes nothing, when an entry disappeared or the page has a table the script does not know.
After a real removal or rename, run `bun run mastery:sync --allow-removals` and commit the result.

The wiki is updated by people, some time after the game. The same workflow therefore also asks Digital Extremes'
[Public Export](https://wiki.warframe.com/w/Public_Export) and keeps an issue about equipment, Star Chart nodes and Railjack intrinsic ranks the lists lack
(`bun run export:check`). It changes no list. What is in the game but gives no mastery is recorded in `scripts/api/public-export-known.json`
(`bun run export:accept`).

The apps save a mastery mark under the entry's `id` or, without one, the slug of its name. When you rename an entry, give it an `id` with the value it had before
(the old `id`, or the slug of the old name, such as `excalibur-umbra`), so the marks stay with it. Wiki content is available under
[CC BY-NC-SA 3.0](https://creativecommons.org/licenses/by-nc-sa/3.0/); additional terms apply.

The same format is available for `primary`, `secondary`, `melee`, `kitgun`, `zaw`, `amp`, `sentinel`, `moa`, `hound`, `beast`, `robotic`, `archwing`, `archgun`,
`archmelee`, `necramech`, `railjack` and `k-drive`. `image` is null for entries without an image in the wiki checklist (Plexus and the five K-Drives). Further endpoints:
`railjack-intrinsic`, `drifter-intrinsic`, `starchart`, `steel-path`, `founders` and `china-founders`; they have a stable `id` and an optional `group`, and `level` is null
for missions and founder items. Update the dates in `updated.json` when the data is refreshed.

`/api/events.json` serves the banners of `data/events.json`. Edit that file and deploy to change them.

## Feedback

`POST /api/feedback` with `Content-Type: application/json` and the fields `title` (3-120 characters), `category` (`bug`, `suggestion` or `other`) and `message`
(10-4000 characters); the body is at most 8 KiB. It answers `201`. Feedback goes to the `DB` D1 binding and is inspected in the D1 dashboard or at `/api/admin/feedback`.

The rate limit is five submissions per client per hour, using daily-rotated keyed hashes of the IP address instead of stored addresses; it is a basic abuse mitigation,
not authentication. Set a long random secret once, the endpoint answers `503` without it:

```sh
bunx wrangler secret put FEEDBACK_RATE_LIMIT_SECRET
```

Locally, put it in `.dev.vars` and run `bunx wrangler d1 migrations apply DB --local`.

## Deploying

`bun run cf:deploy` (or a push to `main` with the build command `bun run cf:build` and the deploy command `bun run cf:deploy`) checks that `worker/dist` is fresh, builds the
site, applies the pending remote D1 migrations (a failed migration stops the deploy) and uploads everything. It never compiles Rust.

Secrets of the Worker: `WORLDSTATE_PROXY` (game state) and `FEEDBACK_RATE_LIMIT_SECRET` (feedback).

Warframe and related names and assets belong to their respective rights holders, including Digital Extremes. WFHub is an independent community project.
