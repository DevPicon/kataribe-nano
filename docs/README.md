# Concept Documentation

This directory contains concept explanations for Kataribe Nano — written for
mobile developers who want to understand how the project works from the ground up.

Each document covers one concept, includes Mermaid diagrams, and connects the
general idea to how it is specifically implemented in this project.

---

## Reading order

Start here if you're new to the project:

| # | Document | Covers |
|---|---|---|
| 1 | [Architecture](concepts/01-architecture.md) | System overview, module boundaries, turn flow |
| 2 | [On-Device Inference](concepts/02-on-device-inference.md) | LiteRT-LM, model lifecycle, platform bridge |
| 3 | [Kotlin Multiplatform](concepts/03-kotlin-multiplatform.md) | KMP structure, shared vs platform code |
| 4 | [Game Engine](concepts/04-game-engine.md) | Deterministic engine, dice, engine vs LLM boundary |
| 5 | [RAG Pipeline](concepts/05-rag-pipeline.md) | Retrieval-Augmented Generation, memory store |
| 6 | [Context Management](concepts/06-context-management.md) | Token budget, prompt assembly, small context strategy |
| 7 | [Embeddings and Retrieval](concepts/07-embeddings-retrieval.md) | Vectors, cosine similarity, hybrid scoring |

---

## Key concepts at a glance

**The engine resolves. The model narrates.**
The game engine computes all outcomes deterministically. The LLM describes
them in natural language. These concerns are strictly separated.

**On-device, offline-first.**
After the one-time model download, Gemma 4 E2B runs locally via LiteRT-LM. No
API keys or server are used for gameplay; initial setup still needs network
access to fetch the model.

**Shared-first Kotlin Multiplatform.**
Game logic, UI, RAG, and memory run from a single Kotlin codebase on both
Android and iOS. Platform code is limited to LiteRT-LM integration.

**Small context strategy.**
Each prompt is assembled fresh from bounded sources: system rules, character
state, current scene, a short recap (3–5 events), and retrieved lore (top-5
entries). Full game history is never sent to the model.

**Deterministic RAG.**
Memory is extracted from narration output, represented as deterministic
hash-based token vectors, and retrieved by lexical/vector hybrid scoring
(vector × 0.7 + keyword × 0.3). These vectors are not neural semantic
embeddings. There is no vector database or external embedding API; all
mechanics are visible and testable.
