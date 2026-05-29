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

## Observations to Record (for future execution)

For each narration attempt:

| Field                 | Value |
|-----------------------|-------|
| Action type           |       |
| Prompt length (chars) |       |
| Generation time (ms)  |       |
| Output length (chars) |       |
| Quality rating        | Good / Acceptable / Poor |
| Notes                 |       |

## Expected Ranges (Hypothesis)

Estimates based on Android CPU inference results for Gemma 4 E2B on mid-range
ARM CPUs. Actual iOS values may differ based on device, thermal state, and
any hardware acceleration.

| Metric                     | Estimate       |
|----------------------------|----------------|
| SHA-256 verification time  | 5–15 seconds   |
| Model load time            | 10–30 seconds  |
| Narration generation time  | 15–60 seconds  |
| Acceptable quality rate    | ≥70% of responses |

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

**Status: BLOCKED**

**Blocker: Native LiteRT-LM iOS framework not linked**

### Evidence

1. **`shared/build.gradle.kts`** — `libs.litertlm.android` is the only LiteRT-LM
   dependency. No iOS equivalent is configured.

2. **`IosLiteRtRuntime.kt` — `UnlinkedLiteRtLmSessionFactory`** — the session
   factory used at runtime is a placeholder that throws
   `IosLiteRtRuntimeException(BRIDGE_UNAVAILABLE)` on any attempt to create
   a session. This is intentional: it isolates the missing bridge from shared
   game logic.

3. **`iosApp.xcodeproj`** — no LiteRT-LM framework or Swift Package Manager
   dependency is linked in the Xcode project. The only linked Kotlin artifact
   is the shared KMP framework.

4. **No Swift bridge code** — there is no Swift-side `LiteRtLmSessionFactory`
   implementation that could call into a native LiteRT-LM library.

### Observable behavior (confirmed via code analysis)

The model lifecycle will progress as follows when a user taps LOAD MODEL:

```
SCAN DEVICE    → state: DOWNLOADED   (if model file exists)
                 state: MISSING      (if model file not found)
LOAD MODEL     → state: VERIFYING   (SHA-256 check — will succeed)
               → state: LOADING     (session factory called)
               → state: ERROR       (BRIDGE_UNAVAILABLE thrown)
```

The app will surface an error message derived from:
```
"The iOS LiteRT-LM bridge is not linked yet.
 Add the native bridge before running local inference on iOS."
```

### Airplane mode

The download flow (Task 022A) is correctly implemented and does not require
changes. Airplane mode behavior of the model download is validated by the
`IosModelDownloadTest` unit tests (14 tests, all passing).

Once the bridge is available, airplane mode inference should work without
modifications since all narration is local.

### What was NOT tested (deferred to post-bridge)

- Real model load time
- Real SHA-256 verification time
- Real narration generation time
- Narration quality
- Memory pressure under inference
- Thermal behavior during sustained inference
- App responsiveness during generation

## Unblock Requirements

To unblock Task 022 and enable real iOS inference:

1. **Obtain the LiteRT-LM iOS framework or Swift Package**

   Monitor: `https://github.com/google/LiteRT` for iOS Swift API availability.
   At the time of Task 019, iOS LiteRT-LM support was documented as early
   preview or not yet stable.

2. **Add the dependency to the iOS target**

   Either:
   - Add a Swift Package Manager dependency in `iosApp.xcodeproj`
   - Or: add a `cinterop` definition in `shared/build.gradle.kts` if a C/ObjC
     API is available for Kotlin/Native interop

3. **Implement a real `LiteRtLmSessionFactory` for iOS**

   Replace or augment `UnlinkedLiteRtLmSessionFactory` with an implementation
   that calls the native LiteRT-LM iOS API. This must stay in `iosMain` and
   must not touch shared game logic.

4. **Link the framework in Xcode**

   Add the native library/framework to the `iosApp` Frameworks build phase.

5. **Re-run Task 022 validation** after linking to confirm real-device behavior.

## Recommendation

**BLOCKED — do not proceed to cross-platform tuning for iOS.**

Android validation (Task 021) confirmed Gemma 4 E2B is capable of offline
gameplay narration on Android. iOS is architecturally ready (narration pipeline,
model manager, download flow, and instrumentation are all in place) but requires
the native LiteRT-LM bridge before real inference can be validated.

**Recommended next step**: complete Task 022B (iOS runtime/UX hardening) items
that can be done without inference (main-thread safety, download progress UX,
loading state polish), then revisit Task 022 once the native bridge becomes
available.
