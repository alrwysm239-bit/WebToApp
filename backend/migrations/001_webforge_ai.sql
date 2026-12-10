-- WebForge AI Multi-Model Integration SQL Schema & Row-Level Security (PostgreSQL / Supabase / D1 compatible)
-- All secrets remain on server env/KMS; this table stores ONLY masked key labels, statuses, metadata, and user-isolated chats.

CREATE TABLE IF NOT EXISTS ai_providers (
    id TEXT PRIMARY KEY, -- 'chatgpt' | 'claude' | 'deepseek' | 'grok'
    display_name TEXT NOT NULL,
    vendor_name TEXT NOT NULL,
    base_url TEXT NOT NULL,
    is_enabled BOOLEAN NOT NULL DEFAULT TRUE,
    use_responses_api BOOLEAN NOT NULL DEFAULT FALSE,
    has_api_key BOOLEAN NOT NULL DEFAULT FALSE,
    masked_api_key TEXT NOT NULL DEFAULT '',
    connection_status TEXT NOT NULL DEFAULT 'NOT_CONFIGURED', -- NOT_CONFIGURED | UNTESTED | CONNECTED | ERROR
    last_tested_at BIGINT,
    last_error TEXT NOT NULL DEFAULT '',
    priority_order INT NOT NULL DEFAULT 0,
    updated_at BIGINT NOT NULL
);

CREATE TABLE IF NOT EXISTS ai_models (
    id TEXT PRIMARY KEY,
    provider_id TEXT NOT NULL REFERENCES ai_providers(id) ON DELETE CASCADE,
    model_id TEXT NOT NULL,
    display_name TEXT NOT NULL,
    is_enabled BOOLEAN NOT NULL DEFAULT TRUE,
    is_default BOOLEAN NOT NULL DEFAULT FALSE,
    supports_streaming BOOLEAN NOT NULL DEFAULT TRUE,
    supports_vision BOOLEAN NOT NULL DEFAULT FALSE,
    supports_code_tools BOOLEAN NOT NULL DEFAULT TRUE,
    supports_reasoning BOOLEAN NOT NULL DEFAULT FALSE,
    use_responses_api BOOLEAN NOT NULL DEFAULT FALSE,
    context_window INT NOT NULL DEFAULT 128000,
    max_output_tokens INT NOT NULL DEFAULT 8192,
    input_cost_per_1m_usd NUMERIC(10, 4) NOT NULL DEFAULT 0,
    output_cost_per_1m_usd NUMERIC(10, 4) NOT NULL DEFAULT 0,
    updated_at BIGINT NOT NULL,
    UNIQUE (provider_id, model_id)
);

CREATE TABLE IF NOT EXISTS ai_conversations (
    id TEXT PRIMARY KEY,
    user_id TEXT NOT NULL,
    title TEXT NOT NULL,
    mode TEXT NOT NULL DEFAULT 'GENERAL_CHAT', -- 'GENERAL_CHAT' | 'AI_PROGRAMMER'
    provider_id TEXT NOT NULL DEFAULT 'chatgpt',
    model_id TEXT NOT NULL DEFAULT 'gpt-4o-mini',
    attached_project_id BIGINT,
    attached_project_name TEXT NOT NULL DEFAULT '',
    is_archived BOOLEAN NOT NULL DEFAULT FALSE,
    created_at BIGINT NOT NULL,
    updated_at BIGINT NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_ai_conversations_user_updated
    ON ai_conversations (user_id, updated_at DESC);

CREATE TABLE IF NOT EXISTS ai_messages (
    id TEXT PRIMARY KEY,
    conversation_id TEXT NOT NULL REFERENCES ai_conversations(id) ON DELETE CASCADE,
    user_id TEXT NOT NULL,
    role TEXT NOT NULL, -- 'user' | 'assistant' | 'system'
    content TEXT NOT NULL,
    provider_id TEXT,
    model_id TEXT,
    mode TEXT NOT NULL DEFAULT 'GENERAL_CHAT',
    token_input INT NOT NULL DEFAULT 0,
    token_output INT NOT NULL DEFAULT 0,
    estimated_cost_usd NUMERIC(12, 6) NOT NULL DEFAULT 0,
    file_patches_json TEXT NOT NULL DEFAULT '[]',
    has_image_attachment BOOLEAN NOT NULL DEFAULT FALSE,
    attached_file_name TEXT,
    status TEXT NOT NULL DEFAULT 'COMPLETED', -- 'STREAMING' | 'COMPLETED' | 'CANCELLED' | 'ERROR'
    error_message TEXT,
    created_at BIGINT NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_ai_messages_conv_created
    ON ai_messages (conversation_id, created_at ASC);

CREATE TABLE IF NOT EXISTS ai_user_preferences (
    user_id TEXT PRIMARY KEY,
    preferred_provider_id TEXT NOT NULL DEFAULT 'chatgpt',
    preferred_model_id TEXT NOT NULL DEFAULT 'gpt-4o-mini',
    preferred_mode TEXT NOT NULL DEFAULT 'GENERAL_CHAT',
    temperature NUMERIC(3, 2) NOT NULL DEFAULT 0.60,
    reply_language TEXT NOT NULL DEFAULT 'auto',
    auto_attach_project BOOLEAN NOT NULL DEFAULT TRUE,
    updated_at BIGINT NOT NULL
);

CREATE TABLE IF NOT EXISTS ai_usage_logs (
    id TEXT PRIMARY KEY,
    user_id TEXT NOT NULL,
    conversation_id TEXT,
    provider_id TEXT NOT NULL,
    model_id TEXT NOT NULL,
    mode TEXT NOT NULL,
    token_input INT NOT NULL DEFAULT 0,
    token_output INT NOT NULL DEFAULT 0,
    estimated_cost_usd NUMERIC(12, 6) NOT NULL DEFAULT 0,
    latency_ms INT NOT NULL DEFAULT 0,
    status TEXT NOT NULL, -- 'OK' | 'ERROR' | 'QUOTA_BLOCKED' | 'RATE_LIMITED'
    error_code TEXT,
    error_summary TEXT,
    created_at BIGINT NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_ai_usage_user_created
    ON ai_usage_logs (user_id, created_at DESC);

CREATE TABLE IF NOT EXISTS ai_admin_settings (
    id TEXT PRIMARY KEY DEFAULT 'global',
    multi_model_enabled BOOLEAN NOT NULL DEFAULT TRUE,
    emergency_stop BOOLEAN NOT NULL DEFAULT FALSE,
    default_provider_id TEXT NOT NULL DEFAULT 'chatgpt',
    default_model_id TEXT NOT NULL DEFAULT 'gpt-4o-mini',
    daily_user_message_limit INT NOT NULL DEFAULT 100,
    daily_user_token_limit INT NOT NULL DEFAULT 250000,
    monthly_user_token_limit INT NOT NULL DEFAULT 3000000,
    global_daily_token_limit INT NOT NULL DEFAULT 5000000,
    quota_warning_percent INT NOT NULL DEFAULT 80,
    rate_limit_per_minute INT NOT NULL DEFAULT 20,
    max_payload_bytes INT NOT NULL DEFAULT 4194304,
    updated_by TEXT NOT NULL,
    updated_at BIGINT NOT NULL
);

-- Postgres Row-Level Security (RLS) when deployed with Supabase/PostgreSQL auth.uid():
-- ALTER TABLE ai_conversations ENABLE ROW LEVEL SECURITY;
-- ALTER TABLE ai_messages ENABLE ROW LEVEL SECURITY;
-- ALTER TABLE ai_user_preferences ENABLE ROW LEVEL SECURITY;
-- ALTER TABLE ai_usage_logs ENABLE ROW LEVEL SECURITY;
-- CREATE POLICY user_own_conversations ON ai_conversations FOR ALL USING (user_id = current_setting('app.current_user_id', true));
-- CREATE POLICY user_own_messages ON ai_messages FOR ALL USING (user_id = current_setting('app.current_user_id', true));
-- CREATE POLICY user_own_prefs ON ai_user_preferences FOR ALL USING (user_id = current_setting('app.current_user_id', true));
-- CREATE POLICY user_own_usage ON ai_usage_logs FOR SELECT USING (user_id = current_setting('app.current_user_id', true));
