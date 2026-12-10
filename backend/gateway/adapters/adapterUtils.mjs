export function sanitizeSecretError(text = "", secrets = []) {
  let out = String(text || "");
  for (const s of secrets) {
    if (s && s.length >= 6) {
      out = out.split(s).join("[REDACTED]");
    }
  }
  return out
    .replace(/Bearer\s+[A-Za-z0-9._\-]+/gi, "Bearer [REDACTED]")
    .replace(/x-goog-api-key[:=]\s*[A-Za-z0-9._\-]+/gi, "x-goog-api-key: [REDACTED]")
    .replace(/AIza[A-Za-z0-9_\-]{12,}/g, "AIza[REDACTED]")
    .replace(/sk-[A-Za-z0-9_\-]{8,}/g, "sk-[REDACTED]")
    .replace(/xai-[A-Za-z0-9_\-]{8,}/g, "xai-[REDACTED]");
}

export function maskApiKey(key) {
  const clean = String(key || "").trim();
  if (!clean) return "";
  if (clean.length <= 8) return "••••";
  return `${clean.slice(0, 5)}••••${clean.slice(-4)}`;
}

export class ProviderGatewayError extends Error {
  constructor(message, { status = 502, code = "PROVIDER_ERROR", retryable = false, providerId = "" } = {}) {
    super(message);
    this.name = "ProviderGatewayError";
    this.status = status;
    this.code = code;
    this.retryable = retryable;
    this.providerId = providerId;
  }
}

export function classifyHttpFailure(providerId, status, rawBody, secrets = []) {
  const safeBody = sanitizeSecretError(rawBody, secrets).slice(0, 400);
  let extracted = "";
  try {
    const parsed = JSON.parse(rawBody);
    extracted = parsed?.error?.message || parsed?.message || "";
  } catch {
    extracted = "";
  }
  const detail = sanitizeSecretError(extracted || safeBody, secrets).trim();
  if (status === 401 || status === 403) {
    return new ProviderGatewayError(
      `Invalid or unauthorized ${providerId} API key on server.`,
      { status: 401, code: "PROVIDER_AUTH_FAILED", retryable: false, providerId },
    );
  }
  if (status === 429) {
    return new ProviderGatewayError(
      detail || `${providerId} rate limit or quota exceeded.`,
      { status: 429, code: "PROVIDER_RATE_LIMITED", retryable: true, providerId },
    );
  }
  if (status === 400 || status === 422) {
    return new ProviderGatewayError(
      detail || `Invalid request payload for ${providerId}.`,
      { status: 400, code: "PROVIDER_BAD_REQUEST", retryable: false, providerId },
    );
  }
  if (status >= 500) {
    return new ProviderGatewayError(
      detail || `${providerId} upstream service unavailable (HTTP ${status}).`,
      { status: 502, code: "PROVIDER_UPSTREAM_5XX", retryable: true, providerId },
    );
  }
  return new ProviderGatewayError(
    detail || `${providerId} request failed (HTTP ${status}).`,
    { status: status || 502, code: "PROVIDER_ERROR", retryable: false, providerId },
  );
}

export async function* parseSseStream(bodyStream) {
  if (!bodyStream) return;
  const reader = bodyStream.getReader();
  const decoder = new TextDecoder("utf-8");
  let buffer = "";
  let currentEvent = "";
  let dataLines = [];

  const flushEvent = () => {
    if (dataLines.length === 0) {
      currentEvent = "";
      return null;
    }
    const payload = dataLines.join("\n").trim();
    const event = currentEvent;
    currentEvent = "";
    dataLines = [];
    if (!payload) return null;
    return { event, data: payload };
  };

  while (true) {
    const { value, done } = await reader.read();
    if (done) break;
    buffer += decoder.decode(value, { stream: true });
    let newlineIndex = buffer.indexOf("\n");
    while (newlineIndex >= 0) {
      const rawLine = buffer.slice(0, newlineIndex).replace(/\r$/, "");
      buffer = buffer.slice(newlineIndex + 1);
      if (rawLine === "") {
        const evt = flushEvent();
        if (evt) yield evt;
      } else if (rawLine.startsWith("event:")) {
        currentEvent = rawLine.slice(6).trim();
      } else if (rawLine.startsWith("data:")) {
        dataLines.push(rawLine.slice(5).trimStart());
      }
      newlineIndex = buffer.indexOf("\n");
    }
  }
  if (buffer.trim()) {
    const tail = buffer.replace(/\r$/, "");
    if (tail.startsWith("data:")) dataLines.push(tail.slice(5).trimStart());
  }
  const last = flushEvent();
  if (last) yield last;
}

export async function fetchWithTimeoutAndRetry(
  fetchImpl,
  url,
  options,
  { timeoutMs = 60000, maxRetries = 1, signal = undefined } = {},
) {
  let attempt = 0;
  while (true) {
    const controller = new AbortController();
    const onAbort = () => controller.abort();
    if (signal) {
      if (signal.aborted) controller.abort();
      else signal.addEventListener("abort", onAbort, { once: true });
    }
    const timer = setTimeout(() => controller.abort(new Error("Request timeout")), timeoutMs);
    try {
      const response = await fetchImpl(url, { ...options, signal: controller.signal });
      clearTimeout(timer);
      if (signal) signal.removeEventListener("abort", onAbort);
      if ((response.status === 429 || response.status >= 500) && attempt < maxRetries) {
        attempt += 1;
        await new Promise((r) => setTimeout(r, 400 * attempt));
        continue;
      }
      return response;
    } catch (err) {
      clearTimeout(timer);
      if (signal) signal.removeEventListener("abort", onAbort);
      if (signal?.aborted) throw err;
      const isAbortTimeout = err?.name === "AbortError" || String(err?.message || "").includes("timeout");
      if (isAbortTimeout && attempt < maxRetries) {
        attempt += 1;
        continue;
      }
      throw isAbortTimeout
        ? new ProviderGatewayError("Upstream AI provider timed out.", { status: 504, code: "PROVIDER_TIMEOUT", retryable: true })
        : err;
    }
  }
}
