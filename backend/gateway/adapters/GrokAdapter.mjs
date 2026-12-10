import {
  ProviderGatewayError,
  classifyHttpFailure,
  fetchWithTimeoutAndRetry,
  parseSseStream,
} from "./adapterUtils.mjs";

/**
 * Official xAI Grok API Adapter (/v1/chat/completions & /v1/responses)
 */
export class GrokAdapter {
  constructor({ baseUrl = "https://api.x.ai", fetchImpl = fetch } = {}) {
    this.providerId = "grok";
    this.displayName = "Grok (xAI)";
    this.baseUrl = baseUrl.replace(/\/+$/, "");
    this.fetchImpl = fetchImpl;
  }

  buildPayload(request) {
    const messages = [];
    if (request.systemPrompt?.trim()) {
      messages.push({ role: "system", content: request.systemPrompt.trim() });
    }
    for (const m of request.messages || []) {
      const role = m.role === "assistant" ? "assistant" : "user";
      if (role === "user" && m.imageBase64) {
        messages.push({
          role: "user",
          content: [
            { type: "text", text: String(m.content || "") },
            {
              type: "image_url",
              image_url: { url: `data:${m.imageMimeType || "image/jpeg"};base64,${m.imageBase64}` },
            },
          ],
        });
      } else {
        messages.push({ role, content: String(m.content || "") });
      }
    }
    return {
      endpoint: `${this.baseUrl}/v1/chat/completions`,
      payload: {
        model: request.model,
        messages,
        max_tokens: Math.min(Math.max(Number(request.maxTokens || 4096), 64), 16384),
        temperature: Number.isFinite(Number(request.temperature)) ? Number(request.temperature) : 0.6,
        stream: true,
        stream_options: { include_usage: true },
      },
    };
  }

  async *streamChat(request, { apiKey, timeoutMs = 60000, signal = undefined } = {}) {
    if (!apiKey) {
      throw new ProviderGatewayError("xAI Grok API key is not configured on backend.", {
        status: 503,
        code: "PROVIDER_KEY_MISSING",
        providerId: this.providerId,
      });
    }
    const { endpoint, payload } = this.buildPayload(request);
    const res = await fetchWithTimeoutAndRetry(
      this.fetchImpl,
      endpoint,
      {
        method: "POST",
        headers: {
          "Content-Type": "application/json",
          Authorization: `Bearer ${apiKey}`,
        },
        body: JSON.stringify(payload),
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

  async testConnection({ apiKey, timeoutMs = 15000 } = {}) {
    if (!apiKey) {
      return { ok: false, status: "NOT_CONFIGURED", message: "XAI_API_KEY missing on server." };
    }
    const started = Date.now();
    try {
      const res = await fetchWithTimeoutAndRetry(
        this.fetchImpl,
        `${this.baseUrl}/v1/models`,
        {
          method: "GET",
          headers: { Authorization: `Bearer ${apiKey}` },
        },
        { timeoutMs, maxRetries: 0 },
      );
      const latencyMs = Date.now() - started;
      if (!res.ok) {
        const body = await res.text().catch(() => "");
        const err = classifyHttpFailure(this.providerId, res.status, body, [apiKey]);
        return { ok: false, status: "ERROR", latencyMs, message: err.message };
      }
      return { ok: true, status: "CONNECTED", latencyMs, message: `xAI Grok verified (${latencyMs}ms).` };
    } catch (err) {
      return { ok: false, status: "ERROR", latencyMs: Date.now() - started, message: err.message || "Connection failed." };
    }
  }
}
