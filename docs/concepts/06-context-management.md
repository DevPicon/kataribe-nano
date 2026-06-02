# Context Management

A language model's context window is the maximum amount of text it can
process in a single call — input prompt plus generated output combined.
Gemma 4 E2B has a 4096-token context window.

On a mobile device, every token has a cost.

---

## What is a token?

A token is roughly a word fragment. As a rule of thumb:

```
1 token ≈ 0.75 words
4 characters ≈ 1 token
```

Examples:
- "The innkeeper smiled." → ~4 tokens
- "You draw your sword and charge at the orc." → ~10 tokens
- A full game transcript of 30 turns → thousands of tokens

---

## Why context management matters here

```mermaid
flowchart TD
    subgraph Problem ["What happens without context management"]
        P1[Turn 1 prompt\n~500 tokens] --> P2[Turn 2 prompt\n~1000 tokens]
        P2 --> P3[Turn 3 prompt\n~1500 tokens]
        P3 --> P4[...]
        P4 --> P5[Turn 8 prompt\n~4000 tokens]
        P5 --> OVERFLOW[Context window full\nmodel loses early facts\nquality degrades\nlatency spikes]
    end
```

On a mobile CPU, inference time scales with prompt length. A prompt twice
as long takes noticeably longer — and on a 2B model, long noisy input
actually degrades output quality, not just speed.

The naive approach of appending every prior turn to the next prompt fails
within a single session.

---

## The small context strategy

Instead of accumulating history, each prompt is **assembled fresh** from
structured, bounded sources:

```mermaid
flowchart TD
    subgraph Sources ["Bounded inputs"]
        R[System rules\n~200 tokens]
        C[Character state\n~300 tokens]
        S[Current scene\n~100 tokens]
        RC[Short recap\n3–5 meaningful events\n~80–180 tokens]
        L[Retrieved lore\ntop-5 RAG entries\n0–300 tokens]
        A[Player action +\ndice result\n~100 tokens]
        F[Output format rules\n~50 tokens]
    end

    subgraph Budget ["Target: ≤ 2048 tokens total"]
        R --> P1[1. SYSTEM RULES]
        C --> P2[2. CHARACTER STATE]
        S --> P3[3. CURRENT SCENE]
        RC --> P4[4. SHORT RECAP]
        L --> P5[5. RETRIEVED LORE]
        A --> P6[6. ACTION + RESOLUTION]
        F --> P7[7. OUTPUT FORMAT]
    end

    P7 --> LLM[Gemma 4 E2B\nremaining ~2048 tokens for output]
```

Total input budget: ≤ 2048 tokens.
Model output budget: ~2048 tokens.
Combined: fits within the 4096-token context window.

---

## What each section contains

| Section | Content | Why |
|---|---|---|
| SYSTEM RULES | Game genre, tone, narrator instructions | Grounds the model in its role |
| CHARACTER STATE | Class, stats, HP, inventory, active effects | Model knows who the player is |
| CURRENT SCENE | Location, visible NPCs, environmental details | Model knows where we are |
| SHORT RECAP | 3–5 recent meaningful events, summarized | Short-term continuity |
| RETRIEVED LORE | Top-5 memory entries relevant to this turn | Long-term memory via RAG |
| ACTION + RESOLUTION | What the player tried and what the engine decided | The facts to narrate |
| OUTPUT FORMAT | Length, style, POV instructions | Constrains model output |

---

## Short recap vs retrieved lore

These are two distinct memory sources with different purposes:

```mermaid
flowchart LR
    subgraph Recap ["Short recap (short-term)"]
        direction TB
        R1[Written by the game system]
        R2[3–5 recent meaningful events]
        R3[Replaced as new events occur]
        R4[Stored in GameSnapshot]
    end

    subgraph Lore ["Retrieved lore (long-term)"]
        direction TB
        L1[Extracted from narration output]
        L2[Any past turn — any age]
        L3[Retrieved by relevance to current query]
        L4[Stored in Vector Store]
    end

    Recap -->|short-term continuity| Prompt[Prompt Builder]
    Lore -->|relevant long-term facts| Prompt
```

Recap gives the narrator recent context. Lore gives it facts from anywhere
in the session that happen to be relevant right now.

---

## Prompt guard

A hard limit of **6,000 characters** (~1,700 tokens) is enforced before
any prompt reaches the model. Prompts over this limit are rejected without
a model call, returning an empty result.

This guard exists on both platforms (`AndroidLiteRtRuntime` and
`IosLiteRtRuntime`) and prevents runaway prompt growth from causing unexpected
model behavior or out-of-memory crashes.

```mermaid
flowchart LR
    PB[Assembled prompt] --> Guard{length ≤ 6000 chars?}
    Guard -->|Yes| LLM[LiteRT-LM\ngenerate]
    Guard -->|No| Empty[Return empty string\nlog rejection]
```

---

## Why full transcripts fail

Sending the entire game history on every turn causes five specific problems:

1. **Token exhaustion** — transcripts grow unboundedly; the context window
   overflows within a single session.
2. **Prompt drift** — the model narrates based on its own previous output,
   amplifying any hallucinations or invented details over time.
3. **Repetition** — models given long transcripts echo their own phrasing,
   making narration feel stale.
4. **Latency increase** — every extra token adds inference time on mobile CPU.
5. **Quality degradation** — small on-device models produce better output with
   short, dense, relevant prompts than with long, noisy ones.

The small context strategy avoids all five by keeping prompts small, fresh,
and semantically loaded.
