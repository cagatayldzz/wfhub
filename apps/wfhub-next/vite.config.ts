import { cloudflare } from "@cloudflare/vite-plugin";
import vinext from "vinext";
import { defineConfig } from "vite";

// Two builds (see next.config.mjs): the static site, and the API (WFHUB_TARGET=api), which runs in workerd and goes to `dist-api`.
const api = process.env.WFHUB_TARGET === "api";

export default defineConfig({
  plugins: [
    vinext(),
    ...(api
      ? [
          cloudflare({
            configPath: "deploy/wrangler.jsonc",
            viteEnvironment: { name: "rsc", childEnvironments: ["ssr"] },
          }),
        ]
      : []),
  ],
  build: { outDir: api ? "dist-api" : "dist" },
});
