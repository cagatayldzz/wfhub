<div align="center">
  <img src="apps/wfhub-web/public/assets/icon.png" width="96" alt="">
  <h1>WFHub</h1>
  <p><strong>A Warframe companion: live activities, the Codex catalogue and market orders in one place.</strong></p>
  <p>
    <img alt="iOS 17+" src="https://img.shields.io/badge/iOS-17%2B-000000?logo=apple&logoColor=white">
    <img alt="SwiftUI" src="https://img.shields.io/badge/UI-SwiftUI-f05138?logo=swift&logoColor=white">
    <img alt="Rust" src="https://img.shields.io/badge/core-Rust-b7410e?logo=rust&logoColor=white">
    <img alt="Cloudflare Workers" src="https://img.shields.io/badge/web-Cloudflare%20Workers-f38020?logo=cloudflare&logoColor=white">
    <img alt="MIT License" src="https://img.shields.io/badge/license-MIT-555555">
  </p>
  <p>
    <a href="https://apps.apple.com/app/id6738619973"><strong>Get the iOS app</strong></a>
    &nbsp;·&nbsp;
    <a href="https://wfhub.cagatayldzz.com">Website</a>
    &nbsp;·&nbsp;
    <a href="https://wfhub.cagatayldzz.com/swagger">API docs</a>
    &nbsp;·&nbsp;
    <a href="#run-from-source">Run from source</a>
  </p>
</div>

<br>

WFHub follows what is happening in Warframe, lets you look up any item and checks what it sells for. Open the app and the
fissures, cycles, Baro Ki'Teer and Nightwave are already there, with the time left counting down. No account is needed.
The app is free with ads, and runs on iPhone and iPad; the Android version is in
[closed testing](https://wfhub.cagatayldzz.com/android-test).

<table>
  <tr>
    <td width="25%"><img src="docs/store/app-store/iphone-1.png" alt="Home screen with Nightwave and events"></td>
    <td width="25%"><img src="docs/store/app-store/iphone-2.png" alt="The list of activities"></td>
    <td width="25%"><img src="docs/store/app-store/iphone-3.png" alt="Market orders with their prices in platinum"></td>
    <td width="25%"><img src="docs/store/app-store/iphone-4.png" alt="The categories of the Codex"></td>
  </tr>
</table>

## What you get

| | |
| --- | --- |
| **Live activities** | Fissures, sorties, archon hunts, invasions, alerts, Baro Ki'Teer, the world cycles, Nightwave, events and news, for the platform you play on. [Where the data comes from](docs/data-and-integrations.md) |
| **Codex** | 24 categories (Warframes, weapons, mods, relics, resources and more), with search across all of them. [How the catalogue is made](apps/wfhub-api/README.md#codex-catalogue) |
| **Market** | Item search, the best buy and sell orders, set prices, favorites and a ready-made trade message. [Integrations](docs/data-and-integrations.md) |
| **Checklists** | Mastery lists for weapons, companions and Warframes, and a daily and weekly checklist with your own objectives. [Mastery data](apps/wfhub-api/README.md#mastery-and-events) |
| **Widgets** | World cycles, Baro Ki'Teer and your checklist on the Home Screen. [How they work](docs/architecture.md#home-screen-widgets) |
| **Make it yours** | Notifications, a Home screen you can rearrange, themes, app icons and 15 languages. |

## Website

[wfhub.cagatayldzz.com](https://wfhub.cagatayldzz.com) is a static site in the same languages as the app.

<table>
  <tr>
    <td width="74%"><img src="docs/images/website-desktop.png" alt="The WFHub website: the headline, the download button and the app screenshots"></td>
    <td width="26%"><img src="docs/images/website-phone.png" alt="The same page on a phone"></td>
  </tr>
  <tr>
    <td align="center"><sub>Desktop</sub></td>
    <td align="center"><sub>Phone</sub></td>
  </tr>
</table>

## One repository

| Part | What it is | Where |
| --- | --- | --- |
| iOS app | SwiftUI, iOS 17 or later | [`apps/wfhub-ios`](apps/wfhub-ios) |
| Android app | Jetpack Compose | [`apps/wfhub-android`](apps/wfhub-android) |
| Shared core | Rust, used from Swift and Kotlin through UniFFI: the addresses, the view models, the translations | [`crates`](crates/README.md) |
| Website | [Vite](https://vite.dev) and [Tailwind CSS](https://tailwindcss.com): static pages that Cloudflare serves itself | [`apps/wfhub-web`](apps/wfhub-web/README.md) |
| API | Rust on a Cloudflare Worker (`/api`), with its data and the tool that makes it from the [WFCD](https://github.com/WFCD) sources | [`apps/wfhub-api`](apps/wfhub-api/README.md) |

## CI

Each part has its own workflow in [`.github/workflows`](.github/workflows), which GitHub runs and lists only when a pull request or push changes its folders:

| Workflow | Changed | Runs |
| --- | --- | --- |
| `api.yml` | `apps/wfhub-api`, `scripts/api` | API unit tests, Worker tests, committed Worker build check |
| `web.yml` | `apps/wfhub-web` | Type check (the site itself is built by Cloudflare Workers Builds) |
| `android.yml` | `apps/wfhub-android`, `crates` | Android unit tests |
| `ios.yml` | `apps/wfhub-ios`, `crates` | Shared core tests (there are no Swift tests) |

A change to one of these workflow files also runs that workflow. [`mastery-sync.yml`](.github/workflows/mastery-sync.yml) runs daily and opens a pull request when the
Warframe Wiki lists something new for the Mastery checklists.

## Run from source

The website needs [Bun](https://bun.sh); the API Worker is committed already built, so running everything locally only needs Bun and Node.js (for Wrangler).

```sh
git clone https://github.com/cagatayldzz/wfhub.git
cd wfhub
bun install --cwd apps/wfhub-web
bun run dev
```

Open [localhost:3000](http://localhost:3000). `bun run dev` is the website's development server with hot reload. `bun run web` builds the site and runs
it with the API Worker, the way Cloudflare does, with a local database.

The apps need Xcode (iOS) or the Android SDK, and Rust for the shared core. [Development setup](docs/development.md)

| Command | What it does |
| --- | --- |
| `bun run dev` | The website with hot reload |
| `bun run web` | Build the site, then run it with the API Worker as in production |
| `bun run format:web` | Type check and format the website with Bun |
| `bun run lint:web` | The same, only checking: fails when something is not formatted or has a type error |
| `bun run test` | The tests of the API and of the shared core |
| `bun run api:build` | Compile the API Worker (needed when the Rust code of the API changes) |
| `bun run update` | Upgrade Bun and choose the dependency updates |
| `bun run ios:install` | Build, install and launch the iOS app on a booted simulator |
| `bun run ios:release` | Create an iOS archive and upload it to TestFlight |
| `bun run android:install` | Build, install and launch the Android app on a device or emulator |
| `bun run android:release` | Build and sign the Android bundle locally, then upload it to Google Play closed testing |

A push to `main` is built and deployed by Cloudflare (`cf:build` and `cf:deploy`).

<div align="center">
  <br>
  <a href="docs/development.md">Development</a> · <a href="docs/architecture.md">Architecture</a> · <a href="docs/data-and-integrations.md">Data and integrations</a> · <a href="apps/wfhub-web/README.md">Website</a> · <a href="apps/wfhub-api/README.md">API</a> · <a href="apps/wfhub-ios/changelog">Changelog</a> · <a href="docs/assets.md">Asset notices</a>
  <p><sub>WFHub is licensed under the <a href="LICENSE">MIT License</a>. Warframe and its artwork belong to Digital Extremes; WFHub is an independent community project and is not affiliated with or endorsed by Digital Extremes. Third-party assets have separate rights, see the asset notices.</sub></p>
</div>
