# WFHub website and API

The website and the API behind `https://wfhub.cagatayldzz.com`: the pages, the Warframe Codex catalogue, mastery checklists, event banners, the **live game state**
(fissures, cycles, Baro, ...) and a feedback endpoint. Swagger documentation: `/swagger`.

Built with [vinext](https://github.com/cloudflare/vinext) (Next.js App Router on Vite) and deployed as one Cloudflare Worker with static assets.

- [How it works](#how-it-works)
- [Project layout](#project-layout)
- [Commands](#commands)
- [Routes](#routes)
- [World state](#world-state)
- [Codex catalogue](#codex-catalogue)
- [Mastery and events](#mastery-and-events)
- [Feedback](#feedback)
- [Deploying](#deploying)

## How it works

Two builds from one source (`scripts/build.sh`):

1. **The site** is a static export (`output: "export"`): every page is a plain file. Cloudflare serves it itself, the Worker never runs for a page, so pages cost no
   Worker requests. `public/_headers` caches everything for one year (`immutable`), except `/data/*` (one hour).
2. **The API** (`app/api`) needs a server, which a static export cannot hold, so it is built without the export (`WFHUB_TARGET=api`, see `next.config.mjs`), for workerd
   (`@cloudflare/vite-plugin`, config in `deploy/wrangler.jsonc`) into `dist-api`. `assets.run_worker_first` sends only `/api` and `/api/*` to the Worker.
3. `dist/site` is the static site plus `data/` (served at `/data`): the one assets folder Cloudflare takes.

- **Almost everything is a static file.** The catalogue, mastery lists, banners and name tables are files in `data/`; the Worker reads them through the `ASSETS` binding.
- **The live game state is the exception.** The Worker fetches it from Warframe's server (through a proxy), keeps it in D1 and parses it per request (see [World state](#world-state)).
- **Feedback** is the only thing users write (D1). The cron trigger (every minute) keeps the game state fresh and, every 5th minute, writes the status checks (D1) that `/status` shows.

## Project layout

```text
app/                      the pages (App Router); app/api/ the API routes
  api/                    one route.ts per endpoint, each a thin call into server/
  globals.css             Tailwind CSS 4: the colours and fonts (@theme), the widths the design changes at (tablet, mobile, ...), a few base rules
components/               the header and footer shared by the pages, and the pieces they are made of (ui.tsx, legal.tsx)
server/                   everything the API does, without the framework
  routes.ts               the categories, the static-file routes
  http.ts                 what a route answers, and how it becomes a Response
  runtime.ts              bindings (DB, ASSETS, secrets), the cache, with local fallbacks
  game.ts                 fetch, store and cache the game state
  tunnel.js               HTTPS through an HTTP proxy (CONNECT tunnel), see World state
  status.ts, compare.ts   the status checks (cron) and the report; the comparison with api.warframestat.us
  feedback.ts, access.ts  feedback in D1; the Cloudflare Access check for the admin route
  cron.ts                 what the cron trigger runs
  worldstate/             the live game state parser (pure functions of the raw state and the names)
deploy/                   wrangler.jsonc and the Worker entry (adds the cron trigger to vinext's handler)
data/                     what the Worker serves (copied to /data)
  events.json             the banners (by hand)
  mastery/<name>.json     mastery checklists (by hand)
  catalogue/              made by catalogue:export: <category>.json and <category>/<first character of slug>.json
  worldstate/             made by worldstate:export: tables.json and names/<shard>.json
migrations/               D1 migrations (feedback, worldstate, status)
public/                   images and the other static files of the site (_headers, _redirects)
scripts/                  build, preview, deploy
tests/                    the routes, feedback, the status comparison, the data, the parser
  fixtures/               a real game state of every platform
  golden/                 the answers the previous Rust parser gave for those fixtures (the TypeScript parser must match them)
../../tools/data-export   the Rust tool that makes data/catalogue and data/worldstate from the WFCD sources
```

`server/openapi.json` (the OpenAPI description) is edited by hand.

The pages are styled with Tailwind utility classes in the markup (no other CSS files). The widths the design changes at are the variants `tablet` (up to 900px),
`mobile` (600), `narrow` (560), `tiny` (520) and `micro` (360), defined in `app/globals.css` as `max-width`, largest first, because Tailwind's own `max-[...]`
variants are not ordered by their value. Swagger UI (`/swagger`) is a third-party page: `globals.css` gives it the browser defaults Tailwind's reset removes.

## Commands

Run from this folder (or from the repository root: `bun run web`).

```sh
bun run dev          # for working on the code: vite dev server on http://localhost:3000, pages and API routes with hot reload (no database: /api/status and feedback answer 503)
bun run start        # build, then run it as in production on http://localhost:3000 (workerd, local D1, the cron handler); rebuild and restart to see changes
bun run build        # dist/site (static site + data) and dist-api (the Worker)
bun run preview      # run an existing build (pages are served with no-store; PREVIEW_PRODUCTION_HEADERS=1 keeps the production cache headers)
bun test             # routes, feedback, status comparison, data files, the parser against the Rust answers
bun run typecheck     # Bun's type check
bun run format        # type check, then format every file (bunfig.toml has the style)
bun run lint          # type check and `bun fmt --check`: fails when something is not formatted (Bun 1.4 has no `bun lint`)
```

From the repository root: `npm run catalogue:fetch` / `catalogue:export` and `worldstate:fetch` / `worldstate:export` (the data tool), `npm run test` (everything).

Locally the cron does not run by itself: `curl "localhost:3000/cdn-cgi/handler/scheduled?cron=*+*+*+*+*"` runs it once (`/status` shows its result). Secrets go in
`apps/wfhub-next/.dev.vars` (gitignored); without one a local-only feedback secret is used.

## Routes

All under `/api`. Public answers carry `Access-Control-Allow-Origin: *`; anything else is `404`, a wrong method `405`.

| Route                                           | Answer                                                                                                                                                                                                                                                                           |
| ----------------------------------------------- | -------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| `GET /api`                                      | redirects to `/swagger` (`/api/swagger/openapi.json` is the description)                                                                                                                                                                                                         |
| `GET /api/health`                               | `"ok"`                                                                                                                                                                                                                                                                           |
| `GET /api/status`                               | the uptime of the API and of api.warframestat.us (D1, written by the cron)                                                                                                                                                                                                       |
| `GET /api/{category}.json`                      | the items of a Codex category, e.g. `/api/warframes.json`                                                                                                                                                                                                                        |
| `GET /api/{category}/{slug}.json`               | one item, e.g. `/api/warframes/excalibur.json`                                                                                                                                                                                                                                   |
| `GET /api/events.json`                          | the banners (`data/events.json`)                                                                                                                                                                                                                                                 |
| `GET /api/mastery/{category}.json`              | a mastery checklist; `/api/mastery/updated.json` says when each was made                                                                                                                                                                                                         |
| `GET /api/worldstate/{platform}.json`           | every section of the live game state. Platforms: `pc`, `xb1`, `ps4`, `swi` (`ps5` and `mob` are aliases)                                                                                                                                                                         |
| `GET /api/worldstate/{platform}/{section}.json` | one section: alerts, arbitration, archonHunt, cambionCycle, cetusCycle, constructionProgress, dailyDeals, duviriCycle, earthCycle, events, fissures, flashSales, invasions, news, nightwave, sentientOutposts, simaris, sortie, steelPath, vallisCycle, voidTrader, zarimanCycle |
| `POST /api/feedback`                            | stores anonymous feedback                                                                                                                                                                                                                                                        |
| `GET /api/admin/feedback`                       | lists feedback (behind Cloudflare Access, not public, no CORS header)                                                                                                                                                                                                            |

## World state

`/api/worldstate/...` replaces `api.warframestat.us`. The Worker parses Warframe's own `worldState.php`
(`api.warframe.com`, `api-xb1`, `api-ps4`, `api-swi`; all `https://{host}.warframe.com/cdn/worldState.php`, about 165 KB, 27 KB gzipped) into the
same JSON shapes as warframe-status. The parser (`server/worldstate/`) is pure TypeScript, tested against real states (`tests/fixtures`) and against the answers
the earlier Rust parser gave (`tests/golden`).

### The path of a request

```text
request ─▶ 1. parsed answer in the Cache API (60 s)         hit: answered, nothing is parsed
              │ miss
              ▼
           2. raw state in the Cache API (5 min)            hit: parse it
              │ miss
              ▼
           3. raw state in D1, table `worldstate`           younger than 5 min: parse it
              │ older or missing                            (one copy shared by all data centres)
              ▼
           4. the game, through the proxy                   store it in D1 and in the cache, parse it
              │ proxy or game fails
              ▼
           5. the last copy in D1, flagged `x-worldstate-stale`; `503` with a `reason` only when there is none
```

Headers: `x-worldstate-age` is the age of the copy (seconds since it was fetched from the game); `x-worldstate-stale: 1` means it is over 30 minutes old.

**Nothing in an answer depends on the clock**: no `eta`, `timeLeft`, `expired`, `active`, `timestamp` or countdown strings. The client counts down from
`activation` and `expiry`. That is why a parsed answer can be cached and the same for every request until the game's state changes.

### The proxy

The game's server answers an empty `403` to Cloudflare's addresses (and to GitHub Actions, Azure, AWS), whatever the headers. A raw socket it accepts, so
`server/tunnel.js` first connects directly with the sockets API; when that fails and the secret `WORLDSTATE_PROXY` is set, it reaches the game through an HTTP proxy,
[Webshare](https://dashboard.webshare.io/dashboard) (free plan: 10 shared proxies, 1 GB of traffic a month): connect to the proxy, `CONNECT {host}:443` with
`Proxy-Authorization`, `startTls({ expectedServerHostname })`, `GET`, then decode chunked and gzip. (Plain `http://` through the proxy does not work, the game redirects to https.)
Outside a Worker (`bun run dev`) it is a plain `fetch`.

Setup, once:

1. Sign in at <https://dashboard.webshare.io/dashboard>. **Proxy > Settings** shows the _Proxy Username_ and _Proxy Password_. If they ever leak, change them
   there and update the secret.
2. The secret is the **rotating** address, so one value works whichever of the proxies the game accepts:
   `http://{username}-rotate:{password}@p.webshare.io:80/` (the username with `-rotate`, host `p.webshare.io`, port `80`).
3. Set it on the Worker. You type the value, it never goes into the repository:
   `bunx wrangler secret put WORLDSTATE_PROXY --config dist-api/server/wrangler.json`, or Cloudflare dashboard > Workers > wfhub > Settings > Variables and Secrets.
4. Locally, put `WORLDSTATE_PROXY=...` in `.dev.vars` (gitignored) and run `bun run start`.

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
npm run catalogue:fetch      # warframe-items (item names)
npm run worldstate:fetch     # warframe-worldstate-data (nodes, languages)
npm run worldstate:export    # writes apps/wfhub-next/data/worldstate
```

Not in the raw state: `arbitration` answers the "unknown" placeholder (as warframe-status does without its extra source); the Vallis, Earth and Duviri constants are the
ones of the WFCD parser; Nightwave reputation is 1000 (daily), 4500 (weekly) and 7000 (elite). The raw state only has English names, so `news.translations` has `en` only.

## Codex catalogue

`npm run catalogue:fetch` downloads the category files of [WFCD / warframe-items](https://github.com/WFCD/warframe-items) and `npm run catalogue:export` turns each into
a list (`name`, `imageName`, `slug`) plus bucket files with the items, named by the first character of the slug, so the Worker never reads more than a small file.
Duplicate names are dropped. Commit the result and deploy; the catalogue changes only when you run it again. The tool is `tools/data-export` (Rust); its category list and
the bucket of a slug must stay the same as `server/routes.ts` (the tests in `tests/data.test.ts` check the files against it).

## Mastery and events

`GET /api/mastery/warframes.json` returns the main Warframe checklist as an array of `{ "name", "image", "level", "mastery" }`. It is a manually maintained snapshot of
the [Warframe Wiki checklist](https://wiki.warframe.com/w/Mastery_Rank_Checklist), checked against the main Warframe table on 2026-11-07 (wiki page last edited
2026-10-23); Founder exclusives are in a separate wiki section and are not included. Image URLs point to the thumbnails shown in the wiki checklist. Update
`data/mastery/warframes.json` and deploy when the checklist changes. Wiki content is available under
[CC BY-NC-SA 3.0](https://creativecommons.org/licenses/by-nc-sa/3.0/); additional terms apply.

The same format is available for `primary`, `secondary`, `melee`, `kitgun`, `zaw`, `amp`, `sentinel`, `moa`, `hound`, `beast`, `robotic`, `archwing`, `archgun`,
`archmelee`, `necramech`, `railjack` and `k-drive`. `image` is null for entries without an image in the wiki checklist (Plexus and the five K-Drives). Further endpoints:
`railjack-intrinsic`, `drifter-intrinsic`, `starchart`, `steel-path`, `founders` and `china-founders`; they have a stable `id` and an optional `group`, and `level` is null
for missions and founder items. Update the dates in `updated.json` when the data is refreshed.

`/api/events.json` serves the banners of `data/events.json`. Edit that file and deploy to change them.

## Feedback

`POST /api/feedback` with `Content-Type: application/json` and the fields `title` (3-120 characters), `category` (`bug`, `suggestion` or `other`) and `message`
(10-4000 characters); the body is at most 8 KiB. It answers `201`. Feedback goes to the `DB` D1 binding and is inspected in the D1 dashboard or at `/feedback`
(which reads `/api/admin/feedback`).

The rate limit is five submissions per client per hour, using daily-rotated keyed hashes of the IP address instead of stored addresses; it is a basic abuse mitigation,
not authentication. Set a long random secret once, the endpoint answers `503` without it:

```sh
bunx wrangler secret put FEEDBACK_RATE_LIMIT_SECRET --config dist-api/server/wrangler.json
```

## Deploying

A push to `main` deploys it. Cloudflare's Workers Builds (root directory `/`) runs `bun run cf:build` (install, build, tests; a failing test stops the deploy) and `bun run cf:deploy` (applies the pending remote D1 migrations, a failed one stops the deploy, then uploads the Worker with `dist/site` as its assets); `bun run cf:preview` uploads a version without making it live. All three are `scripts/ci.sh`, so they can be run by hand too. Nothing in it compiles Rust.

Secrets of the Worker: `WORLDSTATE_PROXY` (game state, optional) and `FEEDBACK_RATE_LIMIT_SECRET` (feedback). `ACCESS_TEAM_DOMAIN` and `ACCESS_AUD` (the admin route) are plain
variables in `deploy/wrangler.jsonc`.

Warframe and related names and assets belong to their respective rights holders, including Digital Extremes. WFHub is an independent community project.
