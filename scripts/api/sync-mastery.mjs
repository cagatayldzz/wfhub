// Makes apps/wfhub-api/data/mastery from the Warframe Wiki's Mastery Rank Checklist.
//
//   bun run mastery:check   says what differs, writes nothing; exits 2 when something does
//   bun run mastery:sync    writes the files and updated.json
//
// An entry that disappears (removed or renamed on the wiki) stops the sync: the apps save marks by name, so a rename needs
// an `id` (see the API README). `--allow-removals` accepts it. `--report <file>` also writes the summary as Markdown.
// `--page <file>` reads a saved API answer instead of asking the wiki.

import { appendFileSync, readFileSync, writeFileSync } from "node:fs";
import { fileURLToPath } from "node:url";
import { parseArgs } from "node:util";

const WIKI = "https://wiki.warframe.com";
const PAGE = "Mastery_Rank_Checklist";
const DATA = fileURLToPath(new URL("../../apps/wfhub-api/data/mastery/", import.meta.url));

/** The `data-tableid` of the wiki table behind each equipment list. */
const EQUIPMENT = {
  warframes: "Warframe",
  primary: "Primary Weapon",
  secondary: "Secondary",
  melee: "Melee",
  kitgun: "Kitgun",
  zaw: "Zaw",
  amp: "Amp",
  sentinel: "Sentinel",
  moa: "MOA (Companion)",
  hound: "Hound (Companion)",
  beast: "Beast",
  robotic: "Robotic Weapons",
  archwing: "Archwing",
  archgun: "Archgun",
  archmelee: "Archmelee",
  necramech: "Necramech",
  railjack: "Railjack",
  "k-drive": "K-Drive",
};
const FOUNDERS = { founders: "Founders Pack Checklist", "china-founders": "WARFRAME (China) Founders Pack Checklist" };

const ENTITIES = { amp: "&", lt: "<", gt: ">", quot: '"', apos: "'", nbsp: " " };
const decode = (text) =>
  text.replace(/&(#x[0-9a-f]+|#\d+|\w+);/gi, (whole, code) => {
    if (code[0] !== "#") return ENTITIES[code] ?? whole;
    return String.fromCodePoint(Number(code[1] === "x" || code[1] === "X" ? `0${code.slice(1)}` : code.slice(1)));
  });
const plain = (html) => decode(html.replace(/<[^>]*>/g, "")).replace(/\s+/g, " ").trim();

/** Every table with a `data-tableid`, as id -> rows. */
function tables(html) {
  const found = new Map();
  for (const [, id, body] of html.matchAll(/<table\b[^>]*\bdata-tableid="([^"]*)"[^>]*>([\s\S]*?)<\/table>/g)) {
    const rows = [];
    for (const [, rowId, row] of body.matchAll(/<tr\b[^>]*\bdata-rowid="([^"]*)"[^>]*>([\s\S]*?)<\/tr>/g)) {
      const cells = [...row.matchAll(/<td\b([^>]*)>([\s\S]*?)(?=<\/td>|<td\b|$)/g)];
      const value = cells.at(-1)?.[1].match(/\bdata-store-value="(\d+)"/) ?? cells.at(-1)?.[1].match(/\bdata-sort-value="(\d+)"/);
      if (cells.length < 2 || !value) throw new Error(`${decode(id)}: cannot read the row "${decode(rowId)}"`);
      const [, , first] = cells[0];
      const level = first.match(/<span class="smallText">\[(\d+)\]<\/span>/i);
      const image = first.match(/\bsrcset="([^" ]+) 2x"/) ?? first.match(/<img\b[^>]*\bsrc="([^"]+)"/);
      rows.push({
        rowId: decode(rowId),
        name: plain(first.replace(/<span class="smallText">[\s\S]*?<\/span>/gi, "")),
        image: image ? new URL(decode(image[1]), WIKI).href : null,
        level: level ? Number(level[1]) : null,
        mastery: Number(value[1]),
      });
    }
    if (rows.length === 0) throw new Error(`${decode(id)}: the table has no rows`);
    found.set(decode(id), rows);
  }
  return found;
}

/** The lists the API serves, from the page. Throws on a table it does not know, so a new kind of mastery is noticed. */
function lists(html) {
  const all = tables(html);
  const unused = new Set(all.keys());
  const take = (id) => {
    if (!unused.delete(id)) throw new Error(`the wiki page has no table "${id}" any more`);
    return all.get(id);
  };
  const out = {};

  for (const [file, title] of Object.entries(EQUIPMENT)) {
    out[file] = take(`${title} Mastery Rank Checklist`).map(({ name, image, level, mastery }) => ({ name, image, level, mastery }));
  }
  for (const [file, id] of Object.entries(FOUNDERS)) {
    out[file] = take(id).map(({ rowId, name, image, level, mastery }) => ({ id: rowId, name, image, level, mastery, group: null }));
  }

  for (const [file, prefix] of [["railjack-intrinsic", "Railjack"], ["drifter-intrinsic", "Drifter"]]) {
    const ids = [...unused].filter((id) => id.startsWith(`${prefix} `) && id.endsWith(" Intrinsic Mastery Rank Checklist"));
    out[file] = ids.flatMap((id) => {
      const group = id.slice(prefix.length + 1, -" Intrinsic Mastery Rank Checklist".length);
      return take(id).map((row) => {
        const rank = row.name.match(/^Rank (\d+): (.+)$/);
        if (!rank) throw new Error(`${id}: cannot read the rank "${row.name}"`);
        const level = Number(rank[1]);
        return { id: `${group}:${level}`, name: rank[2], image: null, level, mastery: row.mastery, group };
      });
    });
  }

  // Planets come and go with updates: every "<planet> Mastery Point Checklist" is one, "SP " marks the Steel Path.
  out.starchart = [];
  out["steel-path"] = [];
  for (const id of [...unused].filter((id) => id.endsWith(" Mastery Point Checklist"))) {
    const steel = id.startsWith("SP ");
    const planet = id.slice(steel ? 3 : 0, -" Mastery Point Checklist".length);
    const rows = take(id);
    // Some missions share a node (in Duviri): their name tells them apart.
    const shared = (row) => rows.filter((other) => other.rowId === row.rowId).length > 1;
    out[steel ? "steel-path" : "starchart"].push(
      ...rows.map((row) => {
        const id = shared(row) ? `${planet}:${row.rowId}:${row.name}` : `${planet}:${row.rowId}`;
        return { id, name: row.name, image: null, level: null, mastery: row.mastery, group: planet };
      }),
    );
  }

  if (unused.size > 0) throw new Error(`the wiki page has tables this script does not know: ${[...unused].join(", ")}`);
  for (const [file, entries] of Object.entries(out)) if (entries.length === 0) throw new Error(`${file}: nothing was found`);
  return out;
}

async function ask(query) {
  const url = `${WIKI}/api.php?${new URLSearchParams({ format: "json", formatversion: "2", ...query })}`;
  const response = await fetch(url, { headers: { "User-Agent": "wfhub-mastery-sync" }, signal: AbortSignal.timeout(60_000) });
  if (!response.ok) throw new Error(`the wiki answered ${response.status}`);
  const answer = await response.json();
  if (answer.error) throw new Error(`the wiki answered: ${answer.error.info}`);
  return answer;
}

/** The rendered page and when its revision was made. */
async function fetchPage() {
  const { parse } = await ask({ action: "parse", page: PAGE, prop: "text|revid" });
  const { query } = await ask({ action: "query", revids: String(parse.revid), prop: "revisions", rvprop: "timestamp" });
  return { html: parse.text, editedAt: query.pages[0].revisions[0].timestamp };
}

const read = (file) => JSON.parse(readFileSync(`${DATA}${file}.json`, "utf8"));
const write = (file, value) => writeFileSync(`${DATA}${file}.json`, `${JSON.stringify(value, null, 2)}\n`);
const key = (entry) => entry.id ?? entry.name;

const { values: options } = parseArgs({
  options: {
    check: { type: "boolean", default: false },
    "allow-removals": { type: "boolean", default: false },
    report: { type: "string" },
    page: { type: "string" },
  },
});

const page = options.page
  ? { html: JSON.parse(readFileSync(options.page, "utf8")).parse.text, editedAt: null }
  : await fetchPage();

const report = [];
const changed = {};
let removals = 0;
for (const [file, fresh] of Object.entries(lists(page.html))) {
  const old = read(file);
  const before = new Map(old.map((entry) => [key(entry), entry]));
  // An `id` given by hand to an equipment entry (to keep marks over a rename) stays.
  const byName = new Map(old.filter((entry) => entry.id).map((entry) => [entry.name, entry.id]));
  const next = fresh.map((entry) => (!entry.id && byName.has(entry.name) ? { id: byName.get(entry.name), ...entry } : entry));
  if (JSON.stringify(next) === JSON.stringify(old)) continue;
  changed[file] = next;

  const after = new Set(next.map(key));
  const added = next.filter((entry) => !before.has(key(entry)));
  const removed = old.filter((entry) => !after.has(key(entry)));
  const edited = next.filter((entry) => before.has(key(entry)) && JSON.stringify(entry) !== JSON.stringify(before.get(key(entry))));
  removals += removed.length;

  report.push(`### ${file}: ${old.length} → ${next.length}`);
  for (const [label, entries] of [["New", added], ["Removed or renamed", removed], ["Changed", edited]]) {
    if (entries.length > 0) report.push(`- **${label}:** ${entries.map((entry) => entry.name).join(", ")}`);
  }
  if (added.length + removed.length + edited.length === 0) report.push("- only the order changed");
}

const summary = report.length > 0 ? report.join("\n") : "The mastery lists match the wiki.";
console.log(summary);
if (options.report) writeFileSync(options.report, `${summary}\n`);
if (process.env.GITHUB_STEP_SUMMARY) appendFileSync(process.env.GITHUB_STEP_SUMMARY, `${summary}\n`);

if (report.length === 0) process.exit(0);
if (options.check) process.exit(2);
if (removals > 0 && !options["allow-removals"]) {
  console.error(`\n${removals} entries disappeared; nothing was written. Look at them, then run again with --allow-removals.`);
  process.exit(1);
}
for (const [file, entries] of Object.entries(changed)) write(file, entries);
const now = read("updated");
write("updated", { updatedAt: new Date().toISOString().slice(0, 10), wikiUpdatedAt: page.editedAt ?? now.wikiUpdatedAt });
