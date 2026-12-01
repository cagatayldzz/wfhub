import type { Metadata } from "next";

import { SwaggerView } from "./SwaggerView";

export const metadata: Metadata = { title: "WFHub API Documentation" };

export default function Swagger() {
  return <SwaggerView />;
}
