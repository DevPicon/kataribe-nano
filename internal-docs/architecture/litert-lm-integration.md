# LiteRT-LM Integration Strategy

## Purpose

This document defines the Android and iOS LiteRT-LM integration boundary for
the MVP.

Task 017A must be completed before Task 018 and Task 019 so Android and iOS
integrations inherit a shared narration pipeline instead of rebuilding prompt
assembly logic.

Task 018 and Task 019 should use this strategy to add platform inference
support without pulling platform runtime concerns into shared game logic.

This document complements, but does not replace, the source-of-truth model
metadata in `internal-docs/architecture/model-management.md`.

## Architecture Boundary

LiteRT-LM must stay platform-specific.

Shared/common code owns:

- `LocalNarrator` contract
- `NarrationOrchestrator`
- `NarrationInput`
- `NarrationOutput`
- `PromptBuilder`
- `PromptFormat`
- model metadata
- game loop
- resolver
- story state

Android-specific code owns:

- LiteRT-LM dependency
- model file loading
- runtime/session creation
- inference call
- streaming support if available
- platform error mapping
- hardware/backend selection

The shared layer prepares resolved gameplay facts and prompt text through
`NarrationOrchestrator`.

The Android layer consumes shared prompt output and performs local inference.

The engine remains authoritative for gameplay outcomes.

The model remains responsible only for narration.

## Android Task 018 Scope

Task 018 should implement:

- Android-specific `LocalNarrator` implementation
- Android-specific model manager implementation if needed
- model readiness state mapping
- loading from the default Gemma 4 E2B `.litertlm` metadata
- inference using prompt text handed off by shared `NarrationOrchestrator`
- basic error handling
- tests where possible without requiring real model execution

Task 018 should NOT implement:

- iOS integration
- RAG/vector memory
- cloud inference
- UI redesign
- persistence backend replacement
- custom model URL flow
- full benchmark system

Task 018 must also keep LiteRT-LM Android code isolated from common game
logic.

## Default Model

The default MVP model is documented in
`internal-docs/architecture/model-management.md`, which remains the source of
truth for model metadata.

Task 018 should use that metadata for the default Android integration:

- Model: Gemma 4 E2B (LiteRT-LM CPU)
- Format: `.litertlm`
- Expected size: 2,588,147,712 bytes
- SHA-256: `181938105e0eefd105961417e8da75903eacda102c4fce9ce90f50b97139a63c`
- Default context length: 4096
- Backend preference: CPU

Task 018 should avoid re-hardcoding the same values in multiple places when a
single shared metadata source can be referenced instead.

## Model Readiness

Task 018 should map Android runtime progress into the following conceptual
states:

- `NotDownloaded`
- `Downloading`
- `Downloaded`
- `Verifying`
- `Verified`
- `Loading`
- `Ready`
- `Error`

Readiness rules:

- Start Game can only be enabled when readiness is `Ready`.
- `Ready` means the model is available, verified if possible, and loaded for
  inference.
- `Downloaded` alone is not enough.
- `Verified` alone is not enough.

If existing shared or UI code uses different enum casing such as `READY`, Task
018 should map Android-specific readiness into the shared UI-readable state
without changing the architectural meaning above.

## Error Handling

Task 018 should document and map these error categories:

- missing model
- invalid file
- checksum mismatch
- unsupported model format
- load failure
- inference failure
- out of memory
- timeout or cancellation

Android-specific failures should be translated into shared UI-readable
states/messages rather than exposing raw platform exceptions through common game
logic.

## Testing Strategy

Real model execution tests are not required for Task 018.

Task 018 should prioritize unit tests that cover:

- adapters
- state mapping
- error mapping
- prompt handoff from shared `NarrationOrchestrator`

Testing constraints:

- Avoid requiring a multi-GB model in automated tests.
- Do not require device-hosted real inference for unit test completion.
- Manual device testing should be documented separately from automated tests.

Task 018 currently verifies adapter behavior, readiness/error mapping, and
prompt handoff in automated tests. Full LiteRT-LM model execution remains
manual Android device validation.

## Manual Validation Checklist

Later Android validation should confirm:

- model metadata loaded
- model downloaded manually or available locally
- SHA-256 verified if implemented
- model loads successfully
- simple prompt returns text
- game prompt returns narration
- airplane mode works
- no cloud calls are made

## Implementation Notes

Task 018 should not commit model files.

Model files must remain ignored by Git.

The integration should preserve the shared prompt-assembly boundary documented
in `internal-docs/architecture/prompt-assembly.md` and the shared persistence
boundary documented in
`internal-docs/architecture/persistence-and-memory-notes.md`.

# iOS LiteRT-LM Integration Strategy

## Architecture Boundary

Shared/common code owns:

- `LocalNarrator` contract
- `NarrationOrchestrator`
- `NarrationInput`
- `NarrationOutput`
- `PromptBuilder`
- `PromptFormat`
- model metadata
- game loop
- resolver
- story state

iOS-specific code owns:

- LiteRT-LM Swift API integration when stable enough
- native framework/package setup
- model file access
- runtime/session creation
- inference call
- streaming support if available
- platform error mapping
- hardware/backend selection
- any Swift/native bridging if required

The shared layer continues to own resolved gameplay facts and prompt text
through `NarrationOrchestrator`.

The iOS layer consumes shared prompt output and performs local inference through
platform adapters only.

## iOS Task 019 Scope

Task 019 should implement:

- iOS-specific `LocalNarrator` implementation
- iOS-specific model manager implementation if needed
- model readiness state mapping
- loading from the default Gemma 4 E2B `.litertlm` metadata
- inference using prompt text handed off by shared `NarrationOrchestrator`
- basic error handling
- tests where possible without requiring real model execution

Task 019 should NOT implement:

- Android integration
- RAG/vector memory
- cloud inference
- UI redesign
- persistence backend replacement
- custom model URL flow
- full benchmark system

Task 019 must also keep iOS LiteRT-LM code isolated from common game logic.

## Early Preview Constraint

LiteRT-LM Swift/iOS support may be early preview or unstable.

Task 019 must not leak early-preview API details into common code.

All iOS-specific details must stay behind platform adapters.

If the API changes, only the iOS adapter should need updates.

If direct Swift API integration is not stable enough, a native bridge or
wrapper may be used later, but it must remain platform-specific.

## Testing Strategy for iOS

Real model execution tests are not required for Task 019.

Current iOS integration validates adapter behavior, readiness/error mapping,
and prompt handoff from shared orchestration.

Real LiteRT-LM execution remains a manual/device validation step until a native
LiteRT-LM bridge or framework is linked into the iOS target.

The "bridge unavailable" runtime state is an expected development-state failure
that remains isolated behind the iOS adapter boundary.

This limitation must not leak into common game logic or shared gameplay code.

Task 019 should prioritize unit tests that cover:

- adapters
- state mapping
- error mapping
- prompt handoff from shared `NarrationOrchestrator` where possible

Testing constraints:

- Do not require a multi-GB model in automated tests.
- Manual device testing should be documented separately.
- Simulator support should not be assumed unless confirmed.

## Manual iOS Validation Checklist

Later iOS validation should confirm:

- model metadata loaded
- model available locally or downloaded manually
- SHA-256 verified if implemented
- model loads successfully
- simple prompt returns text
- game prompt returns narration
- airplane mode works
- no cloud calls are made
- memory pressure is observed
- app remains responsive during inference
