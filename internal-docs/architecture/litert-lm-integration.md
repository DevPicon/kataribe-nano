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

## iOS Model Load Diagnostics (Task 022D)

### Downloader Existence Guard

`IosModelDownloader.download()` checks whether the final model file already
exists on disk before starting any network activity. If it exists with the
expected size (or the descriptor has no size), the download is skipped. A file
with another size is replaced, so DOWNLOAD MODEL can recover from a wrong file.
SHA-256 validation is handled by `IosLiteRtRuntime.prepare()`, which runs on the
separate LOAD MODEL action. A file with the right size and wrong contents can
only be downloaded again after `deleteModel()` removes it.

This prevents accidental re-download of the full 2.4 GB model if `download()`
is ever called while the model is already on disk.

### Timing Instrumentation

`IosLiteRtRuntime.prepare()` logs each phase with millisecond timing:

```
D/LiteRtRuntime: prepare: file found — <bytes>B, stat <ms>ms
D/LiteRtRuntime: prepare: size check — expected <n>B, actual <n>B
D/LiteRtRuntime: prepare: verifying SHA-256 for <file> (<bytes> bytes)
D/LiteRtRuntime: prepare: SHA-256 verified in <ms>ms
D/LiteRtRuntime: prepare: loading model from <path>
D/LiteRtRuntime: prepare: session created — <ms>ms
D/LiteRtRuntime: prepare: session.load() complete — <ms>ms
D/LiteRtRuntime: prepare: model READY — load took <ms>ms, total prepare <ms>ms
```

Phases:
- A: File stat (expected < 1ms)
- B: Size validation (expected < 1ms)
- C: SHA-256 verification (expected 60–120s on a 2.4 GB file via CPU)
- D: Session factory creation
- E: `session.load()` — bridges to Swift `Engine.initialize()`
- F: Total prepare time (sum of all phases)

SHA-256 verification is the suspected dominant bottleneck for the observed
1–2 minute LOAD MODEL time. The hash is computed in pure Kotlin with a 64 KB
read buffer and no hardware acceleration.

### cacheDir Decision

`LiteRtSwiftBridge.swift` uses `<Application Support>/litert-cache/` as the
`cacheDir` for `EngineConfig` (changed from `NSTemporaryDirectory()` in Task
022D). The directory is created if it does not exist. If Application Support
resolution fails, the code falls back to `NSTemporaryDirectory()`.

Rationale: the temp directory is cleared between app launches, which forces
LiteRT-LM to rebuild any compiled runtime artifacts (kernel caches,
quantization lookup tables) on every cold load. Using Application Support
allows LiteRT-LM to reuse these artifacts across launches, potentially
reducing `session.load()` time on second and subsequent loads.

Model weights remain in `<Application Support>/models/`. The two paths are
separate concerns and must not be conflated.

Unknown: LiteRT-LM v0.12.0 is "Early Preview" — it is not confirmed whether
the engine serializes reusable artifacts to `cacheDir`. Real-device testing
should compare `session.load()` time on first vs second launch to determine
whether the change has a measurable effect.

### Main Thread Safety (confirmed)

- `IosLiteRtModelManager.prepareSelectedModel()` runs in `withContext(Dispatchers.Default)`.
- `IosLiteRtLocalNarrator.narrate()` runs in `withContext(Dispatchers.Default)`.
- The Swift bridge blocks internally on `DispatchSemaphore` — this is on the
  Dispatchers.Default thread pool, not the main thread.
- No regression introduced by Task 022D.
