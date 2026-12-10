import { createRoot, hydrateRoot } from "react-dom/client";

import { LangProvider } from "./i18n";
import { match } from "./routes";
import "./styles.css";

// The pages are written to HTML at build time (scripts/prerender.ts): this makes them live. With the dev server there is no HTML yet.
const route = match(location.pathname);
document.title = route.title;
document.documentElement.lang = route.lang;

const root = document.getElementById("root") as HTMLElement;
const page = (
  <LangProvider lang={route.lang} page={route.page}>
    <route.Component />
  </LangProvider>
);
if (root.hasChildNodes()) hydrateRoot(root, page);
else createRoot(root).render(page);
