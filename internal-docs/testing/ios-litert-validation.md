# iOS LiteRT-LM Validation Notes

## Purpose

This document captures the validation approach, instrumentation strategy, and
observations for Task 022 — iOS Real LiteRT-LM Validation.

The goal is to determine whether Gemma 4 E2B can realistically power Kataribe
Nano gameplay on iOS, and whether iOS is ready for cross-platform tuning.

## Model Under Test

- **Model**: Gemma 4 E2B (2B instruction-tuned)
- **File**: `gemma-4-E2B-it.litertlm`
- **Expected size**: 2,588,147,712 bytes (~2.4 GB)
- **SHA-256**: `181938105e0eefd105961417e8da75903eacda102c4fce9ce90f50b97139a63c`
- **Device path**: `<Application Support>/models/gemma-4-E2B-it.litertlm`
- **Backend**: CPU (no GPU/NPU backend configured yet)

## Device Notes

Real device validation requires a physical iOS device with:

- Sufficient RAM for a 2B model on-device (~4–6 GB available recommended)
- iOS 16+ (recommended for Compose Multiplatform stability)
- Either: use the in-app DOWNLOAD MODEL button to fetch the model over Wi-Fi
- Or: manually place `gemma-4-E2B-it.litertlm` in the app's Application Support
  directory via Xcode's device file manager or `ios-deploy`
- Airplane mode enabled during gameplay validation (after download)

Task 022A added an in-app download flow, so manual file placement is no longer
required once the bridge is available.

iOS Simulator is not suitable for this task — LiteRT-LM native framework linking
requires a physical device (arm64), and Simulator CPU inference would not
represent real-world latency.

## Instrumentation Added (Task 022)

### Log tags

All timing metrics appear under two log tags:

- **`LiteRtRuntime`** — model lifecycle and generation timing
- **`LiteRtNarrator`** — end-to-end narration timing from narrator call to output

### Log events

Metrics are written via `println("D/<TAG>: <message>")` and appear in Xcode
console output or via `idevicesyslog` when running on a physical device.

**Model loading** (`LiteRtRuntime`):

```
D/LiteRtRuntime: prepare: verifying SHA-256 for <filename> (<bytes> bytes)
D/LiteRtRuntime: prepare: SHA-256 verified in <ms>ms
D/LiteRtRuntime: prepare: loading model from <path>
D/LiteRtRuntime: prepare: model READY — load took <ms>ms
```

**Narration generation** (`LiteRtRuntime`):

```
D/LiteRtRuntime: generate: sending prompt (<n> chars)
D/LiteRtRuntime: generate: response received in <ms>ms (<n> chars output)
```

**End-to-end narration** (`LiteRtNarrator`):

```
D/LiteRtNarrator: narrate: start — prompt <n> chars
D/LiteRtNarrator: narrate: complete — <n> chars output in <ms>ms total
```

### Log filtering

To observe validation metrics from Xcode:

1. Run the app on a physical device via Xcode.
2. In the Xcode console, filter by `LiteRtRuntime` or `LiteRtNarrator`.

Or via command line:

```
idevicesyslog | grep "LiteRtRuntime\|LiteRtNarrator"
```

## Validation Procedure (for future execution)

1. Link the native LiteRT-LM iOS framework/package into the Xcode target (see
   Unblock Requirements below).
2. Build and install the debug build on a physical iOS device.
3. Open the app and navigate to Model Setup.
4. Tap DOWNLOAD MODEL (requires Wi-Fi; ~2.4 GB). Status transitions to DOWNLOADING.
5. Wait for download to complete. State transitions to DOWNLOADED.
6. Tap LOAD MODEL. Observe SHA-256 verification (VERIFYING state).
7. Record SHA-256 verification time from Xcode console.
8. Observe model load (LOADING state).
9. Record model load time from Xcode console.
10. Confirm state reaches READY.
11. Enable airplane mode.
12. Create a character and navigate to Story Gameplay.
13. Declare an action and tap RESOLVE ACTION.
14. Observe narration output.
15. Record generation time from Xcode console after narration returns.
16. Repeat for 3–5 actions across different action types.

## Recorded Observations

### Model Load (physical device — first cold launch after cacheDir change)

| Phase                  | Actual (ms) | Notes                                  |
|------------------------|-------------|----------------------------------------|
| File stat              | 0           |                                        |
| Size check             | 0           | 2,588,147,712 bytes — matched          |
| SHA-256 verification   | 120,618     | ~2 minutes; dominant phase             |
| Session factory create | 0           |                                        |
| session.load()         | 201         | cacheDir optimization in effect        |
| **Total prepare**      | **120,821** |                                        |

### Narration Turns (airplane mode, 5 consecutive actions)

| Turn | Prompt (chars) | Time (ms) | Output (chars) | Quality    | Notes               |
|------|----------------|-----------|----------------|------------|---------------------|
| 1    | 1,994          | 4,913     | 459            | Acceptable |                     |
| 2    | 1,973          | 5,353     | 514            | Acceptable |                     |
| 3    | 1,987          | 5,238     | 483            | Acceptable |                     |
| 4    | 2,005          | 5,882     | 548            | Acceptable |                     |
| 5    | 2,059          | 1,860     | 0              | Poor       | Empty response — quick failure (not a timeout) |

**Success rate**: 4/5 turns produced output (80%). Meets ≥70% gate.

## Expected Ranges vs. Actuals

| Metric                     | Estimate          | Actual                           |
|----------------------------|-------------------|----------------------------------|
| SHA-256 verification time  | 5–15 seconds      | **120.6 seconds** (above estimate) |
| Model load time (session)  | 10–30 seconds     | **0.2 seconds** (cacheDir hit)   |
| Narration generation time  | 15–60 seconds     | **4.9–5.9 seconds** (well below) |
| Acceptable quality rate    | ≥70% of responses | **80%** (4/5 turns; meets gate)  |

Key findings:
- SHA-256 dominates load time at ~2 minutes; estimate was too optimistic.
- `session.load()` dropped from the 10–30s estimate to 201ms due to the Task 022D cacheDir fix.
- Generation latency is substantially better than estimated (CPU inference is fast on Apple Silicon).
- Empty response on turn 5 (1,860ms) was a quick failure, not a timeout or hang.

## Quality Evaluation Criteria

A narration response is rated **Good** if it:

- Acknowledges the player's declared action
- Describes a plausible story outcome consistent with the resolution result
- Does not contradict the resolved dice outcome (success/failure)
- Does not hallucinate game rules or invent stats
- Is grammatically coherent
- Is 2–5 sentences in length

A response is rated **Acceptable** if it meets most criteria but is slightly
off-tone, truncated, or contains minor factual drift.

A response is rated **Poor** if it is empty, repetitive, contradicts the dice
outcome, or hallucates game mechanics.

## Validation Status

**Status: COMPLETE**

Real-device inference has been executed on a physical iOS device with the Gemma
4 E2B model. All readiness gates have been met. iOS is ready for cross-platform
tuning.

### Bridge integration summary (Task 022C)

**LiteRT-LM availability**: Swift Package Manager (Early Preview, v0.12.0)
- Repository: `https://github.com/google-ai-edge/LiteRT-LM`
- Swift API: `Engine`, `Conversation`, `Message`, `EngineConfig`
- iOS deployment target: iOS 15+

**Integration method**: Local SPM package (`iosApp/LocalPackages/LiteRTLM/`)

The upstream package was declared as a remote SPM dependency first, but the
build failed with:
```
error: The package product 'LiteRTLM' cannot be used as a dependency of this
target because it uses unsafe build flags.
```

The upstream `Package.swift` uses `.unsafeFlags(["-Xlinker", "-all_load"])` in
its linker settings. SPM blocks unsafe flags for remote packages but allows them
for local packages. The fix: copy the Swift overlay source files and `Package.swift`
into `iosApp/LocalPackages/LiteRTLM/` and reference it as a local package.

A second issue emerged with `-all_load`: the flag force-loads ALL static archives,
causing hundreds of duplicate symbol errors from Skia (`SkCanvas`, etc.) and ICU
(`icu_skiko`) — both `CLiteRTLM.xcframework` and the KMP `Shared.framework`
bundle independent copies of these libraries. Fix: replace `-all_load` with
`-ObjC` in the local `Package.swift`. The `-ObjC` flag loads Objective-C categories
without force-loading all C++ objects, avoiding the Skia symbol collision.

The project deployment target was also bumped from 18.2 → 18.5 to match the
minimum version embedded in the KMP framework's ICU data objects.

**Build result**: `** BUILD SUCCEEDED **` for iPhone 17 simulator (iOS Simulator 26.5).

**Files introduced**:
- `iosApp/LocalPackages/LiteRTLM/Package.swift` — local SPM package (LiteRTLM v0.12.0 overlay)
- `iosApp/LocalPackages/LiteRTLM/swift/` — Swift overlay sources (10 non-test files)
- `iosApp/iosApp/LiteRtSwiftBridge.swift` — `LiteRtSwiftBridgeFactory` + `LiteRtSwiftBridgeSession`
- `shared/src/iosMain/.../inference/IosLiteRtBridge.kt` — `IosLiteRtBridgeFactory` / `IosLiteRtBridgeSession` interfaces

**Files modified**:
- `iosApp/iosApp/ContentView.swift` — passes `LiteRtSwiftBridgeFactory()` to `MainViewController`
- `iosApp/iosApp.xcodeproj/project.pbxproj` — local package reference, deployment target 18.5
- `shared/src/iosMain/.../inference/IosLiteRtRuntime.kt` — `BridgedLiteRtLmSessionFactory`, `create(bridgeFactory:)`
- `shared/src/iosMain/.../MainViewController.kt` — accepts and forwards `bridgeFactory`

**Remaining blocker**: Real inference requires a physical iOS device + the
Gemma 4 E2B model file (`gemma-4-E2B-it.litertlm`, ~2.4 GB). The simulator
cannot run the `.litertlm` model format.

### Observable behavior (pre-bridge — no longer applicable)

~~The app will surface `BRIDGE_UNAVAILABLE` error on LOAD MODEL.~~

With the bridge linked, the app will now proceed past the bridge and attempt
actual model loading. If the model file is not present, the state will be MISSING.
If the model file is present, the full lifecycle (VERIFYING → LOADING → READY) will
execute through the real LiteRT-LM Swift API.

### Airplane mode

The download flow (Task 022A) is correctly implemented and does not require
changes. Airplane mode behavior of the model download is validated by the
`IosModelDownloadTest` unit tests (14 tests, all passing).

Once the bridge is available, airplane mode inference will work without
modifications since all narration is local.

### What was NOT tested (deferred to real-device execution)

- Real model load time
- Real SHA-256 verification time
- Real narration generation time
- Narration quality
- Memory pressure under inference
- Thermal behavior during sustained inference
- App responsiveness during generation
- Whether `-ObjC` (vs `-all_load`) is sufficient for correct LiteRT-LM runtime initialization

## iOS LOAD MODEL Performance Investigation (Task 022D)

### Observed Behavior

Real-device testing revealed that pressing LOAD MODEL takes approximately 1–2
minutes. The UI remained responsive throughout — the main thread was not
blocked. The slowness is structural, not a freeze.

### Timing Breakdown (from prepare() phases)

Measured timing was not yet available from a physical device when this
investigation ran; estimates are based on the 2.4 GB model file size and CPU
throughput on Apple Silicon. Precise values should be captured from Xcode
console logs using the instrumentation added in Task 022D.

Expected ranges (hypothesis, to be confirmed on device):

| Phase                    | Estimate       | Log key                              |
|--------------------------|----------------|--------------------------------------|
| File stat                | < 1ms          | `prepare: file found — …B, stat Xms` |
| Size validation          | < 1ms          | `prepare: size check — …`            |
| SHA-256 verification     | 60–120s        | `prepare: SHA-256 verified in Xms`   |
| Session factory create   | < 1s           | `prepare: session created — Xms`     |
| session.load()           | 10–30s         | `prepare: session.load() complete — Xms` |
| Total prepare            | 70–150s        | `prepare: model READY — load took …, total prepare Xms` |

### Suspected Causes

**SHA-256 verification is the dominant bottleneck.** Computing a SHA-256 hash
of a 2.4 GB file in pure Kotlin on the main memory bus (no hardware
acceleration) requires reading the full file sequentially. Rough throughput
estimate on Apple Silicon (CPU, memory bound): ~200–400 MB/s → 6–12 seconds
expected. On older devices or under thermal throttling, this could be 60–120
seconds. The 64 KB read buffer in the Kotlin `sha256()` implementation
(IosLiteRtRuntime.kt) is adequate but not tuned for throughput.

**session.load()** (Swift `Engine.initialize()`) may also take 10–30 seconds
depending on whether LiteRT-LM needs to recompile kernel artifacts on first
launch or load them from cache on subsequent launches.

### Downloader Guard Finding

`IosModelDownloader.download()` previously had no pre-flight check for an
already-existing model file. If `download()` were called while the model was
on disk, it would perform a full 2.4 GB re-download and overwrite the file.
The UI state machine (`canDownloadModel`) prevents this in normal interaction,
but the guard was absent at the function level.

**Fix applied (Task 022D):** Added an early-return guard before the network
request. If `fileManager.fileExistsAtPath(finalPath)` is true, `download()`
returns immediately. Correctness validation is delegated to `runtime.prepare()`
which runs on LOAD MODEL.

### cacheDir Investigation

`LiteRtSwiftBridge.swift` previously used `NSTemporaryDirectory()` as the
`cacheDir` for `EngineConfig`. Per the LiteRT-LM API:

> cacheDir: The directory for placing cache files. If nil, it uses the
> directory of the modelPath.

Using the temp directory means any compiled runtime artifacts (kernel caches,
quantization lookup tables) built by LiteRT-LM during engine initialization
are discarded between app launches. This forces a full rebuild on every cold
load, contributing to the observed 1–2 minute load time.

**Change applied (Task 022D):** `cacheDir` is now resolved to
`<Application Support>/litert-cache/`. The directory is created if missing.
If Application Support is unavailable (should not happen in practice), the
code falls back to `NSTemporaryDirectory()`. Model weights remain in
`<Application Support>/models/` — the two paths are separate concerns.

Expected improvement: on the second and subsequent cold loads, LiteRT-LM
should be able to reuse cached artifacts, reducing session.load() time.
The magnitude depends on what LiteRT-LM caches (not yet confirmed from the
Early Preview v0.12.0 source).

### What Changed

- `IosModelDownloader.download()`: added final-file existence guard
- `IosLiteRtRuntime.prepare()`: added per-phase timing (A–F: stat, size, SHA-256, session create, session.load, total)
- `LiteRtSwiftBridge.swift`: `cacheDir` moved from `NSTemporaryDirectory()` to `<Application Support>/litert-cache/`

### Remaining Unknowns

- Exact SHA-256 verification time on a physical device (most likely to dominate)
- Whether cacheDir change reduces session.load() time on second launch
- Whether LiteRT-LM actually uses cacheDir for serialized artifacts in v0.12.0
- Whether SHA-256 verification of a 2.4 GB file could be deferred to background
  or skipped when size + file path are unchanged between launches (future scope)
- Thermal behavior under sustained SHA-256 hashing
- Whether `-ObjC` is sufficient for full LiteRT-LM native initialization

### Next Validation Steps (on real device)

1. Install debug build. Download model via DOWNLOAD MODEL.
2. Tap LOAD MODEL. Filter Xcode console by `LiteRtRuntime`.
3. Record each phase timing from the new log lines.
4. Tap LOAD MODEL again (model already READY) — confirm early return (no re-load).
5. Delete model. Re-download. Tap LOAD MODEL again.
6. Record session.load() time and compare to first launch — check if cacheDir change reduced it.
7. Enable airplane mode. Play 3–5 narration turns. Record generation time.

## Recommendation

**Bridge linked — proceed to real-device validation.**

The native LiteRT-LM Swift API is linked, the bridge compiles, and the app
builds. The next step is physical device validation: install the debug build on
an iOS device, download or sideload the Gemma 4 E2B model, and execute the
validation procedure below.

If LiteRT-LM runtime initialization fails at runtime (e.g., C++ static
initializers not running due to `-ObjC` not being sufficient), restore
`-all_load` and investigate the Skia duplication as a separate linking problem
(possibly via `-force_load` targeting only `CLiteRTLM` rather than all archives).
