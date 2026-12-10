import { AIProviderGateway } from "./gateway/AIProviderGateway.mjs";

let sharedGateway = null;

function getGateway(env) {
  if (!sharedGateway) {
    sharedGateway = new AIProviderGateway({ env });
  }
  return sharedGateway;
}

export default {
  async fetch(request, env) {
    const url = new URL(request.url);

    // Multi-model AI Gateway routes (/api/ai/*)
    if (url.pathname.startsWith("/api/ai/")) {
      return getGateway(env).handle(request);
    }

    // Legacy Gemini Studio compatibility passthrough (no keys exposed on client)
    if (url.pathname.startsWith("/v1beta/")) {
      if (!env.GEMINI_API_KEY) {
        return new Response(JSON.stringify({ error: { message: "GEMINI_API_KEY missing on Worker secret." } }), {
          status: 503,
          headers: { "Content-Type": "application/json" },
        });
      }
      const target = "https://generativelanguage.googleapis.com" + url.pathname + url.search;
      return fetch(target, {
        method: request.method,
        headers: {
          "Content-Type": "application/json",
          "x-goog-api-key": env.GEMINI_API_KEY,
        },
        body: request.method === "POST" ? await request.text() : undefined,
      });
    }

    return new Response(JSON.stringify({ ok: true, service: "WebForge Cloudflare AI Gateway" }), {
      status: 200,
      headers: { "Content-Type": "application/json" },
    });
  },
};
