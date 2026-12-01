"use client";

import { useEffect } from "react";

const VERSION = "5.35.0";
const CSS_SRI =
  "sha384-WlYgdmXYOOBWL5apwjDEZwN+U3HmXSSu5R6V5aGxEcf7z+KuRNwBhoxKVN1i3D5I";
const JS_SRI =
  "sha384-gjRm0bEPMeTmMh5jT2cHccIwCUZSTd8YC+j0d0sXw0MdGEfScduGpSyF3ZSSLkX9";

declare global {
  interface Window {
    SwaggerUIBundle: any;
  }
}

export function SwaggerView() {
  useEffect(() => {
    const css = Object.assign(document.createElement("link"), {
      rel: "stylesheet",
      href: `https://unpkg.com/swagger-ui-dist@${VERSION}/swagger-ui.css`,
      integrity: CSS_SRI,
      crossOrigin: "anonymous",
    });
    const script = Object.assign(document.createElement("script"), {
      src: `https://unpkg.com/swagger-ui-dist@${VERSION}/swagger-ui-bundle.js`,
      integrity: JS_SRI,
      crossOrigin: "anonymous",
      onload: () =>
        window.SwaggerUIBundle({
          url: "/api/swagger/openapi.json",
          dom_id: "#swagger-ui",
          deepLinking: true,
          presets: [window.SwaggerUIBundle.presets.apis],
          layout: "BaseLayout",
        }),
    });
    document.head.append(css);
    document.body.append(script);
    return () => {
      css.remove();
      script.remove();
    };
  }, []);

  return <div id="swagger-ui" />;
}
