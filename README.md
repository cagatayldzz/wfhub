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

<table>
  <tr>
    <td width="68%"><img src="docs/images/website-desktop.svg" alt="The WFHub website: the headline, the download button and the key numbers"></td>
    <td width="32%"><img src="docs/images/website-phone.svg" alt="The same page on a phone"></td>
  </tr>
  <tr>
    <td align="center"><sub>Desktop</sub></td>
    <td align="center"><sub>Phone</sub></td>
  </tr>
</table>

WFHub follows what is happening in Warframe, lets you look up any item and checks what it sells for. Open the app and the
fissures, cycles, Baro Ki'Teer and Nightwave are already there, with the time left counting down. No account is needed.

## What you get

<table>
  <tr>
    <td width="33%" valign="top">
      <h3>Live activities</h3>
      Fissures, sorties, archon hunts, invasions, alerts, Baro Ki'Teer, the world cycles, Nightwave and events, for every
      platform.<br><br>
      <a href="docs/data-and-integrations.md">Where the data comes from →</a>
    </td>
    <td width="33%" valign="top">
      <h3>Codex</h3>
      Browse the 24 categories of the catalogue (Warframes, weapons, mods, relics, resources and more) and open any item for its
      details.<br><br>
      <a href="apps/wfhub-api/README.md#codex-catalogue">How the catalogue is made →</a>
    </td>
    <td width="33%" valign="top">
      <h3>Market</h3>
      The latest buy and sell orders for an item, with a link to its page on warframe.market.<br><br>
      <a href="docs/data-and-integrations.md">Integrations →</a>
    </td>
  </tr>
  <tr>
    <td width="33%" valign="top">
      <h3>Mastery</h3>
      Checklists for every weapon, companion and Warframe category, kept on your device so you can tick them off as you rank
      up.<br><br>
      <a href="apps/wfhub-api/README.md#mastery-and-events">Mastery data →</a>
    </td>
    <td width="33%" valign="top">
      <h3>15 languages</h3>
      The apps are translated, and the shared core owns the translations, so the iOS and the Android app say the same
      things.<br><br>
      <a href="crates/README.md">The shared core →</a>
    </td>
    <td width="33%" valign="top">
      <h3>Open source</h3>
      The apps, the core, the API and the website live in this repository under the MIT License.<br><br>
      <a href="docs/architecture.md">Architecture →</a>
    </td>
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

A change to one of these workflow files also runs that workflow.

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
