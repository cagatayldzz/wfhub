// Cloudflare Access check for the admin routes. Access already stops anonymous requests at the edge; this verifies the
// `Cf-Access-Jwt-Assertion` token again (signature, issuer, audience, expiry) so a mistake in the Access policy cannot open the data.
// Anything missing or wrong means "not authorized". Port of worker/src/access.rs.
import type { Env } from "./runtime";

const decode = (part: string): Uint8Array<ArrayBuffer> | undefined => {
  try {
    const padded = part.replace(/-/g, "+").replace(/_/g, "/");
    return Uint8Array.from(atob(padded), (c) => c.charCodeAt(0));
  } catch {
    return undefined;
  }
};

const decodeJson = (part: string) => {
  const bytes = decode(part);
  if (!bytes) return undefined;
  try {
    return JSON.parse(new TextDecoder().decode(bytes));
  } catch {
    return undefined;
  }
};

/** `true` only for a valid Access token issued for this application. */
export async function isAuthorized(req: Request, env: Env): Promise<boolean> {
  try {
    return await check(req, env);
  } catch {
    return false;
  }
}

async function check(req: Request, env: Env): Promise<boolean> {
  const team = String(env.ACCESS_TEAM_DOMAIN ?? "");
  const audience = String(env.ACCESS_AUD ?? "");
  if (
    !team.endsWith(".cloudflareaccess.com") ||
    /[/:@ ]/.test(team) ||
    audience === ""
  )
    return false;
  const token = req.headers.get("cf-access-jwt-assertion");
  if (!token) return false;
  const parts = token.split(".");
  if (parts.length !== 3) return false;
  const [headerPart, payloadPart, signaturePart] = parts;
  const header = decodeJson(headerPart);
  if (header?.alg !== "RS256" || typeof header.kid !== "string") return false;
  const claims = decodeJson(payloadPart);
  if (!claims) return false;
  const now = Math.floor(Date.now() / 1000);
  const audienceOk =
    typeof claims.aud === "string"
      ? claims.aud === audience
      : Array.isArray(claims.aud) && claims.aud.includes(audience);
  if (
    claims.iss !== `https://${team}` ||
    !audienceOk ||
    !Number.isInteger(claims.exp) ||
    claims.exp <= now
  )
    return false;
  if (Number.isInteger(claims.nbf) && claims.nbf > now + 60) return false;

  const certs = await fetch(`https://${team}/cdn-cgi/access/certs`);
  if (certs.status !== 200) return false;
  const jwk = (
    (await certs.json()) as { keys?: { kid?: string; kty?: string }[] }
  ).keys?.find((key) => key.kid === header.kid && key.kty === "RSA");
  if (!jwk) return false;
  const key = await crypto.subtle.importKey(
    "jwk",
    jwk as JsonWebKey,
    { name: "RSASSA-PKCS1-v1_5", hash: "SHA-256" },
    false,
    ["verify"]
  );
  const signature = decode(signaturePart);
  if (!signature) return false;
  return crypto.subtle.verify(
    "RSASSA-PKCS1-v1_5",
    key,
    signature,
    new TextEncoder().encode(`${headerPart}.${payloadPart}`)
  );
}
