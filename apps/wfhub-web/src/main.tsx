import { createRoot, hydrateRoot } from "react-dom/client";

import { match } from "./routes";
import "./styles.css";

// The pages are written to HTML at build time (scripts/prerender.ts): this makes them live. With the dev server there is no HTML yet.
const route = match(location.pathname);
document.title = route.title;

const root = document.getElementById("root") as HTMLElement;
const page = <route.Component />;
if (root.hasChildNodes()) hydrateRoot(root, page);
else createRoot(root).render(page);
