# <img src="apps/wfhub-next/public/assets/icon.png" alt="" width="48" align="absmiddle"> WFHub

A Warframe companion for iOS and Android: SwiftUI and Jetpack Compose apps on a shared Rust core, with a Rust API.

WFHub brings live activities, world states, the Codex catalogue, and recent market
orders together in one place. Follow events and cycles, explore items, and check buy
and sell orders from your phone.

## Get started

Download WFHub from the [App Store](https://apps.apple.com/app/id6738619973),
or follow the [development guide](docs/development.md) to run it locally. iOS
development requires Xcode, XcodeGen, and an iOS 17 or later simulator or device; Android
development requires the Android SDK, NDK and `cargo-ndk`.

The website and API can also be run locally with [Bun](https://bun.sh):

```sh
bun run web
```

Open [localhost:3000](http://localhost:3000) to view the site and API.

## Documentation

- [Development](docs/development.md) — prerequisites, setup, checks, and troubleshooting
- [Architecture](docs/architecture.md) — website, API, shared core, iOS and Android apps
- [Core](crates/README.md) — the shared Rust logic used by both apps
- [Data and integrations](docs/data-and-integrations.md) — APIs, images, storage, and refresh behavior
- [Website and API](apps/wfhub-next/README.md) — routes, data, feedback, and deployment
- [Asset notices](docs/assets.md) — third-party artwork and usage considerations
- [Changelog](apps/wfhub-ios/changelog) — iOS release notes

## License

WFHub is licensed under the [MIT License](LICENSE). Third-party assets and trademarks
have separate rights; see the [asset notices](docs/assets.md).
