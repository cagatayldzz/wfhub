// Writes every page of the site as an HTML file (`/legal/contact` is `legal/contact.html`, `/` is `index.html`, and `404.html`), so Cloudflare serves
// them as plain files and the Worker never runs for a page. Also writes `sitemap.xml`. Run by `bun run build`, after the client and the server builds.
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

// The translations of a page (`hreflang`), so search engines show the right language: itself included, and `x-default`.
const translations = (route: (typeof routes)[number]) => {
  if (!route.page) return [];
  const same = routes.filter((other) => other.page === route.page);
  const english = same.find((other) => other.lang === "en");
  return [
    ...same.map((other) => ({ lang: other.lang, url: urlFor(other.path) })),
    ...(english ? [{ lang: "x-default", url: urlFor(english.path) }] : []),
  ];
};

const alternates = (route: (typeof routes)[number]) =>
  translations(route)
    .map(
      ({ lang, url }) =>
        `<link rel="alternate" hreflang="${lang}" href="${url}" />`
    )
    .join("");

// The address of the page (canonical) and its social preview; the image tags are in `index.html`, the same for every page.
// A page left out of search (`404.html`) is served at any address, so it has none of its own.
const identity = (route: (typeof routes)[number]) => {
  const title = `<meta property="og:title" content="${escape(route.title)}" />`;
  const description = `<meta property="og:description" content="${escape(route.description)}" />`;
  if (route.noindex) return title + description;
  const url = urlFor(route.path);
  return (
    `<link rel="canonical" href="${url}" />` +
    `<meta property="og:url" content="${url}" />` +
    title +
    description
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
      () =>
        `${preloads}${identity(route)}${alternates(route)}${jsonLd(route)}</head>`
    )
    .replace(
      /<title>.*?<\/title>/,
      () => `<title>${escape(route.title)}</title>`
    )
    .replace(
      /(<meta\s+name="description"\s+content=")[^"]*(")/,
      (_, open: string, close: string) =>
        `${open}${escape(route.description)}${close}`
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

// Every page search engines may index, with its translations.
const sitemap = routes
  .filter((route) => !route.noindex)
  .map((route) => {
    const links = translations(route)
      .map(
        ({ lang, url }) =>
          `<xhtml:link rel="alternate" hreflang="${lang}" href="${url}" />`
      )
      .join("");
    return `<url><loc>${urlFor(route.path)}</loc>${links}</url>`;
  });
await Bun.write(
  join(dist, "sitemap.xml"),
  `<?xml version="1.0" encoding="UTF-8"?>
<urlset xmlns="http://www.sitemaps.org/schemas/sitemap/0.9" xmlns:xhtml="http://www.w3.org/1999/xhtml">
${sitemap.join("\n")}
</urlset>
`
);
console.log(`  sitemap.xml: ${sitemap.length} pages`);
