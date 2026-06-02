# Game Engine

The game engine is the deterministic core of Kataribe Nano. It owns all
mechanical decisions. The LLM never touches game state.

---

## The golden rule

```
The engine resolves.
The model narrates.
```

Every outcome — hit or miss, success or failure, experience gained — is
computed by the engine before the model is called. By the time the prompt
is assembled, all facts are settled. The model's job is to describe settled
facts in natural language, not to invent them.

---

## Why this separation matters

```mermaid
flowchart TD
    subgraph Wrong ["❌ Letting the LLM decide"]
        WA[Player: I try to pick the lock] --> WL[LLM decides:\nyou pick the lock!\nyou find treasure!]
        WL --> WR[Outcome is\nnon-deterministic\nnot reproducible\nnot balanced]
    end

    subgraph Right ["✅ Engine resolves first"]
        RA[Player: I try to pick the lock] --> RE[Engine: roll d20 + dex\nresult: 14 vs DC 12 → success]
        RE --> RL[LLM narrates:\nthe tumblers click into place...]
        RL --> RR[Outcome is\ndeterministic\nbalanced\nrepeatably testable]
    end
```

If the LLM decided outcomes, the game would be non-deterministic, untestable,
and biased toward whatever the model finds narratively interesting rather than
what the player earned through their character's stats.

---

## Action resolution flow

```mermaid
flowchart TD
    A([Player declares action]) --> B[Engine receives action]
    B --> C{Action type?}

    C -->|ATTACK| D[Roll d20\n+ STR or DEX modifier]
    C -->|CAST_SPELL| E[Roll d20\n+ INT modifier]
    C -->|SKILL_CHECK| F[Roll d20\n+ relevant stat]
    C -->|DIALOGUE| G[Social check\nor auto-resolve]
    C -->|EXPLORE| H[Perception check\nor auto-resolve]

    D --> I{Result vs DC}
    E --> I
    F --> I
    G --> I
    H --> I

    I -->|result ≥ DC| J[SUCCESS]
    I -->|result < DC| K[FAILURE]
    I -->|result = 20 natural| L[CRITICAL SUCCESS]
    I -->|result = 1 natural| M[CRITICAL FAILURE]

    J --> N[ResolutionResult]
    K --> N
    L --> N
    M --> N

    N --> O[Prompt Builder\npackages facts for narrator]
```

---

## Dice system

The dice system is a pure function. Same input, same output. No side effects.

```mermaid
flowchart LR
    Seed[Deterministic seed\nor random source] --> Roller[Dice Roller]
    Stat[Character stat\nmodifier] --> Roller
    DC[Difficulty Class] --> Roller
    Roller --> Raw[Raw roll d4–d20]
    Raw --> Modified[+ modifier]
    Modified --> Compare{vs DC}
    Compare --> Outcome[CRITICAL SUCCESS\nSUCCESS\nFAILURE\nCRITICAL FAILURE]
```

Common dice: d4, d6, d8, d10, d12, d20. The engine picks the right die
based on action type and character class.

---

## The boundary: what the engine owns vs the model

```mermaid
flowchart LR
    subgraph EngineOwns ["Engine owns (immutable facts)"]
        E1[Did the attack hit?]
        E2[How much damage?]
        E3[Did the spell work?]
        E4[Was the check passed?]
        E5[What loot dropped?]
        E6[Did the character level up?]
        E7[What are the current HP?]
    end

    subgraph ModelOwns ["Model owns (description only)"]
        M1[How does the hit feel?]
        M2[What does the room look like?]
        M3[How does the NPC react?]
        M4[What does the player hear?]
        M5[Tone, atmosphere, pacing]
    end

    EngineOwns -->|resolved facts passed as prompt input| ModelOwns
```

The model receives resolved facts as prompt input. It cannot change them.
If the engine says the attack missed, the model narrates a miss — it does
not get to decide the outcome was actually a hit because it makes a better story.

---

## Testability

Because the engine is deterministic, it is fully unit-testable without a device,
an emulator, or a running model. Every action resolver, dice outcome, and
stat calculation has corresponding tests in `commonTest`.

```mermaid
flowchart LR
    Test[Unit test\ncommonTest] -->|calls directly| Engine[Game Engine]
    Engine --> Result[Deterministic result]
    Result --> Assert[assertEquals / assertTrue]
```

No mocking of the LLM is required to test game logic. The LLM is never
invoked in engine tests.
