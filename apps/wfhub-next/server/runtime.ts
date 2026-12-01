// What the API needs from where it runs. In a Worker: the bindings (`DB`, `ASSETS`, secrets) of `cloudflare:workers` and the
// Cache API. Anywhere else (local `vinext dev`/`start`, tests) it falls back to files on disk and an in-memory cache, so the
// routes can be tried without Cloudflare; the database features (status, feedback) then answer 503.

// biome-ignore lint: bindings are whatever the deployment declares
export type Env = Record<string, any>;

let cachedEnv: Promise<Env> | undefined;

export function getEnv(): Promise<Env> {
  cachedEnv ??= (async () => {
    try {
      const specifier = "cloudflare:workers";
      const mod = await import(/* @vite-ignore */ specifier);
      return (mod.env ?? {}) as Env;
    } catch {
      return {} as Env;
    }
  })();
  return cachedEnv;
}

/**
 * Runs `work` after the response was sent (Worker), or just lets it run
 * (elsewhere).
 */
export async function runInBackground(work: Promise<unknown>): Promise<void> {
  try {
    const specifier = "cloudflare:workers";
    const mod = await import(/* @vite-ignore */ specifier);
    if (typeof mod.waitUntil === "function") return mod.waitUntil(work);
  } catch {}
  work.catch(() => {});
}

export const nowSeconds = () => Math.floor(Date.now() / 1000);

/** A file of the site's static assets (`/data/...`); `null` when there is none. */
export async function asset(path: string): Promise<string | null> {
  const env = await getEnv();
  if (env.ASSETS) {
    const response = await env.ASSETS.fetch(`https://assets.invalid${path}`);
    return response.status === 200 ? await response.text() : null;
  }
  // Local: `/data/x` is a file of `apps/wfhub-next/data` (override with WFHUB_DATA_DIR).
  const fsSpecifier = "node:fs/promises";
  const pathSpecifier = "node:path";
  const [{ readFile }, { join, normalize }] = await Promise.all([
    import(/* @vite-ignore */ fsSpecifier),
    import(/* @vite-ignore */ pathSpecifier),
  ]);
  const dir = process.env.WFHUB_DATA_DIR ?? join(process.cwd(), "data");
  const file = join(dir, normalize(path.replace(/^\/data\//, "")));
  if (!file.startsWith(dir)) return null;
  try {
    return await readFile(file, "utf8");
  } catch {
    return null;
  }
}

const memory = new Map<string, { text: string; until: number }>();

/**
 * A small text cache with a time to live: the Workers Cache API in a Worker,
 * memory elsewhere.
 */
export const cache = {
  async get(key: string): Promise<string | null> {
    const store = (globalThis as { caches?: { default?: Cache } }).caches
      ?.default;
    if (store) {
      const hit = await store.match(new Request(key)).catch(() => undefined);
      return hit ? await hit.text() : null;
    }
    const hit = memory.get(key);
    if (!hit || hit.until < Date.now()) return null;
    return hit.text;
  },
  async put(key: string, text: string, ttlSeconds: number): Promise<void> {
    if (ttlSeconds <= 0) return;
    const store = (globalThis as { caches?: { default?: Cache } }).caches
      ?.default;
    if (store) {
      await store
        .put(
          new Request(key),
          new Response(text, {
            headers: { "cache-control": `public, max-age=${ttlSeconds}` },
          })
        )
        .catch(() => {});
      return;
    }
    memory.set(key, { text, until: Date.now() + ttlSeconds * 1000 });
  },
};
