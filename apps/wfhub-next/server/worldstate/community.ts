// Events, news, Nightwave, Simaris and the relay construction progress. Port of community.rs.
import { humanize, type Names } from "./names";
import {
  array,
  bool,
  iso,
  type J,
  ms,
  number,
  oid,
  percent,
  reward,
  text,
  timed,
} from "./value";

export function events(raw: J, now: number, names: Names): J {
  return array(raw, "Goals")
    .filter((goal) => {
      const expiry = ms(goal.Expiry);
      return expiry === undefined || expiry >= now;
    })
    .map((goal) => {
      const map = timed(oid(goal), ms(goal.Activation), ms(goal.Expiry));
      map.description =
        names.lookup(text(goal, "Desc")) ?? humanize(text(goal, "Desc"));
      map.tooltip = names.lookup(text(goal, "ToolTip")) ?? "";
      map.tag = text(goal, "Tag");
      map.node =
        text(goal, "Node") === "" ? null : names.node(text(goal, "Node"));
      map.faction =
        text(goal, "Faction") === ""
          ? null
          : names.faction(text(goal, "Faction"));
      map.scoreLocator = names.lookup(text(goal, "ScoreLocTag")) ?? "";
      map.maximumScore = number(goal, "Goal");
      map.currentScore = number(goal, "Count");
      map.health =
        typeof goal.HealthPct === "number"
          ? Math.round(goal.HealthPct * 10_000) / 100
          : null;
      map.isPersonal = bool(goal, "Personal");
      map.isCommunity = bool(goal, "Community");
      map.rewards =
        goal.Reward !== undefined && goal.Reward !== null
          ? [reward(goal.Reward, names)]
          : [];
      return map;
    });
}

export function news(raw: J, names: Names): J {
  const list: [number, J][] = [];
  for (const event of array(raw, "Events")) {
    if (!Array.isArray(event.Messages)) continue;
    const translations: Record<string, string> = {};
    for (const message of event.Messages) {
      const path = text(message, "Message");
      if (text(message, "LanguageCode") === "en")
        translations.en = path.startsWith("/Lotus/") ? names.text(path) : path;
    }
    const english = translations.en;
    if (english === undefined) continue;
    const lower = english.replace(/[A-Z]/g, (c) => c.toLowerCase());
    const date = ms(event.Date) ?? 0;
    const map = timed(oid(event));
    map.message = english;
    map.link = text(event, "Prop");
    map.imageLink =
      text(event, "ImageUrl") === ""
        ? "https://i.imgur.com/5ZXFzOw.png"
        : text(event, "ImageUrl");
    map.priority = bool(event, "Priority");
    map.date = iso(date);
    map.update = lower.includes("update") || lower.includes("hotfix");
    map.primeAccess = lower.includes("prime access");
    map.stream = lower.includes("devstream") || lower.includes("prime time");
    map.translations = translations;
    map.asString = english;
    list.push([date, map]);
  }
  list.sort((a, b) => b[0] - a[0]);
  return list.map(([, value]) => value);
}

const trimStartMatches = (s: string, prefix: string) => {
  while (prefix !== "" && s.startsWith(prefix)) s = s.slice(prefix.length);
  return s;
};

export function nightwave(raw: J, now: number, names: Names): J {
  const season = raw?.SeasonInfo;
  if (season === undefined || season === null) return {};
  const map = timed(
    `nightwave${number(season, "Season")}`,
    ms(season.Activation),
    ms(season.Expiry)
  );
  const challenges = (
    Array.isArray(season.ActiveChallenges) ? season.ActiveChallenges : []
  )
    .filter((challenge: J) => {
      const expiry = ms(challenge.Expiry);
      return expiry === undefined || expiry > now;
    })
    .map((challenge: J) => {
      const path = text(challenge, "Challenge");
      const daily = bool(challenge, "Daily");
      const elite = path.includes("WeeklyHard");
      const entry = timed(
        oid(challenge),
        ms(challenge.Activation),
        ms(challenge.Expiry)
      );
      let title = names.lookup(path);
      if (title === undefined) {
        const last = path.slice(path.lastIndexOf("/") + 1);
        const stripped = last.startsWith("Season")
          ? last.slice("Season".length)
          : last;
        title = humanize(
          trimStartMatches(
            trimStartMatches(trimStartMatches(stripped, "Daily"), "WeeklyHard"),
            "Weekly"
          )
        );
      }
      entry.isDaily = daily;
      entry.isElite = elite;
      entry.title = title;
      entry.desc = names.desc(path) ?? "";
      entry.reputation = daily ? 1000 : elite ? 7000 : 4500;
      return entry;
    });
  map.season = number(season, "Season");
  map.tag = text(season, "AffiliationTag");
  map.phase = number(season, "Phase");
  map.params = text(season, "Params");
  map.possibleChallenges = [];
  map.activeChallenges = challenges;
  return map;
}

export function simaris(raw: J, names: Names): J {
  const target = raw?.LibraryInfo
    ? text(raw.LibraryInfo, "LastCompletedTargetType")
    : "";
  return {
    target: target === "" ? "N/A" : names.text(target),
    isTargetActive: false,
    asString:
      target === ""
        ? "No active target"
        : `Last completed: ${names.text(target)}`,
  };
}

export function construction(raw: J, now: number): J {
  const progress: J[] = Array.isArray(raw?.ProjectPct) ? raw.ProjectPct : [];
  const at = (index: number) =>
    percent(typeof progress[index] === "number" ? progress[index] : 0);
  return {
    id: `constructionprogress${Math.trunc(now / 60_000)}`,
    fomorianProgress: at(0),
    razorbackProgress: at(1),
    unknownProgress: at(2),
  };
}
