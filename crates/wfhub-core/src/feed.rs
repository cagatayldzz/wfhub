//! The cards of the activity screens that have no layout of their own: sortie, invasions, events, news and the like. Everything
//! is translated and formatted here, so iOS and Android only draw; they pick the icon and the colour from `look`.

use crate::text::title_of;
use crate::{public_url, CoreError, Json, is_web_link, num_of, parse, str_of, translate, translate_data, translate_format};

/// A small label with an icon: the footer of a card.
#[derive(Clone, Debug, uniffi::Record)]
pub struct FeedTag {
  pub text: String,
  pub look: String,
}

/// A line inside a card with its own icon (the two sides of an invasion, the rewards of an event).
#[derive(Clone, Debug, uniffi::Record)]
pub struct FeedRow {
  pub look: String,
  pub title: String,
  pub detail: Option<String>,
}

#[derive(Clone, Debug, uniffi::Record)]
pub struct FeedProgress {
  /// 0...1
  pub fraction: f64,
  pub label: String,
}

#[derive(Clone, Debug, Default, uniffi::Record)]
pub struct FeedCard {
  /// A header to draw above this card, set on the first card of a group.
  pub section: Option<String>,
  /// A reward kind, a mission type, a faction and the like: picks the icon and the colour.
  pub look: String,
  pub title: String,
  pub subtitle: Option<String>,
  pub text: Option<String>,
  pub rows: Vec<FeedRow>,
  pub progress: Option<FeedProgress>,
  pub tags: Vec<FeedTag>,
  /// Show a countdown when the date is still in the future.
  pub expiry: Option<String>,
  /// When it was published (news).
  pub date: Option<String>,
  pub image: Option<String>,
  pub link: Option<String>,
  /// The one that counts right now (this week's Steel Path reward).
  pub highlighted: bool,
  /// Upper case relic tier, only for fissures.
  pub tier: Option<String>,
  /// Lower case text the search field matches.
  pub search: String,
}

/// A countdown further away than this says nothing (the market lists packs "until 2030").
const FAR_SECONDS: i64 = 30 * 86_400;

struct Text<'a> {
  language: &'a str,
}

impl Text<'_> {
  fn t(&self, key: &str) -> String {
    translate(self.language.into(), key.into())
  }

  fn tf(&self, key: &str, arguments: &[String]) -> String {
    translate_format(self.language.into(), key.into(), arguments.to_vec())
  }

  fn td(&self, text: &str) -> String {
    translate_data(self.language.into(), text.into())
  }

  /// "10000" -> "10,000", with the separator of the language.
  fn number(&self, value: i64) -> String {
    let separator = match self.language {
      "de" | "es" | "it" | "pt" | "tr" => '.',
      "fr" | "pl" | "ru" | "uk" => '\u{a0}',
      _ => ',',
    };
    let digits = value.unsigned_abs().to_string();
    let mut out = String::from(if value < 0 { "-" } else { "" });
    for (index, digit) in digits.chars().enumerate() {
      if index > 0 && (digits.len() - index) % 3 == 0 {
        out.push(separator);
      }
      out.push(digit);
    }
    out
  }

  /// The known values of `keys`, translated and joined with " · ".
  fn facts(&self, value: &Json, keys: &[&str]) -> Option<String> {
    let parts: Vec<String> = keys.iter().filter_map(|key| word(value, key)).map(|text| self.td(text)).collect();
    (!parts.is_empty()).then(|| parts.join(" · "))
  }
}

fn word<'a>(value: &'a Json, key: &str) -> Option<&'a str> {
  str_of(value, key).filter(|text| !text.is_empty())
}

fn list<'a>(value: &'a Json, key: &str) -> &'a [Json] {
  value.get(key).and_then(Json::as_array).map_or(&[], Vec::as_slice)
}

fn flag(value: &Json, key: &str) -> bool {
  value.get(key).and_then(Json::as_bool) == Some(true)
}

fn whole(value: &Json, key: &str) -> i64 {
  num_of(value, key).map_or(0, |n| n as i64)
}

fn tag(look: &str, text: String) -> FeedTag {
  FeedTag { text, look: look.into() }
}

fn unix(value: &Json, key: &str) -> Option<i64> {
  word(value, key).and_then(|text| crate::expiry_unix(text.into()))
}

fn faction_look(name: &str) -> &'static str {
  let name = name.to_lowercase();
  [("grineer", "grineer"), ("corpus", "corpus"), ("infest", "infested"), ("corrupt", "orokin"), ("orokin", "orokin"), ("sentient", "sentient")]
    .into_iter()
    .find(|(part, _)| name.contains(part))
    .map_or("mission", |(_, look)| look)
}

fn mission_look(name: &str) -> &'static str {
  let name = name.to_lowercase();
  // "Mobile Defense" before "Defense".
  [
    ("mobile", "mobile"),
    ("defense", "defense"),
    ("defection", "rescue"),
    ("survival", "survival"),
    ("exterminat", "extermination"),
    ("capture", "capture"),
    ("spy", "spy"),
    ("rescue", "rescue"),
    ("sabotage", "sabotage"),
    ("assassin", "assassination"),
    ("intercept", "interception"),
    ("excavat", "excavation"),
    ("disrupt", "disruption"),
    ("void", "void"),
    ("skirmish", "sentient"),
    ("volatile", "sabotage"),
  ]
  .into_iter()
  .find(|(part, _)| name.contains(part))
  .map_or("mission", |(_, look)| look)
}

/// The kind of a thing by its name, for the icon.
fn item_look(name: &str) -> &'static str {
  let lower = name.to_lowercase();
  let has = |word: &str| lower.split_whitespace().any(|part| part == word);
  if has("blueprint") {
    "blueprint"
  } else if lower.contains("forma") && !lower.contains("format") {
    "forma"
  } else if has("reactor") {
    "reactor"
  } else if has("catalyst") {
    "catalyst"
  } else if has("kuva") {
    "kuva"
  } else if has("endo") {
    "endo"
  } else if has("nitain") {
    "nitain"
  } else if has("platinum") {
    "platinum"
  } else if has("relic") {
    "relic"
  } else if ["receiver", "barrel", "stock", "blade", "handle", "grip", "link", "chassis", "neuroptics", "systems", "wraith", "vandal"]
    .into_iter()
    .any(has)
  {
    "part"
  } else if has("riven") || has("mod") {
    "mod"
  } else if has("arcane") {
    "arcane"
  } else if has("pack") || has("bundle") {
    "pack"
  } else if has("skin") || has("armor") || has("armour") || has("ephemera") || has("glyph") || has("sigil") || has("syandana") {
    "cosmetic"
  } else {
    "item"
  }
}

/// `{items, countedItems, credits}` -> the icon of its first thing and "3 × Fieldron, 10,000 cr".
fn reward(text: &Text, value: &Json) -> Option<(&'static str, String)> {
  let mut names: Vec<(String, i64)> =
    list(value, "countedItems").iter().filter_map(|c| word(c, "type").map(|n| (n.to_string(), whole(c, "count")))).collect();
  names.extend(list(value, "items").iter().filter_map(Json::as_str).map(|n| (n.to_string(), 1)));
  let look = names.first().map_or("credits", |(name, _)| item_look(name));
  let mut parts: Vec<String> =
    names.into_iter().map(|(name, count)| if count > 1 { format!("{} × {name}", text.number(count)) } else { name }).collect();
  let credits = whole(value, "credits");
  if credits > 0 {
    parts.push(format!("{} cr", text.number(credits)));
  }
  (!parts.is_empty()).then(|| (look, parts.join(", ")))
}

fn fissure(text: &Text, value: &Json) -> FeedCard {
  let node = word(value, "node").or_else(|| word(value, "nodeKey")).unwrap_or("–");
  let mission = word(value, "missionType").unwrap_or("–");
  let tier = word(value, "tier").unwrap_or("").to_uppercase();
  let enemy = word(value, "enemy").filter(|enemy| *enemy != node).map(|enemy| text.td(enemy));
  let mut tags = Vec::new();
  if !tier.is_empty() {
    tags.push(tag(&tier.to_lowercase(), text.td(&tier)));
  }
  if flag(value, "isStorm") {
    tags.push(tag("void", text.t("voidStorm")));
  }
  if flag(value, "isHard") {
    tags.push(tag("steel", text.t("steelPath")));
  }
  FeedCard {
    look: mission_look(mission).into(),
    title: text.td(mission),
    subtitle: Some(std::iter::once(node.to_string()).chain(enemy).collect::<Vec<_>>().join(" · ")),
    tags,
    expiry: word(value, "expiry").map(str::to_string),
    tier: (!tier.is_empty()).then_some(tier),
    ..Default::default()
  }
}

/// The boss first, then one card for each mission with its modifier.
fn sortie(text: &Text, value: &Json) -> Vec<FeedCard> {
  let Some(boss) = word(value, "boss") else { return vec![] };
  let faction = word(value, "faction").unwrap_or("");
  let missions = list(value, "variants");
  let mut cards = vec![FeedCard {
    look: "assassination".into(),
    title: boss.into(),
    subtitle: text.facts(value, &["faction"]),
    tags: vec![tag(faction_look(faction), text.t("objectiveSortie"))],
    expiry: word(value, "expiry").map(str::to_string),
    highlighted: true,
    ..Default::default()
  }];
  cards.extend(missions.iter().enumerate().map(|(index, mission)| {
    let kind = word(mission, "missionType").unwrap_or("");
    FeedCard {
      section: (index == 0).then(|| text.t("huntMissions")),
      look: mission_look(kind).into(),
      title: text.td(kind),
      subtitle: word(mission, "node").map(str::to_string),
      text: word(mission, "modifierDescription").map(str::to_string),
      tags: word(mission, "modifier").map(|modifier| tag("warning", modifier.into())).into_iter().collect(),
      ..Default::default()
    }
  }));
  cards
}

fn invasion(text: &Text, value: &Json) -> FeedCard {
  let side = |key: &str| {
    let side = value.get(key)?;
    let faction = word(side, "faction")?;
    let reward = side.get("reward").and_then(|r| reward(text, r));
    Some((faction_look(faction), text.td(faction), reward))
  };
  let sides: Vec<_> = ["attacker", "defender"].into_iter().filter_map(side).collect();
  // The icon of the card is what is worth fighting for: the defender's when the infested give nothing.
  let look = sides.iter().rev().find_map(|(_, _, reward)| reward.as_ref().map(|(look, _)| *look)).unwrap_or("mission");
  FeedCard {
    look: look.into(),
    title: word(value, "node").unwrap_or("–").into(),
    subtitle: word(value, "desc").map(str::to_string),
    rows: sides.into_iter().map(|(look, faction, reward)| FeedRow { look: look.into(), title: faction, detail: reward.map(|(_, r)| r) }).collect(),
    progress: num_of(value, "completion").map(|percent| {
      let percent = percent.clamp(0.0, 100.0);
      FeedProgress { fraction: percent / 100.0, label: format!("{}%", percent.round()) }
    }),
    ..Default::default()
  }
}

fn event(text: &Text, value: &Json) -> FeedCard {
  let title = word(value, "description").map_or_else(|| title_of(value), str::to_string);
  let (score, goal) = (whole(value, "currentScore"), whole(value, "maximumScore"));
  let progress = if goal > 0 {
    Some(FeedProgress { fraction: (score as f64 / goal as f64).clamp(0.0, 1.0), label: format!("{} / {}", text.number(score), text.number(goal)) })
  } else {
    num_of(value, "health")
      .filter(|h| *h > 0.0)
      .map(|health| FeedProgress { fraction: (health / 100.0).clamp(0.0, 1.0), label: format!("{} {}%", text.t("health"), health.round()) })
  };
  FeedCard {
    look: "event".into(),
    subtitle: text.facts(value, &["node", "faction"]),
    text: word(value, "tooltip").filter(|tip| *tip != title).map(str::to_string),
    rows: list(value, "rewards")
      .iter()
      .filter_map(|r| reward(text, r))
      .map(|(look, names)| FeedRow { look: look.into(), title: names, detail: None })
      .collect(),
    progress,
    expiry: word(value, "expiry").map(str::to_string),
    title,
    ..Default::default()
  }
}

/// Nothing is shown for the "unknown" placeholder that stands in when no arbitration is known.
fn arbitration(text: &Text, value: &Json) -> Vec<FeedCard> {
  let (Some(node), Some(kind)) = (word(value, "node"), word(value, "type")) else { return vec![] };
  if node == "SolNode000" || kind == "Unknown" {
    return vec![];
  }
  vec![FeedCard {
    look: mission_look(kind).into(),
    title: node.into(),
    subtitle: text.facts(value, &["type", "enemy"]),
    tags: flag(value, "archwing").then(|| tag("archwing", text.t("alertArchwing"))).into_iter().collect(),
    expiry: word(value, "expiry").map(str::to_string),
    ..Default::default()
  }]
}

fn steel_path(text: &Text, value: &Json) -> Vec<FeedCard> {
  let offer = |offer: &Json| -> Option<FeedCard> {
    let name = word(offer, "name")?;
    let cost = whole(offer, "cost");
    Some(FeedCard {
      look: item_look(name).into(),
      title: name.into(),
      tags: (cost > 0).then(|| tag("steel", text.tf("feedSteelEssence", &[text.number(cost)]))).into_iter().collect(),
      ..Default::default()
    })
  };
  let current = value.get("currentReward").and_then(offer);
  let current_name = current.as_ref().map(|card| card.title.clone());
  let mut cards: Vec<FeedCard> = current
    .into_iter()
    .map(|card| FeedCard { section: Some(text.t("huntThisWeek")), expiry: word(value, "expiry").map(str::to_string), highlighted: true, ..card })
    .collect();
  if let Some(expiry) = value.get("incursions").and_then(|i| word(i, "expiry")) {
    cards.push(FeedCard { look: "steel".into(), title: text.t("objectiveSteelPath"), expiry: Some(expiry.into()), ..Default::default() });
  }
  for (key, header) in [("rotation", "rotation"), ("evergreens", "evergreenRewards")] {
    let group = list(value, key).iter().filter_map(offer).enumerate().map(|(index, card)| FeedCard {
      section: (index == 0).then(|| text.t(header)),
      highlighted: key == "rotation" && Some(&card.title) == current_name.as_ref(),
      ..card
    });
    cards.extend(group);
  }
  cards
}

fn sentient(text: &Text, value: &Json, now: i64) -> FeedCard {
  let mission = value.get("mission").filter(|m| m.is_object());
  let active = flag(value, "active") && unix(value, "expiry").is_none_or(|end| end > now);
  let node = mission.and_then(|m| word(m, "node")).filter(|_| active);
  FeedCard {
    look: "sentient".into(),
    title: node.map_or_else(|| text.t("sentientOutpost"), str::to_string),
    subtitle: mission.filter(|_| active).and_then(|m| text.facts(m, &["type", "faction"])),
    tags: vec![if active { tag("active", text.t("feedActive")) } else { tag("inactive", text.t("feedInactive")) }],
    expiry: word(value, "expiry").map(str::to_string).filter(|_| active),
    highlighted: active,
    ..Default::default()
  }
}

fn simaris(text: &Text, value: &Json) -> FeedCard {
  let active = flag(value, "isTargetActive");
  FeedCard {
    look: "target".into(),
    title: word(value, "target").filter(|target| *target != "N/A").map_or_else(|| text.t("unavailable"), str::to_string),
    subtitle: Some(text.t("target")),
    tags: vec![if active { tag("active", text.t("feedActive")) } else { tag("inactive", text.t("feedInactive")) }],
    highlighted: active,
    ..Default::default()
  }
}

fn construction(text: &Text, value: &Json) -> Vec<FeedCard> {
  [("Balor Fomorian", "Grineer", "fomorianProgress"), ("Razorback Armada", "Corpus", "razorbackProgress")]
    .into_iter()
    .map(|(title, faction, key)| {
      let percent = num_of(value, key).filter(|n| (0.0..=100.0).contains(n));
      FeedCard {
        look: faction_look(faction).into(),
        title: title.into(),
        subtitle: Some(match percent {
          Some(_) => text.td(faction),
          None => format!("{} · {}", text.td(faction), text.t("unavailable")),
        }),
        progress: percent.map(|p| FeedProgress { fraction: p / 100.0, label: format!("{p:.2}%") }),
        ..Default::default()
      }
    })
    .collect()
}

fn daily_deal(text: &Text, value: &Json) -> FeedCard {
  let name = word(value, "item").unwrap_or("–");
  let (price, original) = (whole(value, "salePrice"), whole(value, "originalPrice"));
  let (total, sold, discount) = (whole(value, "total"), whole(value, "sold"), whole(value, "discount"));
  let left = (total - sold).max(0);
  let mut tags = Vec::new();
  if discount > 0 {
    tags.push(tag("sale", format!("−{discount}%")));
  }
  if total > 0 && left == 0 {
    tags.push(tag("inactive", text.t("feedSoldOut")));
  }
  FeedCard {
    look: item_look(name).into(),
    title: name.into(),
    subtitle: (price > 0).then(|| {
      let now = text.tf("feedPlatinum", &[text.number(price)]);
      if original > price { format!("{} → {now}", text.number(original)) } else { now }
    }),
    progress: (total > 0)
      .then(|| FeedProgress { fraction: left as f64 / total as f64, label: text.tf("feedStock", &[text.number(left), text.number(total)]) }),
    tags,
    expiry: word(value, "expiry").map(str::to_string),
    ..Default::default()
  }
}

fn flash_sale(text: &Text, value: &Json, now: i64) -> FeedCard {
  let name = word(value, "item").unwrap_or("–");
  let (platinum, credits, discount) = (whole(value, "premiumOverride"), whole(value, "regularOverride"), whole(value, "discount"));
  let mut prices = Vec::new();
  if platinum > 0 {
    prices.push(text.tf("feedPlatinum", &[text.number(platinum)]));
  }
  // 1 credit is how the game marks "not sold for credits".
  if credits > 1 {
    prices.push(format!("{} cr", text.number(credits)));
  }
  let mut tags = Vec::new();
  if discount > 0 {
    tags.push(tag("sale", format!("−{discount}%")));
  }
  if flag(value, "isFeatured") {
    tags.push(tag("featured", text.t("feedFeatured")));
  }
  if flag(value, "isPopular") {
    tags.push(tag("popular", text.t("feedPopular")));
  }
  FeedCard {
    look: item_look(name).into(),
    title: name.into(),
    subtitle: (!prices.is_empty()).then(|| prices.join(" · ")),
    tags,
    expiry: unix(value, "expiry").filter(|end| *end - now < FAR_SECONDS).and_then(|_| word(value, "expiry")).map(str::to_string),
    ..Default::default()
  }
}

fn news(text: &Text, value: &Json) -> FeedCard {
  let translated = |language: &str| value.get("translations").and_then(|t| word(t, language));
  let title = translated(text.language).or_else(|| translated("en")).map_or_else(|| title_of(value), str::to_string);
  let mut tags = Vec::new();
  for (key, look, label) in [
    ("priority", "warning", "feedImportant"),
    ("update", "update", "update"),
    ("primeAccess", "prime", "feedPrimeAccess"),
    ("stream", "stream", "stream"),
  ] {
    if flag(value, key) {
      tags.push(tag(look, text.t(label)));
    }
  }
  FeedCard {
    look: tags.first().map_or_else(|| "news".into(), |t| t.look.clone()),
    title,
    tags,
    // 1970 is how a pinned link without a date arrives.
    date: word(value, "date").filter(|date| !date.starts_with("1970")).map(str::to_string),
    // Stand-ins for "no picture": one of them has been deleted and shows an error picture.
    image: word(value, "imageLink").filter(|url| !url.contains("5ZXFzOw") && !url.contains("news-placeholder")).map(|_| public_url("sections/news.jpg".into())),
    link: word(value, "link").map(str::to_string).filter(|link| is_web_link(link.clone())),
    ..Default::default()
  }
}

/// Reads the answer of an activity endpoint as cards. An empty list means there is nothing to show.
#[uniffi::export]
pub fn parse_feed(endpoint: String, body: String, language: String, now_unix: i64) -> Result<Vec<FeedCard>, CoreError> {
  let text = Text { language: &language };
  let value = parse(&body)?;
  let mut cards = match &value {
    Json::Array(items) => {
      let mut items: Vec<&Json> = items.iter().filter(|item| item.is_object()).collect();
      match endpoint.as_str() {
        "news" => items.sort_by(|a, b| str_of(b, "date").cmp(&str_of(a, "date"))),
        "flashSales" | "dailyDeals" => items.sort_by(|a, b| str_of(a, "expiry").cmp(&str_of(b, "expiry"))),
        _ => {}
      }
      let open = |item: &&Json| unix(item, "expiry").is_none_or(|end| end > now_unix);
      match endpoint.as_str() {
        "fissures" => items.into_iter().filter(open).map(|item| fissure(&text, item)).collect(),
        "invasions" => items.into_iter().filter(|item| !flag(item, "completed")).map(|item| invasion(&text, item)).collect(),
        "events" => items.into_iter().filter(open).map(|item| event(&text, item)).collect(),
        "dailyDeals" => items.into_iter().map(|item| daily_deal(&text, item)).collect(),
        "flashSales" => items.into_iter().filter(open).map(|item| flash_sale(&text, item, now_unix)).collect(),
        "news" => items.into_iter().map(|item| news(&text, item)).collect(),
        _ => items.into_iter().map(|item| FeedCard { look: "mission".into(), title: title_of(item), ..Default::default() }).collect::<Vec<_>>(),
      }
    }
    Json::Object(_) => match endpoint.as_str() {
      "sortie" => sortie(&text, &value),
      "arbitration" => arbitration(&text, &value),
      "steelPath" => steel_path(&text, &value),
      "sentientOutposts" => vec![sentient(&text, &value, now_unix)],
      "simaris" => vec![simaris(&text, &value)],
      "constructionProgress" => construction(&text, &value),
      _ => vec![FeedCard {
        look: "mission".into(),
        title: title_of(&value),
        subtitle: text.facts(&value, &["state"]),
        expiry: word(&value, "expiry").map(str::to_string),
        ..Default::default()
      }],
    },
    _ => return Err(CoreError::Shape),
  };
  for card in &mut cards {
    let words = [Some(&card.title), card.subtitle.as_ref()]
      .into_iter()
      .flatten()
      .chain(card.rows.iter().flat_map(|row| std::iter::once(&row.title).chain(row.detail.as_ref())))
      .chain(card.tags.iter().map(|tag| &tag.text))
      .cloned()
      .collect::<Vec<_>>();
    card.search = words.join(" ").to_lowercase();
  }
  Ok(cards)
}

#[cfg(test)]
mod tests {
  use super::*;

  fn cards(endpoint: &str, body: &str) -> Vec<FeedCard> {
    // 2027-01-01T00:00:00Z
    parse_feed(endpoint.into(), body.into(), "en".into(), 1_798_761_600).unwrap()
  }

  #[test]
  fn sortie_is_a_boss_and_its_missions() {
    let list = cards(
      "sortie",
      r#"{"boss":"Phorid","faction":"Infestation","variants":[{"missionType":"Mobile Defense","node":"Selkie","modifier":"Energy Reduction"}]}"#,
    );
    assert_eq!((list[0].title.as_str(), list[0].tags[0].look.as_str()), ("Phorid", "infested"));
    assert_eq!((list[1].look.as_str(), list[1].section.as_deref()), ("mobile", Some("Missions")));
    assert!(cards("sortie", "{}").is_empty());
  }

  #[test]
  fn invasion_shows_both_sides() {
    let list = cards(
      "invasions",
      r#"[{"node":"Cassini","completion":"83.18","attacker":{"faction":"Corpus","reward":{"countedItems":[{"count":3,"type":"Fieldron"}]}},
           "defender":{"faction":"Grineer","reward":{"credits":35000}}},{"node":"Done","completed":true}]"#,
    );
    assert_eq!(list.len(), 1);
    assert_eq!(list[0].rows[0].detail.as_deref(), Some("3 × Fieldron"));
    assert_eq!(list[0].rows[1].detail.as_deref(), Some("35,000 cr"));
    assert_eq!(list[0].progress.as_ref().unwrap().label, "83%");
  }

  #[test]
  fn steel_path_marks_this_week() {
    let list = cards(
      "steelPath",
      r#"{"currentReward":{"name":"3x Forma","cost":75},"rotation":[{"name":"3x Forma","cost":75},{"name":"50,000 Kuva","cost":55}]}"#,
    );
    assert_eq!(list.len(), 3);
    assert!(list[0].highlighted && list[1].highlighted && !list[2].highlighted);
    assert_eq!((list[2].look.as_str(), list[2].tags[0].text.as_str()), ("kuva", "55 Steel Essence"));
  }

  #[test]
  fn far_ends_are_not_counted_down() {
    let list = cards(
      "flashSales",
      r#"[{"item":"A Pack","premiumOverride":110,"regularOverride":1,"expiry":"2030-01-01T00:00:00Z"},{"item":"B","expiry":"2027-01-02T00:00:00Z"},
          {"item":"Gone","expiry":"2020-01-01T00:00:00Z"}]"#,
    );
    assert_eq!(list.len(), 2);
    assert!(list[0].expiry.is_some());
    assert_eq!((list[1].look.as_str(), list[1].subtitle.as_deref(), list[1].expiry.as_deref()), ("pack", Some("110 Platinum"), None));
  }

  #[test]
  fn placeholders_and_wrong_shapes() {
    assert!(cards("arbitration", r#"{"node":"SolNode000","type":"Unknown"}"#).is_empty());
    assert!(!cards("sentientOutposts", r#"{"active":true,"expiry":"2021-01-01T00:00:00Z","mission":{"node":"H-2"}}"#)[0].highlighted);
    assert!(parse_feed("events".into(), "3".into(), "en".into(), 0).is_err());
  }
}
