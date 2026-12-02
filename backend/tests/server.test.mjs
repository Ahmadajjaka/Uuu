import { test } from "node:test";
import assert from "node:assert/strict";
import http from "node:http";

process.env.NODE_ENV = "test";
process.env.DEFAULT_MODEL = "deepseek/deepseek-v4.1-flash:free";
process.env.ALLOW_PAID_FALLBACK = "false";

const imported = await import("../dist/server.js");
const app = imported.default?.default || imported.default;

function withServer(fn) {
  return new Promise((resolve, reject) => {
    const server = http.createServer(app);
    server.listen(0, "127.0.0.1", async () => {
      const addr = server.address();
      const baseUrl = `http://127.0.0.1:${addr.port}`;
      try {
        await fn(baseUrl);
        server.closeAllConnections?.();
        server.close(resolve);
      } catch (err) {
        server.closeAllConnections?.();
        server.close(() => reject(err));
      }
    });
  });
}

test("GET /health reports default free model without exposing secrets", async () => {
  await withServer(async (baseUrl) => {
    const res = await fetch(`${baseUrl}/health`);
    assert.equal(res.status, 200);
    const body = await res.json();
    assert.equal(body.defaultModel, "deepseek/deepseek-v4.1-flash:free");
    assert.equal(body.allowPaidFallback, false);
    assert.equal("NUMES_API_KEY" in body, false);
  });
});

test("GET /api/v1/capabilities reports conservative DeepSeek flags", async () => {
  await withServer(async (baseUrl) => {
    const res = await fetch(`${baseUrl}/api/v1/capabilities`);
    assert.equal(res.status, 200);
    const body = await res.json();
    assert.equal(body.provider, "Numes AI");
    assert.equal(body.streaming, true);
    assert.equal(body.visionDirect, false);
    assert.equal(body.paidFallbackAllowed, false);
  });
});

test("POST /api/v1/chat/completions fails cleanly when NUMES_API_KEY is unset", async () => {
  delete process.env.NUMES_API_KEY;
  await withServer(async (baseUrl) => {
    const res = await fetch(`${baseUrl}/api/v1/chat/completions`, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({
        model: "deepseek/deepseek-v4.1-flash:free",
        messages: [{ role: "user", content: "مرحباً" }],
      }),
    });
    assert.equal(res.status, 503);
    const body = await res.json();
    assert.equal(body.error.freeModelUnavailable, true);
  });
});
