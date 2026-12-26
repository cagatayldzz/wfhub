// Run: node --import ./tests/register.mjs --test tests/ (from apps/wfhub-api/worker)
import assert from "node:assert/strict";
import { gzipSync } from "node:zlib";
import test from "node:test";
import { decodeAnswer, fetch_via_proxy, parseHead, unchunk } from "../src/tunnel.js";

const enc = new TextEncoder();
const bytes = (text) => enc.encode(text);
const join = (...parts) => {
  const out = new Uint8Array(parts.reduce((n, p) => n + p.length, 0));
  let at = 0;
  for (const part of parts) {
    out.set(part, at);
    at += part.length;
  }
  return out;
};
const response = (head, body = new Uint8Array()) => join(bytes(`${head}\r\n\r\n`), body);

test("plain, content-length and chunked answers decode", async () => {
  assert.equal(await decodeAnswer(response("HTTP/1.1 200 OK\r\nContent-Length: 2", bytes("{}"))), "{}");
  assert.equal(await decodeAnswer(response("HTTP/1.1 200 OK", bytes("{}"))), "{}");
  const chunked = bytes("2\r\n{}\r\n0\r\n\r\n");
  assert.equal(await decodeAnswer(response("HTTP/1.1 200 OK\r\nTransfer-Encoding: chunked", chunked)), "{}");
  assert.equal(await decodeAnswer(response("HTTP/1.1 200 OK\r\nContent-Encoding: gzip", gzipSync("{\"a\":1}"))), '{"a":1}');
});

test("malformed answers fail", async () => {
  await assert.rejects(decodeAnswer(bytes("garbage")), /no headers/);
  await assert.rejects(decodeAnswer(response("NOPE 200")), /bad status line/);
  await assert.rejects(decodeAnswer(response("HTTP/1.1 403 Forbidden")), /answered 403/);
  await assert.rejects(decodeAnswer(response("HTTP/1.1 200 OK\r\nbad header")), /bad header/);
  await assert.rejects(decodeAnswer(response("HTTP/1.1 200 OK\r\nContent-Length: 10", bytes("{}"))), /truncated/);
  await assert.rejects(decodeAnswer(response("HTTP/1.1 200 OK\r\nContent-Length: x", bytes("{}"))), /content-length/);
  await assert.rejects(decodeAnswer(response("HTTP/1.1 200 OK\r\nContent-Encoding: br", bytes("{}"))), /unsupported/);
  assert.throws(() => unchunk(bytes("zz\r\n{}\r\n0\r\n\r\n")), /bad chunk size/);
  assert.throws(() => unchunk(bytes("5\r\n{}\r\n")), /truncated chunk/);
  assert.throws(() => unchunk(bytes("2\r\n{}XX0\r\n\r\n")), /bad chunk end/);
  assert.throws(() => unchunk(bytes("2\r\n{}\r\n")), /bad chunked body/);
});

test("oversized bodies fail safely", async () => {
  // 20 MB of zeros gzips to ~20 KB: it must stop at the decompression bound.
  const bomb = gzipSync(Buffer.alloc(20_000_000));
  await assert.rejects(decodeAnswer(response("HTTP/1.1 200 OK\r\nContent-Encoding: gzip", bomb)), /too large after decompression/);
  await assert.rejects(decodeAnswer(response("HTTP/1.1 200 OK\r\nContent-Length: 99999999", bytes("{}"))), /too large/);
  assert.equal(parseHead(response("HTTP/1.1 200 OK")).status, 200);
});

const sleep = (ms) => new Promise((resolve) => setTimeout(resolve, ms));

/** A fake socket: counts closes and held locks. `script` decides what the readable yields. */
function fakeSocket(log, chunks, { hang = false, stuck = false, slowClose = 0 } = {}) {
  const socket = { closed: false, locks: 0 };
  let cancelled = false;
  let at = 0; // shared by every reader, like a real stream's position
  const unlock = () => {
    let held = true; // like a real stream, releasing twice does nothing
    socket.locks++;
    return () => {
      if (held) socket.locks--;
      held = false;
    };
  };
  // `stuck`: cancel and abort never settle, as on a stream whose peer stopped answering.
  const settle = () => (stuck ? new Promise(() => {}) : Promise.resolve());
  const readable = {
    getReader() {
      const releaseLock = unlock();
      return {
        read: () =>
          new Promise((resolve, reject) => {
            if (at < chunks.length) return resolve({ value: chunks[at++], done: false });
            if (!hang) return resolve({ done: true });
            const poll = setInterval(() => {
              if (cancelled || socket.closed) {
                clearInterval(poll);
                reject(new Error("closed"));
              }
            }, 5);
          }),
        cancel: () => {
          cancelled = true;
          return settle();
        },
        releaseLock,
      };
    },
  };
  const writable = {
    getWriter() {
      return { write: async () => {}, releaseLock: unlock(), abort: settle };
    },
  };
  Object.assign(socket, { readable, writable, close: async () => { socket.closed = true; await sleep(slowClose); }, startTls: () => socket });
  log.push(socket);
  return socket;
}

test("a successful read closes the socket and releases its locks", async () => {
  const sockets = [];
  globalThis.__connect = () => fakeSocket(sockets, [response("HTTP/1.1 200 OK\r\nContent-Length: 2", bytes("{}"))]);
  assert.equal(await fetch_via_proxy("", "api.warframe.com", "/x"), "{}");
  assert.equal(sockets.length, 1);
  assert.ok(sockets.every((s) => s.closed && s.locks === 0));
});

test("a timeout leaves no open sockets or locks", async () => {
  const sockets = [];
  globalThis.__connect = () => fakeSocket(sockets, [], { hang: true });
  await assert.rejects(fetch_via_proxy("", "api.warframe.com", "/x", 50), /timed out/);
  await new Promise((resolve) => setTimeout(resolve, 30));
  assert.ok(sockets.length >= 1);
  assert.ok(sockets.every((s) => s.closed && s.locks === 0), "sockets closed and locks released");
});

test("a malformed answer leaves no open sockets, and the proxy is tried after the direct failure", async () => {
  const sockets = [];
  let calls = 0;
  globalThis.__connect = () => {
    calls++;
    if (calls === 1) return fakeSocket(sockets, [bytes("junk")]);
    // proxy: CONNECT reply, then the real answer on the upgraded socket
    return fakeSocket(sockets, [bytes("HTTP/1.1 200 Connection established\r\n\r\n"), response("HTTP/1.1 200 OK\r\nContent-Length: 2", bytes("{}"))]);
  };
  const text = await fetch_via_proxy("http://u:p@proxy.invalid:8080", "api.warframe.com", "/x");
  assert.equal(text, "{}");
  assert.ok(sockets.every((s) => s.closed && s.locks === 0));
  sockets.length = 0;
  calls = 0;
  globalThis.__connect = () => fakeSocket(sockets, [bytes("junk")]);
  await assert.rejects(fetch_via_proxy("", "api.warframe.com", "/x"), /no headers/);
  assert.ok(sockets.every((s) => s.closed && s.locks === 0));
});

const PROXY = "http://u:p@proxy.invalid:8080";
const CONNECTED = bytes("HTTP/1.1 200 Connection established\r\n\r\n");
const allClosed = (sockets) => sockets.every((s) => s.closed && s.locks === 0);

test("ambiguous or unfinished framing fails", async () => {
  const chunked = bytes("2\r\n{}\r\n0\r\n\r\n");
  const ok = "HTTP/1.1 200 OK\r\n";
  await assert.rejects(decodeAnswer(response(`${ok}Content-Length: 2\r\nContent-Length: 1`, bytes("{}"))), /content-length/);
  await assert.rejects(decodeAnswer(response(`${ok}Transfer-Encoding: chunked\r\nContent-Length: 2`, chunked)), /both/);
  await assert.rejects(decodeAnswer(response(`${ok}Transfer-Encoding: xchunked`, chunked)), /unsupported transfer-encoding/);
  await assert.rejects(decodeAnswer(response(`${ok}Content-Length : 2`, bytes("{}"))), /bad header/);
  await assert.rejects(decodeAnswer(response(`${ok}Transfer-Encoding: chunked`, bytes("2\r\n{}\r\n0\r\n"))), /bad chunked body/);
  assert.equal(new TextDecoder().decode(unchunk(bytes("2\r\n{}\r\n0\r\nX-Trailer: 1\r\n\r\n"))), "{}");
});

test("a bad CONNECT answer from the proxy fails and closes its socket", async () => {
  for (const [reply, message] of [
    ["HTTP/1.1 407 Proxy Authentication Required\r\n\r\n", /407/],
    ["HTTP/1.1 2000 OK\r\n\r\n", /proxy CONNECT/],
    ["HTTP/1.1 200 OK\r\n", /incomplete/],
    ["HTTP/1.1 200 OK\r\n\r\nextra", /unexpected data/],
  ]) {
    const sockets = [];
    globalThis.__connect = () => fakeSocket(sockets, [bytes(sockets.length ? reply : "junk")]);
    await assert.rejects(fetch_via_proxy(PROXY, "api.warframe.com", "/x"), message);
    assert.equal(sockets.length, 2);
    assert.ok(allClosed(sockets));
  }
});

test("a timeout during the proxy attempt leaves no open sockets, even if cancel never settles", async () => {
  for (const chunks of [[], [CONNECTED]]) {
    const sockets = [];
    globalThis.__connect = () => (sockets.length ? fakeSocket(sockets, chunks, { hang: true, stuck: true }) : fakeSocket(sockets, [bytes("junk")]));
    await assert.rejects(fetch_via_proxy(PROXY, "api.warframe.com", "/x", 50), /timed out/);
    await sleep(30);
    assert.equal(sockets.length, 2);
    assert.ok(allClosed(sockets));
  }
});

test("no proxy socket is opened when the time runs out while the direct socket is closing", async () => {
  const sockets = [];
  globalThis.__connect = () => fakeSocket(sockets, [bytes("junk")], { slowClose: 60 });
  await assert.rejects(fetch_via_proxy(PROXY, "api.warframe.com", "/x", 20), /timed out/);
  await sleep(80);
  assert.equal(sockets.length, 1);
  assert.ok(allClosed(sockets));
});

test("a TLS socket that appears after the timeout is closed", async () => {
  const sockets = [];
  globalThis.__connect = () => {
    if (!sockets.length) return fakeSocket(sockets, [bytes("junk")]);
    const proxy = fakeSocket(sockets, [CONNECTED]);
    proxy.startTls = () => fakeSocket(sockets, [], { hang: true });
    const getReader = proxy.readable.getReader;
    proxy.readable.getReader = () => {
      const reader = getReader();
      const read = reader.read;
      reader.read = async () => {
        await sleep(40); // the CONNECT answer arrives after the deadline
        return read();
      };
      return reader;
    };
    return proxy;
  };
  await assert.rejects(fetch_via_proxy(PROXY, "api.warframe.com", "/x", 20), /timed out/);
  await sleep(100);
  assert.ok(allClosed(sockets));
});
