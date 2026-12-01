import tailwindcss from "@tailwindcss/vite";
import react from "@vitejs/plugin-react";
import { defineConfig } from "vite";

export default defineConfig({
  plugins: [react(), tailwindcss()],
  // `public/assets/icon.png` is a file of the site, so the bundles go to another folder.
  build: { assetsDir: "_app" },
  server: { port: 3000 },
});
