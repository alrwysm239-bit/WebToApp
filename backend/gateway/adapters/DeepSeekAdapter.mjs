import {
  ProviderGatewayError,
  classifyHttpFailure,
  fetchWithTimeoutAndRetry,
  parseSseStream,
} from "./adapterUtils.mjs";

/**
 * Official DeepSeek API Adapter (/chat/completions)
 * Supports deepseek-chat and deepseek-reasoner (reasoning_content + content).
 */
export class DeepSeekAdapter {
  constructor({ baseUrl = "https://api.deepseek.com", fetchImpl = fetch } = {}) {
    this.providerId = "deepseek";
    this.displayName = "DeepSeek";
    this.baseUrl = baseUrl.replace(/\/+$/, "");
    this.fetchImpl = fetchImpl;
  }

  buildPayload(request) {
    const messages = [];
    if (request.systemPrompt?.trim()) {
      messages.push({ role: "system", content: request.systemPrompt.trim() });
    }
    for (const m of request.messages || []) {
      messages.push({
        role: m.role === "assistant" ? "assistant" : "user",
        content: String(m.content || ""),
      });
    }
    const isReasoner = String(request.model || "").includes("reasoner");
    const payload = {
      model: request.model,
      messages,
      max_tokens: Math.min(Math.max(Number(request.maxTokens || 4096), 64), 8192),
      stream: true,
      stream_options: { include_usage: true },
    };
    if (!isReasoner && Number.isFinite(Number(request.temperature))) {
      payload.temperature = Math.min(Math.max(Number(request.temperature), 0), 2);
    }
    return {
      endpoint: `${this.baseUrl}/chat/completions`,
      payload,
    };
  }

  async *streamChat(request, { apiKey, timeoutMs = 60000, signal = undefined } = {}) {
    if (!apiKey) {
      throw new ProviderGatewayError("DeepSeek API key is not configured on backend.", {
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
      const choiceDelta = parsed?.choices?.[0]?.delta;
      if (choiceDelta?.reasoning_content) {
        yield { type: "reasoning", text: choiceDelta.reasoning_content };
      }
      if (typeof choiceDelta?.content === "string" && choiceDelta.content.length > 0) {
        yield { type: "delta", text: choiceDelta.content };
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
      return { ok: false, status: "NOT_CONFIGURED", message: "DEEPSEEK_API_KEY missing on server." };
    }
    const started = Date.now();
    try {
      const res = await fetchWithTimeoutAndRetry(
        this.fetchImpl,
        `${this.baseUrl}/models`,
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
      return { ok: true, status: "CONNECTED", latencyMs, message: `DeepSeek verified (${latencyMs}ms).` };
    } catch (err) {
      return { ok: false, status: "ERROR", latencyMs: Date.now() - started, message: err.message || "Connection failed." };
    }
  }
}
