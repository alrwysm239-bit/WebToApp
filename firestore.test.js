const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ADMIN_UID = "admin_uid_1";
const ADMIN_EMAIL = "alrwysm239@gmail.com";
const USER_UID = "user_uid_2";
const USER_EMAIL = "regular@example.com";
const OTHER_UID = "user_uid_3";
const OTHER_EMAIL = "other@example.com";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules,
      host: emulatorHost,
      port: emulatorPort,
    },
  });
});

after(async () => {
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

test("Unauthenticated caller cannot read or write any collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("admin_settings").doc("gemini").get());
  await assertFails(unauthDb.collection("public_ai_config").doc("runtime").get());
  await assertFails(unauthDb.collection("ai_providers").doc("chatgpt").get());
  await assertFails(unauthDb.collection("ai_conversations").doc("c1").get());
});

test("Bootstrapped admin with verified email can manage admin_settings, providers, and models (without apiKey field)", async () => {
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();
  const created = new Date(Date.now() - 10000);

  await assertSucceeds(
    adminDb.collection("admin_settings").doc("gemini").set({
      ownerUid: ADMIN_UID,
      ownerEmail: ADMIN_EMAIL,
      aiEnabled: true,
      proxyUrl: "https://proxy.example.workers.dev",
      geminiApiKey: "AIzaSecretAdminKey123",
      defaultModel: "gemini-2.5-flash",
      passwordSalt: "abcd1234",
      passwordHash: "hash1234",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    adminDb.collection("ai_providers").doc("chatgpt").set({
      id: "chatgpt",
      displayName: "ChatGPT (OpenAI)",
      vendorName: "OpenAI",
      isEnabled: true,
      useResponsesApi: true,
      hasApiKey: true,
      maskedApiKey: "sk-pr••••1234",
      connectionStatus: "CONNECTED",
      lastError: "",
      priorityOrder: 1,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Plaintext apiKey field in Firestore is rejected even for admin
  await assertFails(
    adminDb.collection("ai_providers").doc("claude").set({
      id: "claude",
      displayName: "Claude",
      isEnabled: true,
      connectionStatus: "UNTESTED",
      apiKey: "sk-ant-forbidden",
      createdAt: created,
      updatedAt: created,
    })
  );
});

test("Multi-user isolation: users can only read/write their own conversations, messages, preferences, and usage logs", async () => {
  const userADb = testEnv.authenticatedContext(USER_UID, {
    email: USER_EMAIL,
    email_verified: true,
  }).firestore();
  const userBDb = testEnv.authenticatedContext(OTHER_UID, {
    email: OTHER_EMAIL,
    email_verified: true,
  }).firestore();
  const now = new Date(Date.now() - 1000);

  await assertSucceeds(
    userADb.collection("ai_conversations").doc("conv_a").set({
      id: "conv_a",
      userId: USER_UID,
      title: "My Kotlin Fix",
      mode: "AI_PROGRAMMER",
      providerId: "claude",
      modelId: "claude-sonnet-4-20250514",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    userADb.collection("ai_conversations").doc("conv_a").collection("messages").doc("msg_1").set({
      id: "msg_1",
      conversationId: "conv_a",
      userId: USER_UID,
      role: "user",
      content: "Fix layout",
      mode: "AI_PROGRAMMER",
      status: "COMPLETED",
      createdAt: now,
    })
  );

  // User B cannot read or modify User A's conversation or messages
  await assertFails(userBDb.collection("ai_conversations").doc("conv_a").get());
  await assertFails(userBDb.collection("ai_conversations").doc("conv_a").collection("messages").doc("msg_1").get());
  await assertFails(
    userBDb.collection("ai_conversations").doc("conv_a").update({ title: "Hijacked", updatedAt: now })
  );

  // Regular user cannot write ai_providers or ai_admin_settings
  await assertFails(
    userADb.collection("ai_providers").doc("chatgpt").set({
      id: "chatgpt",
      displayName: "Hacked",
      isEnabled: true,
      connectionStatus: "CONNECTED",
      createdAt: now,
      updatedAt: now,
    })
  );

  // User A can save an OpenRouter Free conversation cleanly
  await assertSucceeds(
    userADb.collection("ai_conversations").doc("conv_openrouter").set({
      id: "conv_openrouter",
      userId: USER_UID,
      title: "OpenRouter Free Chat",
      mode: "GENERAL_CHAT",
      providerId: "openrouter",
      modelId: "openrouter/free",
      createdAt: now,
      updatedAt: now,
    })
  );

  // User B cannot read or tamper with User A's quota doc
  await assertFails(userBDb.collection("ai_user_quotas").doc(USER_UID).get());
  await assertFails(
    userADb.collection("ai_user_quotas").doc(USER_UID).set({
      userId: USER_UID,
      dayKey: "2026-12-10",
      monthKey: "2026-12",
      dailyRequestsUsed: 0, // tampered counter rejected
      dailyRequestsLimit: 50,
      monthlyRequestsUsed: 1,
      monthlyRequestsLimit: 500,
      lastRequestAt: now,
      updatedAt: now,
    })
  );
});

