import {
  ProviderGatewayError,
  classifyHttpFailure,
  fetchWithTimeoutAndRetry,
  parseSseStream,
} from "./adapterUtils.mjs";

export const DEFAULT_GEMINI_BASE_URL = "https://generativelanguage.googleapis.com";
export const DEFAULT_GEMINI_MODEL = "gemini-2.5-flash";

const NON_CHAT_MODEL_RE =
  /(embedding|aqa|imagen|veo|lyria|native-audio|tts|robotics|computer-use|image-generation|-image$)/i;

export function normalizeGeminiModelId(rawName = "") {
  return String(rawName || "")
    .trim()
    .replace(/^models\//i, "");
}

export function isChatCapableGeminiModel(rawModel) {
  if (!rawModel || typeof rawModel !== "object") return false;
  const methods = Array.isArray(rawModel.supportedGenerationMethods)
    ? rawModel.supportedGenerationMethods.map((m) => String(m || ""))
    : [];
  if (!methods.includes("generateContent")) return false;
  const modelId = normalizeGeminiModelId(rawModel.name || rawModel.modelId || "");
  if (!modelId) return false;
  if (NON_CHAT_MODEL_RE.test(modelId)) return false;
  return /^(gemini|gemma)/i.test(modelId);
}

export function describeGeminiModel(rawModel) {
  const modelId = normalizeGeminiModelId(rawModel.name || rawModel.modelId || "");
  const displayName = String(rawModel.displayName || modelId).trim() || modelId;
  const contextWindow = Number(rawModel.inputTokenLimit || 1048576);
  const maxOutputTokens = Number(rawModel.outputTokenLimit || 8192);
  const isPro = /(pro|ultra)/i.test(modelId);
  const isExperimental = /(exp|preview)/i.test(modelId);
  const isReasoning = /(2\.5|3\.|thinking|pro)/i.test(modelId);
  const supportsVision = !/^gemma-/i.test(modelId);

  return {
    id: `gemini:${modelId}`,
    providerId: "gemini",
    modelId,
    displayName,
    description: String(rawModel.description || "").trim(),
    version: String(rawModel.version || "").trim(),
    supportedGenerationMethods: Array.isArray(rawModel.supportedGenerationMethods)
      ? rawModel.supportedGenerationMethods
      : ["generateContent"],
    isEnabled: true,
    isDefault: modelId === DEFAULT_GEMINI_MODEL || modelId === "gemini-flash-latest",
    isFreeTier: false,
    tier: "GEMINI_API_PLAN",
    tierLabel: isPro ? "Gemini API Plan (Pro)" : "Gemini API Key",
    supportsStreaming: true,
    supportsVision,
    supportsCodeTools: true,
    supportsReasoning: isReasoning,
    useResponsesApi: false,
    contextWindow: Number.isFinite(contextWindow) && contextWindow > 0 ? contextWindow : 1048576,
    maxOutputTokens: Number.isFinite(maxOutputTokens) && maxOutputTokens > 0 ? maxOutputTokens : 8192,
    inputCostPer1M: 0,
    outputCostPer1M: 0,
    isExperimental,
    isVerifiedLive: true,
  };
}

export function pickAutoGeminiModel(models = [], mode = "GENERAL_CHAT") {
  const candidates = (Array.isArray(models) ? models : []).filter(
    (m) => m.providerId === "gemini" && m.isEnabled !== false && m.modelId && m.modelId !== "auto",
  );
  if (candidates.length === 0) return DEFAULT_GEMINI_MODEL;

  const preferredOrder =
    mode === "AI_PROGRAMMER"
      ? [
          "gemini-2.5-pro",
          "gemini-2.5-flash",
          "gemini-flash-latest",
          "gemini-2.5-flash-lite",
          "gemini-2.0-flash",
        ]
      : [
          "gemini-2.5-flash",
          "gemini-flash-latest",
          "gemini-2.5-flash-lite",
          "gemini-2.0-flash",
          "gemini-2.5-pro",
        ];

  for (const target of preferredOrder) {
    const match = candidates.find((m) => m.modelId === target);
    if (match) return match.modelId;
  }
  const stable = candidates.find((m) => !/(exp|preview)/i.test(m.modelId));
  return (stable || candidates[0]).modelId;
}

export class GeminiAdapter {
  constructor({ baseUrl = DEFAULT_GEMINI_BASE_URL, fetchImpl = fetch } = {}) {
    this.providerId = "gemini";
    this.displayName = "Google Gemini";
    this.baseUrl = String(baseUrl || DEFAULT_GEMINI_BASE_URL).replace(/\/+$/, "");
    this.fetchImpl = fetchImpl;
  }

  buildHeaders(apiKey = "") {
    const headers = {
      "Content-Type": "application/json",
    };
    const cleanKey = String(apiKey || "").trim();
    if (cleanKey) {
      headers["x-goog-api-key"] = cleanKey;
    }
    return headers;
  }

  buildGeneratePayload(request) {
    const systemPrompt = String(request.systemPrompt || "").trim();
    const rawMessages = Array.isArray(request.messages) ? request.messages : [];
    const contents = [];

    for (const msg of rawMessages) {
      const role = msg.role === "assistant" || msg.role === "model" ? "model" : "user";
      const parts = [];
      const text = String(msg.content || "").trim();
      if (text) {
        parts.push({ text });
      }
      if (role === "user" && msg.imageBase64) {
        parts.push({
          inlineData: {
            mimeType: msg.imageMimeType || "image/jpeg",
            data: String(msg.imageBase64),
          },
        });
      }
      if (parts.length === 0) continue;

      const prev = contents[contents.length - 1];
      if (prev && prev.role === role) {
        prev.parts.push(...parts);
      } else {
        contents.push({ role, parts });
      }
    }

    if (contents.length === 0) {
      contents.push({ role: "user", parts: [{ text: "Hello" }] });
    }

    const maxOutputTokens = Math.min(Math.max(Number(request.maxTokens || 8192), 64), 65536);
    const temperature = Number.isFinite(Number(request.temperature)) ? Number(request.temperature) : 0.65;

    const payload = {
      contents,
      generationConfig: {
        temperature,
        maxOutputTokens,
      },
    };
    if (systemPrompt) {
      payload.systemInstruction = {
        parts: [{ text: systemPrompt }],
      };
    }
    return payload;
  }

  async listModels({ apiKey = "", timeoutMs = 15000 } = {}) {
    const isGoogleDirect = this.baseUrl.includes("generativelanguage.googleapis.com");
    if (isGoogleDirect && !String(apiKey || "").trim()) {
      throw new ProviderGatewayError("GEMINI_API_KEY is not configured on backend.", {
        status: 503,
        code: "PROVIDER_KEY_MISSING",
        providerId: this.providerId,
      });
    }

    const collected = [];
    let pageToken = "";
    let pages = 0;

    do {
      pages += 1;
      const query = new URLSearchParams({ pageSize: "200" });
      if (pageToken) query.set("pageToken", pageToken);

      const url = `${this.baseUrl}/v1beta/models?${query.toString()}`;
      const res = await fetchWithTimeoutAndRetry(
        this.fetchImpl,
        url,
        {
          method: "GET",
          headers: this.buildHeaders(apiKey),
        },
        { timeoutMs, maxRetries: 1 },
      );

      const rawText = await res.text().catch(() => "");
      if (!res.ok) {
        throw classifyHttpFailure(this.providerId, res.status, rawText, [apiKey].filter(Boolean));
      }

      let parsed;
      try {
        parsed = JSON.parse(rawText);
      } catch {
        throw new ProviderGatewayError(
          "Gemini endpoint did not return a valid JSON models list.",
          { status: 502, code: "INVALID_MODELS_LIST", providerId: this.providerId },
        );
      }

      const rawModels = Array.isArray(parsed?.models) ? parsed.models : [];
      for (const rm of rawModels) {
        if (isChatCapableGeminiModel(rm)) {
          collected.push(describeGeminiModel(rm));
        }
      }
      pageToken = String(parsed?.nextPageToken || "").trim();
    } while (pageToken && pages < 4);

    const seen = new Set();
    const deduped = [];
    for (const m of collected) {
      if (!seen.has(m.modelId)) {
        seen.add(m.modelId);
        deduped.push(m);
      }
    }

    const hasDefault = deduped.some((m) => m.isDefault);
    if (!hasDefault && deduped.length > 0) {
      deduped[0].isDefault = true;
    }
    return deduped;
  }

  async *streamChat(request, { apiKey = "", timeoutMs = 60000, signal = undefined } = {}) {
    const isGoogleDirect = this.baseUrl.includes("generativelanguage.googleapis.com");
    if (isGoogleDirect && !String(apiKey || "").trim()) {
      throw new ProviderGatewayError("GEMINI_API_KEY is not configured on backend.", {
        status: 503,
        code: "PROVIDER_KEY_MISSING",
        providerId: this.providerId,
      });
    }

    const requested = normalizeGeminiModelId(request.model || DEFAULT_GEMINI_MODEL);
    const modelId = requested === "auto" || !requested ? request.resolvedModel || DEFAULT_GEMINI_MODEL : requested;
    const endpoint = `${this.baseUrl}/v1beta/models/${encodeURIComponent(modelId)}:streamGenerateContent?alt=sse`;
    const payload = this.buildGeneratePayload(request);

    const res = await fetchWithTimeoutAndRetry(
      this.fetchImpl,
      endpoint,
      {
        method: "POST",
        headers: this.buildHeaders(apiKey),
        body: JSON.stringify(payload),
      },
      { timeoutMs, maxRetries: 1, signal },
    );

    if (!res.ok) {
      const errText = await res.text().catch(() => "");
      throw classifyHttpFailure(this.providerId, res.status, errText, [apiKey].filter(Boolean));
    }

    const contentType = String(res.headers?.get("content-type") || "").toLowerCase();
    let usage = { inputTokens: 0, outputTokens: 0 };
    let emittedModel = false;

    if (contentType.includes("text/event-stream") || res.body) {
      let sawSseEvent = false;
      for await (const evt of parseSseStream(res.body)) {
        sawSseEvent = true;
        if (evt.data === "[DONE]") break;
        let parsed;
        try {
          parsed = JSON.parse(evt.data);
        } catch {
          continue;
        }
        if (parsed?.error) {
          throw new ProviderGatewayError(parsed.error.message || "Gemini streaming error.", {
            status: parsed.error.code || 502,
            code: "PROVIDER_STREAM_ERROR",
            providerId: this.providerId,
          });
        }
        if (!emittedModel && parsed?.modelVersion) {
          emittedModel = true;
          yield { type: "meta_routed", routedModel: normalizeGeminiModelId(parsed.modelVersion) };
        }
        const parts = parsed?.candidates?.[0]?.content?.parts;
        if (Array.isArray(parts)) {
          for (const part of parts) {
            if (typeof part?.text === "string" && part.text.length > 0) {
              if (part.thought === true) {
                yield { type: "reasoning", text: part.text };
              } else {
                yield { type: "delta", text: part.text };
              }
            }
          }
        }
        if (parsed?.usageMetadata) {
          usage = {
            inputTokens: Number(parsed.usageMetadata.promptTokenCount || 0),
            outputTokens: Number(parsed.usageMetadata.candidatesTokenCount || 0),
          };
        }
      }
      if (!sawSseEvent) {
        throw new ProviderGatewayError("Empty response stream from Gemini.", {
          status: 502,
          code: "EMPTY_GEMINI_RESPONSE",
          providerId: this.providerId,
        });
      }
      yield { type: "usage", ...usage };
      return;
    }

    const json = await res.json();
    if (json?.modelVersion) {
      yield { type: "meta_routed", routedModel: normalizeGeminiModelId(json.modelVersion) };
    }
    const parts = json?.candidates?.[0]?.content?.parts || [];
    for (const part of parts) {
      if (typeof part?.text === "string" && part.text.length > 0) {
        yield { type: part.thought ? "reasoning" : "delta", text: part.text };
      }
    }
    if (json?.usageMetadata) {
      usage = {
        inputTokens: Number(json.usageMetadata.promptTokenCount || 0),
        outputTokens: Number(json.usageMetadata.candidatesTokenCount || 0),
      };
    }
    yield { type: "usage", ...usage };
  }

  async testConnection({ apiKey = "", model = DEFAULT_GEMINI_MODEL, timeoutMs = 15000 } = {}) {
    const started = Date.now();
    try {
      const models = await this.listModels({ apiKey, timeoutMs });
      const latencyMs = Date.now() - started;
      const defaultModel = pickAutoGeminiModel(models);
      return {
        ok: true,
        status: "CONNECTED",
        latencyMs,
        defaultModel: model === "auto" ? defaultModel : normalizeGeminiModelId(model) || defaultModel,
        discoveredModels: models,
        discoveredModelsCount: models.length,
        message: `Google Gemini verified (${models.length} models discovered in ${latencyMs}ms).`,
      };
    } catch (err) {
      return {
        ok: false,
        status: err?.code === "PROVIDER_KEY_MISSING" ? "NOT_CONFIGURED" : "ERROR",
        latencyMs: Date.now() - started,
        discoveredModels: [],
        discoveredModelsCount: 0,
        message: err?.message || "Gemini connection failed.",
      };
    }
  }
}
