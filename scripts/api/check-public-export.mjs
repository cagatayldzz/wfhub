// Early warning from Digital Extremes' Public Export (https://wiki.warframe.com/w/Public_Export): names the equipment, Star Chart
// nodes and Railjack intrinsics the game has and the mastery lists do not. It changes no list: those come from the wiki
// (sync-mastery.mjs), which people update some time after the game does.
//
//   bun run export:check    exits 2 when there is something new
//   bun run export:accept   records everything now missing as known (modular parts and other things that give no mastery)
//
// `--report <file>` writes the findings as Markdown, only when there are some. Needs python3, for LZMA.

import { execFileSync } from "node:child_process";
import { appendFileSync, readFileSync, writeFileSync } from "node:fs";
import { fileURLToPath } from "node:url";
import { parseArgs } from "node:util";

const DATA = fileURLToPath(new URL("../../apps/wfhub-api/data/mastery/", import.meta.url));
const KNOWN = fileURLToPath(new URL("./public-export-known.json", import.meta.url));
const EQUIPMENT_LISTS = [
  "warframes", "primary", "secondary", "melee", "kitgun", "zaw", "amp", "sentinel", "moa", "hound", "beast", "robotic",
  "archwing", "archgun", "archmelee", "necramech", "railjack", "k-drive", "founders", "china-founders",
];
const EQUIPMENT_EXPORTS = ["ExportWarframes", "ExportWeapons", "ExportSentinels"];

async function download(url) {
  const response = await fetch(url, { headers: { "User-Agent": "wfhub-mastery-sync" }, signal: AbortSignal.timeout(60_000) });
  if (!response.ok) throw new Error(`${url} answered ${response.status}`);
  return Buffer.from(await response.arrayBuffer());
}

/** The index names the current file of every export. It is LZMA without an end marker, which Node cannot read. */
async function index() {
  const packed = await download("https://origin.warframe.com/PublicExport/index_en.txt.lzma");
  const unpack = "import lzma,sys;sys.stdout.buffer.write(lzma.LZMADecompressor(lzma.FORMAT_ALONE).decompress(sys.stdin.buffer.read()))";
  return execFileSync("python3", ["-I", "-c", unpack], { input: packed }).toString("utf8").split(/\s+/).filter(Boolean);
}

async function load(files, name) {
  const file = files.find((line) => line.startsWith(`${name}_en.json!`));
  if (!file) throw new Error(`the index has no ${name}`);
  const text = (await download(`https://content.warframe.com/PublicExport/Manifest/${file}`)).toString("utf8");
  // The export has raw line breaks inside strings, which JSON does not allow.
  return JSON.parse(text.replace(/[\u0000-\u001f]+/g, " "));
}

const list = (json, key) => {
  if (!Array.isArray(json[key]) || json[key].length === 0) throw new Error(`the export has no ${key}`);
  return json[key];
};
const read = (name) => JSON.parse(readFileSync(`${DATA}${name}.json`, "utf8"));
/** "<ARCHWING> Name" -> "Name" */
const clean = (name) => name.replace(/<[^>]*>/g, "").trim();

const { values: options } = parseArgs({ options: { accept: { type: "boolean", default: false }, report: { type: "string" } } });

const files = await index();
const have = new Set(EQUIPMENT_LISTS.flatMap(read).map((entry) => entry.name.toLowerCase()));
const nodes = new Set(read("starchart").map((entry) => entry.id.split(":")[1]));

const missing = { Equipment: [], "Star Chart nodes": [] };
for (const name of EQUIPMENT_EXPORTS) {
  for (const item of list(await load(files, name), name)) {
    // SpecialItems are the weapons an ability summons: they have no mastery.
    if (item.productCategory === "SpecialItems" || have.has(clean(item.name).toLowerCase())) continue;
    missing.Equipment.push({ id: item.uniqueName, name: clean(item.name) });
  }
}
for (const node of list(await load(files, "ExportRegions"), "ExportRegions")) {
  if (!nodes.has(node.uniqueName)) missing["Star Chart nodes"].push({ id: node.uniqueName, name: `${node.name} (${node.systemName})` });
}

if (options.accept) {
  const ids = Object.values(missing).flat().map((item) => item.id).sort();
  writeFileSync(KNOWN, `${JSON.stringify(ids, null, 2)}\n`);
  console.log(`${ids.length} entries recorded as known.`);
  process.exit(0);
}

const known = new Set(JSON.parse(readFileSync(KNOWN, "utf8")));
const report = [];
for (const [label, items] of Object.entries(missing)) {
  const fresh = items.filter((item) => !known.has(item.id));
  if (fresh.length > 0) report.push(`- **${label}:** ${fresh.map((item) => item.name).join(", ")}`);
}
const intrinsics = list(await load(files, "ExportSortieRewards"), "ExportIntrinsics");
const ranks = intrinsics.reduce((sum, group) => sum + group.ranks.length, 0);
const ours = read("railjack-intrinsic").length;
if (ranks !== ours) report.push(`- **Railjack intrinsic ranks:** the game has ${ranks}, the list has ${ours}`);

if (report.length === 0) {
  console.log("The Public Export has nothing the mastery lists lack.");
  process.exit(0);
}
const summary = [
  "The game has these, and the mastery lists do not (the wiki may not list them yet):",
  "",
  ...report,
  "",
  "If one gives no mastery (a modular part, for example), run `bun run export:accept` and commit the result.",
].join("\n");
console.log(summary);
if (options.report) writeFileSync(options.report, `${summary}\n`);
if (process.env.GITHUB_STEP_SUMMARY) appendFileSync(process.env.GITHUB_STEP_SUMMARY, `${summary}\n`);
process.exit(2);
