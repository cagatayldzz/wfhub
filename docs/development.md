# Development

## Prerequisites

The website (`apps/wfhub-web`) needs [Bun](https://bun.sh); run `bun install --cwd apps/wfhub-web` once. The API (`apps/wfhub-api`) and the shared core (`crates/`) need stable Rust; the API Worker also needs the `wasm32-unknown-unknown` target and `worker-build` 0.8 when you change it (`npm run api:build`), and running it locally needs Node.js for `npx wrangler`. The core also needs the `aarch64-apple-ios` and `aarch64-apple-ios-sim` targets for iOS and `cargo-ndk` with the Android targets for Android. iOS development requires Xcode, XcodeGen, and an iOS 17 or later simulator or device (Apple silicon). Android development requires the Android SDK (API 36), NDK r28 or later, JDK 17 or later and Gradle (or Android Studio).

## Run the clients

To generate the iOS project and open it in Xcode (build the Rust core first; `scripts/app/ios.sh` does this for you):

```sh
bash scripts/app/build-core.sh ios
cd apps/wfhub-ios
xcodegen generate
open WFHub.xcodeproj
```

Select the `WFHub` scheme and a simulator or device. Physical devices require a valid signing team.

Alternatively, from the repository root, `bash scripts/app/ios.sh simulator` generates the project, builds the app, and launches the default iPhone 15 simulator. Set `WFHUB_SIMULATOR` to another device name or UDID when needed. The simulator script requires a matching available simulator.

### Android

```sh
rustup target add aarch64-linux-android armv7-linux-androideabi x86_64-linux-android
cargo install cargo-ndk
bash scripts/app/android.sh install   # builds the core, the debug APK and installs it on the connected device or emulator
```

To use Android Studio instead, run `bash scripts/app/build-core.sh android` once (and again after changing `crates/`), then open `apps/wfhub-android`. Set `sdk.dir` in `apps/wfhub-android/local.properties`. The first run of `scripts/app/android.sh` creates the Gradle wrapper with `gradle wrapper`.

## Website and API

The website is in `apps/wfhub-web` (Vite and Tailwind; images in `public/`) and the API in `apps/wfhub-api` (Rust; data in `data/`). Run `bun run web` from the repository root and open `http://localhost:3000`: it builds the site, merges it with the API's data, documentation, status and feedback pages into `dist/site` (`scripts/web/build-site.sh`) and runs it with the Worker in Wrangler and a local D1 database. `bun run dev` is the Vite dev server of the website alone, with hot reload; it is fully static and has no API. A push to `main` deploys it: Cloudflare runs `bun run cf:build` (checks the committed Worker, builds the site) and `bun run cf:deploy` (pending D1 migrations, then the Worker and the site); nothing in it compiles Rust. Run `npm run catalogue:fetch` and `npm run catalogue:export` to refresh the Codex catalogue files in `apps/wfhub-api/data/catalogue`.

The privacy and terms pages are drafts and require review before publication. See the [API README](../apps/wfhub-api/README.md) for configuration and dataset details.

## Checks

```sh
bun run lint:web      # type check and format check of the website (Bun)
bun run format:web    # the same, and writes the formatting
npm run api:test
npm run core:test
npm run format:rust
```

`core:test` runs the unit tests of the shared Rust core. `api:test` covers the API routes, HTTP methods, feedback validation, the static data files and the game-state parser; it does not replace UI and device testing. Bun 1.4 has `bun check` (type check) and `bun fmt` (format) but no `bun lint`, so `lint:web` is the type check plus `bun fmt --check`. When changing UI behavior, exercise the affected screens and navigation in the relevant client.

## Generated files and release

The iOS `build/` directory and generated `.xcodeproj` files are ignored by Git. Edit `apps/wfhub-ios/project.yml` and regenerate the project instead of editing the generated project as the source of truth.

`bash scripts/app/ios.sh archive` generates an iOS archive and increments `CURRENT_PROJECT_VERSION` in `project.yml` by default. Invoke the script directly with `--no-bump` to retain the current number. Archiving requires an appropriately configured signing team.

If the simulator script cannot find iPhone 15, select an available simulator with `WFHUB_SIMULATOR`. Network-backed screens require access to the services listed in [Data and integrations](data-and-integrations.md).

The website commands are scripts of the root `package.json` that call `apps/wfhub-web`; run them with `bun run`.
