# Android LiteRT-LM Validation Notes

## Purpose

This document captures the validation approach, instrumentation strategy, and
expected observations for Task 021 — Android Real LiteRT-LM Validation.

The goal is to determine whether Gemma 4 E2B can realistically power Kataribe
Nano gameplay on Android in airplane mode.

## Model Under Test

- **Model**: Gemma 4 E2B (2B instruction-tuned)
- **File**: `gemma-4-E2B-it.litertlm`
- **Expected size**: 2,588,147,712 bytes (2.59 GB / 2.41 GiB)
- **SHA-256**: `181938105e0eefd105961417e8da75903eacda102c4fce9ce90f50b97139a63c`
- **Device path**: `<filesDir>/models/gemma-4-E2B-it.litertlm`
- **Backend**: CPU (via LiteRT-LM `Backend.CPU()`)

## Device Notes

Real device validation requires a physical Android device with:

- Sufficient RAM for a 2B model on-device (~4–6 GB available recommended)
- Either: use the in-app DOWNLOAD MODEL button to fetch the model over Wi-Fi
- Or: manually place `gemma-4-E2B-it.litertlm` in `<filesDir>/models/`
- Airplane mode enabled during gameplay validation (after download)

Task 021A adds an in-app download flow, so manual file placement is no longer
required for Task 021 validation.

Emulator is not suitable for this task — LiteRT-LM CPU inference on an
emulated device does not represent real-world latency.

## Instrumentation Added (Task 021)

### Logcat tags

All timing metrics appear under two Logcat tags:

- **`LiteRtRuntime`** — model lifecycle and generation timing
- **`LiteRtNarrator`** — end-to-end narration timing from narrator call to output

### Log events

Metrics are written via `println("D/<TAG>: <message>")` and appear in Logcat
under the process stdout stream.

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

### UI loading state

`StoryUiState.isGeneratingNarration` is set to `true` before `submitAction`
and back to `false` after the narration coroutine completes.

The RESOLVE ACTION button is disabled during generation.

A "NARRATOR GENERATING..." label is shown while inference runs so testers can
distinguish a slow response from a frozen app.

## Logcat Filtering

To observe validation metrics, filter by text prefix:

```
adb logcat | grep "LiteRtRuntime\|LiteRtNarrator"
```

Or in Android Studio, filter the Logcat panel by `LiteRtRuntime` or `LiteRtNarrator`.

## Validation Procedure

1. Install the debug APK on a physical Android device.
2. Open the app and navigate to Model Setup.
3. Tap DOWNLOAD MODEL (requires Wi-Fi; ~2.4 GB). The status bar shows DOWNLOADING.
4. Wait for the download to complete and the state to transition to READY
   (download → auto-verify SHA-256 → auto-load).
5. Record SHA-256 verification time from Logcat.
6. Record model load time from Logcat.
7. Enable airplane mode.
8. Create a character and navigate to Story Gameplay.
9. Declare an action and tap RESOLVE ACTION.
10. Observe that NARRATOR GENERATING... appears and the button is disabled.
11. Record generation time from Logcat after narration returns.
12. Observe the narrated story entry in the story log.
13. Repeat for 3–5 different actions across different action types.

To remove the model and re-download: navigate to Model Setup and tap DELETE MODEL.

## Observations to Record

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

These are estimates based on published Gemma 2B benchmarks on mid-range ARM CPUs.
Actual values depend on device and thermal conditions.

| Metric                     | Estimate       |
|----------------------------|----------------|
| SHA-256 verification time  | 5–15 seconds   |
| Model load time            | 10–30 seconds  |
| Narration generation time  | 15–60 seconds  |
| Acceptable quality rate    | ≥70% of responses |

## Validation Status

**Status: Completed**

Real-device validation was executed on a physical Android device with
Gemma 4 E2B running in airplane mode. The model was confirmed capable of
powering offline gameplay. Runtime behavior, startup timing, and UX
constraints were observed. Findings surfaced an ANR risk from blocking I/O
on the main thread, the need for a download progress indicator, and UX
issues with the startup model-load flow. These led directly to Task 021B
hardening work.

## Offline CPU baseline (2026-11-22)

Single run on a physical Samsung SM-S931B (Android 16 / API 36), using the
debug build at `9af9971`, LiteRT-LM Android `0.15.0`, and Gemma 4 E2B on
CPU. The normal in-app download produced a 2,588,147,712-byte file. The
first SHA-256 verification took 4,773 ms and the first model load took
2,686 ms, both after download and before going offline. These timings do
not imply an OS cold cache.

| Turn | Action text | Prompt chars | Output chars | Full response (ms) |
| --- | --- | ---: | ---: | ---: |
| 1 | Inspect the seams of the obsidian gate. | 1,917 | 445 | 6,911 |
| 2 | Ask the whispering custodian about the vault. | 1,955 | 764 | 6,364 |
| 3 | Move across the sigil floor without touching a rune. | 1,995 | 385 | 5,982 |
| 4 | Use the brass key on the obsidian gate. | 2,040 | 541 | 7,033 |
| 5 | Strike the guardian behind the gate. | 2,077 | 521 | 6,081 |

All five turns returned non-empty text. Median full-response latency was
6,364 ms (range: 5,982–7,033 ms). The synchronous narrator measures the
complete response, not time to first token. This is a device-specific
baseline, not a fixed-dice or cross-platform comparison.

### Reproduce the run

1. Build the same revision with `./gradlew :androidApp:assembleDebug`.
   Verify the runtime with `./gradlew :androidApp:dependencyInsight --dependency litertlm-android --configuration debugRuntimeClasspath`.
2. Install the debug APK on the physical device. Use Model Setup to download
   Gemma on Wi-Fi, wait for READY, and record the first verification and load
   from the `LiteRtRuntime` messages in Logcat. If the verification sidecar
   was reused, record that rather than treating it as a fresh hash.
3. With the device attached by USB, enable airplane mode and turn Wi-Fi off.
   Confirm `adb -d shell settings get global airplane_mode_on` returns `1`,
   `adb -d shell settings get global wifi_on` returns `0`, and
   `adb -d shell dumpsys connectivity` reports `Active default network: none`.
4. Create Mira, a Rogue, and start at Vault Antechamber. Submit the listed
   actions via the normal text input, waiting for each response. Use the
   `LiteRtNarrator` completion logs for full-response timings and count
   explicit blank-response log entries separately. Verify that the device
   still has no default network at the end.

## Quality Evaluation Criteria

A narration response is rated **Good** if it:

- Acknowledges the player's declared action
- Describes a plausible story outcome consistent with the resolution result
- Does not contradict the resolved dice outcome (success/failure)
- Does not hallucinate game rules or invent stats
- Is grammatically coherent
- Is 2–5 sentences in length

A response is rated **Acceptable** if it meets most of the above criteria but
is slightly off-tone, truncated, or contains minor factual drift.

A response is rated **Poor** if it is empty, repetitive, contradicts the dice
outcome, or hallucates game mechanics.

## Blocking Criteria

Task 021 is considered blocked if:

- The model file fails SHA-256 verification on device
- `engine.initialize()` throws on the target device
- Generation consistently times out after 120 seconds
- The app crashes before reaching READY state

If any of these occur, record the exact Logcat output and update the status
to Blocked with the failure details.
