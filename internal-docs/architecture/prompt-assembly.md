# Prompt Assembly

## Purpose

Task 009 defines the shared prompt assembly strategy for local narration.

The goal is to keep prompt building deterministic, small-context, and easy to
test while allowing format experiments for on-device narration with Gemma 4
E2B.

Prompt assembly is a formatting boundary, not a gameplay boundary.

The engine resolves outcomes.

The prompt builder packages already-resolved facts for narration.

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
