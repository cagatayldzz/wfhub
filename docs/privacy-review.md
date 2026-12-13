# Privacy policy review (WFH-007)

The privacy policy and privacy choices pages (`apps/wfhub-web/src/pages/legal/`) are still marked **"Draft for review"**. That note
is removed by the site operator after this review, not by a code change. This file lists what the pages now say, where it comes
from in the code, and what only the operator can confirm.

## What the apps really do

| Topic | Fact | Source |
| --- | --- | --- |
| Accounts | None. No sign-in, no analytics SDK, no cookies on the site. | no such code in `apps/` |
| Stored on the device | Tenno name, platform, language, appearance/colour theme, onboarding flag, Mastery marks. Android also keeps the downloaded Mastery catalogue in the same preferences file. | `Settings.kt`, iOS `@AppStorage` |
| iOS sync | Mastery marks go to iCloud key-value storage (Apple Account). | `MasteryChecklistView.swift`, `WFHub.entitlements` |
| Android backup | `allowBackup=true`; cloud backup and device transfer include only `wfhub.xml` (the preferences above, and the cached Mastery catalogue). | `AndroidManifest.xml`, `backup_rules.xml`, `data_extraction_rules.xml` |
| Advertising | Google Mobile Ads + Google UMP on both platforms. No ad request before consent when consent is required. iOS also shows the ATT prompt. Android declares `AD_ID`. "Privacy options" is in Settings on both. | `Ads.swift`, `Ads.kt`, `AndroidManifest.xml` |
| Network | WFHub API (Cloudflare), api.warframestat.us (legacy/fallback world state), api.warframe.market, raw.githubusercontent.com (Codex images), Google Fonts (website). | `crates/wfhub-core/src/urls.rs`, `provider.rs`, `apps/wfhub-web/index.html` |
| Feedback | title, category, message, time in D1; a keyed daily hash of the IP for rate limiting, deleted after 48 h. | `worker/src/feedback.rs`, `src/feedback.rs` |
| Status checks | Service checks only (no visitor data), deleted after 90 days. | `worker/src/status.rs`, migration `0005` |
| Worker logs | `observability.logs.persist = false` | `wrangler.jsonc` |

## Only the operator can confirm

- [ ] How long feedback is kept (the page says "as long as needed to review and act on it"; set a concrete period and delete old rows).
- [ ] Contact address and any legal entity / data controller name.
- [ ] Whether the Cloudflare account keeps request logs longer than the Worker logs above (dashboard setting).
- [ ] Whether users in the EEA/UK/US states need a rights-request channel beyond the email address.
- [ ] That the Android Mastery catalogue cache really should be in the backup (it is re-downloadable; excluding it from `backup_rules.xml` and
      `data_extraction_rules.xml` would make the statement "only your preferences" exact).
- [ ] The text is the same in the stores: the policy URL is `/legal/privacy-policy`.

## Store declarations to compare with the table

- **App Store Connect, App Privacy**: Identifiers (Device ID / advertising), Usage data and Diagnostics for advertising (Google); User content
  (feedback, optional); no data is linked to an account. Tracking: yes (Google Mobile Ads, after ATT).
- **Google Play, Data safety**: Device or other IDs (advertising ID), App activity / Diagnostics for advertising; Feedback is optional user
  content. Data is encrypted in transit. A deletion request path is the contact address. The ads declaration must say the app contains ads.
- **Play "Advertising ID" declaration**: used for advertising.
- `apps/wfhub-web/public/app-ads.txt` must still list the AdMob publisher.
