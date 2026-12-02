# NOVA AI — Your Personal Intelligence

Hybrid Personal AI Assistant for Android (Kotlin + Jetpack Compose) combining **DeepSeek V4.1 Flash** via **Numes AI** secure proxy with local **llama.cpp GGUF** models, **Arabic-first RTL** 3D Glassmorphic UI, **Global Floating Voice AI**, **Smart Memory**, **AI Files Center**, **Life Management**, **7 Multi-Step AI Agents**, and optional **Google Sign-In + Firestore** cloud sync (with full **Guest Mode**).

## Project Structure

- `/app` — Native Android application (`com.aistudio.novaai.k7m4xp`)
- `/backend` — Deployable Node.js/TypeScript Express proxy protecting `NUMES_API_KEY`
- `/docs` — Setup guides for Numes AI, Local GGUF models, and APK building/testing
- `/firestore.rules` & `/firebase-blueprint.json` — Zero-trust Firestore rules for optional sync

## Building the Android APK

```bash
gradle :app:assembleDebug
```

The APK is output to `app/build/outputs/apk/debug/app-debug.apk`.

## Running Automated Tests

```bash
# Local JVM + Robolectric tests
gradle :app:testDebugUnitTest

# Firestore security rules tests (with emulator on 127.0.0.1:8085)
FIRESTORE_EMULATOR_HOST="127.0.0.1:8085" node --test firestore.test.js
```
