import { renderToString } from "react-dom/server";

import { notFound, type Route, routes } from "./routes";

export { notFound, routes };

/** The HTML of a page. */
export const render = (route: Route) => renderToString(<route.Component />);
