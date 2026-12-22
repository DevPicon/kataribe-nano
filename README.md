# Kataribe Nano

An offline-first, AI-narrated tabletop RPG for Android and iOS, built with
Kotlin Multiplatform and on-device LLM inference via LiteRT-LM.

No cloud. No server. The model runs on your device.

---

## What is this?

Kataribe Nano is a turn-based RPG where a local language model narrates the
outcome of your actions — but never decides them. A deterministic game engine
resolves dice rolls, action checks, and scene changes. The model picks the tone,
the order, and the relevant memories; the game renders the final text from
engine-confirmed results and known facts.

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

- **Offline inference** — after the model downloads, all inference runs
  locally using LiteRT-LM. No API keys, server, or telemetry is required for
  gameplay; only the downloads need network access.
- **Kotlin Multiplatform** — shared game engine, UI, RAG pipeline, and memory
  system across Android and iOS. Platform-specific code is limited to the
  LiteRT-LM integration layer.
- **Compose Multiplatform UI** — single UI codebase for both platforms.
- **Deterministic game engine** — dice rolls, action resolution, stat
  calculations, and progression are fully deterministic. The LLM has no
  influence over game outcomes.
- **Engine-grounded narration** — the model returns a small JSON plan of
  references, constrained by a native response schema. A shared validator checks
  every plan, and an invalid one is repaired from the same resolved turn without
  rerolling dice.
- **Semantic RAG memory** — engine-confirmed facts live in SQLite, scoped by
  campaign. EmbeddingGemma 2 produces normalized 256-dimensional vectors, and
  sqlite-vec retrieves them by cosine distance. If the embedding model is missing
  or invalid, the app reports it and uses basic deterministic retrieval instead.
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
│   SQLite via JNI     │   SQLite via cinterop         │
│   Model download     │   Model download              │
│   SHA-256 verify     │   SHA-256 verify              │
└──────────────────────┴──────────────────────────────┘
```

Platform-specific code is limited to model loading, native inference and SQLite
bridges, and platform services such as storage. Everything else is shared.

Memory is split into its own Gradle modules (`:memory:api`, `:memory:impl`,
`:memory:runtime`, `:memory:sqlite-native`, and the test-only `:memory:mocks`).
See [memory module boundaries](internal-docs/architecture/memory-modules.md).

---

## Tech stack

| Layer | Technology |
|---|---|
| Language | Kotlin 2.3.21 |
| Multiplatform | Kotlin Multiplatform |
| UI | Compose Multiplatform 1.11.0 |
| Inference (Android) | LiteRT-LM Android `0.20.0` |
| Inference (iOS) | LiteRT-LM Swift Overlay `v0.20.0` (local package) |
| Narration model | Gemma 4 E2B (`.litertlm` format) |
| Embedding model | EmbeddingGemma 2 text 270M (`.litertlm` format) |
| Memory storage | SQLite 3.54.1 + sqlite-vec 0.1.9 |
| Android min SDK | API 24 (Android 7.0) |
| iOS deployment target | iOS 18.5 |
| Build system | Gradle 9 + Xcode 16 |

---

## Requirements

**Android:**
- Android Studio Meerkat or later
- Android NDK `29.0.14206865` (builds the native SQLite library)
- Android device or emulator (API 24+, `arm64-v8a` or `x86_64`)
- Free storage for the ~2.6 GB model, plus room for the app and temporary download files

**iOS:**
- Xcode 16 or later
- iOS 18.5+ device, or an arm64 iOS Simulator (functional checks only; its
  timings do not represent a physical iPhone)
- Free storage for the ~2.6 GB model, plus room for the app and temporary download files
- Apple Developer account for running on a device (free tier is sufficient)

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

Kataribe Nano uses two models in LiteRT-LM format: **Gemma 4 E2B** for narration
and **EmbeddingGemma 2 text 270M** for semantic memory. Neither is included in
the repository.

On first launch, the app's model setup screen guides you through the download.
The narration model download is about 2.6 GB (2,588,147,712 bytes). It is saved to
the device's sandboxed storage. Leave additional free space for the app and any
temporary download files. SHA-256 integrity verification runs automatically after
download; subsequent warm loads use a metadata-checked `.verify` sidecar and
re-hash whenever the descriptor, size, or modification time changes.

The embedding model (157 MiB) is optional and prepared separately from the main
menu. The game never downloads it on its own; without it, memory uses basic
retrieval.

See the [Android offline CPU baseline and reproduction steps](internal-docs/testing/android-litert-validation.md#offline-cpu-baseline-2026-11-22).

Gemma 4 E2B is governed by [Google's Gemma Terms of Use](https://ai.google.dev/gemma/terms),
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

The RAG and embeddings pages describe the basic deterministic retrieval, now the
fallback path. For semantic memory, see
[memory module boundaries](internal-docs/architecture/memory-modules.md).

---

## Status

Active MVP development. Last recorded verification: 2026-11-27.

- [x] Character creation
- [x] Deterministic game engine (dice, action resolution, stats)
- [x] Semantic memory with SQLite and on-device embeddings
- [x] Engine-grounded narration (validated plans, EN/ES/PT-BR)
- [x] Durable campaign snapshot persistence
- [x] Session recap and context management
- [x] Model setup with download, verification, and load flow
- [x] Adaptive gameplay layout, including Android foldables
- [ ] Physical iPhone validation of the current runtime, semantic memory, and
      grounded narration (exercised on the iOS Simulator only; an iPhone 12 mini
      completed five turns on the earlier `v0.12.0` runtime)
- [ ] Atomic persistence across the game snapshot and derived memory (Task 051)
- [ ] Cross-platform performance tuning
- [ ] Store publication (planned)

See the validation reports for [semantic memory](internal-docs/development/increments/memory-09-validation.md)
and [grounded narration](internal-docs/development/increments/narration-10-validation.md),
including their limits.

---

## License

This project is licensed under the Apache License, Version 2.0.
See [LICENSE](LICENSE) for the full text.

The Gemma 4 E2B model is governed by a separate license
([Google Gemma Terms of Use](https://ai.google.dev/gemma/terms))
and is not covered by or distributed under this project's Apache 2.0 license.

EmbeddingGemma 2, SQLite, and sqlite-vec are listed in the
[third-party notices](memory/sqlite-native/native/THIRD_PARTY_NOTICES.md).
