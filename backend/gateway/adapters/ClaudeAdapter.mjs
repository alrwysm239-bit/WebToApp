import {
  ProviderGatewayError,
  classifyHttpFailure,
  fetchWithTimeoutAndRetry,
  parseSseStream,
} from "./adapterUtils.mjs";

/**
 * Official Anthropic Claude Messages API Adapter (/v1/messages)
 */
export class ClaudeAdapter {
  constructor({ baseUrl = "https://api.anthropic.com", anthropicVersion = "2023-06-01", fetchImpl = fetch } = {}) {
    this.providerId = "claude";
    this.displayName = "Claude (Anthropic)";
    this.baseUrl = baseUrl.replace(/\/+$/, "");
    this.anthropicVersion = anthropicVersion;
    this.fetchImpl = fetchImpl;
  }

  buildPayload(request) {
    const rawMessages = Array.isArray(request.messages) ? request.messages : [];
    const normalized = [];
    for (const m of rawMessages) {
      const role = m.role === "assistant" ? "assistant" : "user";
      const contentBlocks = [];
      if (role === "user" && m.imageBase64) {
        contentBlocks.push({
          type: "image",
          source: {
            type: "base64",
            media_type: m.imageMimeType || "image/jpeg",
            data: m.imageBase64,
          },
        });
      }
      const text = String(m.content || "").trim() || "(attachment)";
      contentBlocks.push({ type: "text", text });

      const last = normalized[normalized.length - 1];
      if (last && last.role === role) {
        last.content.push(...contentBlocks);
      } else {
        normalized.push({ role, content: contentBlocks });
      }
    }
    if (normalized.length === 0 || normalized[0].role !== "user") {
      normalized.unshift({ role: "user", content: [{ type: "text", text: "Hello" }] });
    }

    const payload = {
      model: request.model,
      max_tokens: Math.min(Math.max(Number(request.maxTokens || 4096), 64), 16384),
      messages: normalized,
      stream: true,
    };
    if (request.systemPrompt?.trim()) {
      payload.system = request.systemPrompt.trim();
    }
    if (Number.isFinite(Number(request.temperature))) {
      payload.temperature = Math.min(Math.max(Number(request.temperature), 0), 1);
    }
    return {
      endpoint: `${this.baseUrl}/v1/messages`,
      payload,
    };
  }

  async *streamChat(request, { apiKey, timeoutMs = 60000, signal = undefined } = {}) {
    if (!apiKey) {
      throw new ProviderGatewayError("Anthropic API key is not configured on backend.", {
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
          "x-api-key": apiKey,
          "anthropic-version": this.anthropicVersion,
        },
        body: JSON.stringify(payload),
      },
      { timeoutMs, maxRetries: 1, signal },
    );

    if (!res.ok) {
      const errText = await res.text().catch(() => "");
      throw classifyHttpFailure(this.providerId, res.status, errText, [apiKey]);
    }

    let inputTokens = 0;
    let outputTokens = 0;

    for await (const evt of parseSseStream(res.body)) {
      if (evt.data === "[DONE]") break;
      let parsed;
      try {
        parsed = JSON.parse(evt.data);
      } catch {
        continue;
      }
      if (parsed.type === "message_start" && parsed.message?.usage) {
        inputTokens = Number(parsed.message.usage.input_tokens || 0);
      } else if (parsed.type === "content_block_delta" && parsed.delta?.type === "text_delta" && parsed.delta.text) {
        yield { type: "delta", text: parsed.delta.text };
      } else if (parsed.type === "message_delta" && parsed.usage) {
        outputTokens = Number(parsed.usage.output_tokens || outputTokens);
      } else if (parsed.type === "error") {
        throw new ProviderGatewayError(parsed.error?.message || "Anthropic streaming error", {
          status: 502,
          code: "PROVIDER_STREAM_ERROR",
          providerId: this.providerId,
        });
      }
    }
    yield { type: "usage", inputTokens, outputTokens };
  }

  async testConnection({ apiKey, model = "claude-3-5-haiku-latest", timeoutMs = 15000 } = {}) {
    if (!apiKey) {
      return { ok: false, status: "NOT_CONFIGURED", message: "ANTHROPIC_API_KEY missing on server." };
    }
    const started = Date.now();
    try {
      const res = await fetchWithTimeoutAndRetry(
        this.fetchImpl,
        `${this.baseUrl}/v1/messages`,
        {
          method: "POST",
          headers: {
            "Content-Type": "application/json",
            "x-api-key": apiKey,
            "anthropic-version": this.anthropicVersion,
          },
          body: JSON.stringify({
            model,
            max_tokens: 16,
            messages: [{ role: "user", content: "ping" }],
          }),
        },
        { timeoutMs, maxRetries: 0 },
      );
      const latencyMs = Date.now() - started;
      if (!res.ok) {
        const body = await res.text().catch(() => "");
        const err = classifyHttpFailure(this.providerId, res.status, body, [apiKey]);
        return { ok: false, status: "ERROR", latencyMs, message: err.message };
      }
      return { ok: true, status: "CONNECTED", latencyMs, message: `Anthropic Claude verified (${latencyMs}ms).` };
    } catch (err) {
      return { ok: false, status: "ERROR", latencyMs: Date.now() - started, message: err.message || "Connection failed." };
    }
  }
}
