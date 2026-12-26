// The JSON-LD of each page (schema.org), written into its `<head>` by `scripts/prerender.ts`. Everything it says is also on the page
// (the texts come from the same dictionaries), so keep it that way: no ratings, reviews or claims a visitor cannot read.
import { dict, pathFor } from "./i18n";
import type { Route } from "./routes";

export const ORIGIN = "https://wfhub.cagatayldzz.com";

/** The full address of a page (the root has no trailing slash). */
export const urlFor = (path: string) => `${ORIGIN}${path === "/" ? "" : path}`;

/** The home page: the app and the questions of its FAQ section. */
function home({ lang, path }: Route) {
  const t = dict(lang).home;
  return [
    {
      // The app on the App Store. The Android one is only in closed testing, so it is not listed.
      "@type": "SoftwareApplication",
      "@id": `${ORIGIN}/#app`,
      name: "WFHub",
      description: t.lead,
      url: urlFor(path),
      image: `${ORIGIN}/assets/icon.png`,
      applicationCategory: "UtilitiesApplication",
      operatingSystem: "iOS, iPadOS",
      downloadUrl: "https://apps.apple.com/app/id6738619973",
      offers: { "@type": "Offer", price: "0", priceCurrency: "USD" },
    },
    {
      "@type": "FAQPage",
      "@id": `${urlFor(path)}#faq`,
      inLanguage: lang,
      mainEntity: t.faqs.map(({ q, a }) => ({
        "@type": "Question",
        name: q,
        acceptedAnswer: { "@type": "Answer", text: a },
      })),
    },
  ];
}

/** Any other page: where it is, below the home page. */
function breadcrumbs({ lang, path }: Route, name: string) {
  const items = [
    { name: "WFHub", path: pathFor("home", lang) },
    { name, path },
  ];
  return [
    {
      "@type": "BreadcrumbList",
      itemListElement: items.map((item, i) => ({
        "@type": "ListItem",
        position: i + 1,
        name: item.name,
        item: urlFor(item.path),
      })),
    },
  ];
}

/** The structured data of a page, if it has any. */
export function structuredData(route: Route) {
  const graph =
    route.page === "home"
      ? home(route)
      : route.crumb
        ? breadcrumbs(route, route.crumb)
        : undefined;
  return graph && { "@context": "https://schema.org", "@graph": graph };
}
