import type { ComponentType } from "react";

import { dict, type Lang, LANGS, type PageKey, pathFor } from "./i18n";
import AndroidTest from "./pages/AndroidTest";
import Home from "./pages/Home";
import Changelog from "./pages/legal/Changelog";
import Contact from "./pages/legal/Contact";
import Credits from "./pages/legal/Credits";
import PrivacyChoices from "./pages/legal/PrivacyChoices";
import PrivacyPolicy from "./pages/legal/PrivacyPolicy";
import Support from "./pages/legal/Support";
import TermsOfService from "./pages/legal/TermsOfService";
import NotFound from "./pages/NotFound";

/**
 * A page of the site: its address, what goes in its `<head>`, and the page
 * itself.
 */
export type Route = {
  path: string;
  title: string;
  description: string;
  /** The language of the page. */
  lang: Lang;
  /** Set when the page exists in every language (to link the translations). */
  page?: PageKey;
  /** The name of the page in its breadcrumbs, as its own heading says it. */
  crumb?: string;
  /** Ask search engines to leave the page out. */
  noindex?: boolean;
  Component: ComponentType;
};

const DESCRIPTION = dict("en").home.description;

/**
 * The pages that are translated: the home page and the Android test, once per
 * language.
 */
const translated: Route[] = LANGS.flatMap(({ code }): Route[] => {
  const t = dict(code);
  return [
    {
      path: pathFor("home", code),
      title: t.home.title,
      description: t.home.description,
      lang: code,
      page: "home",
      Component: Home,
    },
    {
      path: pathFor("android", code),
      title: t.android.title,
      description: t.android.description,
      lang: code,
      page: "android",
      crumb: t.android.eyebrow,
      Component: AndroidTest,
    },
  ];
});

export const routes: Route[] = [
  ...translated,
  {
    path: "/legal/support",
    title: "Support — WFHub",
    description: "Answers to common questions about WFHub.",
    lang: "en",
    crumb: "Support",
    Component: Support,
  },
  {
    path: "/legal/changelog",
    title: "Release notes — WFHub",
    description: "What changed in each version of WFHub.",
    lang: "en",
    crumb: "Release notes",
    Component: Changelog,
  },
  {
    path: "/legal/contact",
    title: "Contact — WFHub",
    description: "Have a question or found an issue?",
    lang: "en",
    crumb: "Contact",
    Component: Contact,
  },
  {
    path: "/legal/privacy-policy",
    title: "Privacy policy — WFHub",
    description: "How WFHub handles information when you use the project.",
    lang: "en",
    crumb: "Privacy policy",
    Component: PrivacyPolicy,
  },
  {
    path: "/legal/privacy-choices",
    title: "Privacy choices — WFHub",
    description: "Options for managing information on your device.",
    lang: "en",
    crumb: "Privacy choices",
    Component: PrivacyChoices,
  },
  {
    path: "/legal/terms-of-service",
    title: "Terms of service — WFHub",
    description: "Information about using WFHub and its content.",
    lang: "en",
    crumb: "Terms of service",
    Component: TermsOfService,
  },
  {
    path: "/legal/credits",
    title: "Credits — WFHub",
    description:
      "Credits and licences for the data, artwork and software WFHub uses.",
    lang: "en",
    crumb: "Credits",
    Component: Credits,
  },
];

/** The page for an address that is not one of the above (written to `404.html`). */
export const notFound: Route = {
  path: "/404",
  title: "404: This page could not be found.",
  description: DESCRIPTION,
  lang: "en",
  noindex: true,
  Component: NotFound,
};

/**
 * The page of an address (`/legal/contact`, `/legal/contact/` and
 * `/legal/contact.html` are the same, and so are `/` and `/index.html`).
 */
export function match(pathname: string): Route {
  const path = pathname
    .replace(/\.html$/, "")
    .replace(/\/index$/, "/")
    .replace(/(.)\/$/, "$1");
  return routes.find((route) => route.path === path) ?? notFound;
}
