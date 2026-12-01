/** @type {import('next').NextConfig} */
// Two builds from one source: the site is a static export (`output: "export"`, served as plain files and never touches a Worker), and the
// API (`app/api`, which a static export cannot hold) is built without it: `WFHUB_TARGET=api`.
export default {
  ...(process.env.WFHUB_TARGET === "api" ? {} : { output: "export" }),
  trailingSlash: false,
  images: { unoptimized: true },
};
