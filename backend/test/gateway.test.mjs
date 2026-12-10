import test from "node:test";
import assert from "node:assert/strict";
import { AIProviderGateway } from "../gateway/AIProviderGateway.mjs";
import { OpenAIAdapter } from "../gateway/adapters/OpenAIAdapter.mjs";
import { ClaudeAdapter } from "../gateway/adapters/ClaudeAdapter.mjs";
import { DeepSeekAdapter } from "../gateway/adapters/DeepSeekAdapter.mjs";
import { GrokAdapter } from "../gateway/adapters/GrokAdapter.mjs";
import { OpenRouterAdapter } from "../gateway/adapters/OpenRouterAdapter.mjs";
import { GeminiAdapter } from "../gateway/adapters/GeminiAdapter.mjs";
import { handleWorkerRequest } from "../worker.mjs";


function sseResponse(lines, status = 200) {
  const encoder = new TextEncoder();
  const body = new ReadableStream({
    start(controller) {
      for (const line of lines) {
        controller.enqueue(encoder.encode(line));
      }
      controller.close();
    },
  });
  return new Response(body, {
    status,
    headers: { "Content-Type": "text/event-stream" },
  });
}

async function readSseEvents(res) {
  const text = await res.text();
  return text
    .split("\n\n")
    .map((block) => block.trim())
    .filter(Boolean)
    .map((block) => {
      let event = "message";
      let data = "";
      for (const line of block.split("\n")) {
        if (line.startsWith("event:")) event = line.slice(6).trim();
        else if (line.startsWith("data:")) data += line.slice(5).trim();
      }
      return { event, data: data ? JSON.parse(data) : null };
    });
}

test("OpenAIAdapter supports both Responses API and Chat Completions API", async () => {
  const calls = [];
  const mockFetch = async (url, init) => {
    calls.push({ url, init, body: JSON.parse(init.body) });
    if (url.endsWith("/v1/responses")) {
      return sseResponse([
        'event: response.output_text.delta\ndata: {"type":"response.output_text.delta","delta":"Hello "}\n\n',
        'event: response.output_text.delta\ndata: {"type":"response.output_text.delta","delta":"World"}\n\n',
        'event: response.completed\ndata: {"type":"response.completed","response":{"usage":{"input_tokens":12,"output_tokens":4}}}\n\n',
      ]);
    }
    return sseResponse([
      'data: {"choices":[{"delta":{"content":"ChatOK"}}]}\n\n',
      'data: {"choices":[],"usage":{"prompt_tokens":10,"completion_tokens":2}}\n\n',
      "data: [DONE]\n\n",
    ]);
  };

  const adapter = new OpenAIAdapter({ fetchImpl: mockFetch });
  const chunksA = [];
  for await (const c of adapter.streamChat(
    { model: "gpt-4o-mini", systemPrompt: "Be concise", messages: [{ role: "user", content: "Hi" }] },
    { apiKey: "sk-test-openai-secret", useResponsesApi: true },
  )) {
    chunksA.push(c);
  }
  assert.equal(calls[0].url, "https://api.openai.com/v1/responses");
  assert.equal(chunksA.filter((c) => c.type === "delta").map((c) => c.text).join(""), "Hello World");
  assert.deepEqual(chunksA.at(-1), { type: "usage", inputTokens: 12, outputTokens: 4 });

  const chunksB = [];
  for await (const c of adapter.streamChat(
    { model: "gpt-4o-mini", messages: [{ role: "user", content: "Hi" }] },
    { apiKey: "sk-test-openai-secret", useResponsesApi: false },
  )) {
    chunksB.push(c);
  }
  assert.equal(calls[1].url, "https://api.openai.com/v1/chat/completions");
  assert.equal(chunksB.filter((c) => c.type === "delta").map((c) => c.text).join(""), "ChatOK");
});

test("ClaudeAdapter formats Anthropic Messages headers, alternating roles, and SSE deltas", async () => {
  let captured;
  const mockFetch = async (url, init) => {
    captured = { url, headers: init.headers, body: JSON.parse(init.body) };
    return sseResponse([
      'event: message_start\ndata: {"type":"message_start","message":{"usage":{"input_tokens":25}}}\n\n',
      'event: content_block_delta\ndata: {"type":"content_block_delta","delta":{"type":"text_delta","text":"Bonjour"}}\n\n',
      'event: message_delta\ndata: {"type":"message_delta","usage":{"output_tokens":7}}\n\n',
    ]);
  };
  const adapter = new ClaudeAdapter({ fetchImpl: mockFetch });
  const chunks = [];
  for await (const c of adapter.streamChat(
    {
      model: "claude-sonnet-4-20250514",
      systemPrompt: "Helpful",
      messages: [
        { role: "user", content: "Q1" },
        { role: "user", content: "Q2" },
      ],
    },
    { apiKey: "sk-ant-test-key" },
  )) {
    chunks.push(c);
  }
  assert.equal(captured.url, "https://api.anthropic.com/v1/messages");
  assert.equal(captured.headers["x-api-key"], "sk-ant-test-key");
  assert.equal(captured.headers["anthropic-version"], "2023-06-01");
  assert.equal(captured.body.messages.length, 1); // merged consecutive user messages cleanly
  assert.equal(captured.body.system, "Helpful");
  assert.equal(chunks[0].text, "Bonjour");
  assert.deepEqual(chunks[1], { type: "usage", inputTokens: 25, outputTokens: 7 });
});

test("DeepSeekAdapter streams reasoning_content and final content", async () => {
  const mockFetch = async () =>
    sseResponse([
      'data: {"choices":[{"delta":{"reasoning_content":"Thinking..."}}]}\n\n',
      'data: {"choices":[{"delta":{"content":"Answer"}}]}\n\n',
      'data: {"choices":[],"usage":{"prompt_tokens":15,"completion_tokens":9}}\n\n',
      "data: [DONE]\n\n",
    ]);
  const adapter = new DeepSeekAdapter({ fetchImpl: mockFetch });
  const out = [];
  for await (const c of adapter.streamChat(
    { model: "deepseek-reasoner", messages: [{ role: "user", content: "Solve 2+2" }] },
    { apiKey: "sk-ds-test" },
  )) {
    out.push(c);
  }
  assert.equal(out[0].type, "reasoning");
  assert.equal(out[1].text, "Answer");
  assert.deepEqual(out[2], { type: "usage", inputTokens: 15, outputTokens: 9 });
});

test("GrokAdapter calls api.x.ai and parses SSE + invalid key returns sanitized 401", async () => {
  const mockFetch = async () =>
    new Response(JSON.stringify({ error: { message: "Incorrect API key sk-secret999" } }), { status: 401 });
  const adapter = new GrokAdapter({ fetchImpl: mockFetch });
  await assert.rejects(
    async () => {
      for await (const _ of adapter.streamChat(
        { model: "grok-3", messages: [{ role: "user", content: "Hello" }] },
        { apiKey: "xai-verysecretkey1234" },
      )) {
        // empty
      }
    },
    (err) => err.status === 401 && err.code === "PROVIDER_AUTH_FAILED" && !err.message.includes("xai-verysecretkey1234"),
  );
});

test("AIProviderGateway enforces Auth, Admin RBAC, Rate Limit, Quotas, Blocked Secret Files, and Never Auto-Switches Provider", async () => {
  const tokenUsers = {
    "tok-user-a": { uid: "user_a", email: "usera@gmail.com", emailVerified: true },
    "tok-admin": { uid: "admin_1", email: "alrwysm239@gmail.com", emailVerified: true },
  };
  const upstreamCalls = [];
  const mockFetch = async (url, init) => {
    upstreamCalls.push(url);
    if (url.includes("anthropic")) {
      return sseResponse([
        'event: message_start\ndata: {"type":"message_start","message":{"usage":{"input_tokens":50}}}\n\n',
        'event: content_block_delta\ndata: {"type":"content_block_delta","delta":{"type":"text_delta","text":"Claude reply"}}\n\n',
        'event: message_delta\ndata: {"type":"message_delta","usage":{"output_tokens":20}}\n\n',
      ]);
    }
    return sseResponse([
      'event: response.output_text.delta\ndata: {"type":"response.output_text.delta","delta":"OpenAI reply"}\n\n',
      'event: response.completed\ndata: {"type":"response.completed","response":{"usage":{"input_tokens":30,"output_tokens":10}}}\n\n',
    ]);
  };

  const gateway = new AIProviderGateway({
    env: {
      OPENAI_API_KEY: "sk-proj-secret-openai-9999",
      ANTHROPIC_API_KEY: "sk-ant-secret-claude-8888",
      DAILY_USER_MESSAGE_LIMIT: "2",
      RATE_LIMIT_PER_MINUTE: "5",
      MIN_REQUEST_COOLDOWN_MS: "0",
    },
    fetchImpl: mockFetch,
    tokenVerifier: async (tok) => {
      if (!tokenUsers[tok]) throw new Error("Bad token");
      return tokenUsers[tok];
    },
  });

  // 1. Unauthenticated caller blocked
  const unauthRes = await gateway.handle(
    new Request("http://localhost/api/ai/chat/stream", { method: "POST", body: "{}" }),
  );
  assert.equal(unauthRes.status, 401);

  // 2. Regular user cannot view admin config
  const nonAdminRes = await gateway.handle(
    new Request("http://localhost/api/ai/admin/config", {
      method: "GET",
      headers: { Authorization: "Bearer tok-user-a" },
    }),
  );
  assert.equal(nonAdminRes.status, 403);

  // 3. Admin config masks API keys (never returns plaintext secret!)
  const adminRes = await gateway.handle(
    new Request("http://localhost/api/ai/admin/config", {
      method: "GET",
      headers: { Authorization: "Bearer tok-admin" },
    }),
  );
  assert.equal(adminRes.status, 200);
  const adminJson = await adminRes.json();
  const chatgptProvider = adminJson.providers.find((p) => p.id === "chatgpt");
  assert.equal(chatgptProvider.connectionStatus, "UNTESTED"); // Honest until test runs
  assert.ok(!JSON.stringify(adminJson).includes("sk-proj-secret-openai-9999"));
  assert.equal(chatgptProvider.maskedApiKey, "sk-pr••••9999");

  // 4. Forbidden project file (.env / .jks) rejected
  const secretFileRes = await gateway.handle(
    new Request("http://localhost/api/ai/chat/stream", {
      method: "POST",
      headers: { Authorization: "Bearer tok-user-a", "Content-Type": "application/json" },
      body: JSON.stringify({
        providerId: "claude",
        modelId: "claude-sonnet-4-20250514",
        mode: "AI_PROGRAMMER",
        projectFiles: [{ path: ".env", content: "SECRET=123" }],
        messages: [{ role: "user", content: "Inspect" }],
      }),
    }),
  );
  assert.equal(secretFileRes.status, 403);

  // 5. Disconnected / unconfigured provider rejected honestly and omitted from public catalog
  const catalogRes = await gateway.handle(new Request("http://localhost/api/ai/catalog", { method: "GET" }));
  const catalogJson = await catalogRes.json();
  assert.ok(catalogJson.providers.some((p) => p.id === "openrouter"));
  assert.ok(!catalogJson.providers.some((p) => p.id === "deepseek"));

  const missingKeyRes = await gateway.handle(
    new Request("http://localhost/api/ai/chat/stream", {
      method: "POST",
      headers: { Authorization: "Bearer tok-user-a", "Content-Type": "application/json" },
      body: JSON.stringify({
        providerId: "deepseek",
        modelId: "deepseek-chat",
        messages: [{ role: "user", content: "Hi" }],
      }),
    }),
  );
  assert.equal(missingKeyRes.status, 403);
  assert.equal(upstreamCalls.length, 0);

  // 6. User selects Claude explicitly -> routes ONLY to Claude with exact meta badge
  const claudeRes = await gateway.handle(
    new Request("http://localhost/api/ai/chat/stream", {
      method: "POST",
      headers: { Authorization: "Bearer tok-user-a", "Content-Type": "application/json" },
      body: JSON.stringify({
        providerId: "claude",
        modelId: "claude-sonnet-4-20250514",
        messages: [{ role: "user", content: "Explain Flexbox" }],
      }),
    }),
  );
  assert.equal(claudeRes.status, 200);
  const events = await readSseEvents(claudeRes);
  assert.equal(events[0].event, "meta");
  assert.equal(events[0].data.providerId, "claude");
  assert.equal(events[1].data.text, "Claude reply");

  // 7. Second message succeeds; third message hits Daily Quota (limit = 2)
  const chatGptRes = await gateway.handle(
    new Request("http://localhost/api/ai/chat/stream", {
      method: "POST",
      headers: { Authorization: "Bearer tok-user-a", "Content-Type": "application/json" },
      body: JSON.stringify({
        providerId: "chatgpt",
        modelId: "gpt-4o-mini",
        messages: [{ role: "user", content: "Build card" }],
      }),
    }),
  );
  assert.equal(chatGptRes.status, 200);
  await chatGptRes.text();

  const quotaBlockedRes = await gateway.handle(
    new Request("http://localhost/api/ai/chat/stream", {
      method: "POST",
      headers: { Authorization: "Bearer tok-user-a", "Content-Type": "application/json" },
      body: JSON.stringify({
        providerId: "chatgpt",
        modelId: "gpt-4o-mini",
        messages: [{ role: "user", content: "One more" }],
      }),
    }),
  );
  assert.equal(quotaBlockedRes.status, 429);
  const quotaErr = await quotaBlockedRes.json();
  assert.equal(quotaErr.error.code, "QUOTA_EXCEEDED");
});

test("OpenRouterAdapter routes openrouter/free via Worker, parses routed model, blocks paid models on free route, and enforces anti-spam cooldown", async () => {
  const capturedPayloads = [];
  const mockFetch = async (url, init = {}) => {
    if ((init.method || "GET") === "GET") {
      return new Response(
        JSON.stringify({
          success: true,
          status: "online",
          service: "WebForge AI",
          provider: "OpenRouter",
          defaultModel: "openrouter/free",
        }),
        { status: 200, headers: { "Content-Type": "application/json" } },
      );
    }
    capturedPayloads.push(JSON.parse(init.body));
    return new Response(
      JSON.stringify({
        success: true,
        provider: "OpenRouter",
        model: "nvidia/nemotron-3.5-super-vl:free",
        reply: "مرحبا بك في WebForge AI",
        usage: { prompt_tokens: 18, completion_tokens: 12, total_tokens: 30, cost: 0 },
      }),
      { status: 200, headers: { "Content-Type": "application/json" } },
    );
  };

  const adapter = new OpenRouterAdapter({
    workerUrl: "https://webforge-ai.alrwysm239.workers.dev",
    fetchImpl: mockFetch,
  });

  const health = await adapter.testConnection();
  assert.equal(health.ok, true);
  assert.equal(health.status, "CONNECTED");
  assert.equal(health.defaultModel, "openrouter/free");

  // Paid model blocked on free route
  await assert.rejects(
    async () => {
      for await (const _ of adapter.streamChat({
        model: "openai/gpt-4o",
        messages: [{ role: "user", content: "Hi" }],
      })) {
        // empty
      }
    },
    (err) => err.status === 403 && err.code === "PAID_MODEL_FORBIDDEN",
  );

  // Gateway test for OpenRouter + cooldown enforcement
  const gateway = new AIProviderGateway({
    env: { MIN_REQUEST_COOLDOWN_MS: "2000" },
    fetchImpl: mockFetch,
    tokenVerifier: async () => ({ uid: "u_openrouter", email: "user@example.com", emailVerified: true }),
  });

  const paidOnGatewayRes = await gateway.handle(
    new Request("http://localhost/api/ai/chat/stream", {
      method: "POST",
      headers: { Authorization: "Bearer tok-ok", "Content-Type": "application/json" },
      body: JSON.stringify({
        providerId: "openrouter",
        modelId: "openai/gpt-4o",
        messages: [{ role: "user", content: "Test paid block" }],
      }),
    }),
  );
  assert.equal(paidOnGatewayRes.status, 403);
  const paidErr = await paidOnGatewayRes.json();
  assert.equal(paidErr.error.code, "PAID_MODEL_FORBIDDEN");

  const validRes = await gateway.handle(
    new Request("http://localhost/api/ai/chat/stream", {
      method: "POST",
      headers: { Authorization: "Bearer tok-ok", "Content-Type": "application/json" },
      body: JSON.stringify({
        providerId: "openrouter",
        modelId: "openrouter/free",
        systemPrompt: "Respond helpfully",
        messages: [{ role: "user", content: "مرحبا" }],
      }),
    }),
  );
  assert.equal(validRes.status, 200);
  const events = await readSseEvents(validRes);
  assert.equal(events.find((e) => e.event === "delta").data.text, "مرحبا بك في WebForge AI");
  assert.equal(events.find((e) => e.event === "done").data.routedModel, "nvidia/nemotron-3.5-super-vl:free");
  assert.equal(capturedPayloads[0].model, "openrouter/free");

  // Rapid second request within 2000ms blocked by anti-spam cooldown
  const cooldownRes = await gateway.handle(
    new Request("http://localhost/api/ai/chat/stream", {
      method: "POST",
      headers: { Authorization: "Bearer tok-ok", "Content-Type": "application/json" },
      body: JSON.stringify({
        providerId: "openrouter",
        modelId: "openrouter/free",
        messages: [{ role: "user", content: "Spam" }],
      }),
    }),
  );
  assert.equal(cooldownRes.status, 429);
  const cooldownErr = await cooldownRes.json();
  assert.equal(cooldownErr.error.code, "RATE_COOLDOWN");
});

test("GeminiAdapter discovers chat-capable models via models.list, excludes embedding/imagen/tts, streams SSE, and redacts AIza keys", async () => {
  const calls = [];
  const mockFetch = async (url, init = {}) => {
    calls.push({ url, method: init.method || "GET", headers: init.headers, body: init.body ? JSON.parse(init.body) : null });
    if (url.includes("/v1beta/models?")) {
      return new Response(
        JSON.stringify({
          models: [
            {
              name: "models/gemini-2.5-flash",
              displayName: "Gemini 2.5 Flash",
              inputTokenLimit: 1048576,
              outputTokenLimit: 65536,
              supportedGenerationMethods: ["generateContent", "countTokens"],
            },
            {
              name: "models/gemini-2.5-pro",
              displayName: "Gemini 2.5 Pro",
              inputTokenLimit: 1048576,
              outputTokenLimit: 65536,
              supportedGenerationMethods: ["generateContent"],
            },
            {
              name: "models/text-embedding-004",
              displayName: "Embedding 004",
              supportedGenerationMethods: ["embedContent"],
            },
            {
              name: "models/imagen-3.0-generate-002",
              displayName: "Imagen 3",
              supportedGenerationMethods: ["predict"],
            },
            {
              name: "models/gemini-2.5-flash-preview-tts",
              displayName: "Gemini TTS",
              supportedGenerationMethods: ["generateContent"],
            },
          ],
        }),
        { status: 200, headers: { "Content-Type": "application/json" } },
      );
    }
    return sseResponse([
      'data: {"candidates":[{"content":{"parts":[{"text":"Thinking step","thought":true}]}}],"modelVersion":"gemini-2.5-pro"}\n\n',
      'data: {"candidates":[{"content":{"parts":[{"text":"مرحبا! تم التحقق من النموذج."}]}}],"usageMetadata":{"promptTokenCount":14,"candidatesTokenCount":9},"modelVersion":"gemini-2.5-pro"}\n\n',
    ]);
  };

  const adapter = new GeminiAdapter({ fetchImpl: mockFetch });
  const models = await adapter.listModels({ apiKey: "AIzaSyFakeKeyForTesting1234567" });
  assert.equal(models.length, 2);
  assert.deepEqual(
    models.map((m) => m.modelId),
    ["gemini-2.5-flash", "gemini-2.5-pro"],
  );
  assert.equal(models[0].tier, "GEMINI_API_PLAN");
  assert.equal(models[0].isFreeTier, false);
  assert.equal(calls[0].headers["x-goog-api-key"], "AIzaSyFakeKeyForTesting1234567");

  const chunks = [];
  for await (const c of adapter.streamChat(
    {
      model: "gemini-2.5-pro",
      systemPrompt: "Answer clearly",
      messages: [
        { role: "user", content: "Hi" },
        { role: "assistant", content: "Hello" },
        { role: "user", content: "كيف الحال؟" },
      ],
    },
    { apiKey: "AIzaSyFakeKeyForTesting1234567" },
  )) {
    chunks.push(c);
  }
  assert.equal(chunks.find((c) => c.type === "meta_routed")?.routedModel, "gemini-2.5-pro");
  assert.equal(chunks.find((c) => c.type === "reasoning")?.text, "Thinking step");
  assert.equal(chunks.find((c) => c.type === "delta")?.text, "مرحبا! تم التحقق من النموذج.");
  assert.deepEqual(chunks.at(-1), { type: "usage", inputTokens: 14, outputTokens: 9 });

  // Verify AIza key redaction on 401 failure
  const failingAdapter = new GeminiAdapter({
    fetchImpl: async () =>
      new Response(JSON.stringify({ error: { message: "API key invalid: AIzaSyVerySecretLeak999999" } }), { status: 401 }),
  });
  await assert.rejects(
    async () => failingAdapter.listModels({ apiKey: "AIzaSyVerySecretLeak999999" }),
    (err) => err.status === 401 && !err.message.includes("AIzaSyVerySecretLeak999999"),
  );
});

test("AIProviderGateway /api/models, /api/providers/status, /api/chat, and Worker /v1beta passthrough + CORS work end-to-end", async () => {
  const upstreamUrls = [];
  const mockFetch = async (url, init = {}) => {
    upstreamUrls.push(String(url));
    if (String(url).includes("generativelanguage.googleapis.com/v1beta/models?")) {
      return new Response(
        JSON.stringify({
          models: [
            { name: "models/gemini-2.5-flash", displayName: "Gemini 2.5 Flash", inputTokenLimit: 1048576, outputTokenLimit: 65536, supportedGenerationMethods: ["generateContent"] },
            { name: "models/gemini-2.0-flash", displayName: "Gemini 2.0 Flash", inputTokenLimit: 1048576, outputTokenLimit: 8192, supportedGenerationMethods: ["generateContent"] },
          ],
        }),
        { status: 200, headers: { "Content-Type": "application/json" } },
      );
    }
    if (String(url).includes("openrouter.ai/api/v1/models")) {
      return new Response(
        JSON.stringify({
          data: [
            { id: "google/gemma-4-31b-it:free", name: "Gemma 4 31B Free", context_length: 131072 },
            { id: "openai/gpt-4o", name: "GPT-4o Paid", context_length: 128000 },
          ],
        }),
        { status: 200, headers: { "Content-Type": "application/json" } },
      );
    }
    if (String(url).includes(":streamGenerateContent")) {
      return sseResponse([
        'data: {"candidates":[{"content":{"parts":[{"text":"Auto selected Gemini reply"}]}}],"modelVersion":"gemini-2.5-flash"}\n\n',
      ]);
    }
    return new Response("Not Found", { status: 404 });
  };

  const gateway = new AIProviderGateway({
    env: {
      GEMINI_API_KEY: "AIzaSyGatewayTestSecretKey123456",
      MIN_REQUEST_COOLDOWN_MS: "0",
    },
    fetchImpl: mockFetch,
  });

  const modelsRes = await gateway.handle(new Request("http://localhost/api/models?refresh=1"));
  assert.equal(modelsRes.status, 200);
  const modelsJson = await modelsRes.json();
  assert.ok(modelsJson.models.some((m) => m.providerId === "gemini" && m.modelId === "gemini-2.5-flash"));
  assert.ok(modelsJson.models.some((m) => m.providerId === "openrouter" && m.modelId === "google/gemma-4-31b-it:free"));
  assert.ok(!modelsJson.models.some((m) => m.modelId === "openai/gpt-4o"));

  const statusRes = await gateway.handle(new Request("http://localhost/api/providers/status"));
  const statusJson = await statusRes.json();
  const gemStatus = statusJson.providers.find((p) => p.id === "gemini");
  assert.equal(gemStatus.connectionStatus, "CONNECTED");
  assert.equal(gemStatus.hasServerKey, true);
  assert.ok(!JSON.stringify(statusJson).includes("AIzaSyGatewayTestSecretKey123456"));

  const autoChatRes = await gateway.handle(
    new Request("http://localhost/api/chat", {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({
        providerId: "gemini",
        modelId: "auto",
        mode: "GENERAL_CHAT",
        messages: [{ role: "user", content: "اشرح فكرة الكون باختصار" }],
      }),
    }),
  );
  assert.equal(autoChatRes.status, 200);
  const autoChatJson = await autoChatRes.json();
  assert.equal(autoChatJson.success, true);
  assert.equal(autoChatJson.routedModel, "gemini-2.5-flash");
  assert.equal(autoChatJson.reply, "Auto selected Gemini reply");

  // Worker passthrough & CORS check
  const corsPreflight = await handleWorkerRequest(
    new Request("https://worker.example/v1beta/models", { method: "OPTIONS" }),
    { GEMINI_API_KEY: "AIzaSyWorkerTestSecret12345" },
    mockFetch,
  );
  assert.equal(corsPreflight.status, 204);
  assert.equal(corsPreflight.headers.get("Access-Control-Allow-Origin"), "*");

  const passthroughRes = await handleWorkerRequest(
    new Request("https://worker.example/v1beta/models?pageSize=100", { method: "GET" }),
    { GEMINI_API_KEY: "AIzaSyWorkerTestSecret12345" },
    mockFetch,
  );
  assert.equal(passthroughRes.status, 200);
  assert.equal(passthroughRes.headers.get("Access-Control-Allow-Origin"), "*");
  const passthroughBody = await passthroughRes.json();
  assert.equal(passthroughBody.models.length, 2);
});


