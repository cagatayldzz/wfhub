// Writes every page of the site as an HTML file (`/legal/contact` is `legal/contact.html`, `/` is `index.html`, and `404.html`), so Cloudflare serves
// them as plain files and the Worker never runs for a page. Run by `bun run build`, after the client and the server builds.
import { mkdir } from "node:fs/promises";
import { dirname, join } from "node:path";

const root = join(import.meta.dir, "..");
const dist = join(root, "dist");
const { notFound, ORIGIN, render, routes, structuredData, urlFor } =
  (await import(
    join(root, "dist-ssr", "entry-server.js")
  )) as typeof import("../src/entry-server");

// `dist/index.html` made by Vite is the template: the head with the scripts and the style sheet, and an empty `#root`.
const template = await Bun.file(join(dist, "index.html")).text();
const EMPTY = '<div id="root" class="contents"></div>';
if (!template.includes(EMPTY)) throw new Error("index.html has no empty #root");

const escape = (text: string) =>
  text.replace(/&/g, "&amp;").replace(/</g, "&lt;").replace(/"/g, "&quot;");

// React puts the image preloads of a page in front of its markup: they belong in the head.
const PRELOAD = /<link rel="preload" as="image"[^>]*\/?>/g;

// The translations of a page, linked from each of them (`hreflang`) so search engines show the right language.
const alternates = (route: (typeof routes)[number]) => {
  if (!route.page) return "";
  const same = routes.filter((other) => other.page === route.page);
  const link = (lang: string, path: string) =>
    `<link rel="alternate" hreflang="${lang}" href="${urlFor(path)}" />`;
  const english = same.find((other) => other.lang === "en");
  return (
    same.map((other) => link(other.lang, other.path)).join("") +
    (english ? link("x-default", english.path) : "")
  );
};

// `<` is escaped so no text can close the script element.
const jsonLd = (route: (typeof routes)[number]) => {
  const data = structuredData(route);
  if (!data) return "";
  const json = JSON.stringify(data).replace(/</g, "\\u003c");
  return `<script type="application/ld+json">${json}</script>`;
};

for (const route of [...routes, notFound]) {
  const markup = render(route);
  const preloads = markup.match(PRELOAD)?.join("") ?? "";
  const html = template
    .replace(
      EMPTY,
      `<div id="root" class="contents">${markup.replace(PRELOAD, "")}</div>`
    )
    .replace('<html lang="en"', `<html lang="${route.lang}"`)
    .replace(
      "</head>",
      () => `${preloads}${alternates(route)}${jsonLd(route)}</head>`
    )
    .replace(/<title>.*?<\/title>/, `<title>${escape(route.title)}</title>`)
    .replace(
      /(<meta name="description" content=")[^"]*(")/,
      `$1${escape(route.description)}$2`
    )
    .replace(
      "</head>",
      route.noindex
        ? '<meta name="robots" content="noindex" /></head>'
        : "</head>"
    );
  const file =
    route === notFound
      ? "404.html"
      : route.path === "/"
        ? "index.html"
        : `${route.path.slice(1)}.html`;
  await mkdir(dirname(join(dist, file)), { recursive: true });
  await Bun.write(join(dist, file), html);
  console.log(`  ${route.path.padEnd(24)} -> ${file}`);
}
