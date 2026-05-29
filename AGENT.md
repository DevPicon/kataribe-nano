# Kataribe Nano

Kataribe Nano is an offline-first, AI-assisted role-playing game (RPG)
inspired by tabletop games like D&D.

The project focuses on experimenting with:

- On-device LLM inference
- Narrative generation
- Context management
- Retrieval-Augmented Generation (RAG)
- Vector databases
- Persistent world memory
- Kotlin Multiplatform development

The project is intentionally MVP-first.

---

# Core Principles

## 1. Offline First

The game MUST work completely offline.

No cloud inference is allowed.

All narrative generation must happen locally using
LiteRT-LM-compatible models.

Current target model:

- Gemma 4 E2B

---

## 2. The Model Is NOT The Game Engine

The LLM is a storyteller.

The engine decides outcomes.

Never let the model decide:

- combat results
- dice outcomes
- success/failure
- stats calculations
- progression

The model narrates the consequences.

---

## 3. Shared-First Architecture

Prefer shared logic in Kotlin Multiplatform.

Share:

- UI
- Game logic
- Character system
- Dice engine
- Context handling
- Save/load
- RAG orchestration

Keep platform-specific:

- LiteRT-LM integration
- Model loading
- Native inference APIs
- Hardware acceleration

---

## 4. Small Context Strategy

Never send full game history to the model.

Context should be assembled from:

1. Current scene
2. Recent recap
3. Retrieved lore
4. Relevant character state

Avoid context explosion.

---

## 5. Deterministic Systems First

Prefer deterministic rules.

Use randomness only through the dice engine.

The model should not invent gameplay mechanics.

---

# Documentation

The following documentation should be referenced
before implementing features.

## Architecture

- internal-docs/architecture/

## Gameplay Rules

- internal-docs/gameplay/

## Prompts

- internal-docs/prompts/

## ADR

- internal-docs/adr/

---

## Development Workflow

Development workflow rules are defined in:

- internal-docs/development/commit-conventions.md

Before committing code, contributors and AI assistants must follow the commit conventions and task completion rules defined there.

Avoid duplicating commit rules directly in AGENT.md.

Development tasks are defined in:

- internal-docs/development/mvp-development-plan.md

AI assistants should follow the task backlog and avoid implementing work outside
the active task. The backlog is the source of truth for task status, required
tests, verification commands, and completion criteria.

---

# Coding Guidelines

- Prefer small composables.
- Prefer immutable state.
- Avoid premature abstractions.
- Use interfaces for platform boundaries.
- Favor composition over inheritance.
- Keep platform-specific code isolated.

---

# Current Scope (MVP)

Current MVP includes:

- Character creation
- Narrative generation
- Out-of-game preparation
- Session recap
- Scene resolution
- Dice simulation
- Downtime / level-up

Features outside MVP should be avoided unless justified.

---

# Golden Rule

The engine resolves.

The model narrates.
