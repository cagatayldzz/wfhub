import type { ComponentType } from "react";

import Home from "./pages/Home";
import Contact from "./pages/legal/Contact";
import PrivacyChoices from "./pages/legal/PrivacyChoices";
import PrivacyPolicy from "./pages/legal/PrivacyPolicy";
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
  /** Ask search engines to leave the page out. */
  noindex?: boolean;
  Component: ComponentType;
};

const DESCRIPTION =
  "Track live activities, browse the item catalogue, and check market orders with WFHub.";

export const routes: Route[] = [
  {
    path: "/",
    title: "WFHub — Activity & Market Tracker",
    description: DESCRIPTION,
    Component: Home,
  },
  {
    path: "/legal/contact",
    title: "Contact — WFHub",
    description: "Have a question or found an issue?",
    Component: Contact,
  },
  {
    path: "/legal/privacy-policy",
    title: "Privacy policy — WFHub",
    description: "How WFHub handles information when you use the project.",
    Component: PrivacyPolicy,
  },
  {
    path: "/legal/privacy-choices",
    title: "Privacy choices — WFHub",
    description: "Options for managing information on your device.",
    Component: PrivacyChoices,
  },
  {
    path: "/legal/terms-of-service",
    title: "Terms of service — WFHub",
    description: "Information about using WFHub and its content.",
    Component: TermsOfService,
  },
];

/** The page for an address that is not one of the above (written to `404.html`). */
export const notFound: Route = {
  path: "/404",
  title: "404: This page could not be found.",
  description: DESCRIPTION,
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
