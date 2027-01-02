//! Where the live game state comes from, and what to do when a source fails.
//!
//! Two providers answer the same sections: the WFHub API (`/api/worldstate/...`, first party) and the community API
//! `api.warframestat.us` (legacy). The apps do the HTTP; this decides *which* addresses to try, in which order, and whether an
//! answer is good enough, so iOS and Android behave the same and the rules are tested once:
//!
//! - **Selection.** The preferred provider is a build/rollout setting. With `Legacy` nothing changes: only the legacy address is
//!   ever used (that is the rollback). With `WfHub` the first-party address comes first and the legacy one is the fallback.
//!   Sections the first party does not serve faithfully ([`FIRST_PARTY_UNSUPPORTED`]) always go to the legacy provider.
//! - **Bounded fallback.** A request tries each provider at most once, so at most two requests: timeouts, network errors, `408`, `429`
//!   and `5xx` move on to the next one; other client errors stop (a retry would not change them). Nothing loops.
//! - **Respecting the upstream.** A provider that failed is left alone for a while (`COOLDOWN_*`), the legacy one longer after a `429`
//!   or `5xx`, so a struggling community API is not hammered by every screen and every refresh.
//! - **Freshness.** The first party marks a copy of the game state older than [`STALE_AFTER_SECONDS`] with `x-worldstate-stale`. Such an
//!   answer is not trusted while the other provider can answer: it is kept, the next provider is asked, and only when that fails too
//!   the stale answer is used, labelled as stale.

use crate::PLATFORMS;
use crate::home::PLATFORM_KEYS;
use crate::urls::{SITE, WORLD_STATE as LEGACY};
use std::sync::{Arc, Mutex};

/// A copy of the game state older than this (seconds) is stale: the same threshold the API uses for `x-worldstate-stale`.
pub const STALE_AFTER_SECONDS: i64 = 30 * 60;
/// How long the first-party API is left alone after a failure (ms).
const COOLDOWN_WFHUB_MS: i64 = 60_000;
/// How long the legacy API is left alone after a failure (ms): it is a community service, so be gentle with it.
const COOLDOWN_LEGACY_MS: i64 = 300_000;

/// The sections (`/api/worldstate/{platform}/{section}.json`) the WFHub API serves and the apps can use as they are.
pub const FIRST_PARTY_SECTIONS: &[&str] = &[
  "alerts",
  "archonHunt",
  "cambionCycle",
  "cetusCycle",
  "constructionProgress",
  "dailyDeals",
  "duviriCycle",
  "earthCycle",
  "events",
  "fissures",
  "flashSales",
  "invasions",
  "news",
  "nightwave",
  "sentientOutposts",
  "simaris",
  "sortie",
  "steelPath",
  "vallisCycle",
  "voidTrader",
  "zarimanCycle",
];

/// Sections the apps show that the WFHub API does not serve faithfully, so they stay on the legacy provider.
/// `arbitration`: the arbitration schedule is not in the game's `worldState.php`; the API only answers an "unknown" placeholder.
pub const FIRST_PARTY_UNSUPPORTED: &[&str] = &["arbitration"];

#[derive(Clone, Copy, Debug, PartialEq, Eq, uniffi::Enum)]
pub enum WorldStateProvider {
  /// The WFHub API.
  WfHub,
  /// api.warframestat.us
  Legacy,
}

/// One address to try.
#[derive(Clone, Debug, PartialEq, Eq, uniffi::Record)]
pub struct WorldStateCandidate {
  pub provider: WorldStateProvider,
  pub url: String,
}

/// What to do with one answer.
#[derive(Clone, Copy, Debug, PartialEq, Eq, uniffi::Enum)]
pub enum Verdict {
  /// Use it.
  Accept,
  /// Usable but old (labelled stale): keep it and ask the next candidate; use it only when none gives a fresh answer.
  AcceptStale,
  /// Failed in a way another provider may not: go on with the next candidate, if any.
  Fallback,
  /// Failed in a way another provider would not change: stop.
  Fail,
}

fn platform_code(platform: &str) -> &str {
  if PLATFORMS.iter().any(|(code, _)| *code == platform) { platform } else { "pc" }
}

/// Whether the first-party API serves `endpoint` faithfully.
#[uniffi::export]
pub fn first_party_supports(endpoint: String) -> bool {
  FIRST_PARTY_SECTIONS.contains(&endpoint.as_str())
}

/// The address of `endpoint` at one provider.
#[uniffi::export]
pub fn world_state_url(provider: WorldStateProvider, platform: String, endpoint: String) -> String {
  let platform = platform_code(&platform);
  match provider {
    WorldStateProvider::WfHub => format!("{SITE}/api/worldstate/{platform}/{endpoint}.json"),
    WorldStateProvider::Legacy => format!("{LEGACY}/{platform}/{endpoint}/"),
  }
}

/// The provider named by a setting (`"wfhub"`; anything else, including nothing, is the legacy provider: the rollout is opt-in).
#[uniffi::export]
pub fn provider_from_setting(value: Option<String>) -> WorldStateProvider {
  match value.as_deref().map(str::trim).map(str::to_ascii_lowercase).as_deref() {
    Some("wfhub") => WorldStateProvider::WfHub,
    _ => WorldStateProvider::Legacy,
  }
}

/// The value a setting stores for a provider: what [`provider_from_setting`] reads back.
#[uniffi::export]
pub fn provider_setting(provider: WorldStateProvider) -> String {
  match provider {
    WorldStateProvider::WfHub => "wfhub",
    WorldStateProvider::Legacy => "legacy",
  }
  .to_string()
}

/// The provider to offer the player when sections of the Home screen (`failed`, their keys) could not be loaded. Only a failed
/// section of the game state counts, and only with the legacy provider: with the first party the legacy one has already been tried.
#[uniffi::export]
pub fn alternative_provider(current: WorldStateProvider, failed: Vec<String>) -> Option<WorldStateProvider> {
  let game_state_failed = failed.iter().any(|key| PLATFORM_KEYS.contains(&key.as_str()));
  (current == WorldStateProvider::Legacy && game_state_failed).then_some(WorldStateProvider::WfHub)
}

#[derive(Default)]
struct Health {
  /// Until when (ms) each provider is left alone: `[wfhub, legacy]`.
  blocked_until: [i64; 2],
}

fn slot(provider: WorldStateProvider) -> usize {
  match provider {
    WorldStateProvider::WfHub => 0,
    WorldStateProvider::Legacy => 1,
  }
}

/// Plans and judges the requests of one app run. One router is shared by all screens, so a provider that failed is left alone by all.
#[derive(uniffi::Object)]
pub struct WorldStateRouter {
  preferred: WorldStateProvider,
  health: Mutex<Health>,
}

#[uniffi::export]
impl WorldStateRouter {
  #[uniffi::constructor]
  pub fn new(preferred: WorldStateProvider) -> Arc<Self> {
    Arc::new(Self { preferred, health: Mutex::new(Health::default()) })
  }

  /// The provider the app was set to use first.
  pub fn preferred(&self) -> WorldStateProvider {
    self.preferred
  }

  /// The addresses to try for `endpoint`, in order: one or two, never none. A provider that is being left alone is skipped, unless
  /// that would leave nothing.
  pub fn plan(&self, platform: String, endpoint: String, now_ms: i64) -> Vec<WorldStateCandidate> {
    let mut order = Vec::with_capacity(2);
    if self.preferred == WorldStateProvider::WfHub && first_party_supports(endpoint.clone()) {
      order.push(WorldStateProvider::WfHub);
    }
    order.push(WorldStateProvider::Legacy);
    let health = self.health.lock().unwrap_or_else(|poisoned| poisoned.into_inner());
    let available: Vec<_> = order.iter().copied().filter(|provider| now_ms >= health.blocked_until[slot(*provider)]).collect();
    let chosen = if available.is_empty() { vec![order[0]] } else { available };
    chosen.into_iter().map(|provider| WorldStateCandidate { provider, url: world_state_url(provider, platform.clone(), endpoint.clone()) }).collect()
  }

  /// Judges an answer (`status` is `None` when there was none: timeout, no network) and remembers a failure.
  /// `stale` is whether the answer is flagged stale (header `x-worldstate-stale`, or an age over [`STALE_AFTER_SECONDS`]).
  pub fn judge(&self, provider: WorldStateProvider, status: Option<u16>, stale: bool, now_ms: i64) -> Verdict {
    let mut health = self.health.lock().unwrap_or_else(|poisoned| poisoned.into_inner());
    let cooldown = if provider == WorldStateProvider::Legacy { COOLDOWN_LEGACY_MS } else { COOLDOWN_WFHUB_MS };
    let mut fail = |verdict: Verdict| {
      health.blocked_until[slot(provider)] = now_ms + cooldown;
      verdict
    };
    match status {
      Some(200..=299) if stale && provider == WorldStateProvider::WfHub => Verdict::AcceptStale,
      Some(200..=299) => {
        health.blocked_until[slot(provider)] = 0;
        Verdict::Accept
      }
      None | Some(408 | 429 | 500..=599) => fail(Verdict::Fallback),
      // A first-party route that is not there (yet): another provider may have it.
      Some(404) if provider == WorldStateProvider::WfHub => fail(Verdict::Fallback),
      Some(_) => Verdict::Fail,
    }
  }
}

#[cfg(test)]
mod tests {
  use super::*;

  const T: i64 = 1_000_000;

  fn urls(plan: &[WorldStateCandidate]) -> Vec<&str> {
    plan.iter().map(|candidate| candidate.url.as_str()).collect()
  }

  #[test]
  fn legacy_is_the_default_and_the_rollback() {
    assert_eq!(provider_from_setting(None), WorldStateProvider::Legacy);
    assert_eq!(provider_from_setting(Some(String::new())), WorldStateProvider::Legacy);
    assert_eq!(provider_from_setting(Some("legacy".into())), WorldStateProvider::Legacy);
    assert_eq!(provider_from_setting(Some(" WFHub ".into())), WorldStateProvider::WfHub);
    let router = WorldStateRouter::new(WorldStateProvider::Legacy);
    assert_eq!(urls(&router.plan("xb1".into(), "fissures".into(), T)), ["https://api.warframestat.us/xb1/fissures/"]);
    // Even after failures the legacy router never asks the first party.
    router.judge(WorldStateProvider::Legacy, Some(503), false, T);
    assert_eq!(urls(&router.plan("xb1".into(), "fissures".into(), T)).len(), 1);
  }

  #[test]
  fn the_other_provider_is_offered_only_when_the_game_state_failed_on_legacy() {
    let failed = |keys: &[&str]| keys.iter().map(|key| key.to_string()).collect::<Vec<_>>();
    assert_eq!(alternative_provider(WorldStateProvider::Legacy, failed(&["events"])), Some(WorldStateProvider::WfHub));
    assert_eq!(alternative_provider(WorldStateProvider::Legacy, failed(&["banners"])), None, "banners do not come from a provider");
    assert_eq!(alternative_provider(WorldStateProvider::Legacy, failed(&[])), None);
    assert_eq!(alternative_provider(WorldStateProvider::WfHub, failed(&["events"])), None);
    for provider in [WorldStateProvider::WfHub, WorldStateProvider::Legacy] {
      assert_eq!(provider_from_setting(Some(provider_setting(provider))), provider);
    }
  }

  #[test]
  fn first_party_first_then_legacy() {
    let router = WorldStateRouter::new(WorldStateProvider::WfHub);
    let plan = router.plan("ps4".into(), "voidTrader".into(), T);
    assert_eq!(urls(&plan), ["https://wfhub.cagatayldzz.com/api/worldstate/ps4/voidTrader.json", "https://api.warframestat.us/ps4/voidTrader/"]);
    assert_eq!((plan[0].provider, plan[1].provider), (WorldStateProvider::WfHub, WorldStateProvider::Legacy));
    // An unknown platform can not build a broken address.
    assert!(urls(&router.plan("../x".into(), "alerts".into(), T))[0].contains("/pc/alerts"));
  }

  #[test]
  fn unsupported_sections_stay_on_legacy() {
    let router = WorldStateRouter::new(WorldStateProvider::WfHub);
    assert!(!first_party_supports("arbitration".into()));
    assert_eq!(urls(&router.plan("pc".into(), "arbitration".into(), T)), ["https://api.warframestat.us/pc/arbitration/"]);
    // Every section the apps show is either served by the first party or explicitly not.
    for route in crate::activity_sections()
      .into_iter()
      .flat_map(|section| section.routes)
      .chain([crate::activity_route("voidTrader".into(), String::new())])
      .chain(crate::cycle_routes())
      .filter(|route| route.endpoint != "cycles")
    {
      let (served, not_served) =
        (FIRST_PARTY_SECTIONS.contains(&route.endpoint.as_str()), FIRST_PARTY_UNSUPPORTED.contains(&route.endpoint.as_str()));
      assert!(served != not_served, "{} must be in exactly one of the two lists", route.endpoint);
    }
  }

  #[test]
  fn failures_fall_back_once_and_cool_down() {
    let router = WorldStateRouter::new(WorldStateProvider::WfHub);
    for status in [None, Some(408), Some(429), Some(500), Some(502), Some(503), Some(504), Some(404)] {
      let router = WorldStateRouter::new(WorldStateProvider::WfHub);
      assert_eq!(router.judge(WorldStateProvider::WfHub, status, false, T), Verdict::Fallback, "{status:?}");
    }
    assert_eq!(router.judge(WorldStateProvider::WfHub, Some(503), false, T), Verdict::Fallback);
    // The first party is left alone for a minute: the next requests go straight to the legacy provider.
    assert_eq!(urls(&router.plan("pc".into(), "alerts".into(), T + 1)), ["https://api.warframestat.us/pc/alerts/"]);
    assert_eq!(router.plan("pc".into(), "alerts".into(), T + 61_000).len(), 2);
    // A success clears it.
    router.judge(WorldStateProvider::WfHub, Some(503), false, T);
    router.judge(WorldStateProvider::WfHub, Some(200), false, T + 10);
    assert_eq!(router.plan("pc".into(), "alerts".into(), T + 20).len(), 2);
  }

  #[test]
  fn other_client_errors_do_not_fall_back() {
    let router = WorldStateRouter::new(WorldStateProvider::WfHub);
    for status in [400, 401, 403, 410, 422] {
      assert_eq!(router.judge(WorldStateProvider::WfHub, Some(status), false, T), Verdict::Fail, "{status}");
    }
    assert_eq!(router.judge(WorldStateProvider::Legacy, Some(404), false, T), Verdict::Fail);
    assert_eq!(router.plan("pc".into(), "alerts".into(), T).len(), 2, "a plain client error is not held against the provider");
  }

  #[test]
  fn the_legacy_provider_is_given_a_longer_rest() {
    let router = WorldStateRouter::new(WorldStateProvider::WfHub);
    assert_eq!(router.judge(WorldStateProvider::Legacy, Some(429), false, T), Verdict::Fallback);
    assert_eq!(urls(&router.plan("pc".into(), "alerts".into(), T + 120_000)).len(), 1);
    assert!(urls(&router.plan("pc".into(), "alerts".into(), T + 120_000))[0].contains("wfhub.cagatayldzz.com"));
    assert_eq!(router.plan("pc".into(), "alerts".into(), T + 301_000).len(), 2);
  }

  #[test]
  fn there_is_always_something_to_try_and_never_more_than_two() {
    let router = WorldStateRouter::new(WorldStateProvider::WfHub);
    router.judge(WorldStateProvider::WfHub, None, false, T);
    router.judge(WorldStateProvider::Legacy, None, false, T);
    let plan = router.plan("pc".into(), "alerts".into(), T + 1);
    assert_eq!(plan.len(), 1, "both resting: one attempt at the preferred provider, no more");
    assert_eq!(plan[0].provider, WorldStateProvider::WfHub);
    let legacy = WorldStateRouter::new(WorldStateProvider::Legacy);
    legacy.judge(WorldStateProvider::Legacy, None, false, T);
    assert_eq!(legacy.plan("pc".into(), "alerts".into(), T + 1)[0].provider, WorldStateProvider::Legacy);
  }

  #[test]
  fn stale_first_party_answers_are_labelled_and_second_guessed() {
    let router = WorldStateRouter::new(WorldStateProvider::WfHub);
    assert_eq!(router.judge(WorldStateProvider::WfHub, Some(200), true, T), Verdict::AcceptStale);
    assert_eq!(router.judge(WorldStateProvider::WfHub, Some(200), false, T), Verdict::Accept);
    // Not a failure: the first party is not left alone for being old.
    router.judge(WorldStateProvider::WfHub, Some(200), true, T);
    assert_eq!(router.plan("pc".into(), "alerts".into(), T + 1).len(), 2);
    // The legacy provider has no such flag.
    assert_eq!(router.judge(WorldStateProvider::Legacy, Some(200), true, T), Verdict::Accept);
  }
}
