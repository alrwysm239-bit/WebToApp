import { AIProviderGateway } from "./gateway/AIProviderGateway.mjs";

let sharedGateway = null;

function getGateway(env) {
  if (!sharedGateway) {
    sharedGateway = new AIProviderGateway({ env });
  }
  return sharedGateway;
}

const WORKER_CORS_HEADERS = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Methods": "GET, POST, OPTIONS",
  "Access-Control-Allow-Headers": "Content-Type, Authorization, x-goog-api-key",
};

function withCorsHeaders(response) {
  const headers = new Headers(response.headers);
  for (const [k, v] of Object.entries(WORKER_CORS_HEADERS)) {
    headers.set(k, v);
  }
  return new Response(response.body, {
    status: response.status,
    statusText: response.statusText,
    headers,
  });
}

export async function handleWorkerRequest(request, env = {}, fetchImpl = fetch) {
  const url = new URL(request.url);
  const method = request.method.toUpperCase();

  if (method === "OPTIONS") {
    return new Response(null, { status: 204, headers: WORKER_CORS_HEADERS });
  }

  // Multi-model AI Gateway routes (/api/* including /api/ai/*, /api/models, /api/chat, /api/providers/status, /api/health)
  if (url.pathname.startsWith("/api/")) {
    const gateway = env === sharedGateway?.env && fetchImpl === fetch ? getGateway(env) : new AIProviderGateway({ env, fetchImpl });
    return gateway.handle(request);
  }

  // Full Google Gemini REST v1beta passthrough (GET /v1beta/models, POST /v1beta/models/{model}:generateContent | :streamGenerateContent)
  if (url.pathname.startsWith("/v1beta/")) {
    const apiKey = String(env.GEMINI_API_KEY || "").trim();
    if (!apiKey) {
      return new Response(
        JSON.stringify({
          error: {
            code: 503,
            status: "UNAVAILABLE",
            message: "GEMINI_API_KEY missing on Worker secret.",
          },
        }),
        {
          status: 503,
          headers: {
            ...WORKER_CORS_HEADERS,
            "Content-Type": "application/json; charset=utf-8",
          },
        },
      );
    }

    const upstreamUrl = `https://generativelanguage.googleapis.com${url.pathname}${url.search}`;
    const upstreamHeaders = {
      "x-goog-api-key": apiKey,
    };
    if (method !== "GET" && method !== "HEAD") {
      upstreamHeaders["Content-Type"] = request.headers.get("content-type") || "application/json";
    }

    try {
      const upstreamResponse = await fetchImpl(upstreamUrl, {
        method,
        headers: upstreamHeaders,
        body: method === "GET" || method === "HEAD" ? undefined : await request.text(),
      });
      return withCorsHeaders(upstreamResponse);
    } catch (err) {
      return new Response(
        JSON.stringify({
          error: {
            code: 502,
            status: "BAD_GATEWAY",
            message: String(err?.message || "Failed to reach Google Gemini upstream.").replace(/AIza[A-Za-z0-9_\-]{12,}/g, "AIza[REDACTED]"),
          },
        }),
        {
          status: 502,
          headers: {
            ...WORKER_CORS_HEADERS,
            "Content-Type": "application/json; charset=utf-8",
          },
        },
      );
    }
  }

  return new Response(
    JSON.stringify({
      ok: true,
      success: true,
      status: "online",
      service: "WebForge Cloudflare AI Gateway",
      routes: ["/api/health", "/api/models", "/api/providers/status", "/api/chat", "/api/ai/*", "/v1beta/*"],
      geminiConfigured: Boolean(env.GEMINI_API_KEY),
    }),
    {
      status: 200,
      headers: {
        ...WORKER_CORS_HEADERS,
        "Content-Type": "application/json; charset=utf-8",
      },
    },
  );
}

export default {
  async fetch(request, env) {
    return handleWorkerRequest(request, env, fetch);
  },
};
