# Third-party notices

Wallet uses the following components. Each remains under its own license.

| Component | License |
|---|---|
| AndroidX (Core, Activity, Lifecycle, Navigation, Room, DataStore, WorkManager, Biometric, Fragment) | Apache License 2.0 |
| Jetpack Compose (UI, Material 3, Material Icons) | Apache License 2.0 |
| Hilt and Dagger | Apache License 2.0 |
| Kotlin and kotlinx.coroutines | Apache License 2.0 |
| MediaPipe LLM Inference (`com.google.mediapipe:tasks-genai`) | Apache License 2.0 |
| Guava and Protocol Buffers (used by MediaPipe) | Apache License 2.0 / BSD 3-Clause |
| ML Kit GenAI Prompt API (Gemini Nano) | [ML Kit Terms of Service](https://developers.google.com/ml-kit/terms) |

## Optional AI model

The optional offline model, Qwen 2.5 0.5B Instruct (8-bit, converted to MediaPipe format by the [LiteRT community](https://huggingface.co/litert-community/Qwen2.5-0.5B-Instruct)), is **not** part of this repository and is not covered by its MIT license. It is released by Alibaba Cloud (Qwen team) under the [Apache License 2.0](https://huggingface.co/Qwen/Qwen2.5-0.5B-Instruct/blob/main/LICENSE). It is redistributed unmodified as an asset of this repository's [model release](https://github.com/zayanzaman/Wallet/releases/tag/model-qwen2.5-0.5b-v1), together with a copy of its licence. Wallet is not affiliated with or endorsed by Alibaba Cloud.

## Cloud AI services

Google Gemini and Groq are optional services that you connect with your own API key. Your use of them is governed by their own terms: [Gemini API terms](https://ai.google.dev/gemini-api/terms), [Groq terms](https://groq.com/terms-of-use/). Wallet is not affiliated with or endorsed by Google or Groq.
