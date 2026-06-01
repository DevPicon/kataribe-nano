# Prompt Assembly

## Purpose

Task 009 defines the shared prompt assembly strategy for local narration.

The goal is to keep prompt building deterministic, small-context, and easy to
test while allowing format experiments for on-device narration with Gemma 4
E2B.

Prompt assembly is a formatting boundary, not a gameplay boundary.

The engine resolves outcomes.

The prompt builder packages already-resolved facts for narration.

## Bounded Context Strategy

Prompt assembly enforces the bounded context philosophy defined in
`internal-docs/architecture/context-management.md`. That document is the
authoritative source for:

- Why full transcripts must never be sent to the model
- The canonical context assembly order
- Per-section token budget guidance
- The distinction between recap (short-term) and retrieved lore (long-term)
- Hard guardrails against context explosion

The prompt builders in this layer format and arrange the sections; the
context-management document defines which sections exist and why.

**Recap vs. lore distinction:**

The `shortRecap` section in `PromptBuildInput` carries recent summarized events
(short-term continuity). The `retrievedLore` section carries relevance-surfaced
long-term memory entries. These are distinct sources with distinct roles and
must not be conflated. Retrieved lore supplements recap; it does not replace it.

**Canonical assembly order:**

```
1. SYSTEM RULES
2. CHARACTER STATE
3. CURRENT SCENE
4. SHORT RECAP
5. RETRIEVED LORE
6. PLAYER ACTION
7. RESOLUTION RESULT
8. NARRATIVE INTENT
9. OUTPUT FORMAT RULES
```

Prompt builders should follow this ordering. See `context-management.md` for the
rationale and trade-offs for each position.

**Target prompt size:** ≤2048 tokens assembled input, leaving the remainder of
Gemma 4 E2B's 4096-token window for model output.

## Design Decision

Kataribe Nano should support multiple prompt assembly formats through a simple
factory.

Supported formats:

- `MARKDOWN_SECTIONS`
- `XML_TAGS`
- `JSON_BLOCK`

Default format:

- `MARKDOWN_SECTIONS`

## Rationale

`MARKDOWN_SECTIONS` is the default because it is readable, easy to debug, and
likely friendly for small on-device models.

`XML_TAGS` is included as an experiment because explicit tag boundaries may help
separate instruction sections more clearly.

`JSON_BLOCK` is included as an experiment because explicit structure may help in
some cases, but it may also increase brittleness or bias the model toward
JSON-style responses.

Supporting multiple formats allows the project to compare which approach works
better with Gemma 4 E2B on-device without changing the rest of the narration
pipeline.

## Narration Orchestrator Boundary

Task 017A adds a shared `NarrationOrchestrator` between resolved engine output
and any `LocalNarrator` implementation.

The orchestrator is responsible for:

- accepting an already-resolved `SceneResolutionResult`
- selecting a `PromptFormat`
- building prompt text through `PromptBuilderFactory`
- attaching the generated prompt to `NarrationInput`
- invoking the configured `LocalNarrator`
- returning `NarrationOutput`

The orchestrator must remain deterministic except for the injected narrator.

The orchestrator must not:

- resolve mechanics
- modify dice results
- decide success or failure
- implement persistence
- implement retrieval or RAG

This keeps prompt assembly shared while allowing Android and iOS inference
layers to implement only `LocalNarrator`.

## Required Task 009 Types

Task 009 should explicitly implement:

- `PromptFormat` enum
- `PromptBuilder` interface if not already present
- `MarkdownPromptBuilder`
- `XmlPromptBuilder`
- `JsonPromptBuilder`
- `PromptBuilderFactory`
- `PromptBuildInput` model if needed

## Required Prompt Sections

Every supported format must include the same semantic sections:

- System rules
- Character state
- Current scene
- Player action
- Resolved dice/result data
- Short recap
- Output rules

Section labels and delimiters may vary by format, but the content contract
should stay equivalent across formats.

## Constraints

Task 009 must not:

- Call any LLM
- Implement `FakeNarrator`
- Implement UI
- Implement persistence
- Implement RAG
- Pass full story history

Task 009 must:

- Preserve raw player input exactly
- Include resolved dice/result data
- Avoid requiring retrieved lore
- Remain deterministic
- Remain unit-testable

## Testing Expectations

Unit tests are mandatory.

Tests should verify:

- Each format includes all required sections
- Markdown is the default
- Resolved dice/result data is included
- Raw player input is preserved
- Full transcript/history is not required

Tests should also confirm that prompt builders do not ask the model to decide
dice, stats, success, failure, progression, or other gameplay rules.

## Architectural Notes

Prompt assembly should depend only on shared gameplay state needed for the next
narration step.

It should not depend on:

- Platform inference code
- UI state
- Persistence implementation details
- Retrieval/vector infrastructure

Future retrieval-backed lore may be added as an optional extension after Task
020, but Task 009 should not require it.

Task 018 and Task 019 should consume prompt text through the shared narration
orchestrator rather than rebuilding prompts inside platform integrations.

## Retrieved Lore in Prompt Assembly (Task 020 / Task 020A)

Retrieved lore is injected into the prompt via `PromptBuildInput.retrievedLore`
and `NarrationOrchestrator.narrate(retrievedLore = ...)`. The lore section is
optional: prompt builders only include it when the list is non-empty.

### Lore Cap

`PromptBuildInput.maxRetrievedLore` (default: 5) is enforced inside prompt
assembly regardless of how many entries are passed via `retrievedLore`. Entries
are sorted by `RetrievedMemory.relevanceScore` descending before the cap is
applied, so only the most relevant entries are included. This bound enforces the
small-context strategy and prevents accidental context explosion.

The cap can be adjusted per call by setting `maxRetrievedLore` explicitly in
`PromptBuildInput`, but the default of 5 should be sufficient for MVP narration.

### Per-Entry Lore Token Budget

Each retrieved lore entry should target **40–80 tokens** of assembled text.
Prompt assembly must not blindly render arbitrarily long lore entries. If a
lore entry exceeds this range, it should be compressed before or during prompt
assembly.

The preferred enforcement order is:
1. `MemoryEntry` creation time (Task 029) — store concise entries.
2. `RetrievalEngine` (Task 028) — truncate or compress before returning results.
3. Prompt assembly — final safety cap as a last defense.

The exact enforcement mechanism is decided by Task 028 and Task 029. Prompt
assembly acts as the last line of defense in all cases.

See `context-management.md` for the full per-entry budget rationale.

### Audit Note

Retrieved lore is intentionally not propagated into `NarrationInput`. It is
consumed during prompt assembly and surfaces only in the assembled prompt string.
`NarrationInput` is the narrator's view of an already-built prompt, not an audit
record of retrieval decisions. If traceability becomes a concrete requirement,
the retrieval decision should be logged outside the narration pipeline rather
than expanding `NarrationInput`.

## Narrative Intent Section (Task 032)

Task 032 adds a Narrative Intent section to all three prompt formats, placed between
Resolved Dice/Result Data and Output Rules.

**Purpose:** Provide action-specific narrative guidance so the model produces
dialogue, sensory detail, and consequence rather than mechanical success/failure reports.

**`NarrativeIntentBuilder` (`narration/prompt/NarrativeIntentBuilder.kt`):**
Internal to the prompt package. Pure, deterministic, no IO. Accepts a
`SceneResolutionResult`, reads `action.type`, `action.target?.displayName`, and
`success`. Produces one concise guidance string per action type (TALK, INSPECT, ATTACK,
CAST_SPELL, USE_ITEM, SNEAK, CUSTOM) with distinct success and failure variants.

**Token budget:** 40–120 tokens. Named targets are embedded by name for specificity.
Full worst-case assembled prompt is estimated at ~820 tokens — within the 2048 target.

**Design rationale — why not another LLM call:**
A second inference call would double latency and power consumption on-device, violate
the single-model architecture, and make the system non-viable for Gemma 4 E2B in
real-time gameplay. Deterministic intent enrichment achieves the goal (richer model
input) without these costs.

**Format support:**
- Markdown: `## Narrative Intent`
- XML: `<narrative_intent>`
- JSON: `"narrative_intent":`

**Limitations for small models (Gemma 4 E2B):**
Intent guidance is instructional, not prescriptive. A small model may follow it
partially or inconsistently. Improvement is probabilistic: better context tends to
shift outputs toward richer narration but is not a guarantee.

## Context Management Reference (Task 025)

For the full bounded context strategy — including section budget tables, recap
rules, lore rules, importance heuristics, assembly order rationale, and
guardrails — see:

`internal-docs/architecture/context-management.md`

That document governs what fills each prompt section. This document governs how
sections are formatted and assembled into prompt text.
