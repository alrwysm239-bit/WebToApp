import http from "node:http";
import { AIProviderGateway } from "./gateway/AIProviderGateway.mjs";

const port = Number(process.env.PORT || 8787);
const gateway = new AIProviderGateway({ env: process.env });

const server = http.createServer(async (req, res) => {
  try {
    const protocol = req.headers["x-forwarded-proto"] || "http";
    const host = req.headers.host || `127.0.0.1:${port}`;
    const url = `${protocol}://${host}${req.url || "/"}`;

    const chunks = [];
    for await (const chunk of req) {
      chunks.push(chunk);
    }
    const rawBody = chunks.length > 0 ? Buffer.concat(chunks) : undefined;
    const headers = new Headers();
    for (const [k, v] of Object.entries(req.headers)) {
      if (v !== undefined) headers.set(k, Array.isArray(v) ? v.join(",") : String(v));
    }

    const webReq = new Request(url, {
      method: req.method || "GET",
      headers,
      body: req.method === "GET" || req.method === "HEAD" ? undefined : rawBody,
    });

    const webRes = await gateway.handle(webReq);
    res.writeHead(webRes.status, Object.fromEntries(webRes.headers.entries()));
    if (!webRes.body) {
      res.end();
      return;
    }
    const reader = webRes.body.getReader();
    while (true) {
      const { value, done } = await reader.read();
      if (done) break;
      res.write(Buffer.from(value));
    }
    res.end();
  } catch (err) {
    res.writeHead(500, { "Content-Type": "application/json" });
    res.end(JSON.stringify({ error: { message: err?.message || "Server error" } }));
  }
});

server.listen(port, () => {
  console.log(`WebForge AI Gateway listening on http://0.0.0.0:${port}`);
});
