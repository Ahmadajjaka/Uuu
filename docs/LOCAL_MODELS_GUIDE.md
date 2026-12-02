# Local AI Models (GGUF & llama.cpp) Guide

NOVA AI includes a real on-device inference engine (`LocalModelManager` + `llama.cpp` JNI bridge via `Llamatik`) that executes quantized `.gguf` models offline inside Android.

## Supported Categories (A–F)

| Category | Model | Family | Approx. Download | Est. RAM | Languages |
|---|---|---|---|---|---|
| A. General Chat | Qwen 2.5 0.5B Instruct (Q4_K_M) | Qwen | ~398 MB | ~750 MB | AR / EN / 29+ |
| B. Reasoning | Qwen 2.5 1.5B Instruct (Q4_K_M) | Qwen | ~986 MB | ~1.5 GB | AR / EN |
| C. Coding | Qwen 2.5 Coder 1.5B Instruct (Q4_K_M) | Qwen | ~986 MB | ~1.5 GB | Code / AR / EN |
| D. Arabic Language | Gemma 2 2B Instruct (Q4_K_M) | Gemma | ~1.63 GB | ~2.4 GB | AR / EN |
| E. Vision / Lightweight | Llama 3.2 1B Instruct (Q4_K_M) | Llama | ~770 MB | ~1.2 GB | Multilingual |
| F. Embedding | All-MiniLM-L6-v2 (GGUF F16) | MiniLM | ~46 MB | ~150 MB | Semantic Vectors |

## Safety & Memory Rules

1. **No Auto-Downloads**: Large `.gguf` files are never downloaded without explicit user confirmation in **Local Model Manager**.
2. **Integrity Verification**: Downloaded and imported `.gguf` files are verified for valid `GGUF` magic bytes (`0x46554747`) and SHA-256 digest when configured.
3. **Single Heavy Model Guard**: Loading a new model automatically unloads any active heavy GGUF model from memory to prevent OOM crashes on low-RAM phones.
4. **Custom GGUF Import**: You can also import a local `.gguf` file directly from device storage using Android's Storage Access Framework (`OpenDocument`).
5. **Voice Recognition**: Uses Android `SpeechRecognizer` + `TextToSpeech` out of the box, with optional Whisper/Sherpa offline model support when local speech assets are installed.
