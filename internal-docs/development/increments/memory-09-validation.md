# Memory 09 — Validation and delivery

Work started 2026-11-26; mobile verification continued 2026-11-27 (America/Santiago).
Branch: `codex/semantic-memory-integration`. Scope: [stories and acceptance](memory-09-semantic-integration.md).

Status: delivered within the Memory 09 integration scope. Physical iOS and the explicitly listed safety/quality follow-ups remain open.

## Implemented behavior

Android and iOS now compose a real local memory backend: pinned EmbeddingGemma 2 text-270M, normalized 256-dimensional vectors, SQLite 3.54.1 and sqlite-vec 0.1.9. LiteRT-LM is pinned to 0.20.0 on both platforms. Gemma 4 E2B remains the local narrator.

SQLite facts become canonical after a transactional one-time import. The original JSON remains intact. Indexes are disposable and bound to the exact model hash, prefixes, dimensions and runtime profile; a failed reindex preserves source facts. Campaign filtering occurs before top-k. General-category filtering handles omitted serialization defaults, including legacy payloads.

The additional 157 MiB embedding asset is explicitly prepared from the menu. Queries and memory writes never acquire it automatically. Missing/invalid assets expose basic retrieval; model and SQLite work run off the main thread. Download does not lock gameplay reads/writes. Native embedding sessions close after each bounded batch; cancellation is cooperative between native calls.

Only deterministic engine/extraction facts enter memory. Generated prose cannot grant items, change scenes or become an authored memory fact.

## Modules

| Module | Responsibility |
| --- | --- |
| `:memory:api` | Contracts, value types, profiles, observable backend state and SQL seam. |
| `:memory:impl` | Retrieval policies, legacy stores and transactional SQLite memory service. |
| `:memory:runtime` | LiteRT embedding adapters; JNI/cinterop connections. |
| `:memory:sqlite-native` | Checksum-pinned, namespaced SQLite + sqlite-vec native build and Android packaging. |
| `:memory:mocks` | Reusable doubles, referenced only by test configurations. |
| `:shared` | Game extraction, app composition, asset installation and UI. |

Tests remain in their owning source sets. Android-only authored-game fixtures stay in androidTest. A separate test module would add no useful shared contract yet. No whole-app modular rewrite was performed.

## Local gates

- 487 host tests: shared 382, impl 84, mocks 4, runtime 17; no failures. API contracts are exercised by consumers.
- Native tests cover bound Unicode/emoji/NUL inputs, real vec registration, transactions, source/index rollback, migration retry, deletion/reopen, profile replacement, campaign isolation and metadata filtering before limit.
- Shared Android/iOS Simulator arm64/iOS device arm64 compilation passed. Device compilation is not physical-device execution.
- Android APK zipalign with `-P 16` passed. All 17 packaged .so files had ELF LOAD alignment at least 0x4000.
- Kotlin formatting/Detekt and SwiftFormat/SwiftLint pass for project-owned sources. Vendored Swift SDK sources remain excluded under the existing quality policy.
- Native tooling resolves NDK 29.0.14206865 through AGP and selects macOS/Linux compiler paths. macOS was executed locally; a remote Ubuntu CI run has not been triggered.

Full final iOS app compile/link passed with Xcode. Android regression instrumentation passed: 16 gameplay UI tests and 4 fold/window tests. Third-party notices were verified in both packaged apps.

## Real Android quality evaluation

Galaxy S25 SM-S931B, API 37, LiteRT-LM 0.20.0 CPU, exact pinned embedding bytes. Facts came from actual successful authored dialogue through the deterministic game engine/extractor. Two distinct authored facts, duplicated only into isolated campaign fixtures; no richer invented documents.

A versioned calibration split selected the threshold before held-out evaluation. v1 used scene-enriched text and underperformed; its evidence remains committed. v2 uses the raw action for semantic embedding while retaining expanded text for basic retrieval.

| Held-out v2 observation | Semantic | Existing hash baseline |
| --- | --- | --- |
| Positives with expected fact recovered | 12/12 | 11/12 |
| Negative queries with any false-positive hit | 2/12 | 9/12 |

Threshold: 0.6871511, selected only from calibration. Across all 36 v2 query operations, median retrieval was 570 ms and nearest-rank p95 597 ms; indexing eight scoped entries took 1047 ms. PSS measurements are whole-process checkpoints, not peak or incremental model memory.

This small manually labeled corpus does not establish population recall, precision or universal multilingual quality. A positive query can also retrieve an unnecessary second fact; negative-query false-positive counts do not measure all result precision. See [plan and frozen evidence](../../testing/semantic-memory-2026-11-26/PLAN.md).

## Real Android model coexistence

A separate opt-in test used the production memory composition in an isolated QA directory and the actual Gemma 4 E2B runtime. No fake narrator, downloader or cloud client was used. Learned facts were recovered in two turns, included in the prompt and followed by nonblank native narration. Reopening the service retained recall; a foreign scope returned no facts.

The run passed in 24.85 s. Narrator load: 5517 ms; complete turns: 8841 ms and 7001 ms, including retrieval and narration. Whole-process PSS after the run: 1,577,249 KiB, not peak memory. The phone retained its existing network settings (airplane mode 0); this proves local model execution, not an OS-enforced offline test.

Raw prompts and responses are retained in [coexistence evidence](../../testing/semantic-memory-2026-11-26/s25-coexistence.json).

## Android with Internet unavailable

A dedicated API 36.1 arm64 emulator was created in a temporary AVD directory. Existing AVDs and the physical phone's network settings were not changed. Both checksummed models were staged first. Airplane mode was enabled and Wi-Fi disabled; an IP route lookup and TCP probe to 1.1.1.1:443 both returned `Network is unreachable` before inference.

The same real-model coexistence test passed in 148.49 s, including isolated fixture setup, first narrator verification/load, two turns and service reopen/isolation checks. Narrator preparation: 70,859 ms; turn operations: 27,635 ms and 15,322 ms. These emulator figures are correctness evidence, not mobile performance targets. The report records airplane mode 1 and the pinned hashes.

See [raw run](../../testing/semantic-memory-2026-11-26/android-offline-instrumentation.txt), [model/prompt/results](../../testing/semantic-memory-2026-11-26/android-offline-coexistence.json) and [failed network probes](../../testing/semantic-memory-2026-11-26/android-offline-network.txt).

## iOS Simulator execution

Dedicated iPhone 16 Pro simulator, iOS 18.5. A controlled legacy fixture reused two actual authored facts and unchanged old vectors, with own/foreign campaign copies. It is a migration/bridge fixture, not an untouched user save.

The app imported four facts and indexed all four through the real Kotlin → Swift EmbeddingEngine bridge and native SQLite. After a real UI turn, LORE DEBUG showed `SEMANTIC` hits only in `own`: brass key 0.91038394 and an unnecessary floor warning 0.6937443. The latter illustrates remaining precision work near the threshold.

Gemma generated the turn locally in approximately 34.3 s. On this debug simulator, initial full narrator SHA verification took 186,718 ms and native load 22,220 ms (209,027 ms total); these are not physical iPhone timings. The UI remained interactive, but its existing “up to 45 seconds” message was inaccurate for this cold path.

After process termination/relaunch the menu again showed semantic memory ready. The SQLite profile/import marker and both scopes remained intact. Original JSON SHA-256 remained `b297bf503905729b4ebf2cbbc7978d0cf4ee9a6fd647844ce7cccb233d7b08d4`. The saved transcript contains the new turn; engine scene remains Vault Antechamber and source memory still contains only the four fixture facts.

- [Actual semantic retrieval panel](../../testing/semantic-memory-2026-11-26/ios-semantic-lore.png)
- [Memory ready after restart](../../testing/semantic-memory-2026-11-26/ios-memory-reopened.png)
- [Controlled input JSON](../../testing/semantic-memory-2026-11-26/ios-legacy-fixture.json)
- [Saved transcript after the turn](../../testing/semantic-memory-2026-11-26/ios-after-snapshot.json)

The final packaged app was reinstalled and a punctuation-free question (`Can a brass key open the sealed obsidian gate`) was entered through the UI. It produced a new deterministic `SYSTEM_PROMPT` confirmed clue, followed by native narration. The engine still remained in Vault Antechamber and source memory still contained four fixture facts. With the previously verified narrator sidecar, load took 999 ms and narration approximately 10.25 s on this warm simulator run.

The earlier automation input translated `?` to `_`; that trace demonstrates semantic retrieval but did not match the authored recall regex. Both traces are retained, and the final exact input validates deterministic clue presentation. See [confirmed-clue capture](../../testing/semantic-memory-2026-11-26/ios-confirmed-clue.png), [final snapshot](../../testing/semantic-memory-2026-11-26/ios-final-snapshot.json) and [SQLite/source checks](../../testing/semantic-memory-2026-11-26/ios-runtime-check.json).

No physical iOS device was available. Simulator execution establishes native bridge/link behavior, not physical performance or thermal/memory safety.

## Limits and next work

1. **Narrative fidelity remains open.** Despite the correct fact entering the prompt, real Gemma responses invented gate opening/passage changes when the engine had granted no such outcome. The engine state and memory facts were not changed by this prose. The coexistence test validates functioning inference and retrieval, not narrative truthfulness or equivalence of 0.15 vs 0.20 output quality. Strengthen authoritative outcome presentation/validation before describing this as a reliable game master.
2. Expand the frozen corpus with more actual game facts, ambiguous positives and multi-fact questions before tuning thresholds further. Preserve campaign/unlearned negatives.
3. Snapshot persistence and derived memory are not one cross-store transaction/outbox. Existing Task 051 safety gates remain open; a process death between the two can leave a durable turn without its derived memory.
4. Legacy JSON is a retained migration backup. Deletion is logical deletion in canonical SQLite with an import receipt preventing resurrection; it is not secure erasure of backups or filesystem pages.
5. Download failure and native inference cancellation are distinct. No native-abort or peak-RAM guarantee is made. The small model session is bounded; actual peak/thermal testing and physical iOS remain future gates.
6. Improve preparation feedback: cold integrity verification can exceed the current narrator estimate; preparation controls should distinguish already-ready memory from first acquisition more clearly.

This increment does not close Task 051 or certify store/production readiness. No cloud inference or remote chapter generator was added.

## Reproduction

From the repository root (models are acquired separately and not committed):

```sh
./quality-kotlin verify
./quality-kotlin test
./quality-swift verify
./gradlew :androidApp:assembleDebug :androidApp:assembleDebugAndroidTest \
  :shared:compileKotlinIosArm64 :shared:compileKotlinIosSimulatorArm64
```

The two native Android tests are opt-in. Build an isolated application ID with `-PqaApplicationId=dev.picon.mobile.ondevice.kataribenano.memoryvalidation`, stage the pinned models in that QA sandbox, and invoke AndroidJUnitRunner with `-e semanticMemoryValidation true`. Select `SemanticMemoryDeviceTest` for the frozen calibration/evaluation corpus and `SemanticMemoryCoexistenceTest` for real narrator coexistence. The latter uses an isolated database directory; fixture/model staging contributes to total test time. Use an explicit adb serial. Existing `GameplayUiTest` and `AndroidWindowFoldTest` use controlled screen/fold fixtures and do not substitute for real-model tests.

[Local gate summary](../../testing/semantic-memory-2026-11-26/local-gates.txt) and [evidence hashes](../../testing/semantic-memory-2026-11-26/SHA256SUMS) accompany the raw results. Native ELF LOAD measurements are retained in [alignment evidence](../../testing/semantic-memory-2026-11-26/android-elf-16kb.txt).
