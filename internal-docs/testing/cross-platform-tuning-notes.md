# Cross-Platform Tuning Notes

Output document for Task 041 — Cross-Platform Tuning.

Sections are appended per sub-task as work is completed.

---

## Sub-task E — SHA-256 Skip Strategy (Design Decision)

**Status:** Decision recorded. Implementation spawned as Task 042.

### Problem

iOS SHA-256 verification takes ~120 seconds on every `prepare()` call for
Gemma 4 E2B (~2.59 GB). This is the dominant UX cost of model loading and runs
on every "LOAD MODEL" tap, including warm restarts where the file has not changed.

Android timing is not yet measured but is expected to be similar in magnitude.

### Options Evaluated

#### Option A — Sidecar file next to model (selected)

A small properties file is written alongside the model after successful
verification: `<modelFilename>.verify` (e.g. `gemma4e2b.litertlm.verify`).

On subsequent `prepare()` calls, SHA-256 is skipped if all four conditions hold:

1. Sidecar file exists and is readable.
2. `expectedSha256` in sidecar matches `modelDescriptor.sha256`
   (catches app updates that ship a new descriptor for a new model version).
3. `fileSize` in sidecar matches the current file size.
4. `fileLastModifiedSec` in sidecar matches the file's current last-modified
   timestamp (seconds precision, from `stat.st_mtime`).

If any condition fails, full SHA-256 runs and the sidecar is rewritten on success.
If the sidecar is unreadable or corrupt, fall back to full verification silently.

**Pros:**
- No `expect/actual` — logic lives in each platform's runtime where the file I/O
  already happens (`androidMain`, `iosMain`).
- Self-cleaning: when `deleteModelFile()` removes the model, the sidecar is deleted
  in the same call. No orphan state.
- Auto-invalidated on re-download: the new file has a new last-modified timestamp,
  so the sidecar from the old file fails condition 4 immediately.
- Auto-invalidated on model version update: new `sha256` in the descriptor fails
  condition 2.
- Testable without platform APIs: sidecar read/write is plain file I/O, fake-able
  in tests.

**Cons:**
- Sidecar lives in the models directory, which is slightly unconventional.
  It is not user-visible on either platform (sandboxed app directories).
- Seconds-precision mtime means a file replaced within the same second would
  not be caught by condition 4 alone. Condition 3 (file size) provides a
  second-layer guard; in practice, replacing a 2.59 GB model file without changing
  its size is not a realistic attack or accident vector.

#### Option B — SharedPreferences / UserDefaults via expect/actual

Conventional app-preferences location. Requires an `expect/actual` abstraction
for the storage interface, manual cleanup when the model is deleted, and path
coupling between the preferences key and the model descriptor ID. More code for
the same result.

**Rejected:** higher complexity, no meaningful benefit over Option A.

#### Option C — DataStore (Multiplatform)

Modern KMP solution but adds a dependency and async complexity for a single small
record. Overkill.

**Rejected:** dependency cost not justified.

### Decision: Option A — Sidecar file

Implement Option A as Task 042.

### Sidecar Format

Plain properties (no JSON dependency, no serialization library):

```
expectedSha256=<hex string from descriptor>
fileSize=<bytes>
fileLastModifiedSec=<unix seconds>
verifiedAtMs=<unix milliseconds, for logging only>
```

Stored at: `<modelsDirectory>/<modelFilename>.verify`

Example: `Application Support/models/gemma4e2b.litertlm.verify`

### Skip Logic (pseudocode, applies to both platforms)

```
fun prepare():
    if sidecar exists and is parseable:
        if sidecar.expectedSha256 == descriptor.sha256
          AND sidecar.fileSize == currentFile.size
          AND sidecar.fileLastModifiedSec == currentFile.lastModifiedSec:
            log("prepare: SHA-256 skipped — sidecar valid (${verifyMs}ms saved)")
            skip to VERIFIED state
            continue with LOADING

    // full verification path (unchanged)
    run SHA-256
    if match:
        write sidecar
        continue
    else:
        throw CHECKSUM_MISMATCH
```

### Cleanup Requirements

`deleteModelFile()` on both platforms must delete the sidecar alongside the
model file. If the sidecar does not exist, `deleteModelFile()` must not throw.

### Platform Implementation Notes

**Android (`AndroidLiteRtRuntime`):**
- `File.lastModified()` returns milliseconds; divide by 1000 for seconds
  precision to match iOS behavior.
- Sidecar: `File(modelsDirectory, "${descriptor.localFilename}.verify")`

**iOS (`IosLiteRtRuntime`):**
- `stat.st_mtime` (the `tv_sec` field of `st_mtimespec`) gives seconds.
  The `FileStatus` data class must be extended to expose `lastModifiedSec: Long`.
- Sidecar: `"$modelsDirectoryPath/${modelDescriptor.localFilename}.verify"`
- POSIX `remove()` is already used for model deletion; same call for sidecar.

### Risk Assessment

| Risk | Likelihood | Impact | Mitigation |
|---|---|---|---|
| False skip (corrupt file not detected) | Very low | S1 | Size + mtime double-guard; mtime changes on any write |
| File replaced in same second with same size | Negligible | S1 | Acceptable MVP risk; document in sidecar format notes |
| Sidecar corruption causing boot loop | None | — | Unreadable sidecar falls back to full verification |
| Orphan sidecar after manual file deletion | Low | S3 | On next LOAD MODEL, sidecar's expected file is gone → `prepare()` returns MISSING before sidecar is even read |
| Model version update not caught | None | — | Condition 2 (descriptor sha256 comparison) catches it |

### Expected UX Impact

- **First LOAD MODEL after download:** full SHA-256 (~120s iOS, TBD Android). Sidecar written on success.
- **Subsequent LOAD MODEL (same file, same app version):** SHA-256 skipped. Only `stat` call needed (~1ms). Total `prepare()` time drops from ~120s + 200ms to ~200ms (dominated by `Engine.initialize()`).
- **After app update with new model descriptor:** full SHA-256 re-runs once. Sidecar rewritten.
- **After re-download (model deleted and re-downloaded):** full SHA-256 runs once. New sidecar written.

### Store Publication Note

The 120-second verification is invisible in development (run once per session) but
visible to store users who restart the app. Implementing the skip cache is a
prerequisite for acceptable store UX. The first-install experience still takes 120s,
which should be communicated in the onboarding UI ("Verifying model integrity —
this only happens once").

---

*Further sub-tasks (A, B, C, D) will be appended here as device sessions are completed.*

---

## Task 041 execution record — 2026-08-10

**Implementation baseline:** commit `cb4c099` (sidecar cache), with Android LiteRT-LM pinned to
`0.15.0` and iOS local Swift overlay pinned to upstream `v0.12.0`.

### Scenario manifest prepared for A

The same manifest must be used on both devices once the model and app builds are available:

| Turn | Action type | Exact action text | Target | Expected deterministic outcome |
|---:|---|---|---|---|
| 1 | INSPECT | `Inspect the seams of the obsidian gate.` | Obsidian gate | success, DC 12 |
| 2 | TALK | `Ask the whispering custodian about the vault.` | Whispering custodian | success, DC 10 |
| 3 | SNEAK | `Move across the sigil floor without touching a rune.` | Sigil floor | failure, DC 14 |
| 4 | USE_ITEM | `Use the brass key on the obsidian gate.` | Obsidian gate | success, DC 12 |
| 5 | ATTACK | `Strike the guardian behind the gate.` | Guardian | failure, DC 15 |

Character: Mira, `ROGUE`, fixed stats from the existing gameplay fixture; starting scene: Vault
Antechamber; locale: system default (English for the baseline); model: Gemma 4 E2B `.litertlm`.
The final manifest must include the recorded dice values and assembled prompt text, not only the
action labels above.

### Sub-task A — post-fix baseline profiling

**Status: Blocked before turn 1 on both platforms.**

- Android device visibility passed at the start of the run (`SM-S938U`, Android 16/API 36), but
  the installed app has no `files/models/<model>.litertlm` file. The model manager consequently
  reports `MISSING` and keeps `START GAME` disabled; no model load or generation log exists.
- iOS CoreDevice visibility could not be refreshed: `xcrun devicectl list devices` timed out while
  initializing `CoreDeviceService` after reporting an XPC invalidation. The iOS native build also
  remains blocked by the Kotlin/Native cache lock under `~/.konan`, so no comparable app build was
  produced.
- Therefore no prompt length, generation time, output length, quality rating, checksum, airplane
  mode, or five-turn result is claimed. Re-run the manifest on both devices after placing the same
  model file and restoring CoreDevice/SwiftPM services.

### Sub-task B — context budget analysis

**Status: Prepared, measurements pending A.** The guard remains `MAX_PROMPT_CHARS = 6,000` on both
platform runtimes. The prompt builder has separate system, character, scene/action, dice/result,
recap, and optional retrieved-lore sections; current retrieval is capped at five entries. Actual
per-section character counts must be captured from one of the manifest prompts before changing
the context budget. No trimming change is justified without that evidence.

### Sub-task C — prompt template evaluation

**Status: Pending model output.** The deterministic contract and prompt tests still assert that
the narrator receives the raw action, resolved dice facts, recap, and output rules. Qualitative
claims about model obedience, hallucination, length, or tone are intentionally deferred until
the five real outputs exist on each platform.

### Sub-task D — streaming evaluation

**Decision: Defer after static API inspection.** Android's pinned `0.15.0` integration exposes
`Conversation.sendMessage()` through `LiteRtLmSession`; no streaming method is used or exposed by
the Android adapter. The iOS `v0.12.0` Swift overlay contains `Conversation.sendMessageStream()`,
but the current Kotlin/Swift bridge is a blocking `generate()` call and has no first-token device
measurement. Implementing streaming would therefore create a platform asymmetry and bridge
redesign. Keep non-streaming narration for MVP and revisit after device profiling.
