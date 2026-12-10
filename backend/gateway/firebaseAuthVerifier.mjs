// Web Crypto RS256 Firebase ID Token Verifier (works natively in Node 20+ & Cloudflare Workers)

const JWKS_URL =
  "https://www.googleapis.com/service_accounts/v1/jwk/securetoken@system.gserviceaccount.com";

let cachedKeys = null;
let cachedAt = 0;

function base64UrlToUint8Array(b64u) {
  const padded = b64u.replace(/-/g, "+").replace(/_/g, "/") + "=".repeat((4 - (b64u.length % 4)) % 4);
  const bin = atob(padded);
  const bytes = new Uint8Array(bin.length);
  for (let i = 0; i < bin.length; i++) bytes[i] = bin.charCodeAt(i);
  return bytes;
}

function decodeJwtPart(b64u) {
  const bytes = base64UrlToUint8Array(b64u);
  return JSON.parse(new TextDecoder().decode(bytes));
}

async function fetchGooglePublicKeys(fetchImpl = fetch) {
  const now = Date.now();
  if (cachedKeys && now - cachedAt < 3600_000) {
    return cachedKeys;
  }
  const res = await fetchImpl(JWKS_URL);
  if (!res.ok) {
    throw new Error(`Failed to load Firebase JWKS (HTTP ${res.status})`);
  }
  const data = await res.json();
  cachedKeys = Array.isArray(data?.keys) ? data.keys : [];
  cachedAt = now;
  return cachedKeys;
}

export async function verifyFirebaseIdToken(
  token,
  { projectId, fetchImpl = fetch, customVerifier = null } = {},
) {
  if (customVerifier) {
    return customVerifier(token);
  }
  if (!token || typeof token !== "string") {
    throw new Error("Missing Bearer authentication token.");
  }
  const parts = token.split(".");
  if (parts.length !== 3) {
    throw new Error("Malformed JWT token.");
  }

  const header = decodeJwtPart(parts[0]);
  const payload = decodeJwtPart(parts[1]);

  if (header.alg !== "RS256" || !header.kid) {
    throw new Error("Unsupported JWT algorithm or missing key id.");
  }
  const nowSec = Math.floor(Date.now() / 1000);
  if (!payload.exp || payload.exp <= nowSec) {
    throw new Error("Authentication token expired.");
  }
  if (!payload.iat || payload.iat > nowSec + 300) {
    throw new Error("Invalid token issued-at timestamp.");
  }
  if (projectId) {
    if (payload.aud !== projectId) {
      throw new Error("Invalid token audience.");
    }
    if (payload.iss !== `https://securetoken.google.com/${projectId}`) {
      throw new Error("Invalid token issuer.");
    }
  }
  if (!payload.sub || typeof payload.sub !== "string") {
    throw new Error("Missing token subject.");
  }

  const keys = await fetchGooglePublicKeys(fetchImpl);
  const jwk = keys.find((k) => k.kid === header.kid);
  if (!jwk) {
    throw new Error("Unable to match Firebase signing key.");
  }

  const cryptoKey = await crypto.subtle.importKey(
    "jwk",
    jwk,
    { name: "RSASSA-PKCS1-v1_5", hash: "SHA-256" },
    false,
    ["verify"],
  );
  const signingInput = new TextEncoder().encode(`${parts[0]}.${parts[1]}`);
  const signature = base64UrlToUint8Array(parts[2]);
  const valid = await crypto.subtle.verify(
    "RSASSA-PKCS1-v1_5",
    cryptoKey,
    signature,
    signingInput,
  );
  if (!valid) {
    throw new Error("Invalid Firebase token signature.");
  }

  return {
    uid: payload.sub,
    email: String(payload.email || "").toLowerCase(),
    emailVerified: Boolean(payload.email_verified),
    name: String(payload.name || ""),
  };
}
