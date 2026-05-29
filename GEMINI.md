# GEMINI.md

This file provides guidance for Gemini-based coding assistants working on Kataribe Nano.

Before making code or architecture changes, read:

- AGENT.md

AGENT.md is the canonical source of truth for this project.

Do not duplicate foundational rules in this file.

If a relevant project decision is made while working with Gemini, update AGENT.md or the appropriate document under internal-docs/ instead of adding the decision here.

This project follows these core constraints:

- Offline-first execution
- Local-only inference
- Shared-first Kotlin Multiplatform architecture
- Platform-specific model integration
- Deterministic game engine
- LLM as narrator, not as rules engine
- Small-context strategy
- RAG-based memory retrieval

Golden rule:

The engine resolves.
The model narrates.
