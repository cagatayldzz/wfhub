# Development

## Prerequisites

The website (`apps/wfhub-web`) needs [Bun](https://bun.sh); run `bun install --cwd apps/wfhub-web` once. The API (`apps/wfhub-api`) and the shared core (`crates/`) need stable Rust; the API Worker also needs the `wasm32-unknown-unknown` target and `worker-build` 0.8 when you change it (`bun run api:build`), and it runs locally through `bunx wrangler`. The core also needs the `aarch64-apple-ios` and `aarch64-apple-ios-sim` targets for iOS and `cargo-ndk` with the Android targets for Android. iOS development requires Xcode, XcodeGen, and an iOS 17 or later simulator or device (Apple silicon). Android development requires the Android SDK (API 36), NDK r28 or later, JDK 17 or later and Gradle (or Android Studio).

## Run the clients

To generate the iOS project and open it in Xcode (build the Rust core first; `scripts/app/ios.sh` does this for you):

```sh
bash scripts/app/build-core.sh ios
cd apps/wfhub-ios
xcodegen generate
open WFHub.xcodeproj
```

Select the `WFHub` scheme and a simulator or device. Physical devices require a valid signing team.

From the repository root, `bun run ios:install` builds, installs and launches the debug app on a booted simulator. If multiple simulators are booted, pass the target UDID to `bun run ios:install <UDID>`.

### Android

```sh
rustup target add aarch64-linux-android armv7-linux-androideabi x86_64-linux-android
cargo install cargo-ndk
bun run android:install   # builds, installs and launches the app on the connected device or emulator
```

To use Android Studio instead, run `bash scripts/app/build-core.sh android` once (and again after changing `crates/`), then open `apps/wfhub-android`. Set `sdk.dir` in `apps/wfhub-android/local.properties`. The first run of `scripts/app/android.sh` creates the Gradle wrapper with `gradle wrapper`.

## Website and API

Use the Bun version in the root `package.json` and the Node.js version in `.node-version`. GitHub Actions and Cloudflare Workers Builds read these pins from the repository root. Keep any Cloudflare `BUN_VERSION` or `NODE_VERSION` build overrides aligned with them. The site build installs dependencies with `--frozen-lockfile`. When changing dependencies, run `bun install --cwd apps/wfhub-web` and commit the updated `bun.lock` with the manifest.

The website is in `apps/wfhub-web` (Vite and Tailwind; images in `public/`) and the API in `apps/wfhub-api` (Rust; data in `data/`). Run `bun run web` from the repository root and open `http://localhost:3000`: it builds the site, merges it with the API's data, documentation, status and feedback pages into `dist/site` (`scripts/web/build-site.sh`) and runs it with the Worker in Wrangler and a local D1 database. `bun run dev` is the Vite dev server of the website alone, with hot reload; it is fully static and has no API. A push to `main` deploys it: Cloudflare runs `bun run cf:build` (checks the committed Worker, builds the site) and `bun run cf:deploy` (pending D1 migrations, then the Worker and the site); nothing in it compiles Rust. Run `bun run catalogue:fetch` and `bun run catalogue:export` to refresh the Codex catalogue files in `apps/wfhub-api/data/catalogue`.

The privacy and terms pages are drafts and require review before publication. See the [API README](../apps/wfhub-api/README.md) for configuration and dataset details.

## Checks

```sh
bun run lint:web      # type check and format check of the website (Bun)
bun run format:web    # the same, and writes the formatting
bun run api:test
bun run core:test
bun run format:rust
```

`core:test` runs the unit tests of the shared Rust core. `api:test` covers the API routes, HTTP methods, feedback validation, the static data files and the game-state parser; it does not replace UI and device testing. Bun 1.4 has `bun check` (type check) and `bun fmt` (format) but no `bun lint`, so `lint:web` is the type check plus `bun fmt --check`. When changing UI behavior, exercise the affected screens and navigation in the relevant client.

## Generated files and release

The iOS `build/` directory and generated `.xcodeproj` files are ignored by Git. Edit `apps/wfhub-ios/project.yml` and regenerate the project instead of editing the generated project as the source of truth.

`bun run ios:release` creates an iOS archive and uploads it to App Store Connect for TestFlight. It increments `CURRENT_PROJECT_VERSION` in `project.yml` by default and requires a configured signing team. Pass `--no-bump` to retain the current number.

`bun run android:release` builds and signs the Android bundle locally, then uploads it to the existing Google Play closed testing track (`alpha`) with Fastlane (`brew install fastlane`). The signing values come from environment variables. Keep them as secrets in gCode (Settings > Secrets, category `android`; a file such as the keystore is added with **File…** and its variable then holds the path of a private copy), and every gCode terminal starts with them. Outside gCode, export them yourself or run the command through the CLI: `ws-cli secrets run --category android -- bun run android:release`.

| Variable | Value |
| --- | --- |
| `ANDROID_KEYSTORE_FILE` | Absolute path to the Play upload keystore |
| `ANDROID_KEYSTORE_PASSWORD` | Keystore password |
| `ANDROID_KEY_ALIAS` | Upload key alias |
| `ANDROID_KEY_PASSWORD` | Upload key password |
| `ANDROID_PLAY_JSON_FILE` | Absolute path to the Google Play service account JSON with release access |

Android's version name is set in `apps/wfhub-android/app/build.gradle.kts`. iOS uses `MARKETING_VERSION` in `apps/wfhub-ios/project.yml`.

Network-backed screens require access to the services listed in [Data and integrations](data-and-integrations.md).

The website commands are scripts of the root `package.json` that call `apps/wfhub-web`; run them with `bun run`.
