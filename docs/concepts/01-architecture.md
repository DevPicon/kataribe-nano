# System Architecture

Kataribe Nano is built around one principle:

> **The engine resolves. The model narrates.**

The game engine handles every mechanical decision — dice rolls, action outcomes,
stat calculations. The local language model's only job is to describe what
happened in natural language. These two concerns are strictly separated.

---

## High-level system

```mermaid
flowchart TD
    Player([Player]) --> UI[Compose Multiplatform UI]

    UI --> Engine[Deterministic Game Engine]
    Engine --> Dice[Dice Roller]
    Engine --> Resolver[Action Resolver]

    Resolver --> PB[Prompt Builder]
    PB --> RAG[RAG Memory Pipeline]
    RAG --> VS[(Vector Store)]
    VS --> RAG

    PB --> Runtime[LiteRT-LM Runtime]
    Runtime --> Model[(Gemma 4 E2B\non-device)]
    Model --> Narration[Narration Text]

    Narration --> UI
    UI --> Player
```

Everything inside the dashed boundary runs **locally on the device**.
No data leaves the device. No internet connection is required after the
model is downloaded.

---

## A single turn, end to end

```mermaid
sequenceDiagram
    actor Player
    participant UI as Compose UI
    participant Engine as Game Engine
    participant Dice as Dice Roller
    participant PB as Prompt Builder
    participant RAG as RAG Pipeline
    participant LLM as LiteRT-LM

    Player->>UI: declares action
    UI->>Engine: resolveAction(action, character)
    Engine->>Dice: roll(stat modifier)
    Dice-->>Engine: outcome (success / failure / critical)
    Engine-->>UI: ResolutionResult

    UI->>PB: buildPrompt(gameState, resolutionResult)
    PB->>RAG: retrieve(query)
    RAG-->>PB: top relevant lore entries
    PB-->>UI: assembled prompt (≤ 2048 tokens)

    UI->>LLM: generate(prompt)
    LLM-->>UI: narration text (2–5 sentences)

    UI->>Player: displays narration + outcome
```

---

## Module boundaries

```mermaid
graph TB
    subgraph shared [shared module — Kotlin Multiplatform]
        direction TB
        CM[commonMain\nGame Engine · UI · RAG · Memory\nPrompt Builder · State]
        AM[androidMain\nLiteRT-LM Android\nModel download]
        IM[iosMain\nLiteRT-LM iOS\nSwift bridge · Model download]
        CM --> AM
        CM --> IM
    end

    AA[androidApp\nAndroid entry point] --> AM
    IA[iosApp\niOS entry point + Swift bridge] --> IM
```

The split is intentional: all game logic, UI, and intelligence live in
`commonMain` — written once, running on both platforms. Platform-specific code
is limited to the LiteRT-LM integration layer.

---

## Key design decisions

| Decision | Rationale |
|---|---|
| Engine decides outcomes, LLM narrates | Prevents hallucinated game mechanics |
| Shared-first KMP | One codebase for logic and UI |
| On-device inference only | Privacy, offline play, latency control |
| Small context assembly | 4096-token model context is finite |
| RAG for long-term memory | Avoids sending full game history to model |
| Deterministic embeddings | No external API, reproducible results |
| Linear scan retrieval | Dataset is small; mechanics stay visible |
