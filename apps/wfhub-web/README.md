# WFHub website

The landing page of `https://wfhub.cagatayldzz.com` and its legal pages (help, contact, changelog, privacy policy, privacy choices, terms, credits). They are React pages styled with
[Tailwind CSS](https://tailwindcss.com), built with [Vite](https://vite.dev) and written to plain HTML files: the site is fully static and talks to nothing. Cloudflare
serves the files itself.

## Commands

Run from this folder (or from the repository root: `bun run dev`, `bun run format:web`, `bun run lint:web`).

```sh
bun install          # once
bun run dev          # Vite dev server on http://localhost:3000 with hot reload
bun run build        # dist/: the bundles and one HTML file per page
bun run preview      # serve dist/
bun run typecheck    # Bun's type check
bun run format       # type check, then format every file (bunfig.toml has the style)
bun run lint         # type check and `bun fmt --check` (Bun 1.4 has no `bun lint`)
```

## How it is built

1. `vite build` makes the client bundle (`dist/_app/*.js` and `.css`, hashed) and `dist/index.html`, the template of every page. `public/` is copied as it is.
2. `vite build --ssr` makes `dist-ssr/entry-server.js`, which renders a page to HTML.
3. `scripts/prerender.ts` writes every page of `src/routes.tsx` into the template: `/` is `index.html`, `/legal/contact` is `legal/contact.html`, and the page for an
   unknown address is `404.html`. Cloudflare serves `/legal/contact` from `legal/contact.html`. Each page also gets its JSON-LD (`src/structured-data.ts`):
   the app and the FAQ on the home pages, breadcrumbs on the others.
4. In the browser `src/main.tsx` makes the page live (`hydrateRoot`).

The site is deployed together with the API (`apps/wfhub-api`): `scripts/web/build-site.sh` copies this `dist/` into the one folder Cloudflare serves, next to the API's
own pages and data. Nothing here depends on them.

## Project layout

```text
index.html                the template: the head, the fonts, the empty #root
src/
  main.tsx                the browser entry
  entry-server.tsx        the build-time entry: render a page to HTML
  routes.tsx              every page: its address, title, description and component
  styles.css              Tailwind: the colours and fonts (@theme), the widths the design changes at (tablet, mobile, ...), a few base rules
  pages/                  Home, NotFound, legal/
  components/             the header and footer (Shell), the button and the eyebrow (ui), the legal page pieces (legal)
scripts/prerender.ts      writes the HTML files
public/                   copied to the site as it is: images (/public/...), the icon, _headers, _redirects, app-ads.txt
```

## Styling

The pages are styled with Tailwind utility classes in the markup; `src/styles.css` is the only style sheet. The widths the design changes at are the variants
`tablet` (up to 900px), `mobile` (600), `narrow` (560), `tiny` (520) and `micro` (360), defined there as `max-width`, largest first, because Tailwind's own
`max-[...]` variants are not ordered by their value. The apps load images from `/public/...`, so keep that folder name.

## Release notes and help

The layout of the legal pages (`src/components/legal.tsx`) follows the Hexumi website. When a version is **released** (not before: the site deploys on every push),
add a `Section` at the top of `src/pages/legal/Changelog.tsx` from the "What's New" text in `apps/wfhub-ios/changelog/v<version>.md`. Change an answer in
`Support.tsx` when the app's behaviour changes.

## Cache

`public/_headers` caches every file for a year (`immutable`); the bundles have hashed names. Cloudflare serves all of it as static files, so none of it costs a
Worker request.
