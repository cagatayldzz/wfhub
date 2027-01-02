use crate::{CoreError, Json, is_web_link, num_of, parse, str_of};

/// The answer of one `HomeRequest`; `body` is `None` when the request failed.
#[derive(Clone, Debug, uniffi::Record)]
pub struct HomeResponse {
  pub key: String,
  pub body: Option<String>,
  /// The answer is an old copy of the game state (`Answer.stale` of the clients' `WorldState`).
  pub stale: bool,
}

#[derive(Clone, Debug, uniffi::Record)]
pub struct NightwaveSummary {
  pub season: Option<i64>,
  pub expiry: Option<String>,
}

#[derive(Clone, Debug, uniffi::Record)]
pub struct TraderSummary {
  pub location: Option<String>,
  pub expiry: Option<String>,
}

#[derive(Clone, Debug, uniffi::Record)]
pub struct EventCard {
  pub title: String,
  pub node: String,
  /// 0...100
  pub progress: Option<f64>,
  pub expiry: Option<String>,
}

#[derive(Clone, Debug, uniffi::Record)]
pub struct AlertCard {
  pub title: String,
  pub rewards: String,
  pub expiry: Option<String>,
}

#[derive(Clone, Debug, uniffi::Record)]
pub struct NewsCard {
  pub title: String,
  pub image: Option<String>,
  pub date: Option<String>,
  pub link: Option<String>,
}

#[derive(Clone, Debug, uniffi::Record)]
pub struct HomeBanner {
  pub title: String,
  pub link: String,
  pub image: Option<String>,
}

/// Everything the Home screen shows. `failed` lists the keys that could not be loaded in the last refresh (the screen offers a retry).
/// `stale` lists the keys whose value is old, so the screen says so: the provider could only give an old copy of the game state, or the
/// refresh failed and [`merge_home`] kept the value of an earlier one (then the key is in `failed` too).
#[derive(Clone, Debug, Default, uniffi::Record)]
pub struct HomeState {
  pub nightwave: Option<NightwaveSummary>,
  pub trader: Option<TraderSummary>,
  pub events: Vec<EventCard>,
  pub alerts: Vec<AlertCard>,
  pub news: Vec<NewsCard>,
  pub banners: Vec<HomeBanner>,
  pub failed: Vec<String>,
  pub stale: Vec<String>,
}

fn owned(value: &Json, key: &str) -> Option<String> {
  str_of(value, key).map(str::to_string)
}

fn objects(body: &str) -> Result<Vec<Json>, CoreError> {
  match parse(body)? {
    Json::Array(items) => Ok(items),
    _ => Err(CoreError::Shape),
  }
}

fn object(body: &str) -> Result<Json, CoreError> {
  match parse(body)? {
    value @ Json::Object(_) => Ok(value),
    _ => Err(CoreError::Shape),
  }
}

fn event_progress(event: &Json) -> Option<f64> {
  if let (Some(current), Some(maximum)) = (event.get("currentScore").and_then(Json::as_f64), event.get("maximumScore").and_then(Json::as_f64))
    && maximum > 0.0
  {
    return Some((100.0 - current / maximum * 100.0).clamp(0.0, 100.0));
  }
  event.get("health").and_then(Json::as_f64).map(|health| health.clamp(0.0, 100.0))
}

fn alert_card(alert: &Json) -> AlertCard {
  let mission = alert.get("mission").cloned().unwrap_or(Json::Null);
  let reward = mission.get("reward").cloned().unwrap_or(Json::Null);
  let items: Vec<String> =
    reward.get("items").and_then(Json::as_array).map(|a| a.iter().filter_map(|v| v.as_str().map(str::to_string)).collect()).unwrap_or_default();
  let counted: Vec<String> = reward
    .get("countedItems")
    .and_then(Json::as_array)
    .map(|a| {
      a.iter()
        .map(|c| format!("{} {}", num_of(c, "count").map(|n| n.to_string()).unwrap_or_else(|| "–".into()), str_of(c, "type").unwrap_or("")))
        .collect()
    })
    .unwrap_or_default();
  let title = if str_of(alert, "tag") == Some("LotusGift") {
    "Gifts of the Lotus".to_string()
  } else {
    owned(&mission, "node").unwrap_or_else(|| "Alert".into())
  };
  AlertCard { title, rewards: (if items.is_empty() { counted } else { items }).join(", "), expiry: owned(alert, "expiry") }
}

fn news_card(item: &Json, language: &str) -> NewsCard {
  let translations = item.get("translations");
  let translated = |code: &str| translations.and_then(|t| str_of(t, code));
  let title = translated(language).or_else(|| translated("en")).or_else(|| str_of(item, "message")).unwrap_or("News");
  NewsCard {
    title: title.to_string(),
    image: owned(item, "imageLink"),
    date: owned(item, "date"),
    link: owned(item, "link").filter(|l| is_web_link(l.clone())),
  }
}

fn banner(item: &Json, language: &str) -> Option<HomeBanner> {
  let title = owned(item, "title")?;
  let link = owned(item, "link")?.replace("{lang}", language);
  is_web_link(link.clone()).then(|| HomeBanner { title, link, image: owned(item, "imageLink") })
}

/// Reads the answers of `home_requests`. A key that is missing, failed or has an unexpected shape lands in `failed`.
#[uniffi::export]
pub fn parse_home(responses: Vec<HomeResponse>, language: String) -> HomeState {
  let mut state = HomeState::default();
  for key in ["nightwave", "voidTrader", "events", "alerts", "news", "banners"] {
    let response = responses.iter().find(|r| r.key == key);
    let body = response.and_then(|r| r.body.as_deref());
    let read = body.map(|body| -> Result<(), CoreError> {
      match key {
        "nightwave" => {
          let value = object(body)?;
          state.nightwave = Some(NightwaveSummary { season: num_of(&value, "season").map(|s| s as i64), expiry: owned(&value, "expiry") });
        }
        "voidTrader" => {
          let value = object(body)?;
          state.trader = Some(TraderSummary { location: owned(&value, "location"), expiry: owned(&value, "expiry") });
        }
        "events" => {
          state.events = objects(body)?
            .iter()
            .map(|event| EventCard {
              title: owned(event, "description").unwrap_or_else(|| "Event".into()),
              node: owned(event, "node").or_else(|| owned(event, "victimNode")).unwrap_or_else(|| "–".into()),
              progress: event_progress(event),
              expiry: owned(event, "expiry"),
            })
            .collect()
        }
        "alerts" => state.alerts = objects(body)?.iter().map(alert_card).collect(),
        "news" => {
          let mut items = objects(body)?;
          items.sort_by(|a, b| str_of(b, "date").unwrap_or("").cmp(str_of(a, "date").unwrap_or("")));
          state.news = items.iter().take(2).map(|item| news_card(item, &language)).collect();
        }
        _ => state.banners = objects(body)?.iter().filter_map(|item| banner(item, &language)).collect(),
      }
      Ok(())
    });
    if !matches!(read, Some(Ok(()))) {
      state.failed.push(key.to_string());
    } else if response.is_some_and(|r| r.stale) {
      state.stale.push(key.to_string());
    }
  }
  state
}

/// The keys whose answer depends on the platform (the site's banners do not).
pub(crate) const PLATFORM_KEYS: [&str; 5] = ["nightwave", "voidTrader", "events", "alerts", "news"];

/// Puts the result of a refresh over what the screen shows, section by section. A section that failed keeps the value of the earlier
/// refresh (and is listed in `stale`) instead of disappearing; a section that succeeded replaces it, even when it is empty (nothing is
/// running right now is an answer); and nothing of another platform is kept: after a platform change only the new refresh counts.
#[uniffi::export]
pub fn merge_home(previous: HomeState, refreshed: HomeState, previous_platform: String, platform: String) -> HomeState {
  let mut merged = refreshed.clone();
  for key in &refreshed.failed {
    let platform_bound = PLATFORM_KEYS.contains(&key.as_str());
    if platform_bound && previous_platform != platform {
      continue;
    }
    let kept = match key.as_str() {
      "nightwave" => previous.nightwave.clone().map(|value| merged.nightwave = Some(value)).is_some(),
      "voidTrader" => previous.trader.clone().map(|value| merged.trader = Some(value)).is_some(),
      "events" => keep(&previous.events, &mut merged.events),
      "alerts" => keep(&previous.alerts, &mut merged.alerts),
      "news" => keep(&previous.news, &mut merged.news),
      "banners" => keep(&previous.banners, &mut merged.banners),
      _ => false,
    };
    if kept {
      merged.stale.push(key.clone());
    }
  }
  merged
}

/// Copies `from` into `to` when there is something to keep.
fn keep<T: Clone>(from: &[T], to: &mut Vec<T>) -> bool {
  if from.is_empty() {
    return false;
  }
  *to = from.to_vec();
  true
}

#[cfg(test)]
mod tests {
  use super::*;

  fn response(key: &str, body: &str) -> HomeResponse {
    HomeResponse { key: key.into(), body: Some(body.into()), stale: false }
  }

  #[test]
  fn reads_home() {
    let state = parse_home(
      vec![
        response("nightwave", r#"{"season":4,"expiry":"2030-01-01T00:00:00.000Z"}"#),
        response("events", r#"[{"description":"Op","currentScore":25,"maximumScore":100,"victimNode":"Mars"}]"#),
        response("alerts", r#"[{"tag":"LotusGift","mission":{"node":"X","reward":{"countedItems":[{"count":3,"type":"Credits"}]}}}]"#),
        response("news", r#"[{"date":"2024","message":"old"},{"date":"2025","message":"new","translations":{"tr":"yeni"},"link":"javascript:1"}]"#),
        response("banners", r#"[{"title":"Site","link":"https://x.y/{lang}/"},{"title":"Bad","link":"ftp://x"}]"#),
        HomeResponse { key: "voidTrader".into(), body: None, stale: false },
      ],
      "tr".into(),
    );
    assert_eq!(state.nightwave.unwrap().season, Some(4));
    assert_eq!(state.events[0].progress, Some(75.0));
    assert_eq!(state.events[0].node, "Mars");
    assert_eq!((state.alerts[0].title.as_str(), state.alerts[0].rewards.as_str()), ("Gifts of the Lotus", "3 Credits"));
    assert_eq!(state.news[0].title, "yeni");
    assert_eq!(state.news[0].link, None);
    assert_eq!(state.banners.len(), 1);
    assert_eq!(state.banners[0].link, "https://x.y/tr/");
    assert_eq!(state.failed, vec!["voidTrader"]);
  }

  fn loaded(platform_marker: &str) -> HomeState {
    parse_home(
      vec![
        response("nightwave", &format!(r#"{{"season":{platform_marker},"expiry":"2030-01-01T00:00:00.000Z"}}"#)),
        response("voidTrader", r#"{"location":"Kronia Relay","expiry":"2030-01-01T00:00:00.000Z"}"#),
        response("events", r#"[{"description":"Op","node":"Mars"}]"#),
        response("alerts", r#"[{"mission":{"node":"X","reward":{"items":["Forma"]}}}]"#),
        response("news", r#"[{"date":"2025","message":"new"}]"#),
        response("banners", r#"[{"title":"Site","link":"https://x.y/"}]"#),
      ],
      "en".into(),
    )
  }

  fn failing(keys: &[&str], empty: &[&str]) -> HomeState {
    parse_home(
      ["nightwave", "voidTrader", "events", "alerts", "news", "banners"]
        .iter()
        .map(|key| {
          if keys.contains(key) {
            HomeResponse { key: (*key).into(), body: None, stale: false }
          } else if empty.contains(key) {
            response(key, if matches!(*key, "nightwave" | "voidTrader") { "{}" } else { "[]" })
          } else {
            response(key, if matches!(*key, "nightwave" | "voidTrader") { r#"{"season":9}"# } else { "[]" })
          }
        })
        .collect(),
      "en".into(),
    )
  }

  #[test]
  fn an_old_copy_from_the_provider_is_labelled() {
    let mut old = response("events", r#"[{"description":"Op","node":"Mars"}]"#);
    old.stale = true;
    let mut broken = response("alerts", "not JSON");
    broken.stale = true;
    let state = parse_home(vec![old, broken, response("news", "[]")], "en".into());
    assert_eq!(state.stale, ["events"], "only a value that is shown can be old");
    // The label survives the merge, next to the values of earlier refreshes that are kept.
    let merged = merge_home(loaded("4"), state, "pc".into(), "pc".into());
    let mut stale = merged.stale.clone();
    stale.sort();
    assert_eq!(stale, ["alerts", "banners", "events", "nightwave", "voidTrader"]);
    assert!(!merged.failed.contains(&"events".to_string()), "old is not failed");
  }

  #[test]
  fn a_failed_section_keeps_its_value_and_says_so() {
    let first = loaded("4");
    assert!(first.failed.is_empty() && first.stale.is_empty());
    let merged = merge_home(first.clone(), failing(&["events", "nightwave"], &[]), "pc".into(), "pc".into());
    assert_eq!(merged.events.len(), 1, "events keep the last good value");
    assert_eq!(merged.nightwave.as_ref().unwrap().season, Some(4));
    let mut stale = merged.stale.clone();
    stale.sort();
    assert_eq!(stale, ["events", "nightwave"]);
    assert_eq!(merged.failed.len(), 2, "the screen still offers a retry");
    // The sections that did refresh are the new ones.
    assert_eq!(merged.trader.as_ref().unwrap().location, None);
    assert!(merged.alerts.is_empty());
  }

  #[test]
  fn an_empty_success_clears_and_is_not_stale() {
    let merged = merge_home(loaded("4"), failing(&[], &["events", "alerts", "news", "banners", "voidTrader"]), "pc".into(), "pc".into());
    assert!(merged.events.is_empty() && merged.alerts.is_empty() && merged.news.is_empty() && merged.banners.is_empty());
    assert!(merged.failed.is_empty() && merged.stale.is_empty());
  }

  #[test]
  fn nothing_of_another_platform_is_kept() {
    let merged =
      merge_home(loaded("4"), failing(&["events", "alerts", "nightwave", "voidTrader", "news", "banners"], &[]), "pc".into(), "xb1".into());
    assert!(merged.events.is_empty() && merged.alerts.is_empty() && merged.news.is_empty());
    assert!(merged.nightwave.is_none() && merged.trader.is_none());
    // The banners come from the site and do not depend on the platform.
    assert_eq!(merged.banners.len(), 1);
    assert_eq!(merged.stale, ["banners"]);
    assert_eq!(merged.failed.len(), 6);
  }

  #[test]
  fn a_section_that_never_loaded_is_not_stale() {
    let merged = merge_home(HomeState::default(), failing(&["events"], &[]), "pc".into(), "pc".into());
    assert!(merged.events.is_empty() && merged.stale.is_empty());
    assert_eq!(merged.failed, ["events"]);
    // A kept value survives a second failed refresh.
    let first = merge_home(loaded("4"), failing(&["events"], &[]), "pc".into(), "pc".into());
    let second = merge_home(first, failing(&["events"], &[]), "pc".into(), "pc".into());
    assert_eq!(second.events.len(), 1);
    assert_eq!(second.stale, ["events"]);
    // And a later success replaces it and clears the mark.
    let third = merge_home(second, loaded("5"), "pc".into(), "pc".into());
    assert!(third.stale.is_empty() && third.failed.is_empty());
    assert_eq!(third.nightwave.unwrap().season, Some(5));
  }
}
