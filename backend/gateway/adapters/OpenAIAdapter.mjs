import {
  ProviderGatewayError,
  classifyHttpFailure,
  fetchWithTimeoutAndRetry,
  parseSseStream,
} from "./adapterUtils.mjs";

/**
 * Official OpenAI Adapter:
 * - Supports Responses API (/v1/responses) when enabled by Admin/model config
 * - Supports Chat Completions API (/v1/chat/completions)
 */
export class OpenAIAdapter {
  constructor({ baseUrl = "https://api.openai.com", fetchImpl = fetch } = {}) {
    this.providerId = "chatgpt";
    this.displayName = "ChatGPT (OpenAI)";
    this.baseUrl = baseUrl.replace(/\/+$/, "");
    this.fetchImpl = fetchImpl;
  }

  buildPayload(request, useResponsesApi = false) {
    const systemPrompt = request.systemPrompt?.trim() || "";
    const messages = Array.isArray(request.messages) ? request.messages : [];
    const maxTokens = Math.min(Math.max(Number(request.maxTokens || 4096), 64), 32768);
    const temperature = Number.isFinite(Number(request.temperature)) ? Number(request.temperature) : 0.6;
    const isReasoningModel = /^(o1|o3|o4)/.test(String(request.model || ""));

    if (useResponsesApi) {
      const input = messages.map((m) => {
        const content = [{ type: m.role === "assistant" ? "output_text" : "input_text", text: String(m.content || "") }];
        if (m.role !== "assistant" && m.imageBase64) {
          content.push({
            type: "input_image",
            image_url: `data:${m.imageMimeType || "image/jpeg"};base64,${m.imageBase64}`,
          });
        }
        return { role: m.role === "assistant" ? "assistant" : "user", content };
      });
      const payload = {
        model: request.model,
        instructions: systemPrompt || undefined,
        input,
        max_output_tokens: maxTokens,
        stream: true,
      };
      if (!isReasoningModel) payload.temperature = temperature;
      return {
        endpoint: `${this.baseUrl}/v1/responses`,
        payload,
      };
    }

    const chatMessages = [];
    if (systemPrompt) {
      chatMessages.push({ role: "system", content: systemPrompt });
    }
    for (const m of messages) {
      const role = m.role === "assistant" ? "assistant" : "user";
      if (role === "user" && m.imageBase64) {
        chatMessages.push({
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
        chatMessages.push({ role, content: String(m.content || "") });
      }
    }
    const payload = {
      model: request.model,
      messages: chatMessages,
      max_completion_tokens: maxTokens,
      stream: true,
      stream_options: { include_usage: true },
    };
    if (!isReasoningModel) payload.temperature = temperature;
    return {
      endpoint: `${this.baseUrl}/v1/chat/completions`,
      payload,
    };
  }

  async *streamChat(request, { apiKey, useResponsesApi = false, timeoutMs = 60000, signal = undefined } = {}) {
    if (!apiKey) {
      throw new ProviderGatewayError("OpenAI API key is not configured on backend.", {
        status: 503,
        code: "PROVIDER_KEY_MISSING",
        providerId: this.providerId,
      });
    }
    const { endpoint, payload } = this.buildPayload(request, useResponsesApi);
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

      if (useResponsesApi) {
        if (parsed.type === "response.output_text.delta" && parsed.delta) {
          yield { type: "delta", text: parsed.delta };
        } else if (parsed.type === "response.completed" && parsed.response?.usage) {
          usage = {
            inputTokens: Number(parsed.response.usage.input_tokens || 0),
            outputTokens: Number(parsed.response.usage.output_tokens || 0),
          };
        } else if (parsed.type === "error" || parsed.error) {
          throw new ProviderGatewayError(parsed.error?.message || "OpenAI streaming error", {
            status: 502,
            code: "PROVIDER_STREAM_ERROR",
            providerId: this.providerId,
          });
        }
      } else {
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
    }
    yield { type: "usage", ...usage };
  }

  async testConnection({ apiKey, model = "gpt-4o-mini", useResponsesApi = false, timeoutMs = 15000 } = {}) {
    if (!apiKey) {
      return { ok: false, status: "NOT_CONFIGURED", message: "OPENAI_API_KEY missing on server." };
    }
    const started = Date.now();
    const url = useResponsesApi ? `${this.baseUrl}/v1/responses` : `${this.baseUrl}/v1/models`;
    const init = useResponsesApi
      ? {
          method: "POST",
          headers: { "Content-Type": "application/json", Authorization: `Bearer ${apiKey}` },
          body: JSON.stringify({ model, input: "ping", max_output_tokens: 16 }),
        }
      : {
          method: "GET",
          headers: { Authorization: `Bearer ${apiKey}` },
        };
    try {
      const res = await fetchWithTimeoutAndRetry(this.fetchImpl, url, init, { timeoutMs, maxRetries: 0 });
      const latencyMs = Date.now() - started;
      if (!res.ok) {
        const body = await res.text().catch(() => "");
        const err = classifyHttpFailure(this.providerId, res.status, body, [apiKey]);
        return { ok: false, status: "ERROR", latencyMs, message: err.message };
      }
      return { ok: true, status: "CONNECTED", latencyMs, message: `OpenAI verified (${latencyMs}ms).` };
    } catch (err) {
      return { ok: false, status: "ERROR", latencyMs: Date.now() - started, message: err.message || "Connection failed." };
    }
  }
}
