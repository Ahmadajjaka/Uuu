# NOVA AI Secure Backend Proxy

Proxies Android requests to **Numes AI** (`https://api.numes.ai/api/v1/chat/completions`) while keeping `NUMES_API_KEY` strictly server-side.

## Endpoints

- `GET /health` — Service health, model config, and aggregate counters (no secrets).
- `GET /api/v1/capabilities` — Reports verified model capabilities (`deepseek/deepseek-v4.1-flash:free`).
- `POST /api/v1/chat/completions` — OpenAI-compatible SSE streaming & JSON proxy with rate limiting, 45s timeout, and zero paid-model auto-fallback.
- `POST /api/v1/search` — Web search proxy for Smart AI Router online lookup.

## Deploy on Render

1. Push this repository to GitHub (via AI Studio export/GitHub push).
2. In Render Dashboard, choose **New + -> Blueprint** (auto-uses `/render.yaml`) or **New + -> Web Service** with **Root Directory** = `backend`, **Build Command** = `npm install --include=dev && npm run build`, **Start Command** = `npm start`, and **Health Check Path** = `/health`.
3. Add environment variable `NUMES_API_KEY` with your Numes API key.
4. Copy the generated `https://<service>.onrender.com` URL into **NOVA AI -> Settings -> Backend Proxy URL** and tap **Verify Backend Proxy**.

