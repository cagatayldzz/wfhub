# WFHub documentation

- [Architecture](architecture.md) — website, Rust API, shared core, iOS and Android apps.
- [Core](../crates/README.md) — the shared Rust logic and how to build it for iOS and Android.
- [Development](development.md) — prerequisites, setup, checks, and troubleshooting.
- [Data and integrations](data-and-integrations.md) — APIs, images, storage, and refresh behavior.
- [Asset notices](assets.md) — third-party artwork and usage considerations.
- [Website README](../apps/wfhub-web/README.md) — the Vite and Tailwind site: pages, build, styling.
- [API README](../apps/wfhub-api/README.md) — routes, static data, catalogue export, feedback, and deploying.
- [Changelog](../apps/wfhub-ios/changelog) — release notes by version.
- [App Store listing](app-store.md) — stable listing text (keywords, description) for the iOS app.
- [Store visuals](designs.html) — every App Store and Google Play image as editable components; open it in a browser.
  `bash scripts/dev/store-images.sh` writes the PNGs into [`store`](store) (add a filter such as `google-play/phone`).

For a quick start, see the [repository README](../README.md).
