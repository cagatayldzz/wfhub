// The cycles: Cetus, Cambion Drift, Earth, Orb Vallis, Zariman and Duviri. Port of cycles.rs.
import {
  array,
  type J,
  ms,
  remEuclid,
  roundHalfAway,
  text,
  timed,
} from "./value";

function bountyEnd(raw: J, tag: string): number {
  const mission = array(raw, "SyndicateMissions").find(
    (m) => text(m, "Tag") === tag
  );
  return (mission ? ms(mission.Expiry) : undefined) ?? 0;
}

const minute = (n: number) => Math.trunc(n / 60_000) * 60_000;
const roundMinute = (n: number) => roundHalfAway(n / 60_000) * 60_000;

/**
 * Cetus: the bounties end with the night, a whole cycle is 150 minutes (100 of
 * day, 50 of night).
 */
function cetusState(raw: J, now: number): [boolean, number, number] {
  const end = minute(bountyEnd(raw, "CetusSyndicate"));
  let seconds = remEuclid(roundHalfAway((end - now) / 1000), 9000);
  if (seconds === 0) seconds = 9000;
  const day = seconds > 3000;
  const remaining = day ? seconds - 3000 : seconds;
  const expiry = roundMinute(now + remaining * 1000);
  const start = expiry - (day ? 6_000_000 : 3_000_000);
  return [day, start, expiry];
}

export function cetus(raw: J, now: number): J {
  const [day, start, expiry] = cetusState(raw, now);
  const map = timed(`cetusCycle${expiry}`, start, expiry);
  map.isDay = day;
  map.state = day ? "day" : "night";
  map.isCetus = true;
  return map;
}

export function cambion(raw: J, now: number): J {
  const [day, start, expiry] = cetusState(raw, now);
  const map = timed(`cambionCycle${expiry}`, start, expiry);
  map.state = day ? "fass" : "vome";
  return map;
}

export function earth(now: number): J {
  const cycle = remEuclid(Math.trunc(now / 1000), 28_800);
  const day = cycle < 14_400;
  const left = 14_400 - (cycle % 14_400);
  const expiry = now + left * 1000;
  const rounded = roundMinute(expiry);
  const map = timed(`earthCycle${rounded}`, expiry - 14_400_000, expiry);
  map.isDay = day;
  map.state = day ? "day" : "night";
  return map;
}

export function vallis(now: number): J {
  const START = 1_770_234_408_000; // 2026-02-04T19:46:48Z
  const LOOP = 1_600_000;
  const WARM = 400_000;
  const COLD = LOOP - WARM;
  const since = remEuclid(now - START, LOOP);
  const toFull = LOOP - since;
  const warm = toFull > COLD;
  const toNext = warm ? toFull - COLD : toFull;
  const previous = minute(now + toFull - (warm ? LOOP : COLD));
  const map = timed(`vallisCycle${previous}`, previous, now + toNext);
  map.isWarm = warm;
  map.state = warm ? "warm" : "cold";
  return map;
}

export function zariman(raw: J, now: number): J {
  const CORPUS = 1_655_182_800_000;
  const FULL = 18_000_000;
  const HALF = 9_000_000;
  const end = bountyEnd(raw, "CetusSyndicate") - 5000;
  const elapsed = remEuclid(end - CORPUS, FULL);
  const left = FULL - elapsed;
  const corpus = left > HALF;
  const remaining = corpus ? left - HALF : left;
  const expiry = roundMinute(now + Math.max(remaining, 0));
  const map = timed(`zarimanCycle${expiry}`, expiry - HALF, expiry);
  map.isCorpus = corpus;
  map.state = corpus ? "corpus" : "grineer";
  return map;
}

export function duviri(raw: J, now: number): J {
  const CYCLE = 36_000;
  const STATE = 7200;
  const STATES = ["sorrow", "fear", "joy", "anger", "envy"];
  const delta = remEuclid(Math.trunc(now / 1000) - 52, CYCLE);
  const index = Math.trunc(delta / STATE);
  const until = STATE - (delta % STATE);
  const expiry = minute(now + until * 1000);
  const map = timed(
    `duviriCycle${STATES[index]}${expiry}`,
    expiry - STATE * 1000,
    expiry
  );
  map.state = STATES[index];
  const schedule = array(raw, "EndlessXpSchedule")[0];
  map.choices = (
    Array.isArray(schedule?.CategoryChoices) ? schedule.CategoryChoices : []
  ).map((choice: J) => {
    const category = text(choice, "Category");
    return {
      title: category === "EXC_HARD" ? "Incarnon" : "Warframe",
      categoryKey: category,
      choices: choice.Choices ?? [],
    };
  });
  return map;
}
