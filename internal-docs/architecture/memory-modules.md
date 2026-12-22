# Memory module boundaries

Date: 2026-11-26. First extraction preserves package names and persisted data formats.

- `:memory:api`: memory value types and embedding/retrieval/store interfaces. No Compose, platform runtime, app domain or test-double dependency.
- `:memory:impl`: deterministic retrieval, similarity and the legacy JSON/in-memory stores. Depends only on api and serialization.
- `:memory:mocks`: fake embedding strategy. Referenced only from test configurations.
- `:shared`: game-specific extraction, app composition and platform file storage. It depends on api/impl; the app domain is not moved into generic memory.

Tests move with the code they own, in commonTest. Integration/game tests remain in shared.
A separate `test` module is deferred until multiple concrete backends consume common conformance fixtures.
This avoids putting all tests in one module or introducing empty modules to satisfy a naming pattern.
The semantic backend depends on the same api boundary; native libraries stay outside api and mocks.

## First extraction verification

468 host tests pass across shared (380), impl (84) and mocks (4).
Android debug and shared iOS Simulator arm64 compilation pass.
ktlint/Detekt pass; existing ktlint entries moved with file paths without adding new suppressions.
The quality wrapper includes memory sources and all module test tasks.
This is a behavior-preserving extraction, not activation of semantic inference or SQLite.


## Semantic integration boundaries

- api also owns suspend query/document embeddings, their profile, backend state, MemoryService and the blocking SQL seam.
- impl owns SQLite source/import/index transactions and semantic policy. It accepts a connection factory and embedder.
- runtime implements SQLite JNI/cinterop and LiteRT-LM text sessions. It knows no scenes, characters or gameplay extraction.
- sqlite-native builds one namespaced SQLite 3.54.1 core with sqlite-vec 0.1.9 statically registered per connection.
- shared composes the native service, explicit model preparation and game-specific extraction. GameMemoryDependencies groups this composition;
  a compatibility constructor retains the prior low-level test injections.
- runtime's host tests use the actual native SQLite library and depend on impl only in test configuration.
  Test doubles used by one suite stay local; reusable legacy doubles remain in mocks. No production dependency on mocks is introduced.

Legacy JSON is imported transactionally once and kept. SQLite facts become canonical; embeddings are disposable profile-bound indexes.
No model acquisition occurs during query/remember. Missing or invalid assets use the explicitly reported basic retrieval path.
The embedding native session is closed after each bounded batch; cancellation is cooperative between native calls, not a native abort promise.
Semantic query text is the raw action. Target/scene-enriched text is retained for the legacy path.
The default score threshold 0.6871511 comes only from the v2 Galaxy S25 calibration fixture.
The held-out v2 observation is 12/12 positive recall and 2/12 negative false positives; it is not broad production certification.

## Native build contract

The existing Ubuntu Android/host-test CI must remain viable. The builder selects Linux/macOS compiler and JNI include paths, and host library names use `System.mapLibraryName`. Android NDK 29.0.14206865 is resolved through AGP sdkComponents, respecting SDK configuration instead of assuming a macOS home directory. Source checksum verification uses standard hashlib APIs available before Python 3.11.

Kotlin cinterop commonization is enabled for the shared iOS hierarchy. Android ships arm64-v8a and x86_64 libraries with 16KB LOAD alignment; iOS uses a static archive per target. macOS host tests/builds were executed; the Linux branch is implemented and reviewed but has not been executed on a remote CI runner in this session. Windows native tooling is not supported by this increment.

The host native binary is an explicit Gradle Test input, so changing C sources or the resulting library invalidates cached test results. The final 17 native/runtime host tests were executed with this input contract.

## Application-owned source corrections (Narration 10)

`MemoryFactMigration` is an api seam for pure versioned source corrections. The generic SQLite impl applies each revision transactionally after legacy import, keeps the old payload in a non-retrieved backup table, preserves identity/campaign ownership, invalidates corrected vectors and records an idempotent receipt. Normal indexing then regenerates vectors from the corrected canonical source. Delete/clear remove matching migration backups; retained legacy JSON still follows the existing import-receipt policy.

The shared game supplies `CombatCheckMemoryMigration` to both native factories. Only the exact historical combat producer shape is corrected from an unsupported defeat claim to an attack-check result. New extraction and factual recap use check outcomes; arbitrary model prose is not an event source. This is a source-data revision, not a new embedding profile or a new combat rule.

## Incremental module decision during Narration 10

The api/impl/mocks split is already active for memory. Native binary/build details have their own runtime and sqlite-native responsibilities. Tests belong to their component source sets; a separate test module is justified only for a shared integration harness, not as a mandatory empty layer. Narration policy stays in shared/commonMain while its protocol is validated; native adapters contain SDK calls only. A future narration api/impl extraction should follow a stable contract and remove actual dependency cycles, rather than move game-specific SceneResolutionResult/character/scene models solely to create more modules. No whole-app rewrite is required to deliver memory fidelity.
