// GET of an https address through an HTTP proxy (CONNECT tunnel), from a Worker. `fetch` cannot use a proxy and workers-rs's
// `start_tls()` cannot say which host the certificate must match, so the tunnel is done here, with the sockets API.
// The game's server answers 403 to Cloudflare's `fetch` addresses; a raw socket it accepts, and the proxy's addresses too.
import { connect } from "cloudflare:sockets";

const MAX_BYTES = 3_000_000; // compressed bytes read from the socket
const MAX_BODY_BYTES = 12_000_000; // bytes after gzip
const MAX_HEAD_BYTES = 16_384;
const HEADER_NAME = /^[!#$%&'*+.^_`|~0-9a-z-]+$/;
const TIMEOUT_MS = 20_000;
const encoder = new TextEncoder();
const decoder = new TextDecoder();

function indexOfBytes(bytes, text, from = 0) {
  const needle = encoder.encode(text);
  outer: for (let i = from; i <= bytes.length - needle.length; i++) {
    for (let j = 0; j < needle.length; j++) if (bytes[i + j] !== needle[j]) continue outer;
    return i;
  }
  return -1;
}

function concat(parts) {
  const out = new Uint8Array(parts.reduce((sum, part) => sum + part.length, 0));
  let at = 0;
  for (const part of parts) {
    out.set(part, at);
    at += part.length;
  }
  return out;
}

/** Reads until `done(bytesSoFar)` says it is enough (without `done`: until the stream ends); returns everything read. Bounded by `limit`. */
async function readWhile(reader, done, limit = MAX_BYTES) {
  const parts = [];
  let size = 0;
  for (;;) {
    const { value, done: ended } = await reader.read();
    if (value) {
      parts.push(value);
      size += value.length;
      if (size > limit) throw new Error("answer too large");
    }
    if (ended) return concat(parts);
    if (done) {
      const all = concat(parts);
      if (done(all)) return all;
    }
  }
}

/** Decodes a chunked body; the terminating chunk must be there (a truncated answer is an error, not a short body). */
export function unchunk(body) {
  const parts = [];
  let total = 0;
  let at = 0;
  for (;;) {
    const lineEnd = indexOfBytes(body, "\r\n", at);
    if (lineEnd < 0) throw new Error("bad chunked body");
    const sizeText = decoder.decode(body.slice(at, lineEnd)).split(";")[0].trim();
    if (!/^[0-9a-fA-F]{1,8}$/.test(sizeText)) throw new Error("bad chunk size");
    const size = parseInt(sizeText, 16);
    if (size === 0) {
      // The last chunk, optional trailers, then an empty line.
      if (indexOfBytes(body, "\r\n\r\n", lineEnd) < 0) throw new Error("bad chunked body");
      return concat(parts);
    }
    total += size;
    if (total > MAX_BYTES) throw new Error("answer too large");
    const start = lineEnd + 2;
    if (start + size + 2 > body.length) throw new Error("truncated chunk");
    if (body[start + size] !== 13 || body[start + size + 1] !== 10) throw new Error("bad chunk end");
    parts.push(body.slice(start, start + size));
    at = start + size + 2;
  }
}

/** Splits a raw HTTP/1.1 answer into status, headers and the (still encoded) body; validates the framing. */
export function parseHead(raw) {
  const split = indexOfBytes(raw, "\r\n\r\n");
  if (split < 0) throw new Error(`game answer: no headers (${raw.length} bytes)`);
  if (split > MAX_HEAD_BYTES) throw new Error("game answer: headers too large");
  const head = decoder.decode(raw.slice(0, split)).split("\r\n");
  const match = /^HTTP\/1\.[01] (\d{3})(?: |$)/.exec(head[0]);
  if (!match) throw new Error("game answer: bad status line");
  const headers = Object.create(null);
  for (const line of head.slice(1)) {
    const colon = line.indexOf(":");
    const name = line.slice(0, Math.max(colon, 0)).toLowerCase();
    if (!HEADER_NAME.test(name)) throw new Error("game answer: bad header line");
    const value = line.slice(colon + 1).trim();
    // A repeated header is a list, so two lengths or two encodings fail the checks below instead of the last one winning.
    headers[name] = name in headers ? `${headers[name]}, ${value}` : value;
  }
  return { status: Number(match[1]), headers, body: raw.slice(split + 4) };
}

/** gunzip with a bound on the decompressed size: a small compressed body must not expand without limit. */
async function gunzip(body) {
  const stream = new Blob([body]).stream().pipeThrough(new DecompressionStream("gzip"));
  const reader = stream.getReader();
  const parts = [];
  let size = 0;
  try {
    for (;;) {
      const { value, done } = await reader.read();
      if (done) break;
      size += value.length;
      if (size > MAX_BODY_BYTES) throw new Error("answer too large after decompression");
      parts.push(value);
    }
  } catch (error) {
    await reader.cancel().catch(() => {});
    throw error;
  }
  return concat(parts);
}

/** The text of a raw answer: status, framing (chunked or Content-Length) and gzip checked. */
export async function decodeAnswer(raw) {
  const { status, headers, body: rest } = parseHead(raw);
  if (status !== 200) throw new Error(`game answered ${status}`);
  let body = rest;
  if (headers["transfer-encoding"] !== undefined) {
    if (headers["transfer-encoding"].toLowerCase() !== "chunked") throw new Error("unsupported transfer-encoding");
    if (headers["content-length"] !== undefined) throw new Error("both content-length and transfer-encoding");
    body = unchunk(rest);
  } else if (headers["content-length"] !== undefined) {
    if (!/^\d+$/.test(headers["content-length"])) throw new Error("bad content-length");
    const length = Number(headers["content-length"]);
    if (length > MAX_BYTES) throw new Error("answer too large");
    if (rest.length < length) throw new Error("truncated body");
    body = rest.slice(0, length);
  }
  const encoding = (headers["content-encoding"] || "").toLowerCase();
  if (encoding === "gzip") body = await gunzip(body);
  else if (encoding && encoding !== "identity") throw new Error("unsupported content-encoding");
  return decoder.decode(body);
}

/** Everything opened for one request, closed on every exit (success, error or timeout). */
class Resources {
  constructor() {
    this.sockets = [];
    this.locks = [];
    this.closed = false;
  }
  /** Registers a socket; one that arrives after `close()` is closed at once, so a late attempt cannot leave it open. */
  socket(socket) {
    // Failures show up on the streams; these promises must not also become unhandled rejections.
    socket.opened?.catch(() => {});
    socket.closed?.catch?.(() => {});
    if (this.closed) {
      socket.close().catch(() => {});
      throw new Error("request already over");
    }
    this.sockets.push(socket);
    return socket;
  }
  lock(streamLock) {
    this.locks.push(streamLock);
    return streamLock;
  }
  /** Closes what is open now; more may be opened afterwards (the next attempt). */
  async release() {
    // Nothing is awaited until every socket is told to close: `cancel()` or `abort()` of a stuck stream may never settle.
    for (const lock of this.locks.splice(0)) {
      try {
        (lock.cancel ? lock.cancel() : lock.abort()).catch(() => {});
      } catch {}
      try {
        lock.releaseLock();
      } catch {} // it must not keep the sockets from closing
    }
    await Promise.allSettled(this.sockets.splice(0).map((socket) => socket.close()));
  }
  /** `release()` for good. */
  async close() {
    this.closed = true;
    await this.release();
  }
}

/** GET over an open TLS stream pair; the reader and writer are registered in `resources` so they are released on any exit. */
async function get(resources, tls, host, path) {
  const writer = resources.lock(tls.writable.getWriter());
  const reader = resources.lock(tls.readable.getReader());
  await writer.write(
    encoder.encode(`GET ${path} HTTP/1.1\r\nHost: ${host}\r\nAccept-Encoding: gzip\r\nAccept: application/json\r\nConnection: close\r\n\r\n`),
  );
  return decodeAnswer(await readWhile(reader));
}

/** Straight to the game with a raw TLS socket: its server answers 403 to Workers' `fetch`, but not to a socket. */
async function runDirect(resources, host, path) {
  const socket = resources.socket(connect({ hostname: host, port: 443 }, { secureTransport: "on", allowHalfOpen: false }));
  return get(resources, socket, host, path);
}

async function runViaProxy(resources, proxyUrl, host, path) {
  const proxy = new URL(proxyUrl);
  const socket = resources.socket(connect({ hostname: proxy.hostname, port: Number(proxy.port || 80) }, { secureTransport: "starttls", allowHalfOpen: false }));
  const writer = resources.lock(socket.writable.getWriter());
  const reader = resources.lock(socket.readable.getReader());
  const credentials = btoa(`${decodeURIComponent(proxy.username)}:${decodeURIComponent(proxy.password)}`);
  await writer.write(
    encoder.encode(`CONNECT ${host}:443 HTTP/1.1\r\nHost: ${host}:443\r\nProxy-Authorization: Basic ${credentials}\r\nProxy-Connection: keep-alive\r\n\r\n`),
  );
  const reply = await readWhile(reader, (bytes) => indexOfBytes(bytes, "\r\n\r\n") >= 0, MAX_HEAD_BYTES);
  const statusLine = decoder.decode(reply).split("\r\n")[0];
  if (!/^HTTP\/1\.[01] 200(?: |$)/.test(statusLine)) throw new Error(`proxy CONNECT: ${statusLine.slice(0, 80) || "no answer"}`);
  const end = indexOfBytes(reply, "\r\n\r\n");
  if (end < 0) throw new Error("proxy CONNECT: incomplete answer");
  if (end + 4 !== reply.length) throw new Error("proxy CONNECT: unexpected data after the answer");
  // `startTls` needs the streams unlocked.
  writer.releaseLock();
  reader.releaseLock();
  return get(resources, resources.socket(socket.startTls({ expectedServerHostname: host })), host, path);
}

/** Direct first, then the proxy, each with its own resources (so a failed attempt leaves nothing open). */
async function attempt(resources, proxyUrl, host, path) {
  try {
    return await runDirect(resources, host, path);
  } catch (direct) {
    if (!proxyUrl || resources.closed) throw direct;
    await resources.release();
    if (resources.closed) throw direct; // timed out while the first socket was closing
    try {
      return await runViaProxy(resources, proxyUrl, host, path);
    } catch (proxied) {
      throw new Error(`direct: ${direct.message}; proxy: ${proxied.message}`);
    }
  }
}

/** The body of `https://{host}{path}`: with a raw socket, else through the proxy at `proxyUrl` (http://user:password@host:port; may be empty).
 * A timeout closes the sockets (which rejects the pending reads), so nothing keeps running or stays open after an answer or an error. */
export async function fetch_via_proxy(proxyUrl, host, path, timeoutMs = TIMEOUT_MS) {
  const resources = new Resources();
  let timer;
  const timeout = new Promise((_, reject) => {
    timer = setTimeout(() => {
      reject(new Error("timed out"));
      resources.close();
    }, timeoutMs);
  });
  const work = attempt(resources, proxyUrl, host, path);
  work.catch(() => {}); // an attempt that loses the race must not become an unhandled rejection
  try {
    return await Promise.race([work, timeout]);
  } finally {
    clearTimeout(timer);
    await resources.close();
  }
}
