# Numes AI & Backend Proxy Setup Guide

NOVA AI connects to **Numes AI** (`https://api.numes.ai/api/v1/chat/completions`) using the default free model:

- **Default Model ID**: `deepseek/deepseek-v4.1-flash:free`
- **Security Policy**: `NUMES_API_KEY` is **never** packaged into the Android APK. All cloud requests travel over HTTPS to the `/backend` proxy server.

## 1. Deploy the Backend Proxy

1. Navigate to `/backend`:
   ```bash
   cd backend
   cp .env.example .env
   ```
2. Set `NUMES_API_KEY` in `backend/.env` (or in your cloud platform secrets such as Cloud Run / Railway / Render / Fly.io):
   ```env
   NUMES_API_KEY=sk-numes-your-key-here
   DEFAULT_MODEL=deepseek/deepseek-v4.1-flash:free
   ALLOW_PAID_FALLBACK=false
   ```
3. Build and start locally or via Docker:
   ```bash
   npm install
   npm run build
   npm start
   ```
   Or deploy via Docker:
   ```bash
   docker build -t nova-ai-backend .
   docker run -p 8080:8080 -e NUMES_API_KEY=your_key nova-ai-backend
   ```

## 2. Connect the Android App

1. Open **NOVA AI -> Settings -> Cloud AI Provider**.
2. Set **Backend Proxy Base URL** to your deployed HTTPS endpoint (e.g. `https://your-nova-proxy.run.app`, or `http://10.0.2.2:8080` when testing on a local Android emulator against your workstation).
3. Tap **Test Capabilities** to verify `/api/v1/capabilities` and `/health` without exposing secrets.
4. If the free model returns `401`, `403`, `404`, `429`, `500`, `502`, or `503`, NOVA AI displays a localized temporary-unavailability message with a **Retry** button and never switches silently to a paid model.
