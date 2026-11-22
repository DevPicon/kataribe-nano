# Kataribe Nano

An offline-first, AI-narrated tabletop RPG for Android and iOS, built with
Kotlin Multiplatform and on-device LLM inference via LiteRT-LM.

No cloud. No server. The model runs on your device.

---

## What is this?

Kataribe Nano is a turn-based RPG where a local language model narrates the
outcome of your actions — but never decides them. A deterministic game engine
resolves dice rolls, combat, and progression. The model's only job is to
describe what happens next in 2–5 sentences.

> The engine resolves. The model narrates.

The project has four explicit purposes:

1. **Learning platform** — hands-on exploration of on-device LLM inference,
   RAG memory, vector retrieval, and context management on mobile hardware.
2. **Architecture experiment** — a production-minded Kotlin Multiplatform
   architecture under real constraints (token budgets, memory pressure,
   sandboxed storage, no network).
3. **Conference and demo project** — built to be shown publicly and discussed
   in technical talks.
4. **Teaching resource** — source code and internal documentation written to
   explain how RAG, embeddings, hybrid retrieval, and local inference actually
   work in a real mobile app.

---

## Technical highlights

- **Offline inference** — after the one-time model download, all inference runs
  locally using LiteRT-LM. No API keys, server, or telemetry is required for
  gameplay; the first download needs network access.
- **Kotlin Multiplatform** — shared game engine, UI, RAG pipeline, and memory
  system across Android and iOS. Platform-specific code is limited to the
  LiteRT-LM integration layer.
- **Compose Multiplatform UI** — single UI codebase for both platforms.
- **Deterministic game engine** — dice rolls, action resolution, stat
  calculations, and progression are fully deterministic. The LLM has no
  influence over game outcomes.
- **RAG memory system** — a deterministic, file-persisted retrieval pipeline
  with lexical/vector hybrid scoring, cosine similarity, and retrieval
  observability. The current hash-based vectors are not neural semantic
  embeddings. No vector database — linear scan is intentional at this dataset
  size to keep the mechanics visible.
- **Small context strategy** — each narration prompt is assembled from the
  current scene, a condensed recap, retrieved lore, and character state.
  Full game history is never sent to the model.
- **Debug tooling** — lore inspector, prompt inspector, clipboard export,
  and per-turn timing logs for observability during development.

---

## Architecture overview

```
┌─────────────────────────────────────────────────────┐
│                  Shared (commonMain)                 │
│  Game Engine · Character System · Dice · Recap       │
│  RAG Pipeline · Memory Store · Prompt Builder        │
│  Compose Multiplatform UI                            │
├──────────────────────┬──────────────────────────────┤
│   androidMain        │          iosMain              │
│   LiteRT-LM Android  │   LiteRT-LM iOS (Swift bridge)│
│   Model download     │   Model download              │
│   SHA-256 verify     │   SHA-256 verify              │
└──────────────────────┴──────────────────────────────┘
```

Platform-specific code is limited to model loading, native inference APIs,
and hardware-accelerated session management. Everything else is shared.

---

## Tech stack

| Layer | Technology |
|---|---|
| Language | Kotlin 2.3.21 |
| Multiplatform | Kotlin Multiplatform |
| UI | Compose Multiplatform 1.11.0 |
| Inference (Android) | LiteRT-LM Android `0.15.0` |
| Inference (iOS) | LiteRT-LM Swift Overlay `v0.12.0` (local package) |
| Model | Gemma 4 E2B (`.litertlm` format) |
| Android min SDK | API 24 (Android 7.0) |
| iOS deployment target | iOS 18.5 |
| Build system | Gradle 9 + Xcode 16 |

---

## Requirements

**Android:**
- Android Studio Meerkat or later
- Android device or emulator (API 24+)
- At least 3 GB of free storage for the model and setup headroom

**iOS:**
- Xcode 16 or later
- Physical iOS device running iOS 18.5+ (LiteRT-LM requires device hardware)
- At least 3 GB of free storage for the model and setup headroom
- Apple Developer account (free tier is sufficient for personal device)

---

## Building

**Android**

Open the project in Android Studio and run the `androidApp` configuration,
or build from the command line:

```bash
./gradlew :androidApp:assembleDebug
```

**iOS**

Open `iosApp/iosApp.xcodeproj` in Xcode, set your Team ID in
`iosApp/Configuration/Config.xcconfig`, select your device, and run.

The Kotlin shared framework is built automatically by the Xcode build phase.

---

## Model setup

Kataribe Nano uses **Gemma 4 E2B** in LiteRT-LM format. The model is not
included in the repository and must be downloaded separately.

On first launch, the app's model setup screen guides you through the download.
The model file is about 2.59 GB (2.41 GiB) and is downloaded directly to the
device's sandboxed storage. SHA-256 integrity verification runs automatically
after download; subsequent warm loads use a metadata-checked `.verify` sidecar
and re-hash whenever the descriptor, size, or modification time changes.

See the [Android offline CPU baseline and reproduction steps](internal-docs/testing/android-litert-validation.md#offline-cpu-baseline-2026-11-22).

The model is governed by [Google's Gemma Terms of Use](https://ai.google.dev/gemma/terms),
which are separate from this project's Apache 2.0 license.

---

## Concept documentation

New to the project? The [`docs/`](docs/) directory contains concept
explanations with Mermaid diagrams covering every key idea:

- [System Architecture](docs/concepts/01-architecture.md)
- [On-Device Inference](docs/concepts/02-on-device-inference.md)
- [Kotlin Multiplatform](docs/concepts/03-kotlin-multiplatform.md)
- [Game Engine](docs/concepts/04-game-engine.md)
- [RAG Pipeline](docs/concepts/05-rag-pipeline.md)
- [Context Management](docs/concepts/06-context-management.md)
- [Embeddings and Retrieval](docs/concepts/07-embeddings-retrieval.md)

---

## Status

Active MVP development. Core systems are functional on both platforms:

- [x] Character creation
- [x] Deterministic game engine (dice, action resolution, stats)
- [ ] On-device narration physical validation (Android + iOS integration exists)
- [x] Deterministic RAG memory pipeline (extraction, hash vectors, hybrid retrieval)
- [x] Durable campaign snapshot persistence
- [x] Session recap and context management
- [x] Model setup with download, verification, and load flow
- [ ] Cross-platform performance tuning (blocked pending model/device session)
- [ ] Store publication (planned)

---

## License

This project is licensed under the Apache License, Version 2.0.
See [LICENSE](LICENSE) for the full text.

The Gemma 4 E2B model is governed by a separate license
([Google Gemma Terms of Use](https://ai.google.dev/gemma/terms))
and is not covered by or distributed under this project's Apache 2.0 license.
