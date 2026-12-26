import { renderToString } from "react-dom/server";

import { LangProvider } from "./i18n";
import { notFound, type Route, routes } from "./routes";

export { ORIGIN, structuredData, urlFor } from "./structured-data";
export { notFound, routes };

/** The HTML of a page. */
export const render = (route: Route) =>
  renderToString(
    <LangProvider lang={route.lang} page={route.page}>
      <route.Component />
    </LangProvider>
  );
