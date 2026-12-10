import { OpenAIAdapter } from "./adapters/OpenAIAdapter.mjs";
import { ClaudeAdapter } from "./adapters/ClaudeAdapter.mjs";
import { DeepSeekAdapter } from "./adapters/DeepSeekAdapter.mjs";
import { GrokAdapter } from "./adapters/GrokAdapter.mjs";
import {
  DEFAULT_GEMINI_BASE_URL,
  DEFAULT_GEMINI_MODEL,
  GeminiAdapter,
  normalizeGeminiModelId,
  pickAutoGeminiModel,
} from "./adapters/GeminiAdapter.mjs";
import {
  DEFAULT_OPENROUTER_WORKER_URL,
  OPENROUTER_FREE_MODEL,
  OpenRouterAdapter,
  isAllowedFreeOpenRouterModel,
} from "./adapters/OpenRouterAdapter.mjs";
import { ProviderGatewayError, maskApiKey, sanitizeSecretError } from "./adapters/adapterUtils.mjs";
import { verifyFirebaseIdToken } from "./firebaseAuthVerifier.mjs";

const SENSITIVE_FILE_PATTERNS = [
  /(^|\/)\.env(\.|$)/i,
  /\.jks$/i,
  /\.keystore$/i,
  /google-services\.json$/i,
  /\.pem$/i,
  /\.key$/i,
  /id_rsa/i,
  /secrets?\.(json|ya?ml|properties|xml)$/i,
];

export function isForbiddenProjectFilePath(path = "") {
  const clean = String(path || "").trim();
  return SENSITIVE_FILE_PATTERNS.some((re) => re.test(clean));
}

export function createDefaultCatalog() {
  const now = Date.now();
  return {
    providers: [
      {
        id: "openrouter",
        displayName: "OpenRouter Free",
        vendorName: "OpenRouter",
        baseUrl: DEFAULT_OPENROUTER_WORKER_URL,
        isEnabled: true,
        useResponsesApi: false,
        connectionStatus: "UNTESTED",
        isFreeRoute: true,
        lastTestedAt: null,
        lastError: "",
        priorityOrder: 1,
        updatedAt: now,
      },
      {
        id: "gemini",
        displayName: "Google Gemini",
        vendorName: "Google",
        baseUrl: "https://generativelanguage.googleapis.com",
        isEnabled: true,
        useResponsesApi: false,
        connectionStatus: "CONNECTED",
        isFreeRoute: false,
        lastTestedAt: now,
        lastError: "",
        priorityOrder: 2,
        updatedAt: now,
      },
      {
        id: "chatgpt",
        displayName: "ChatGPT (OpenAI)",
        vendorName: "OpenAI",
        baseUrl: "https://api.openai.com",
        isEnabled: false,
        useResponsesApi: true,
        connectionStatus: "NOT_CONFIGURED",
        isFreeRoute: false,
        lastTestedAt: null,
        lastError: "",
        priorityOrder: 3,
        updatedAt: now,
      },
      {
        id: "claude",
        displayName: "Claude (Anthropic)",
        vendorName: "Anthropic",
        baseUrl: "https://api.anthropic.com",
        isEnabled: false,
        useResponsesApi: false,
        connectionStatus: "NOT_CONFIGURED",
        isFreeRoute: false,
        lastTestedAt: null,
        lastError: "",
        priorityOrder: 4,
        updatedAt: now,
      },
      {
        id: "deepseek",
        displayName: "DeepSeek",
        vendorName: "DeepSeek",
        baseUrl: "https://api.deepseek.com",
        isEnabled: false,
        useResponsesApi: false,
        connectionStatus: "NOT_CONFIGURED",
        isFreeRoute: false,
        lastTestedAt: null,
        lastError: "",
        priorityOrder: 5,
        updatedAt: now,
      },
      {
        id: "grok",
        displayName: "Grok (xAI)",
        vendorName: "xAI",
        baseUrl: "https://api.x.ai",
        isEnabled: false,
        useResponsesApi: false,
        connectionStatus: "NOT_CONFIGURED",
        isFreeRoute: false,
        lastTestedAt: null,
        lastError: "",
        priorityOrder: 6,
        updatedAt: now,
      },
      {
        id: "groq",
        displayName: "Groq",
        vendorName: "Groq",
        baseUrl: "https://api.groq.com/openai/v1",
        isEnabled: false,
        useResponsesApi: false,
        connectionStatus: "NOT_CONFIGURED",
        isFreeRoute: false,
        lastTestedAt: null,
        lastError: "",
        priorityOrder: 7,
        updatedAt: now,
      },
      {
        id: "llama",
        displayName: "Llama Models",
        vendorName: "Meta / Gateway",
        baseUrl: DEFAULT_OPENROUTER_WORKER_URL,
        isEnabled: false,
        useResponsesApi: false,
        connectionStatus: "NOT_CONFIGURED",
        isFreeRoute: false,
        lastTestedAt: null,
        lastError: "",
        priorityOrder: 8,
        updatedAt: now,
      },
      {
        id: "qwen",
        displayName: "Qwen Models",
        vendorName: "Alibaba / Gateway",
        baseUrl: DEFAULT_OPENROUTER_WORKER_URL,
        isEnabled: false,
        useResponsesApi: false,
        connectionStatus: "NOT_CONFIGURED",
        isFreeRoute: false,
        lastTestedAt: null,
        lastError: "",
        priorityOrder: 9,
        updatedAt: now,
      },
      {
        id: "mistral",
        displayName: "Mistral Models",
        vendorName: "Mistral AI",
        baseUrl: "https://api.mistral.ai/v1",
        isEnabled: false,
        useResponsesApi: false,
        connectionStatus: "NOT_CONFIGURED",
        isFreeRoute: false,
        lastTestedAt: null,
        lastError: "",
        priorityOrder: 10,
        updatedAt: now,
      },
    ],
    models: [
      {
        id: "openrouter:openrouter/free",
        providerId: "openrouter",
        modelId: OPENROUTER_FREE_MODEL,
        displayName: "OpenRouter Free (Auto Free Router)",
        isEnabled: true,
        isDefault: true,
        isFreeTier: true,
        supportsStreaming: false,
        supportsVision: false,
        supportsCodeTools: true,
        supportsReasoning: true,
        useResponsesApi: false,
        contextWindow: 128000,
        maxOutputTokens: 8192,
        inputCostPer1M: 0.0,
        outputCostPer1M: 0.0,
      },
      {
        id: "gemini:gemini-3.8-flash",
        providerId: "gemini",
        modelId: "gemini-3.8-flash",
        displayName: "Gemini 3.8 Flash",
        isEnabled: true,
        isDefault: false,
        isFreeTier: false,
        supportsStreaming: true,
        supportsVision: true,
        supportsCodeTools: true,
        supportsReasoning: true,
        useResponsesApi: false,
        contextWindow: 2097152,
        maxOutputTokens: 8192,
        inputCostPer1M: 0.0,
        outputCostPer1M: 0.0,
      },
      {
        id: "gemini:gemini-3.5-flash",
        providerId: "gemini",
        modelId: "gemini-3.5-flash",
        displayName: "Gemini 3.5 Flash",
        isEnabled: true,
        isDefault: true,
        isFreeTier: false,
        supportsStreaming: true,
        supportsVision: true,
        supportsCodeTools: true,
        supportsReasoning: true,
        useResponsesApi: false,
        contextWindow: 1048576,
        maxOutputTokens: 8192,
        inputCostPer1M: 0.0,
        outputCostPer1M: 0.0,
      },
      {
        id: "gemini:gemini-3.5-flash-lite",
        providerId: "gemini",
        modelId: "gemini-3.5-flash-lite",
        displayName: "Gemini 3.5 Flash-Lite",
        isEnabled: true,
        isDefault: false,
        isFreeTier: false,
        supportsStreaming: true,
        supportsVision: true,
        supportsCodeTools: true,
        supportsReasoning: false,
        useResponsesApi: false,
        contextWindow: 1048576,
        maxOutputTokens: 8192,
        inputCostPer1M: 0.0,
        outputCostPer1M: 0.0,
      },
      {
        id: "gemini:gemini-3.1-flash-lite",
        providerId: "gemini",
        modelId: "gemini-3.1-flash-lite",
        displayName: "Gemini 3.1 Flash-Lite",
        isEnabled: true,
        isDefault: false,
        isFreeTier: false,
        supportsStreaming: true,
        supportsVision: true,
        supportsCodeTools: true,
        supportsReasoning: false,
        useResponsesApi: false,
        contextWindow: 1048576,
        maxOutputTokens: 8192,
        inputCostPer1M: 0.0,
        outputCostPer1M: 0.0,
      },
      {
        id: "gemini:gemini-3.1-pro-preview",
        providerId: "gemini",
        modelId: "gemini-3.1-pro-preview",
        displayName: "Gemini 3.1 Pro Preview",
        isEnabled: true,
        isDefault: false,
        isFreeTier: false,
        supportsStreaming: true,
        supportsVision: true,
        supportsCodeTools: true,
        supportsReasoning: true,
        useResponsesApi: false,
        contextWindow: 2097152,
        maxOutputTokens: 8192,
        inputCostPer1M: 0.0,
        outputCostPer1M: 0.0,
      },
      {
        id: "gemini:gemini-2.5-flash",
        providerId: "gemini",
        modelId: "gemini-2.5-flash",
        displayName: "Gemini 2.5 Flash",
        isEnabled: true,
        isDefault: false,
        isFreeTier: false,
        supportsStreaming: true,
        supportsVision: true,
        supportsCodeTools: true,
        supportsReasoning: true,
        useResponsesApi: false,
        contextWindow: 1048576,
        maxOutputTokens: 8192,
        inputCostPer1M: 0.0,
        outputCostPer1M: 0.0,
      },
      {
        id: "gemini:gemini-2.5-pro",
        providerId: "gemini",
        modelId: "gemini-2.5-pro",
        displayName: "Gemini 2.5 Pro",
        isEnabled: true,
        isDefault: false,
        isFreeTier: false,
        supportsStreaming: true,
        supportsVision: true,
        supportsCodeTools: true,
        supportsReasoning: true,
        useResponsesApi: false,
        contextWindow: 2097152,
        maxOutputTokens: 8192,
        inputCostPer1M: 0.0,
        outputCostPer1M: 0.0,
      },
      {
        id: "chatgpt:gpt-4.1",
        providerId: "chatgpt",
        modelId: "gpt-4.1",
        displayName: "GPT-4.1",
        isEnabled: true,
        isDefault: false,
        supportsStreaming: true,
        supportsVision: true,
        supportsCodeTools: true,
        supportsReasoning: false,
        useResponsesApi: true,
        contextWindow: 1000000,
        maxOutputTokens: 16384,
        inputCostPer1M: 2.0,
        outputCostPer1M: 8.0,
      },
      {
        id: "chatgpt:gpt-4o-mini",
        providerId: "chatgpt",
        modelId: "gpt-4o-mini",
        displayName: "GPT-4o mini",
        isEnabled: true,
        isDefault: true,
        supportsStreaming: true,
        supportsVision: true,
        supportsCodeTools: true,
        supportsReasoning: false,
        useResponsesApi: true,
        contextWindow: 128000,
        maxOutputTokens: 16384,
        inputCostPer1M: 0.15,
        outputCostPer1M: 0.6,
      },
      {
        id: "chatgpt:o4-mini",
        providerId: "chatgpt",
        modelId: "o4-mini",
        displayName: "o4-mini (Reasoning)",
        isEnabled: true,
        isDefault: false,
        supportsStreaming: true,
        supportsVision: true,
        supportsCodeTools: true,
        supportsReasoning: true,
        useResponsesApi: true,
        contextWindow: 200000,
        maxOutputTokens: 16384,
        inputCostPer1M: 1.1,
        outputCostPer1M: 4.4,
      },
      {
        id: "claude:claude-sonnet-4-20250514",
        providerId: "claude",
        modelId: "claude-sonnet-4-20250514",
        displayName: "Claude Sonnet 4",
        isEnabled: true,
        isDefault: true,
        supportsStreaming: true,
        supportsVision: true,
        supportsCodeTools: true,
        supportsReasoning: true,
        useResponsesApi: false,
        contextWindow: 200000,
        maxOutputTokens: 8192,
        inputCostPer1M: 3.0,
        outputCostPer1M: 15.0,
      },
      {
        id: "claude:claude-3-5-haiku-latest",
        providerId: "claude",
        modelId: "claude-3-5-haiku-latest",
        displayName: "Claude 3.5 Haiku",
        isEnabled: true,
        isDefault: false,
        supportsStreaming: true,
        supportsVision: true,
        supportsCodeTools: true,
        supportsReasoning: false,
        useResponsesApi: false,
        contextWindow: 200000,
        maxOutputTokens: 8192,
        inputCostPer1M: 0.8,
        outputCostPer1M: 4.0,
      },
      {
        id: "deepseek:deepseek-chat",
        providerId: "deepseek",
        modelId: "deepseek-chat",
        displayName: "DeepSeek Chat (V3)",
        isEnabled: true,
        isDefault: true,
        supportsStreaming: true,
        supportsVision: false,
        supportsCodeTools: true,
        supportsReasoning: false,
        useResponsesApi: false,
        contextWindow: 64000,
        maxOutputTokens: 8192,
        inputCostPer1M: 0.27,
        outputCostPer1M: 1.1,
      },
      {
        id: "deepseek:deepseek-reasoner",
        providerId: "deepseek",
        modelId: "deepseek-reasoner",
        displayName: "DeepSeek Reasoner (R1)",
        isEnabled: true,
        isDefault: false,
        supportsStreaming: true,
        supportsVision: false,
        supportsCodeTools: true,
        supportsReasoning: true,
        useResponsesApi: false,
        contextWindow: 64000,
        maxOutputTokens: 8192,
        inputCostPer1M: 0.55,
        outputCostPer1M: 2.19,
      },
      {
        id: "grok:grok-3",
        providerId: "grok",
        modelId: "grok-3",
        displayName: "Grok 3",
        isEnabled: true,
        isDefault: true,
        supportsStreaming: true,
        supportsVision: true,
        supportsCodeTools: true,
        supportsReasoning: false,
        useResponsesApi: false,
        contextWindow: 131072,
        maxOutputTokens: 8192,
        inputCostPer1M: 3.0,
        outputCostPer1M: 15.0,
      },
      {
        id: "grok:grok-3-mini",
        providerId: "grok",
        modelId: "grok-3-mini",
        displayName: "Grok 3 Mini",
        isEnabled: true,
        isDefault: false,
        supportsStreaming: true,
        supportsVision: false,
        supportsCodeTools: true,
        supportsReasoning: true,
        useResponsesApi: false,
        contextWindow: 131072,
        maxOutputTokens: 8192,
        inputCostPer1M: 0.3,
        outputCostPer1M: 0.5,
      },
    ],
    settings: {
      multiModelEnabled: true,
      emergencyStop: false,
      defaultProviderId: "openrouter",
      defaultModelId: OPENROUTER_FREE_MODEL,
      dailyUserMessageLimit: 50,
      monthlyUserMessageLimit: 500,
      dailyUserTokenLimit: 250000,
      monthlyUserTokenLimit: 3000000,
      globalDailyTokenLimit: 5000000,
      quotaWarningPercent: 80,
      rateLimitPerMinute: 15,
      minRequestCooldownMs: 2000,
      maxPayloadBytes: 4 * 1024 * 1024,
    },
  };
}

export class AIProviderGateway {
  constructor(options = {}) {
    this.env = options.env || {};
    this.fetchImpl = options.fetchImpl || fetch;
    this.tokenVerifier = options.tokenVerifier || null;
    this.projectId = options.projectId || this.env.FIREBASE_PROJECT_ID || "gen-lang-client-0836729242";
    this.adminMasterEmail = String(options.adminMasterEmail || this.env.ADMIN_MASTER_EMAIL || "alrwysm239@gmail.com").toLowerCase();
    this.timeoutMs = Number(options.timeoutMs || this.env.AI_REQUEST_TIMEOUT_MS || 60000);
    this.openRouterWorkerUrl = String(options.openRouterWorkerUrl || this.env.OPENROUTER_WORKER_URL || DEFAULT_OPENROUTER_WORKER_URL).trim();

    this.geminiBaseUrl = String(options.geminiBaseUrl || this.env.GEMINI_BASE_URL || DEFAULT_GEMINI_BASE_URL).trim();

    this.adapters = options.adapters || {
      openrouter: new OpenRouterAdapter({ workerUrl: this.openRouterWorkerUrl, fetchImpl: this.fetchImpl }),
      gemini: new GeminiAdapter({ baseUrl: this.geminiBaseUrl, fetchImpl: this.fetchImpl }),
      chatgpt: new OpenAIAdapter({ baseUrl: this.env.OPENAI_BASE_URL || "https://api.openai.com", fetchImpl: this.fetchImpl }),
      claude: new ClaudeAdapter({ baseUrl: this.env.ANTHROPIC_BASE_URL || "https://api.anthropic.com", fetchImpl: this.fetchImpl }),
      deepseek: new DeepSeekAdapter({ baseUrl: this.env.DEEPSEEK_BASE_URL || "https://api.deepseek.com", fetchImpl: this.fetchImpl }),
      grok: new GrokAdapter({ baseUrl: this.env.XAI_BASE_URL || "https://api.x.ai", fetchImpl: this.fetchImpl }),
    };

    const seed = createDefaultCatalog();
    this.providers = new Map(seed.providers.map((p) => [p.id, { ...p }]));
    this.models = [...seed.models];
    this.settings = {
      ...seed.settings,
      dailyUserMessageLimit: Number(this.env.DAILY_USER_MESSAGE_LIMIT || seed.settings.dailyUserMessageLimit),
      monthlyUserMessageLimit: Number(this.env.MONTHLY_USER_MESSAGE_LIMIT || seed.settings.monthlyUserMessageLimit),
      dailyUserTokenLimit: Number(this.env.DAILY_USER_TOKEN_LIMIT || seed.settings.dailyUserTokenLimit),
      monthlyUserTokenLimit: Number(this.env.MONTHLY_USER_TOKEN_LIMIT || seed.settings.monthlyUserTokenLimit),
      globalDailyTokenLimit: Number(this.env.GLOBAL_DAILY_TOKEN_LIMIT || seed.settings.globalDailyTokenLimit),
      rateLimitPerMinute: Number(this.env.RATE_LIMIT_PER_MINUTE || seed.settings.rateLimitPerMinute),
      minRequestCooldownMs: this.env.MIN_REQUEST_COOLDOWN_MS !== undefined
        ? Number(this.env.MIN_REQUEST_COOLDOWN_MS)
        : seed.settings.minRequestCooldownMs,
    };

    // Server-side secret keys (from env or write-only admin update)
    this.apiKeys = {
      openrouter: String(this.env.OPENROUTER_API_KEY || "").trim(),
      gemini: String(this.env.GEMINI_API_KEY || "").trim(),
      chatgpt: String(this.env.OPENAI_API_KEY || "").trim(),
      claude: String(this.env.ANTHROPIC_API_KEY || "").trim(),
      deepseek: String(this.env.DEEPSEEK_API_KEY || "").trim(),
      grok: String(this.env.XAI_API_KEY || "").trim(),
      groq: String(this.env.GROQ_API_KEY || "").trim(),
      llama: String(this.env.LLAMA_API_KEY || "").trim(),
      qwen: String(this.env.QWEN_API_KEY || "").trim(),
      mistral: String(this.env.MISTRAL_API_KEY || "").trim(),
    };
    this.syncProviderKeyStates();

    // Runtime rate limit, model discovery cache & usage tracking stores (scoped strictly by verified uid)
    this.rateWindows = new Map();
    this.lastRequestTimestamps = new Map();
    this.usageLogs = [];
    this.lastDiscoveryAt = { openrouter: 0, gemini: 0 };
  }

  syncProviderKeyStates() {
    for (const [id, p] of this.providers.entries()) {
      if (id === "openrouter") {
        // Free Cloudflare Worker route manages its own server secret; leave existing tested state or UNTESTED
        p.isEnabled = p.isEnabled !== false;
        if (p.connectionStatus === "NOT_CONFIGURED") {
          p.connectionStatus = "UNTESTED";
        }
        continue;
      }
      const isGeminiCustomProxy =
        id === "gemini" && this.geminiBaseUrl && !this.geminiBaseUrl.includes("generativelanguage.googleapis.com");
      const hasKey = Boolean(this.apiKeys[id]) || isGeminiCustomProxy;
      if (!hasKey) {
        p.connectionStatus = "NOT_CONFIGURED";
        p.isEnabled = false;
      } else {
        p.isEnabled = true;
        if (p.connectionStatus === "NOT_CONFIGURED") {
          p.connectionStatus = "UNTESTED";
        }
      }
    }
  }

  allKnownSecrets() {
    return Object.values(this.apiKeys).filter(Boolean);
  }

  isAdminUser(user) {
    return Boolean(user && user.emailVerified && user.email === this.adminMasterEmail);
  }

  async authenticate(request) {
    const authHeader = request.headers.get("authorization") || request.headers.get("Authorization") || "";
    if (!authHeader.startsWith("Bearer ")) {
      throw new ProviderGatewayError("Authentication required. Sign in with Google to use WebForge AI.", {
        status: 401,
        code: "AUTH_REQUIRED",
      });
    }
    const token = authHeader.slice(7).trim();
    try {
      return await verifyFirebaseIdToken(token, {
        projectId: this.projectId,
        fetchImpl: this.fetchImpl,
        customVerifier: this.tokenVerifier,
      });
    } catch (err) {
      throw new ProviderGatewayError(err.message || "Invalid Firebase Auth token.", {
        status: 401,
        code: "AUTH_INVALID",
      });
    }
  }

  enforceRateLimit(uid) {
    const now = Date.now();
    const lastTs = this.lastRequestTimestamps.get(uid) || 0;
    const minCooldown = Number(this.settings.minRequestCooldownMs || 0);
    if (minCooldown > 0 && now - lastTs < minCooldown) {
      throw new ProviderGatewayError("Please wait a moment before sending another request.", {
        status: 429,
        code: "RATE_COOLDOWN",
      });
    }
    const cutoff = now - 60_000;
    const prev = (this.rateWindows.get(uid) || []).filter((ts) => ts >= cutoff);
    if (prev.length >= this.settings.rateLimitPerMinute) {
      throw new ProviderGatewayError("Too many requests per minute. Please wait a moment.", {
        status: 429,
        code: "RATE_LIMITED",
      });
    }
    prev.push(now);
    this.rateWindows.set(uid, prev);
    this.lastRequestTimestamps.set(uid, now);
  }

  computeUserUsage(uid) {
    const now = new Date();
    const dayStart = Date.UTC(now.getUTCFullYear(), now.getUTCMonth(), now.getUTCDate());
    const monthStart = Date.UTC(now.getUTCFullYear(), now.getUTCMonth(), 1);

    let dailyMessages = 0;
    let monthlyMessages = 0;
    let dailyTokens = 0;
    let monthlyTokens = 0;
    let globalDailyTokens = 0;
    let lastRequestAt = null;
    let lastUsedModel = "";
    const byProvider = {};
    const byModel = {};

    for (const row of this.usageLogs) {
      if (row.status === "OK" && row.createdAt >= dayStart) {
        globalDailyTokens += row.tokenInput + row.tokenOutput;
      }
      if (row.userId !== uid) continue;
      if (row.status === "OK") {
        if (lastRequestAt === null || row.createdAt >= lastRequestAt) {
          lastRequestAt = row.createdAt;
          lastUsedModel = row.modelId;
        }
        if (row.createdAt >= dayStart) {
          dailyMessages += 1;
          dailyTokens += row.tokenInput + row.tokenOutput;
        }
        if (row.createdAt >= monthStart) {
          monthlyMessages += 1;
          monthlyTokens += row.tokenInput + row.tokenOutput;
        }
      }
      if (!byProvider[row.providerId]) {
        byProvider[row.providerId] = { requests: 0, tokens: 0, costUsd: 0 };
      }
      byProvider[row.providerId].requests += 1;
      byProvider[row.providerId].tokens += row.tokenInput + row.tokenOutput;
      byProvider[row.providerId].costUsd += row.estimatedCostUsd;

      const mKey = `${row.providerId}:${row.modelId}`;
      if (!byModel[mKey]) {
        byModel[mKey] = { requests: 0, tokens: 0, costUsd: 0 };
      }
      byModel[mKey].requests += 1;
      byModel[mKey].tokens += row.tokenInput + row.tokenOutput;
      byModel[mKey].costUsd += row.estimatedCostUsd;
    }

    const dailyMsgPct = this.settings.dailyUserMessageLimit > 0
      ? Math.round((dailyMessages / this.settings.dailyUserMessageLimit) * 100)
      : 0;
    const dailyTokPct = this.settings.dailyUserTokenLimit > 0
      ? Math.round((dailyTokens / this.settings.dailyUserTokenLimit) * 100)
      : 0;

    return {
      dailyMessagesUsed: dailyMessages,
      dailyMessagesLimit: this.settings.dailyUserMessageLimit,
      monthlyRequestsUsed: monthlyMessages,
      monthlyRequestsLimit: this.settings.monthlyUserMessageLimit,
      dailyTokensUsed: dailyTokens,
      dailyTokensLimit: this.settings.dailyUserTokenLimit,
      monthlyTokensUsed: monthlyTokens,
      monthlyTokensLimit: this.settings.monthlyUserTokenLimit,
      globalDailyTokensUsed: globalDailyTokens,
      globalDailyTokenLimit: this.settings.globalDailyTokenLimit,
      lastRequestAt,
      lastUsedModel,
      warningThresholdReached:
        Math.max(dailyMsgPct, dailyTokPct) >= this.settings.quotaWarningPercent,
      byProvider,
      byModel,
    };
  }

  enforceQuota(uid) {
    const usage = this.computeUserUsage(uid);
    if (usage.dailyMessagesUsed >= usage.dailyMessagesLimit) {
      throw new ProviderGatewayError("Daily message quota exceeded.", {
        status: 429,
        code: "QUOTA_EXCEEDED",
      });
    }
    if (usage.monthlyRequestsUsed >= usage.monthlyRequestsLimit) {
      throw new ProviderGatewayError("Monthly message quota exceeded.", {
        status: 429,
        code: "MONTHLY_QUOTA_EXCEEDED",
      });
    }
    if (usage.dailyTokensUsed >= usage.dailyTokensLimit) {
      throw new ProviderGatewayError("Daily token quota exceeded.", {
        status: 429,
        code: "QUOTA_EXCEEDED",
      });
    }
    if (usage.monthlyTokensUsed >= usage.monthlyTokensLimit) {
      throw new ProviderGatewayError("Monthly token quota exceeded.", {
        status: 429,
        code: "QUOTA_EXCEEDED",
      });
    }
    if (usage.globalDailyTokensUsed >= usage.globalDailyTokenLimit) {
      throw new ProviderGatewayError("Platform global daily AI capacity reached.", {
        status: 429,
        code: "GLOBAL_QUOTA_EXCEEDED",
      });
    }
    return usage;
  }

  publicCatalogView() {
    this.syncProviderKeyStates();
    const providers = Array.from(this.providers.values())
      .filter((p) => p.isEnabled && (p.id === "openrouter" || Boolean(this.apiKeys[p.id]) || (p.id === "gemini" && !this.geminiBaseUrl.includes("generativelanguage.googleapis.com"))))
      .sort((a, b) => a.priorityOrder - b.priorityOrder)
      .map((p) => {
        const providerModels = this.models.filter((m) => m.providerId === p.id && m.isEnabled);
        return {
          id: p.id,
          displayName: p.displayName,
          vendorName: p.vendorName,
          isEnabled: p.isEnabled,
          isFreeRoute: Boolean(p.isFreeRoute),
          useResponsesApi: p.useResponsesApi,
          hasApiKey: p.id === "openrouter" ? true : Boolean(this.apiKeys[p.id]),
          connectionStatus: p.connectionStatus,
          lastTestedAt: p.lastTestedAt,
          lastError: p.lastError || "",
          discoveredCount: providerModels.length,
        };
      });
    const activeIds = new Set(providers.map((p) => p.id));
    const models = this.models
      .filter((m) => m.isEnabled && activeIds.has(m.providerId))
      .map((m) => ({ ...m }));
    return {
      multiModelEnabled: this.settings.multiModelEnabled && !this.settings.emergencyStop,
      emergencyStop: this.settings.emergencyStop,
      defaultProviderId: this.settings.defaultProviderId,
      defaultModelId: this.settings.defaultModelId,
      providers,
      models,
      limits: {
        dailyUserMessageLimit: this.settings.dailyUserMessageLimit,
        monthlyUserMessageLimit: this.settings.monthlyUserMessageLimit,
        dailyUserTokenLimit: this.settings.dailyUserTokenLimit,
        monthlyUserTokenLimit: this.settings.monthlyUserTokenLimit,
        quotaWarningPercent: this.settings.quotaWarningPercent,
      },
    };
  }

  async refreshDiscoveredModels({ providerId = "all", force = false } = {}) {
    this.syncProviderKeyStates();
    const target = String(providerId || "all").trim().toLowerCase();
    const now = Date.now();
    const ttlMs = 60_000;

    if (
      (target === "all" || target === "gemini") &&
      this.providers.get("gemini")?.isEnabled &&
      this.adapters.gemini &&
      (force || now - (this.lastDiscoveryAt.gemini || 0) > ttlMs || !this.models.some((m) => m.providerId === "gemini"))
    ) {
      const geminiProvider = this.providers.get("gemini");
      try {
        const discovered = await this.adapters.gemini.listModels({
          apiKey: this.apiKeys.gemini,
          timeoutMs: 12000,
        });
        if (Array.isArray(discovered) && discovered.length > 0) {
          this.models = this.models.filter((m) => m.providerId !== "gemini").concat(discovered);
        }
        geminiProvider.connectionStatus = "CONNECTED";
        geminiProvider.lastTestedAt = Date.now();
        geminiProvider.lastError = "";
        this.lastDiscoveryAt.gemini = Date.now();
      } catch (err) {
        geminiProvider.connectionStatus = err?.code === "PROVIDER_KEY_MISSING" ? "NOT_CONFIGURED" : "ERROR";
        geminiProvider.lastTestedAt = Date.now();
        geminiProvider.lastError = sanitizeSecretError(err?.message || "Gemini discovery failed.", this.allKnownSecrets());
      }
    }

    if (
      (target === "all" || target === "openrouter") &&
      this.providers.get("openrouter")?.isEnabled &&
      this.adapters.openrouter &&
      (force || now - (this.lastDiscoveryAt.openrouter || 0) > ttlMs)
    ) {
      const orProvider = this.providers.get("openrouter");
      try {
        const freeModels = await this.adapters.openrouter.fetchFreeModels({ timeoutMs: 12000 });
        if (Array.isArray(freeModels) && freeModels.length > 0) {
          this.models = this.models.filter((m) => m.providerId !== "openrouter").concat(freeModels);
        }
        if (orProvider.connectionStatus === "UNTESTED") {
          orProvider.connectionStatus = "CONNECTED";
          orProvider.lastTestedAt = Date.now();
        }
        this.lastDiscoveryAt.openrouter = Date.now();
      } catch {
        // Keep existing OpenRouter Free auto-router entry intact
      }
    }
    return this.publicCatalogView();
  }

  adminConfigView() {
    this.syncProviderKeyStates();
    const providers = Array.from(this.providers.values())
      .sort((a, b) => a.priorityOrder - b.priorityOrder)
      .map((p) => ({
        ...p,
        hasApiKey: Boolean(this.apiKeys[p.id]),
        maskedApiKey: maskApiKey(this.apiKeys[p.id]),
      }));
    const recentErrors = this.usageLogs
      .filter((l) => l.status !== "OK")
      .slice(-25)
      .reverse();

    const perProviderTotals = {};
    for (const row of this.usageLogs) {
      if (!perProviderTotals[row.providerId]) {
        perProviderTotals[row.providerId] = { requests: 0, errors: 0, tokens: 0, costUsd: 0 };
      }
      perProviderTotals[row.providerId].requests += 1;
      if (row.status !== "OK") perProviderTotals[row.providerId].errors += 1;
      perProviderTotals[row.providerId].tokens += row.tokenInput + row.tokenOutput;
      perProviderTotals[row.providerId].costUsd += row.estimatedCostUsd;
    }

    return {
      settings: { ...this.settings },
      providers,
      models: this.models.map((m) => ({ ...m })),
      analytics: {
        totalLogs: this.usageLogs.length,
        perProviderTotals,
        recentErrors,
      },
    };
  }

  recordLog(entry) {
    this.usageLogs.push({
      id: `log_${Date.now()}_${Math.random().toString(36).slice(2, 8)}`,
      createdAt: Date.now(),
      tokenInput: 0,
      tokenOutput: 0,
      estimatedCostUsd: 0,
      latencyMs: 0,
      errorCode: null,
      errorSummary: null,
      ...entry,
      errorSummary: entry.errorSummary
        ? sanitizeSecretError(entry.errorSummary, this.allKnownSecrets())
        : null,
    });
    if (this.usageLogs.length > 2000) {
      this.usageLogs.splice(0, this.usageLogs.length - 2000);
    }
  }

  validateChatPayload(body) {
    if (!body || typeof body !== "object") {
      throw new ProviderGatewayError("Invalid JSON request body.", { status: 400, code: "INVALID_JSON" });
    }
    const providerId = String(body.providerId || body.provider || "").trim().toLowerCase();
    const provider = this.providers.get(providerId);
    if (!provider) {
      throw new ProviderGatewayError(`Unknown AI provider: ${providerId}`, { status: 400, code: "UNKNOWN_PROVIDER" });
    }
    if (!this.settings.multiModelEnabled || this.settings.emergencyStop) {
      throw new ProviderGatewayError("AI Gateway is currently paused by Administrator.", { status: 503, code: "AI_PAUSED" });
    }
    if (!provider.isEnabled) {
      throw new ProviderGatewayError(`${provider.displayName} is disabled by Administrator.`, {
        status: 403,
        code: "PROVIDER_DISABLED",
        providerId,
      });
    }
    const mode = body.mode === "AI_PROGRAMMER" ? "AI_PROGRAMMER" : "GENERAL_CHAT";
    let modelId = String(body.modelId || body.model || "").trim();
    if (providerId === "gemini") {
      modelId = normalizeGeminiModelId(modelId);
    }
    if (!modelId || modelId.toLowerCase() === "auto") {
      if (providerId === "gemini") {
        modelId = pickAutoGeminiModel(this.models, mode);
      } else if (providerId === "openrouter") {
        modelId = OPENROUTER_FREE_MODEL;
      } else {
        const defaultCandidate =
          this.models.find((m) => m.providerId === providerId && m.isEnabled && m.isDefault) ||
          this.models.find((m) => m.providerId === providerId && m.isEnabled);
        modelId = defaultCandidate?.modelId || "";
      }
    }
    if (providerId === "openrouter" && !this.apiKeys.openrouter && !isAllowedFreeOpenRouterModel(modelId)) {
      throw new ProviderGatewayError(`Paid model "${modelId}" cannot be routed over OpenRouter Free.`, {
        status: 403,
        code: "PAID_MODEL_FORBIDDEN",
        providerId,
      });
    }
    let modelDef = this.models.find((m) => m.providerId === providerId && m.modelId === modelId);
    if (!modelDef) {
      if (providerId === "gemini" && modelId) {
        modelDef = {
          id: `gemini:${modelId}`,
          providerId: "gemini",
          modelId,
          displayName: modelId,
          isEnabled: true,
          isDefault: modelId === DEFAULT_GEMINI_MODEL,
          isFreeTier: false,
          tier: "GEMINI_API_PLAN",
          supportsStreaming: true,
          supportsVision: !/^gemma-/i.test(modelId),
          supportsCodeTools: true,
          supportsReasoning: /(2\.5|3\.|thinking|pro)/i.test(modelId),
          useResponsesApi: false,
          contextWindow: 1048576,
          maxOutputTokens: 8192,
          inputCostPer1M: 0,
          outputCostPer1M: 0,
        };
      } else if (providerId === "openrouter" && isAllowedFreeOpenRouterModel(modelId)) {
        modelDef = {
          id: `openrouter:${modelId}`,
          providerId: "openrouter",
          modelId,
          displayName: modelId,
          isEnabled: true,
          isDefault: modelId === OPENROUTER_FREE_MODEL,
          isFreeTier: true,
          tier: "FREE",
          supportsStreaming: false,
          supportsVision: false,
          supportsCodeTools: true,
          supportsReasoning: true,
          useResponsesApi: false,
          contextWindow: 128000,
          maxOutputTokens: 8192,
          inputCostPer1M: 0,
          outputCostPer1M: 0,
        };
      }
    }
    if (!modelDef || !modelDef.isEnabled) {
      throw new ProviderGatewayError(`Model "${modelId}" is not available under ${provider.displayName}.`, {
        status: 400,
        code: "MODEL_UNAVAILABLE",
        providerId,
      });
    }

    const messages = Array.isArray(body.messages) ? body.messages : [];
    if (messages.length === 0) {
      throw new ProviderGatewayError("At least one message is required.", { status: 400, code: "EMPTY_MESSAGES" });
    }
    if (messages.length > 40) {
      throw new ProviderGatewayError("Too many messages in conversation window (max 40).", { status: 400, code: "TOO_MANY_MESSAGES" });
    }
    const hasVisionAttachment = messages.some((m) => Boolean(m.imageBase64));
    if (hasVisionAttachment && !modelDef.supportsVision) {
      throw new ProviderGatewayError(`Selected model (${modelDef.displayName}) does not support image input.`, {
        status: 400,
        code: "VISION_NOT_SUPPORTED",
        providerId,
      });
    }

    if (Array.isArray(body.projectFiles)) {
      for (const pf of body.projectFiles) {
        if (isForbiddenProjectFilePath(pf?.path)) {
          throw new ProviderGatewayError(`Blocked sensitive file path: ${pf?.path}`, {
            status: 403,
            code: "FORBIDDEN_FILE",
          });
        }
      }
    }

    return { provider, modelDef, mode, messages };
  }

  estimateCost(modelDef, inputTokens, outputTokens) {
    const inCost = (Number(inputTokens || 0) / 1_000_000) * Number(modelDef.inputCostPer1M || 0);
    const outCost = (Number(outputTokens || 0) / 1_000_000) * Number(modelDef.outputCostPer1M || 0);
    return Number((inCost + outCost).toFixed(6));
  }

  async handle(request) {
    const url = new URL(request.url);
    const path = url.pathname;
    const method = request.method.toUpperCase();

    if (method === "OPTIONS") {
      return new Response(null, { status: 204, headers: this.corsHeaders() });
    }

    if (method === "GET" && (path === "/api/ai/health" || path === "/api/health")) {
      this.syncProviderKeyStates();
      return this.json({
        ok: true,
        status: "online",
        service: "WebForge AI Gateway",
        providers: this.publicCatalogView().providers,
        ts: Date.now(),
      });
    }

    if (method === "GET" && path === "/api/ai/catalog") {
      return this.json(this.publicCatalogView());
    }

    if (method === "GET" && path === "/api/models") {
      const providerFilter = String(url.searchParams.get("provider") || "all").trim().toLowerCase();
      const refresh = url.searchParams.get("refresh") === "1" || url.searchParams.get("refresh") === "true";
      const catalog = await this.refreshDiscoveredModels({ providerId: providerFilter, force: refresh });
      const filteredModels =
        providerFilter && providerFilter !== "all"
          ? catalog.models.filter((m) => m.providerId === providerFilter)
          : catalog.models;
      return this.json({
        ok: true,
        provider: providerFilter,
        providers: catalog.providers,
        models: filteredModels,
        lastRefreshedAt: Date.now(),
      });
    }

    if (method === "GET" && path === "/api/providers/status") {
      this.syncProviderKeyStates();
      const statuses = Array.from(this.providers.values())
        .sort((a, b) => a.priorityOrder - b.priorityOrder)
        .map((p) => ({
          id: p.id,
          displayName: p.displayName,
          vendorName: p.vendorName,
          isEnabled: p.isEnabled,
          isFreeRoute: Boolean(p.isFreeRoute),
          hasServerKey: p.id === "openrouter" ? true : Boolean(this.apiKeys[p.id]),
          connectionStatus: p.connectionStatus,
          lastTestedAt: p.lastTestedAt,
          lastError: p.lastError || "",
          discoveredCount: this.models.filter((m) => m.providerId === p.id && m.isEnabled).length,
        }));
      return this.json({ ok: true, providers: statuses, ts: Date.now() });
    }

    if (method === "POST" && path === "/api/chat") {
      let chatUser = null;
      const authHeader = request.headers.get("authorization") || request.headers.get("Authorization") || "";
      if (authHeader.startsWith("Bearer ")) {
        try {
          chatUser = await this.authenticate(request);
        } catch (err) {
          return this.errorResponse(err);
        }
      } else if (this.env.REQUIRE_AUTH_FOR_API_CHAT === "true") {
        return this.errorResponse(
          new ProviderGatewayError("Authentication required.", { status: 401, code: "AUTH_REQUIRED" }),
        );
      } else {
        const clientIp =
          request.headers.get("cf-connecting-ip") ||
          request.headers.get("x-forwarded-for") ||
          "public_worker_client";
        chatUser = { uid: `public:${String(clientIp).split(",")[0].trim()}`, email: "", emailVerified: false };
      }
      return this.handlePublicChat(request, chatUser);
    }

    // All operational endpoints below strictly verify Firebase Auth ID tokens
    let user;
    try {
      user = await this.authenticate(request);
    } catch (err) {
      return this.errorResponse(err);
    }

    if (method === "GET" && path === "/api/ai/usage") {
      return this.json(this.computeUserUsage(user.uid));
    }

    if (method === "POST" && path === "/api/ai/chat/stream") {
      return this.handleChatStream(request, user);
    }

    // Admin endpoints require verified master admin or admin claim
    if (path.startsWith("/api/ai/admin")) {
      if (!this.isAdminUser(user)) {
        return this.errorResponse(
          new ProviderGatewayError("Administrator privileges required.", { status: 403, code: "ADMIN_REQUIRED" }),
        );
      }
      if (method === "GET" && path === "/api/ai/admin/config") {
        return this.json(this.adminConfigView());
      }
      if (method === "POST" && path === "/api/ai/admin/config") {
        const body = await this.readJsonBody(request);
        return this.handleAdminUpdateConfig(body, user);
      }
      if (method === "POST" && path === "/api/ai/admin/models") {
        const body = await this.readJsonBody(request);
        return this.handleAdminUpsertModels(body);
      }
      if (method === "POST" && path === "/api/ai/admin/test-provider") {
        const body = await this.readJsonBody(request);
        return this.handleAdminTestProvider(body);
      }
    }

    return this.errorResponse(new ProviderGatewayError("Route not found.", { status: 404, code: "NOT_FOUND" }));
  }

  async handlePublicChat(request, user) {
    const startedAt = Date.now();
    const rawText = await request.text();
    if (rawText.length > this.settings.maxPayloadBytes) {
      return this.errorResponse(
        new ProviderGatewayError("Request payload too large.", { status: 413, code: "PAYLOAD_TOO_LARGE" }),
      );
    }
    let body;
    try {
      body = JSON.parse(rawText);
    } catch {
      return this.errorResponse(
        new ProviderGatewayError("Malformed JSON payload.", { status: 400, code: "INVALID_JSON" }),
      );
    }

    if (body?.stream === true) {
      const cloned = new Request(request.url, {
        method: "POST",
        headers: request.headers,
        body: rawText,
      });
      return this.handleChatStream(cloned, user);
    }

    let validated;
    try {
      validated = this.validateChatPayload(body);
      this.enforceRateLimit(user.uid);
      this.enforceQuota(user.uid);
    } catch (err) {
      return this.errorResponse(err);
    }

    const { provider, modelDef, mode, messages } = validated;
    const apiKey = this.apiKeys[provider.id] || "";
    const adapter = this.adapters[provider.id];
    if (!adapter) {
      return this.errorResponse(
        new ProviderGatewayError(`${provider.displayName} is not connected on this gateway yet.`, {
          status: 503,
          code: "PROVIDER_NOT_CONNECTED",
          providerId: provider.id,
        }),
      );
    }
    const isGeminiCustomProxy =
      provider.id === "gemini" &&
      this.geminiBaseUrl &&
      !this.geminiBaseUrl.includes("generativelanguage.googleapis.com");
    if (provider.id !== "openrouter" && !isGeminiCustomProxy && !apiKey) {
      return this.errorResponse(
        new ProviderGatewayError(
          `${provider.displayName} API key is not configured on backend. Configure it in Worker Secrets.`,
          { status: 503, code: "PROVIDER_KEY_MISSING", providerId: provider.id },
        ),
      );
    }

    try {
      let reply = "";
      let reasoning = "";
      let routedModel = modelDef.modelId;
      let inputTokens = 0;
      let outputTokens = 0;

      for await (const chunk of adapter.streamChat(
        {
          model: modelDef.modelId,
          systemPrompt: body.systemPrompt || "",
          messages,
          temperature: body.temperature,
          maxTokens: Math.min(Number(body.maxTokens || modelDef.maxOutputTokens), modelDef.maxOutputTokens),
        },
        { apiKey, useResponsesApi: Boolean(provider.useResponsesApi || modelDef.useResponsesApi), timeoutMs: this.timeoutMs },
      )) {
        if (chunk.type === "meta_routed" && chunk.routedModel) routedModel = chunk.routedModel;
        else if (chunk.type === "reasoning" && chunk.text) reasoning += chunk.text;
        else if (chunk.type === "delta" && chunk.text) reply += chunk.text;
        else if (chunk.type === "usage") {
          inputTokens = Number(chunk.inputTokens || 0);
          outputTokens = Number(chunk.outputTokens || 0);
        }
      }

      if (!reply.trim()) {
        throw new ProviderGatewayError("Empty reply returned by provider.", {
          status: 502,
          code: "EMPTY_REPLY",
          providerId: provider.id,
        });
      }

      provider.connectionStatus = "CONNECTED";
      provider.lastTestedAt = Date.now();
      provider.lastError = "";
      this.recordLog({
        userId: user.uid,
        conversationId: body?.conversationId || null,
        providerId: provider.id,
        modelId: routedModel,
        mode,
        tokenInput: inputTokens,
        tokenOutput: outputTokens,
        latencyMs: Date.now() - startedAt,
        status: "OK",
      });

      return this.json({
        success: true,
        ok: true,
        providerId: provider.id,
        providerName: provider.displayName,
        modelId: modelDef.modelId,
        routedModel,
        mode,
        reply,
        reasoning,
        usage: { inputTokens, outputTokens },
      });
    } catch (err) {
      const safeMsg = sanitizeSecretError(err?.message || "Chat error", this.allKnownSecrets());
      this.recordLog({
        userId: user.uid,
        conversationId: body?.conversationId || null,
        providerId: provider.id,
        modelId: modelDef.modelId,
        mode,
        latencyMs: Date.now() - startedAt,
        status: "ERROR",
        errorCode: err?.code || "CHAT_ERROR",
        errorSummary: safeMsg,
      });
      return this.errorResponse(err);
    }
  }

  async handleAdminUpdateConfig(body, user) {
    if (body?.settings && typeof body.settings === "object") {
      const s = body.settings;
      if (typeof s.multiModelEnabled === "boolean") this.settings.multiModelEnabled = s.multiModelEnabled;
      if (typeof s.emergencyStop === "boolean") this.settings.emergencyStop = s.emergencyStop;
      if (typeof s.defaultProviderId === "string" && this.providers.has(s.defaultProviderId)) {
        this.settings.defaultProviderId = s.defaultProviderId;
      }
      if (typeof s.defaultModelId === "string" && s.defaultModelId.trim()) {
        this.settings.defaultModelId = s.defaultModelId.trim();
      }
      for (const k of [
        "dailyUserMessageLimit",
        "monthlyUserMessageLimit",
        "dailyUserTokenLimit",
        "monthlyUserTokenLimit",
        "globalDailyTokenLimit",
        "quotaWarningPercent",
        "rateLimitPerMinute",
        "minRequestCooldownMs",
      ]) {
        if (Number.isFinite(Number(s[k])) && Number(s[k]) >= 0) {
          this.settings[k] = Number(s[k]);
        }
      }
    }

    if (Array.isArray(body?.providers)) {
      for (const upd of body.providers) {
        const p = this.providers.get(String(upd.id || ""));
        if (!p) continue;
        if (typeof upd.isEnabled === "boolean") p.isEnabled = upd.isEnabled;
        if (typeof upd.useResponsesApi === "boolean") p.useResponsesApi = upd.useResponsesApi;
        // Write-only API key update on backend memory/worker store; masked in all GET responses
        if (typeof upd.apiKey === "string") {
          const clean = upd.apiKey.trim();
          if (clean) {
            this.apiKeys[p.id] = clean;
            p.connectionStatus = "UNTESTED";
            p.lastError = "";
          } else if (upd.clearApiKey === true) {
            this.apiKeys[p.id] = "";
            p.connectionStatus = "NOT_CONFIGURED";
            p.lastError = "";
          }
        }
        p.updatedAt = Date.now();
      }
    }
    this.syncProviderKeyStates();
    return this.json({ ok: true, updatedBy: user.uid, config: this.adminConfigView() });
  }

  async handleAdminUpsertModels(body) {
    const incoming = Array.isArray(body?.models) ? body.models : body?.model ? [body.model] : [];
    for (const m of incoming) {
      const providerId = String(m.providerId || "").trim().toLowerCase();
      const modelId = String(m.modelId || "").trim();
      if (!this.providers.has(providerId) || !modelId) continue;
      const key = `${providerId}:${modelId}`;
      const idx = this.models.findIndex((x) => x.id === key);
      const next = {
        id: key,
        providerId,
        modelId,
        displayName: String(m.displayName || modelId).trim(),
        isEnabled: m.isEnabled !== undefined ? Boolean(m.isEnabled) : true,
        isDefault: Boolean(m.isDefault),
        supportsStreaming: m.supportsStreaming !== undefined ? Boolean(m.supportsStreaming) : true,
        supportsVision: Boolean(m.supportsVision),
        supportsCodeTools: m.supportsCodeTools !== undefined ? Boolean(m.supportsCodeTools) : true,
        supportsReasoning: Boolean(m.supportsReasoning),
        useResponsesApi: Boolean(m.useResponsesApi),
        contextWindow: Number(m.contextWindow || 128000),
        maxOutputTokens: Number(m.maxOutputTokens || 8192),
        inputCostPer1M: Number(m.inputCostPer1M || 0),
        outputCostPer1M: Number(m.outputCostPer1M || 0),
      };
      if (next.isDefault) {
        this.models.forEach((row) => {
          if (row.providerId === providerId) row.isDefault = false;
        });
      }
      if (idx >= 0) this.models[idx] = next;
      else this.models.push(next);
    }
    return this.json({ ok: true, models: this.models });
  }

  async handleAdminTestProvider(body) {
    const providerId = String(body?.providerId || "").trim().toLowerCase();
    const provider = this.providers.get(providerId);
    const adapter = this.adapters[providerId];
    if (!provider || !adapter) {
      return this.errorResponse(new ProviderGatewayError("Unknown provider.", { status: 400, code: "UNKNOWN_PROVIDER" }));
    }
    const candidateKey = String(body?.apiKey || "").trim() || this.apiKeys[providerId] || "";
    const result = await adapter.testConnection({
      apiKey: candidateKey,
      model: String(body?.modelId || "").trim() || undefined,
      useResponsesApi: provider.useResponsesApi,
      timeoutMs: 15000,
    });
    provider.connectionStatus = result.status;
    provider.lastTestedAt = Date.now();
    provider.lastError = result.ok ? "" : sanitizeSecretError(result.message, [candidateKey]);
    return this.json({ providerId, ...result });
  }

  async handleChatStream(request, user) {
    const startedAt = Date.now();
    let body;
    try {
      const rawText = await request.text();
      if (rawText.length > this.settings.maxPayloadBytes) {
        throw new ProviderGatewayError("Request payload too large.", { status: 413, code: "PAYLOAD_TOO_LARGE" });
      }
      body = JSON.parse(rawText);
    } catch (err) {
      return this.errorResponse(
        err instanceof ProviderGatewayError
          ? err
          : new ProviderGatewayError("Malformed JSON payload.", { status: 400, code: "INVALID_JSON" }),
      );
    }

    let validated;
    try {
      validated = this.validateChatPayload(body);
      this.enforceRateLimit(user.uid);
      this.enforceQuota(user.uid);
    } catch (err) {
      this.recordLog({
        userId: user.uid,
        conversationId: body?.conversationId || null,
        providerId: String(body?.providerId || "unknown"),
        modelId: String(body?.modelId || "unknown"),
        mode: String(body?.mode || "GENERAL_CHAT"),
        status: err.code === "RATE_LIMITED" ? "RATE_LIMITED" : err.code?.includes("QUOTA") ? "QUOTA_BLOCKED" : "ERROR",
        errorCode: err.code || "BAD_REQUEST",
        errorSummary: err.message,
      });
      return this.errorResponse(err);
    }

    const { provider, modelDef, mode, messages } = validated;
    const apiKey = this.apiKeys[provider.id] || "";
    const adapter = this.adapters[provider.id];
    if (!adapter) {
      const err = new ProviderGatewayError(
        `${provider.displayName} is not connected on this gateway yet.`,
        { status: 503, code: "PROVIDER_NOT_CONNECTED", providerId: provider.id },
      );
      this.recordLog({
        userId: user.uid,
        conversationId: body?.conversationId || null,
        providerId: provider.id,
        modelId: modelDef.modelId,
        mode,
        status: "ERROR",
        errorCode: err.code,
        errorSummary: err.message,
      });
      return this.errorResponse(err);
    }
    if (provider.id !== "openrouter" && !apiKey) {
      const err = new ProviderGatewayError(
        `${provider.displayName} API key is not configured on backend. Open Admin Panel or backend secrets.`,
        { status: 503, code: "PROVIDER_KEY_MISSING", providerId: provider.id },
      );
      this.recordLog({
        userId: user.uid,
        conversationId: body?.conversationId || null,
        providerId: provider.id,
        modelId: modelDef.modelId,
        mode,
        status: "ERROR",
        errorCode: err.code,
        errorSummary: err.message,
      });
      return this.errorResponse(err);
    }
    const useResponsesApi = Boolean(provider.useResponsesApi || modelDef.useResponsesApi);
    const encoder = new TextEncoder();

    const stream = new ReadableStream({
      start: async (controller) => {
        const sendEvent = (event, dataObj) => {
          controller.enqueue(encoder.encode(`event: ${event}\ndata: ${JSON.stringify(dataObj)}\n\n`));
        };

        sendEvent("meta", {
          providerId: provider.id,
          providerName: provider.displayName,
          modelId: modelDef.modelId,
          modelDisplayName: modelDef.displayName,
          mode,
          useResponsesApi,
        });

        let finalInputTokens = 0;
        let finalOutputTokens = 0;
        let streamedChars = 0;
        try {
          const it = adapter.streamChat(
            {
              model: modelDef.modelId,
              systemPrompt: body.systemPrompt || "",
              messages,
              temperature: body.temperature,
              maxTokens: Math.min(Number(body.maxTokens || modelDef.maxOutputTokens), modelDef.maxOutputTokens),
            },
            { apiKey, useResponsesApi, timeoutMs: this.timeoutMs, signal: request.signal },
          );

          let routedModel = modelDef.modelId;
          for await (const chunk of it) {
            if (chunk.type === "meta_routed" && chunk.routedModel) {
              routedModel = chunk.routedModel;
            } else if (chunk.type === "reasoning" && chunk.text) {
              sendEvent("reasoning", { text: chunk.text });
            } else if (chunk.type === "delta" && chunk.text) {
              streamedChars += chunk.text.length;
              sendEvent("delta", { text: chunk.text });
            } else if (chunk.type === "usage") {
              finalInputTokens = Number(chunk.inputTokens || 0);
              finalOutputTokens = Number(chunk.outputTokens || 0);
            }
          }

          if (finalInputTokens === 0 && finalOutputTokens === 0 && streamedChars > 0) {
            finalOutputTokens = Math.max(1, Math.ceil(streamedChars / 4));
            finalInputTokens = Math.max(1, Math.ceil(JSON.stringify(messages).length / 4));
          }
          const costUsd = this.estimateCost(modelDef, finalInputTokens, finalOutputTokens);
          provider.connectionStatus = "CONNECTED";
          provider.lastTestedAt = Date.now();
          this.recordLog({
            userId: user.uid,
            conversationId: body?.conversationId || null,
            providerId: provider.id,
            modelId: routedModel,
            mode,
            tokenInput: finalInputTokens,
            tokenOutput: finalOutputTokens,
            estimatedCostUsd: costUsd,
            latencyMs: Date.now() - startedAt,
            status: "OK",
          });

          sendEvent("done", {
            providerId: provider.id,
            modelId: modelDef.modelId,
            routedModel,
            usage: {
              inputTokens: finalInputTokens,
              outputTokens: finalOutputTokens,
              estimatedCostUsd: costUsd,
            },
            quota: this.computeUserUsage(user.uid),
          });
        } catch (err) {
          const safeMsg = sanitizeSecretError(err?.message || "Streaming error", this.allKnownSecrets());
          const code = err?.code || "STREAM_ERROR";
          if (err?.status === 401 || err?.status === 403) {
            provider.connectionStatus = "ERROR";
            provider.lastError = safeMsg;
          }
          this.recordLog({
            userId: user.uid,
            conversationId: body?.conversationId || null,
            providerId: provider.id,
            modelId: modelDef.modelId,
            mode,
            latencyMs: Date.now() - startedAt,
            status: "ERROR",
            errorCode: code,
            errorSummary: safeMsg,
          });
          sendEvent("error", { code, message: safeMsg, providerId: provider.id, modelId: modelDef.modelId });
        } finally {
          controller.close();
        }
      },
    });

    return new Response(stream, {
      status: 200,
      headers: {
        ...this.corsHeaders(),
        "Content-Type": "text/event-stream; charset=utf-8",
        "Cache-Control": "no-cache, no-transform",
      },
    });
  }

  async readJsonBody(request) {
    try {
      return await request.json();
    } catch {
      return {};
    }
  }

  corsHeaders() {
    return {
      "Access-Control-Allow-Origin": "*",
      "Access-Control-Allow-Methods": "GET, POST, OPTIONS",
      "Access-Control-Allow-Headers": "Content-Type, Authorization",
    };
  }

  json(data, status = 200) {
    return new Response(JSON.stringify(data), {
      status,
      headers: {
        ...this.corsHeaders(),
        "Content-Type": "application/json; charset=utf-8",
      },
    });
  }

  errorResponse(err) {
    const status = err?.status || 500;
    const safeMessage = sanitizeSecretError(err?.message || "Internal gateway error.", this.allKnownSecrets());
    return this.json(
      {
        error: {
          code: err?.code || "INTERNAL_ERROR",
          message: safeMessage,
          providerId: err?.providerId || "",
        },
      },
      status,
    );
  }
}
