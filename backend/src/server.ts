import "dotenv/config";
import express, { Request, Response, NextFunction } from "express";
import cors from "cors";
import helmet from "helmet";
import crypto from "node:crypto";

const app = express();
const PORT = Number(process.env.PORT || 8080);
const NUMES_BASE_URL = (process.env.NUMES_BASE_URL || "https://api.numes.ai/api/v1").replace(/\/$/, "");
const DEFAULT_MODEL = process.env.DEFAULT_MODEL || "deepseek/deepseek-v4.1-flash:free";
const ALLOW_PAID_FALLBACK = process.env.ALLOW_PAID_FALLBACK === "true";
const RATE_LIMIT_WINDOW_MS = Number(process.env.RATE_LIMIT_WINDOW_MS || 60_000);
const RATE_LIMIT_MAX_REQUESTS = Number(process.env.RATE_LIMIT_MAX_REQUESTS || 30);
const NOVA_CLIENT_TOKEN = (process.env.NOVA_CLIENT_TOKEN || "").trim();

app.use(helmet());
app.use(cors());
app.use(express.json({ limit: "2mb" }));

interface RateBucket {
  count: number;
  resetAt: number;
}

const rateBuckets = new Map<string, RateBucket>();

interface UsageStats {
  totalRequests: number;
  successfulRequests: number;
  failedRequests: number;
  lastErrorStatus: number | null;
  lastErrorAt: string | null;
}

const usageStats: UsageStats = {
  totalRequests: 0,
  successfulRequests: 0,
  failedRequests: 0,
  lastErrorStatus: null,
  lastErrorAt: null,
};

function sanitizeSessionHash(req: Request): string {
  const raw = (req.header("x-nova-session") || req.ip || "anonymous").toString();
  return crypto.createHash("sha256").update(raw).digest("hex").slice(0, 12);
}

function logEvent(event: string, details: Record<string, unknown>): void {
  // Never log API keys, auth headers, or raw user prompts
  console.log(
    JSON.stringify({
      ts: new Date().toISOString(),
      event,
      ...details,
    })
  );
}

function rateLimitMiddleware(req: Request, res: Response, next: NextFunction): void {
  const key = req.header("x-nova-session") || req.ip || "global";
  const now = Date.now();
  const bucket = rateBuckets.get(key);
  if (!bucket || now > bucket.resetAt) {
    rateBuckets.set(key, { count: 1, resetAt: now + RATE_LIMIT_WINDOW_MS });
    next();
    return;
  }
  if (bucket.count >= RATE_LIMIT_MAX_REQUESTS) {
    const retryAfterSec = Math.ceil((bucket.resetAt - now) / 1000);
    res.setHeader("Retry-After", String(retryAfterSec));
    res.status(429).json({
      error: {
        code: "RATE_LIMIT_EXCEEDED",
        status: 429,
        message: "Too many requests. Please retry shortly.",
        retryable: true,
        freeModelUnavailable: true,
      },
    });
    return;
  }
  bucket.count += 1;
  next();
}

function clientAuthMiddleware(req: Request, res: Response, next: NextFunction): void {
  if (!NOVA_CLIENT_TOKEN) {
    next();
    return;
  }
  const auth = req.header("x-nova-client-token") || "";
  if (auth !== NOVA_CLIENT_TOKEN) {
    res.status(401).json({
      error: {
        code: "UNAUTHORIZED_CLIENT",
        status: 401,
        message: "Invalid or missing NOVA client token.",
        retryable: false,
      },
    });
    return;
  }
  next();
}

app.get("/health", (_req: Request, res: Response) => {
  res.json({
    status: "ok",
    service: "nova-ai-backend",
    defaultModel: DEFAULT_MODEL,
    numesConfigured: Boolean(process.env.NUMES_API_KEY && process.env.NUMES_API_KEY.trim().length > 0),
    allowPaidFallback: ALLOW_PAID_FALLBACK,
    stats: usageStats,
  });
});

app.get("/api/v1/capabilities", (_req: Request, res: Response) => {
  // Conservative verified capability flags for deepseek/deepseek-v4.1-flash:free
  res.json({
    provider: "Numes AI",
    defaultModel: DEFAULT_MODEL,
    streaming: true,
    visionDirect: false,
    audioDirect: false,
    nativeToolCallingTested: false,
    maxContextTokens: 64000,
    paidFallbackAllowed: ALLOW_PAID_FALLBACK,
  });
});

app.post(
  "/api/v1/chat/completions",
  clientAuthMiddleware,
  rateLimitMiddleware,
  async (req: Request, res: Response) => {
    const startedAt = Date.now();
    const sessionHash = sanitizeSessionHash(req);
    usageStats.totalRequests += 1;

    const apiKey = (process.env.NUMES_API_KEY || "").trim();
    if (!apiKey) {
      usageStats.failedRequests += 1;
      usageStats.lastErrorStatus = 503;
      usageStats.lastErrorAt = new Date().toISOString();
      res.status(503).json({
        error: {
          code: "NUMES_KEY_NOT_CONFIGURED",
          status: 503,
          message: "Backend NUMES_API_KEY is not configured.",
          retryable: false,
          freeModelUnavailable: true,
        },
      });
      return;
    }

    const body = req.body || {};
    const messages = Array.isArray(body.messages) ? body.messages : null;
    if (!messages || messages.length === 0) {
      usageStats.failedRequests += 1;
      res.status(400).json({
        error: {
          code: "INVALID_MESSAGES",
          status: 400,
          message: "Request must include a non-empty messages array.",
          retryable: false,
        },
      });
      return;
    }

    const requestedModel = typeof body.model === "string" && body.model.trim().length > 0
      ? body.model.trim()
      : DEFAULT_MODEL;

    // Guard against silent fallback to paid models unless explicitly permitted
    const targetModel =
      !ALLOW_PAID_FALLBACK && !requestedModel.endsWith(":free") && requestedModel !== DEFAULT_MODEL
        ? DEFAULT_MODEL
        : requestedModel;

    const stream = body.stream !== false;
    const temperature = typeof body.temperature === "number" ? body.temperature : 0.7;
    const maxTokens = typeof body.max_tokens === "number" ? body.max_tokens : 2048;

    const controller = new AbortController();
    const timeout = setTimeout(() => controller.abort(), 45_000);

    try {
      const upstream = await fetch(`${NUMES_BASE_URL}/chat/completions`, {
        method: "POST",
        headers: {
          "Content-Type": "application/json",
          Authorization: `Bearer ${apiKey}`,
          Accept: stream ? "text/event-stream" : "application/json",
        },
        body: JSON.stringify({
          model: targetModel,
          messages,
          stream,
          temperature,
          max_tokens: maxTokens,
        }),
        signal: controller.signal,
      });

      if (!upstream.ok) {
        clearTimeout(timeout);
        const status = upstream.status;
        usageStats.failedRequests += 1;
        usageStats.lastErrorStatus = status;
        usageStats.lastErrorAt = new Date().toISOString();

        logEvent("numes_http_error", {
          sessionHash,
          model: targetModel,
          status,
          latencyMs: Date.now() - startedAt,
        });

        res.status(status).json({
          error: {
            code: `UPSTREAM_HTTP_${status}`,
            status,
            message:
              status === 429
                ? "Free model rate limit reached. Please try again soon."
                : status === 401 || status === 403
                  ? "Upstream authorization failed on backend."
                  : "Free cloud model is temporarily unavailable.",
            retryable: [408, 429, 500, 502, 503, 504].includes(status),
            freeModelUnavailable: true,
          },
        });
        return;
      }

      if (stream && upstream.body) {
        res.setHeader("Content-Type", "text/event-stream; charset=utf-8");
        res.setHeader("Cache-Control", "no-cache, no-transform");
        res.setHeader("Connection", "keep-alive");

        const reader = upstream.body.getReader();
        req.on("close", () => {
          controller.abort();
        });

        while (true) {
          const { done, value } = await reader.read();
          if (done) break;
          if (value) {
            res.write(Buffer.from(value));
          }
        }
        clearTimeout(timeout);
        usageStats.successfulRequests += 1;
        logEvent("numes_stream_complete", {
          sessionHash,
          model: targetModel,
          latencyMs: Date.now() - startedAt,
        });
        res.end();
        return;
      }

      const json = await upstream.json();
      clearTimeout(timeout);
      usageStats.successfulRequests += 1;
      logEvent("numes_completion", {
        sessionHash,
        model: targetModel,
        latencyMs: Date.now() - startedAt,
      });
      res.json(json);
    } catch (err: unknown) {
      clearTimeout(timeout);
      usageStats.failedRequests += 1;
      const isAbort = err instanceof Error && err.name === "AbortError";
      const status = isAbort ? 504 : 502;
      usageStats.lastErrorStatus = status;
      usageStats.lastErrorAt = new Date().toISOString();

      logEvent("numes_network_error", {
        sessionHash,
        model: targetModel,
        status,
        isAbort,
        latencyMs: Date.now() - startedAt,
      });

      if (!res.headersSent) {
        res.status(status).json({
          error: {
            code: isAbort ? "UPSTREAM_TIMEOUT" : "UPSTREAM_NETWORK_ERROR",
            status,
            message: isAbort
              ? "Cloud model request timed out."
              : "Could not reach Numes AI upstream.",
            retryable: true,
            freeModelUnavailable: true,
          },
        });
      } else {
        res.end();
      }
    }
  }
);

app.post("/api/v1/search", clientAuthMiddleware, rateLimitMiddleware, async (req: Request, res: Response) => {
  const query = typeof req.body?.query === "string" ? req.body.query.trim() : "";
  if (!query) {
    res.status(400).json({ error: { code: "EMPTY_QUERY", message: "Query is required" } });
    return;
  }

  try {
    const url = `https://api.duckduckgo.com/?q=${encodeURIComponent(query)}&format=json&no_html=1&skip_disambig=1`;
    const ddgRes = await fetch(url);
    const data = (await ddgRes.json()) as {
      Heading?: string;
      AbstractText?: string;
      AbstractURL?: string;
      RelatedTopics?: Array<{ Text?: string; FirstURL?: string }>;
    };
    const results: Array<{ title: string; snippet: string; url: string }> = [];
    if (data.AbstractText) {
      results.push({
        title: data.Heading || query,
        snippet: data.AbstractText,
        url: data.AbstractURL || "",
      });
    }
    for (const topic of (data.RelatedTopics || []).slice(0, 5)) {
      if (topic.Text) {
        results.push({
          title: topic.Text.split(" - ")[0] || query,
          snippet: topic.Text,
          url: topic.FirstURL || "",
        });
      }
    }
    res.json({ query, results });
  } catch {
    res.status(502).json({
      error: {
        code: "SEARCH_UPSTREAM_ERROR",
        message: "Web search service unavailable.",
        retryable: true,
      },
    });
  }
});

if (process.env.NODE_ENV !== "test") {
  app.listen(PORT, () => {
    logEvent("backend_started", { port: PORT, defaultModel: DEFAULT_MODEL });
  });
}

export default app;
