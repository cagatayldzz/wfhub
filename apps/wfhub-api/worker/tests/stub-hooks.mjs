// Resolves `cloudflare:sockets` to a stub whose `connect` is `globalThis.__connect`, so tunnel.js runs under node.
export async function resolve(specifier, context, next) {
  if (specifier === "cloudflare:sockets") return { url: "data:text/javascript,export const connect = (...args) => globalThis.__connect(...args);", shortCircuit: true };
  return next(specifier, context);
}
