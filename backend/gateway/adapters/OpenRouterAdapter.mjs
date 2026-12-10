import {
  ProviderGatewayError,
  classifyHttpFailure,
  fetchWithTimeoutAndRetry,
  parseSseStream,
} from "./adapterUtils.mjs";

export const DEFAULT_OPENROUTER_WORKER_URL = "https://webforge-ai.alrwysm239.workers.dev";
export const OPENROUTER_FREE_MODEL = "openrouter/free";

export function isAllowedFreeOpenRouterModel(modelId = "") {
  const clean = String(modelId || "").trim().toLowerCase();
  return clean === OPENROUTER_FREE_MODEL || clean.endsWith(":free");
}

/**
 * OpenRouter Adapter:
 * - Primary Free Route: existing Cloudflare Worker at https://webforge-ai.alrwysm239.workers.dev
 *   Expects GET / (health) and POST / {"model":"openrouter/free","messages":[...]} -> {"success":true,"provider":"OpenRouter","model":"<routed>","reply":"...","usage":{...}}
 * - Strictly blocks non-:free / paid models when using the free Worker route.
 */
export class OpenRouterAdapter {
  constructor({
    workerUrl = DEFAULT_OPENROUTER_WORKER_URL,
    baseUrl = "https://openrouter.ai/api/v1",
    fetchImpl = fetch,
  } = {}) {
    this.providerId = "openrouter";
    this.displayName = "OpenRouter Free";
    this.workerUrl = String(workerUrl || DEFAULT_OPENROUTER_WORKER_URL).replace(/\/+$/, "");
    this.baseUrl = String(baseUrl || "https://openrouter.ai/api/v1").replace(/\/+$/, "");
    this.fetchImpl = fetchImpl;
  }

  buildWorkerPayload(request) {
    const model = String(request.model || OPENROUTER_FREE_MODEL).trim() || OPENROUTER_FREE_MODEL;
    if (!isAllowedFreeOpenRouterModel(model)) {
      throw new ProviderGatewayError(
        `Model "${model}" is not permitted on the OpenRouter Free route.`,
        { status: 403, code: "PAID_MODEL_FORBIDDEN", providerId: this.providerId },
      );
    }
    const messages = [];
    const systemPrompt = request.systemPrompt?.trim() || "";
    if (systemPrompt) {
      messages.push({ role: "system", content: systemPrompt });
    }
    for (const m of Array.isArray(request.messages) ? request.messages : []) {
      const role = m.role === "assistant" ? "assistant" : "user";
      const content = String(m.content || "").trim();
      if (content) {
        messages.push({ role, content });
      }
    }
    return { model, messages };
  }

  async *streamChat(request, { apiKey = "", timeoutMs = 60000, signal = undefined } = {}) {
    const useDirectOpenRouter = Boolean(apiKey && !isAllowedFreeOpenRouterModel(request.model));
    if (!useDirectOpenRouter) {
      const payload = this.buildWorkerPayload(request);
      const res = await fetchWithTimeoutAndRetry(
        this.fetchImpl,
        this.workerUrl,
        {
          method: "POST",
          headers: {
            "Content-Type": "application/json",
            Accept: "application/json",
          },
          body: JSON.stringify(payload),
        },
        { timeoutMs, maxRetries: 1, signal },
      );

      const rawText = await res.text().catch(() => "");
      if (!res.ok) {
        throw classifyHttpFailure(this.providerId, res.status, rawText, [apiKey].filter(Boolean));
      }

      let parsed;
      try {
        parsed = JSON.parse(rawText);
      } catch {
        throw new ProviderGatewayError("Malformed JSON returned by OpenRouter Worker.", {
          status: 502,
          code: "INVALID_WORKER_JSON",
          providerId: this.providerId,
        });
      }
      if (!parsed || parsed.success !== true || typeof parsed.reply !== "string" || !parsed.reply.trim()) {
        throw new ProviderGatewayError(
          parsed?.error || parsed?.message || "OpenRouter Worker did not return a reply.",
          { status: 502, code: "WORKER_NO_REPLY", providerId: this.providerId },
        );
      }

      yield { type: "meta_routed", routedModel: String(parsed.model || payload.model) };
      yield { type: "delta", text: parsed.reply };
      const u = parsed.usage || {};
      yield {
        type: "usage",
        inputTokens: Number(u.prompt_tokens || 0),
        outputTokens: Number(u.completion_tokens || 0),
      };
      return;
    }

    const chatMessages = [];
    if (request.systemPrompt?.trim()) {
      chatMessages.push({ role: "system", content: request.systemPrompt.trim() });
    }
    for (const m of Array.isArray(request.messages) ? request.messages : []) {
      chatMessages.push({
        role: m.role === "assistant" ? "assistant" : "user",
        content: String(m.content || ""),
      });
    }

    const res = await fetchWithTimeoutAndRetry(
      this.fetchImpl,
      `${this.baseUrl}/chat/completions`,
      {
        method: "POST",
        headers: {
          "Content-Type": "application/json",
          Authorization: `Bearer ${apiKey}`,
          "HTTP-Referer": "https://webforge.app",
          "X-Title": "WebForge Studio",
        },
        body: JSON.stringify({
          model: request.model,
          messages: chatMessages,
          stream: true,
        }),
      },
      { timeoutMs, maxRetries: 1, signal },
    );

    if (!res.ok) {
      const errText = await res.text().catch(() => "");
      throw classifyHttpFailure(this.providerId, res.status, errText, [apiKey]);
    }

    let usage = { inputTokens: 0, outputTokens: 0 };
    for await (const evt of parseSseStream(res.body)) {
      if (evt.data === "[DONE]") break;
      let parsed;
      try {
        parsed = JSON.parse(evt.data);
      } catch {
        continue;
      }
      const delta = parsed?.choices?.[0]?.delta?.content;
      if (typeof delta === "string" && delta.length > 0) {
        yield { type: "delta", text: delta };
      }
      if (parsed?.usage) {
        usage = {
          inputTokens: Number(parsed.usage.prompt_tokens || 0),
          outputTokens: Number(parsed.usage.completion_tokens || 0),
        };
      }
    }
    yield { type: "usage", ...usage };
  }

  async testConnection({ timeoutMs = 15000 } = {}) {
    const started = Date.now();
    try {
      const res = await fetchWithTimeoutAndRetry(
        this.fetchImpl,
        this.workerUrl,
        { method: "GET", headers: { Accept: "application/json" } },
        { timeoutMs, maxRetries: 0 },
      );
      const latencyMs = Date.now() - started;
      const body = await res.text().catch(() => "");
      if (!res.ok) {
        const err = classifyHttpFailure(this.providerId, res.status, body);
        return { ok: false, status: "ERROR", latencyMs, message: err.message };
      }
      const parsed = JSON.parse(body);
      const isOnline = parsed?.success === true && String(parsed?.status || "").toLowerCase() === "online";
      if (!isOnline) {
        return {
          ok: false,
          status: "ERROR",
          latencyMs,
          message: parsed?.message || "OpenRouter Worker reported offline state.",
        };
      }
      return {
        ok: true,
        status: "CONNECTED",
        latencyMs,
        defaultModel: parsed?.defaultModel || OPENROUTER_FREE_MODEL,
        message: `OpenRouter Worker online (${latencyMs}ms)`,
      };
    } catch (err) {
      return {
        ok: false,
        status: "ERROR",
        latencyMs: Date.now() - started,
        message: err?.message || "OpenRouter Worker health check failed.",
      };
    }
  }
}
