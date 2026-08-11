# Persistence And Memory Notes

**Current implementation (2026-08-10):** `FileBackedGameSnapshotStore` durably persists campaign
state and recap using a versioned JSON envelope. `FileBackedVectorStore` durably persists memory
entries plus deterministic 64-dimensional hash vectors through the platform file adapter. The
historical task notes below intentionally preserve earlier in-memory designs and are not the
production runtime contract.

## MVP Persistence

Session persistence should be minimal in the MVP.

Only persist the state required to continue play coherently:

- Character state
- Current story state
- Session recap
- Inventory
- Stats
- Relevant game progress

This keeps save and restore behavior practical while the project is still
validating the core offline gameplay loop and local inference stack.

## Memory Priorities

The MVP should prioritize simple, explicit state over advanced memory systems.

Vector database support and RAG are expected later, but they must not block the
MVP.

## Future Memory Direction

Future memory architecture should support:

- Persistent world memory
- Short-term recap
- Retrieved lore
- Small-context prompt assembly

This should stay aligned with the guidance in `AGENT.md`, especially the
small-context strategy where prompt context is assembled from the current scene,
recent recap, retrieved lore, and relevant character state.

Before RAG exists, Task 009 prompt assembly should remain independent from
retrieval. It should be possible to build narration prompts using only current
shared gameplay state, resolved engine output, and a short recap.

## Architectural Constraint

The system should separate:

- Persisted gameplay state
- Short-lived prompt assembly data
- Future retrieval-backed memory sources

This separation will make it easier to introduce RAG and vector storage later
without rewriting the core deterministic game loop.

Prompt assembly format is also separate from persistence and memory strategy.
The MVP should support multiple deterministic prompt formats through a simple
factory, with Markdown sections as the default. Format experimentation must not
change what state is persisted or require full transcript storage.

## Recap and Memory Persistence Boundary (Task 025)

The persistence layer must separate recap from memory. These are structurally
distinct concerns with different persistence needs, update frequencies, and
lifetimes.

### Short-term recap

Recap is a summarized prose record of **meaningful** recent events. It is
stored as part of `GameSnapshot` (or an equivalent session-scoped record), not
in the vector store. Recap:

- Is written by the game system, not by the narrator
- Is persisted at scene/session checkpoints
- Is restored into prompt assembly on session resume
- Is bounded: 3–5 recent **meaningful** events, not the full story log
- Grows by replacement (new events replace old ones), not by accumulation
- Does not require a vector index or embedding
- Is filtered before entry: low-signal actions (inspect, look, wait) do not
  enter recap unless they produce a meaningful outcome (Task 027)
- Is rendered chronologically for prompt assembly, even though internal storage
  is ordered by importance for retention priority (Task 027)

**Recap schema (Task 025A):**

Recap is persisted as a `RecapState` — a structured list of `RecapEntry`
objects, not a raw string or transcript blob. Each `RecapEntry` carries:
`id`, `summary`, `importance` (`Float` in `[0.0, 1.0]`), `sourceSceneId`,
`sourceTurn`, `tags`, `createdAtTurn`, and `shouldPromoteToMemory`.

`RecapState` also carries session-scoped metadata: `maxEntries` (default 5),
`currentSceneId`, `lastUpdatedTurn`, and `lastUpdatedSceneId`.

Task 026 must persist this schema as part of `GameSnapshot` or `GameProgress`.
Task 026 must not invent a different shape. See `context-management.md` for the
full field-by-field contract.

Recap persistence is a prerequisite for Task 026 (recap restore on session
resume).

**Task 026 implementation note:**

Task 026 adds `recapState: RecapState` to `GameSnapshot`. The `RecapState` field
defaults to an empty state and is fully separate from `GameProgress.recap` (the
legacy string field, retained for backward compat). The authoritative structured
recap is `GameSnapshot.recapState`.

Autosave is triggered by `KataribeNanoAppViewModel` after two events:
1. After character creation completes (the campaign has a protagonist).
2. After a turn fully completes — defined as: `PlayerAction` → `ResolutionResult`
   → `NarrationOutput` → `StoryLog updated` → `RecapState updated` →
   `Snapshot saved`. Partial or error states (narration failed, no character,
   blank input) do not trigger a save.

On resume, `KataribeNanoAppViewModel.init` calls `snapshotStore.load()`. If a
snapshot exists, character state and story UI state (including `recapState`) are
restored before the model readiness check runs. The campaign continues from where
it was saved.

The save and restore path is shared-only — no platform-specific persistence is
involved in Task 026. `InMemoryGameSnapshotStore` serves as the runtime store;
a platform file-backed store will replace it in a future task.

### Long-term memory (lore)

Long-term memory entries are stored in the `VectorStore`. Each entry is a
`MemoryEntry` — a named, typed, importance-weighted fact extracted from a past
event. Memory:

- Is created by the future memory extraction engine (Task 029)
- Is retrieved per-turn by the `RetrievalEngine` using relevance scoring
- Persists indefinitely across sessions until explicitly pruned
- Is bounded in prompt context by the lore cap (≤5 entries per turn)
- Is separate from the recap system

### The full story log

The full story log shown in the UI (every action, every narration line) is a UI
display concern only. It is NOT part of the narration context. It must NOT be
written to the vector store, passed to the narrator, or serialized as prompt
input.

If the story log is persisted at all, it is persisted as a display-only record
(for UI restore) and never used as a narration source.

### Extraction and retrieval boundaries (Task 029 complete)

The memory extraction engine reads game engine output (deterministic facts) and
must NOT read or extract from prior narration outputs. Narration text is not
authoritative.

`DeterministicMemoryExtractionEngine` (Task 029) is implemented: it produces
`List<MemoryEntry>` from a `MemoryExtractionRequest` using rule-based extraction.
It is pure computation — no IO, no coroutines, no embeddings, no NLP.

**Task 030 — Extraction → storage → retrieval pipeline (complete):**

The full RAG pipeline is now wired end-to-end for architecture validation:

```
PlayerAction → SceneResolutionResult
→ DeterministicMemoryExtractionEngine.extract()    [pure computation]
→ FakeEmbeddingStrategy.computeFor(entry.content)  [placeholder only]
→ InMemoryVectorStore.upsertAll()                  [process-scoped storage]
→ DeterministicRetrievalEngine.retrieve(query)     [keyword-based]
→ NarrationOrchestrator → PromptBuildInput.retrievedLore
→ Assembled prompt (Retrieved Lore section)
```

`FakeEmbeddingStrategy` produces a deterministic 16-dimensional float array
from a text hash. The values carry no semantic information and are ignored by
`InMemoryVectorStore` during search. Replace with a real embedding model when
semantic retrieval is introduced.

`InMemoryVectorStore` is process-scoped: storage survives only for the process
lifetime and is lost on app relaunch. A file-backed or platform-native store is
a future task. Search is keyword-based: entity names must appear verbatim in the
query to match stored memories (synonym resolution is not supported).

**Keyword retrieval limitation:** the current system retrieves memories only when
the entity name matches verbatim. "Talk to the witch" does not retrieve "Spoke
with Seraphine." Named references ("Talk to Seraphine") do retrieve correctly.
This is the expected MVP behavior, validated by `MemoryStorageIntegrationTest`.

**Target resolution (Task 031):** `StoryUiState.submitAction()` now resolves an
`ActionTarget` from the current scene's `suggestedTargets` before dispatching to the
action resolver. `SceneTargetResolver` uses token overlap (length ≥ 3, case-insensitive)
to match the player's raw input against named scene entities. When a match is found,
the `PlayerAction` is updated with the resolved target and the extraction engine produces
a `MemoryEntry`. When no match is found, the action proceeds without a target and the
extraction returns empty (graceful zero-entry path, unchanged behavior).

The ViewModel target gap from Task 030 is closed. Normal gameplay — talking to a named
NPC, attacking a named creature, or inspecting a named object — now stores memories and
surfaces them as "Retrieved Lore" on subsequent turns via the RAG pipeline.

The `RetrievalEngine` reads from the `VectorStore` and supplies bounded results
to `NarrationOrchestrator`. Prompt assembly and narration never touch the
`VectorStore` directly.

**Task 030A hardening (EmbeddingStrategy boundary):**

`EmbeddingStrategy` is a shared interface in `memory/engine/`. `FakeEmbeddingStrategy`
implements it. `KataribeNanoAppViewModel` accepts `embeddingStrategy: EmbeddingStrategy`
as a constructor param (default: `FakeEmbeddingStrategy`). The memory extraction engine
is also injectable (`memoryExtractionEngine: MemoryExtractionEngine`) for test isolation.

`storeMemories()` is wrapped in `try/catch(Exception)`. If extraction or upsert throws,
the memory write is skipped silently; the completed turn, narration, and snapshot save
are unaffected. Memory write failure is non-fatal.

`InMemoryVectorStore` uses a plain `MutableMap`. Thread-safe for the current
single-coroutine ViewModel write path. Requires a `Mutex` if concurrent write paths
are introduced.

`DeterministicRetrievalEngine.MINIMUM_SCORE` was `0.1f` under keyword-only scoring.
Task 036 raised it to `0.25f` for hybrid scoring — see the Hybrid Retrieval section below.

**Update-vs-insert rule (Task 025A):**

When Task 029 encounters a new event involving an entity already in the vector
store, it must update the existing `MemoryEntry` rather than inserting a
duplicate. Stable entities matched for update include: named NPCs, named
locations, quest/thread IDs, named factions, and plot-relevant named objects.
A new entry is inserted only for wholly new entities, distinct occurrences that
should remain separate, or major irreversible state transitions where the old
and new state both carry narrative weight.

MVP deduplication uses: explicit source IDs → normalized entity name →
category + name. Text similarity matching is deferred to a later task.

For the full extraction rules and update-vs-insert guidance, see:
`internal-docs/architecture/context-management.md`

## Memory Contract Details (Task 020 / Task 020A)

### MemoryEntry

`MemoryEntry.timestamp` is `Long?`. Null means unknown or unset. A value of `0L`
is a valid timestamp (Unix epoch) and is explicitly distinct from null. This
avoids silently ordering entries by recency when no timestamp was captured.

`MemoryEntry.importance` is a `Float` in the range `[0.0, 1.0]`. Values outside
this range are rejected at construction time via `require(...)`. Higher values
indicate entries that should be preferred when competing for limited prompt space.

`MemoryEntry.tags` are plain strings. Tag filtering in `MemoryQuery` uses OR
semantics: an entry matches a query if it contains at least one of the query's
listed tags. An empty tag list in the query means no tag filter is applied.

### VectorStore and EmbeddingVector

`VectorStore` owns raw vector persistence and similarity search. It accepts
`VectorStoreItem` pairs (a `MemoryEntry` plus a pre-computed `EmbeddingVector`).
The store does not generate embeddings; a future `EmbeddingService` will bridge
raw entry text to `EmbeddingVector` values before calling `VectorStore.upsert`.

### RetrievalEngine role in MVP (Task 028)

Task 028 wires `RetrievalEngine` into `NarrationOrchestrator` as a constructor
dependency. The default implementation is `NoOpRetrievalEngine`, which always
returns an empty list. This keeps the retrieval pipeline end-to-end connected
without requiring a vector store or embedding service during the MVP phase.

The retrieval call is non-blocking and failure-safe: if `retrieve()` throws or
returns empty, narration proceeds with `retrievedLore = emptyList()`. Retrieval
is treated as optional enrichment, not a hard dependency.

Real semantic retrieval (embeddings, vector similarity search) is deferred to
Task 029+. The pipeline shape is already established — only the scoring
algorithm and store backend need to be added.

### RetrievalEngine vs VectorStore

`VectorStore` is the low-level persistence and search contract.
`RetrievalEngine` is the higher-level read API used by prompt and context
assembly. It may wrap a `VectorStore` and apply additional filtering, re-ranking,
importance weighting, or result-count caps on top of raw similarity results.
Prompt assembly and the narration orchestrator depend only on `RetrievalEngine`,
never directly on `VectorStore`.

## Memory Quality Validation Phase (Task 033)

Before implementing real embeddings or persistent vector storage, the quality of what
is stored and retrieved must be understood systematically. Task 033 establishes a
validation framework and documents the baseline behavior of the deterministic pipeline.

**What was validated (see `MemoryQualityValidationTest.kt`):**

- NPC continuity: memory from turn 1 is retrievable and injected into the prompt on turn 2.
- Object/place discovery: inspected targets store WORLD_LORE entries retrievable by keyword.
- Combat continuity: attack outcomes (both success and failure) are stored and retrievable.
- Noise rejection: SNEAK and targetless CUSTOM actions produce no entries.
- Update vs. duplicate: same entity name → same ID → upsert replaces, not duplicates.
- Irrelevant retrieval rejection: unrelated queries do not surface unrelated lore.
- Content quality: conciseness (≤200 chars), no dice notation, no transcript echo, correct
  category, valid importance range, meaningful tags, sourceSceneId propagated.
- Keyword limitation: synonym queries ("witch") do not retrieve verbatim entries ("Seraphine").

**Why real vector persistence is deferred until quality is validated:**
Introducing a file-backed or platform-native store before the extraction and retrieval
quality is understood risks hardening a poor-quality data model. The `InMemoryVectorStore`
provides a clean reset per process, making it easy to iterate on the extraction rules and
the entry schema without legacy data complications. Once quality is verified, persistence
can be added without changes to the extraction or retrieval logic.

**Storage contract requirements for future vector persistence (Task 034):**
The file-backed store must persist:
- `MemoryEntry` (id, content, tags, category, importance, sourceSceneId, timestamp)
- `EmbeddingVector` (values: List<Float>) — even if placeholder while FakeEmbeddingStrategy
  is in use, so the schema is ready when real embeddings arrive
- `VectorStoreItem` metadata (entry + embedding as a unit)
- Update/overwrite behavior keyed by `MemoryEntry.id` (upsert semantics)

The storage format must support replacing `EmbeddingVector` values in-place when the
embedding strategy is upgraded from `FakeEmbeddingStrategy` to a real on-device model
without requiring a full data migration of `MemoryEntry` content.

**Full validation checklist and known limitations:**
See `internal-docs/testing/memory-quality-validation.md`.

## File-Backed Vector Store (Task 034 complete, wired in Task 038)

`FileBackedVectorStore` is the production `VectorStore` implementation as of Task 038.
`KataribeNanoAppViewModel` uses it by default, backed by `PlatformVectorStorePersistence`.
`FileBackedVectorStore` implements `VectorStore` with the same keyword-based and hybrid
scoring logic as `InMemoryVectorStore`.

### Serialization

`kotlinx.serialization` is used for JSON persistence. All four memory model types
are annotated with `@Serializable`: `MemoryCategory`, `EmbeddingVector`, `MemoryEntry`,
`VectorStoreItem`.

The serialized schema is:

```json
{ "version": 1, "items": [ ...VectorStoreItem... ] }
```

`VectorStoreSnapshot` is a file-private class inside `FileBackedVectorStore`. It is
not part of the public API. The `version` field enables future migrations.

### VectorStorePersistence abstraction

`VectorStorePersistence` is a shared interface with three suspend operations:
- `read(): String?` — returns the raw JSON string, or null if nothing is stored
- `write(content: String)` — writes the raw JSON string
- `delete()` — removes all persisted data

`InMemoryFilePersistence` implements this interface using a `String?` variable for
test isolation. A platform file-backed implementation will be wired in a future task.

### Lazy loading

`FileBackedVectorStore` loads from persistence on the first operation that requires
the data (`ensureLoaded()`). Malformed or missing JSON results in an empty in-memory
store — no crash, no data loss.

**Corrupt snapshot behavior:** If any single `MemoryEntry` in the snapshot fails
validation during deserialization (for example, an `importance` value outside
`0.0..1.0`), the entire snapshot is discarded and the store initializes empty.
Entry-level quarantine is not implemented. One invalid record causes total snapshot
loss for that session.

**Multi-instance stale cache:** Two `FileBackedVectorStore` instances sharing the
same `VectorStorePersistence` do not observe each other's writes after initialization.
Each instance keeps an independent in-memory cache loaded at first access. Use one
store instance per owner.

**`read()` contract:** `VectorStorePersistence.read()` must return `null` for the
missing-content case (first run, after delete). Platform adapters must not return `""`
for absent files — an empty string is treated as malformed JSON and results in a silent
empty-store initialization.

### Upsert semantics

Writes are keyed by `MemoryEntry.id`. Upserting the same ID replaces the prior entry
and its embedding. This matches `InMemoryVectorStore` behavior. Retrieval parity between
both stores is verified by `FileBackedVectorStoreTest` scenario G.

### Embedding strategy and upsert flow (Task 035)

The serialized snapshot schema (Task 035) is:

```json
{ "version": 1, "items": [...], "embeddingDimensions": 64 }
```

`embeddingDimensions` records the dimension count of the embedding strategy that wrote
the snapshot. On load, if the stored value differs from `expectedEmbeddingDimensions`
(both non-null), the snapshot is discarded and the store initializes empty. `null`
in either field means "unknown" and is treated as compatible (backward compat).

This is a deliberate re-index boundary. No automatic migration or re-embedding is
performed. The caller must re-populate the store after upgrading the embedding strategy.

### ViewModel integration

`KataribeNanoAppViewModel` continues to accept `vectorStore: VectorStore` as a constructor
parameter with `InMemoryVectorStore()` as the default. Callers (Android app, iOS app) can
substitute `FileBackedVectorStore(persistence, expectedEmbeddingDimensions = DeterministicEmbeddingStrategy.DIMENSIONS)`
when wiring platform-level persistence in a future task.

## Embedding Strategy (Task 035 complete)

### DeterministicEmbeddingStrategy

`DeterministicEmbeddingStrategy` is the production default embedding strategy,
replacing `FakeEmbeddingStrategy` as the ViewModel default in Task 035.

**Algorithm:**
1. Tokenize input (lowercase, min-length 3, stopwords removed — same rules as retrieval).
2. For each token, compute a per-dimension float contribution via integer hashing.
3. Sum all token contributions into a 64-dimensional accumulator.
4. L2-normalize to unit magnitude.

Texts sharing tokens produce vectors with partial alignment. Their cosine similarity is
higher than unrelated texts. This prepares the pipeline for Task 036 semantic retrieval.

**This is NOT semantic search.** "Seraphine" and "the witch" remain unrelated vectors.
Synonym resolution requires real on-device embeddings, deferred to Task 036+.

**Dimension:** 64. Accessible as `DeterministicEmbeddingStrategy.DIMENSIONS`.

**Why FakeEmbeddingStrategy still exists:** Test injection. Tests that need a
predictable, non-normalizing, 16-dimensional placeholder still use it. It must not
be removed without updating all injection sites.

### Embedding dimension compatibility

When wiring `FileBackedVectorStore` for a platform, pass
`expectedEmbeddingDimensions = DeterministicEmbeddingStrategy.DIMENSIONS` so that
dimension mismatches (e.g., from a prior session using fake embeddings) are detected
at load time and the store is safely re-initialized rather than serving vectors of
the wrong shape to future cosine similarity search.

### Token deduplication and term frequency

`DeterministicEmbeddingStrategy` tokenizes via `MemoryTokenizer.tokenize()`, which
returns a `Set<String>`. Duplicate tokens are deduplicated — "Seraphine Seraphine"
produces an identical vector to "Seraphine". Term frequency does not increase
embedding weight. Token order is also irrelevant (bag-of-words). This is intentional
for deterministic MVP behavior and ensures vector stability across paraphrased inputs.

**Forward compatibility:** Changing the tokenization rules (stopwords, minimum length,
Set vs Bag) will produce different vector values for the same text, invalidating
persisted `FileBackedVectorStore` snapshots even when the dimension count is unchanged.
Any such change requires a strategy version bump or a store invalidation step.

## Shared Tokenizer (Task 035A complete)

`MemoryTokenizer` (`memory/engine/MemoryTokenizer.kt`) is the single source of truth
for tokenization across the retrieval and embedding pipeline. All tokenization in
`InMemoryVectorStore`, `FileBackedVectorStore`, and `DeterministicEmbeddingStrategy`
delegates to `MemoryTokenizer.tokenize()`. This eliminates the risk of STOPWORDS
divergence between components.

**Rules (canonical):**
- Lowercase the input.
- Split on runs of non-alphanumeric characters.
- Drop tokens shorter than 3 characters.
- Remove stopwords (36 English function words).
- Return `Set<String>` — duplicates deduplicated, order-independent.

Task 036 (semantic retrieval) must not introduce independent tokenization. Any query
tokenization during cosine similarity lookup must also use `MemoryTokenizer.tokenize()`
to ensure scoring vocabulary matches embedding vocabulary.

## Hybrid Retrieval (Task 036 complete)

`DeterministicRetrievalEngine` now applies a hybrid scoring formula combining cosine
similarity (weight 0.7) and keyword overlap (weight 0.3).

### CosineSimilarity

`CosineSimilarity` is an `internal object` in `memory/engine/CosineSimilarity.kt`.

```
CosineSimilarity.compute(left, right): Float
```

- Returns `0f` for dimension mismatch, zero vectors, NaN inputs, or Infinity inputs.
- Result is clamped to `[-1f, 1f]`.
- Negative cosine is allowed (opposite vectors produce `-1f`).

### Query embedding flow

1. `DeterministicRetrievalEngine.retrieve(query)` computes a 64-dim query embedding
   once via the injected `EmbeddingStrategy`.
2. The embedding is copied into `MemoryQuery.queryEmbedding` (a new nullable field,
   default `null`).
3. Both `InMemoryVectorStore` and `FileBackedVectorStore` check for a non-null
   `queryEmbedding` and apply the hybrid formula; `null` falls back to keyword-only.

### Hybrid formula

```
finalScore = (semScore × 0.7) + (kwScore × 0.3)
```

- `semScore = CosineSimilarity.compute(queryEmbedding, itemEmbedding).coerceAtLeast(0f)`
- `kwScore` = importance-weighted token overlap (unchanged from pre-036).

### MINIMUM_SCORE recalibration

`DeterministicRetrievalEngine.MINIMUM_SCORE` raised from `0.1f` to `0.25f`.

Effective thresholds:
- Semantic-only path (no keyword overlap): cosine ≥ 0.36 (since 0.7 × 0.36 ≈ 0.25).
- Keyword-only path (dimension mismatch → semantic = 0): `0.3 × kwScore ≥ 0.25`
  → kwScore ≥ 0.833 → ~2 token overlaps at importance ≥ 0.5.

### Backward compatibility

Items stored with 16-dim `FakeEmbeddingStrategy` embeddings produce a dimension mismatch
against the 64-dim query embedding. `CosineSimilarity` returns `0f` for dimension
mismatch, so the formula degrades gracefully to `0.3 × kwScore`. This preserves
existing test behavior without changes to test helper embeddings.

## Platform Vector Store Persistence (Task 038 complete)

### Goal

Replace `InMemoryVectorStore()` (process-scoped, lost on app relaunch) with
`FileBackedVectorStore(PlatformVectorStorePersistence(), DeterministicEmbeddingStrategy.DIMENSIONS)`
as the production default in `KataribeNanoAppViewModel`. Memories now survive app restarts.

### Architecture

```
KataribeNanoAppViewModel
    → FileBackedVectorStore(
          persistence = PlatformVectorStorePersistence(),
          expectedEmbeddingDimensions = DeterministicEmbeddingStrategy.DIMENSIONS (64)
      )
```

`PlatformVectorStorePersistence` is a KMP `expect class` with platform actuals:

- **Android** (`androidMain`): writes to `context.filesDir/kataribe_vector_store.json`.
  Requires `PlatformVectorStorePersistence.init(context)` to be called from
  `MainActivity.onCreate` before `setContent {}`. If not initialized, all operations
  are safe no-ops (read returns null, write/delete do nothing — no crash).

- **iOS** (`iosMain`): writes to `NSApplicationSupportDirectory/kataribe_vector_store.json`.
  Self-contained — `NSFileManager.defaultManager` is always available without explicit
  initialization. All file I/O is wrapped in try/catch for fail-safe behavior.

### Storage locations

| Platform | Path |
|---|---|
| Android | `context.filesDir/kataribe_vector_store.json` — internal app storage, never user-visible, never external |
| iOS | `NSApplicationSupportDirectory/kataribe_vector_store.json` — sandboxed Application Support, never iCloud-synced by default |

### Why not ObjectBox / sqlite-vec / Room / SQLDelight

The extraction and retrieval quality is validated and the data model is stable (Task 033).
The dataset size at MVP is small (< few hundred memories per session). A JSON file with
linear scan retrieval is:
- Zero additional dependencies
- No migration surface
- Trivially inspectable for debugging
- Already tested through `FileBackedVectorStore` and `VectorStorePersistence` contracts
- Replaceable without changing the `VectorStore` or `RetrievalEngine` interface

ANN indexes (HNSW, IVF) and embedded DBs (ObjectBox, sqlite-vec) add significant
complexity and binary size for a dataset that doesn't need them. They are deferred until
the MVP proves the game loop is worth optimizing.

### Limitations (intentional MVP scope)

- **Linear scan**: every search reads all entries from the in-memory cache. No index.
  Acceptable for < few thousand entries; revisit if the store grows larger.
- **JSON snapshot**: the entire store is written as one JSON file on every upsert.
  No delta writes, no write-ahead log. Acceptable for infrequent writes (once per turn).
- **No ANN**: retrieval is exact hybrid scoring, not approximate nearest-neighbor.
- **No multi-process synchronization**: one store instance per process. Two instances
  sharing the same file produce stale reads after initialization (documented in Task 034).
- **Corrupt snapshot = empty store**: if any single `MemoryEntry` fails validation on
  load, the entire snapshot is discarded. Entry-level quarantine is not implemented.

### Bootstrap initialization

**Android:** `MainActivity.onCreate` calls `PlatformVectorStorePersistence.init(this)`
before `setContent {}` and before `DebugBuild.init(...)`. The Android actual stores
`context.filesDir` as a `File` reference (safe — no Context memory leak).

**iOS:** No explicit initialization. `MainViewController` already calls `DebugBuild.init(debugEnabled)`;
no persistence init call is needed for iOS.

### Embedding dimension guard

`FileBackedVectorStore` is constructed with `expectedEmbeddingDimensions = 64`
(= `DeterministicEmbeddingStrategy.DIMENSIONS`). If a snapshot was written by a prior
session using `FakeEmbeddingStrategy` (16-dim), the dimension mismatch is detected at
load and the snapshot is silently discarded — the store starts empty for that session.
No automatic re-embedding is performed. This is the intended behavior when the embedding
strategy changes.

### Known test coverage gap — iOS write path

The iOS `PlatformVectorStorePersistence` NSData write path has no automated test
coverage. There is no `iosSimulatorArm64` Kotlin/Native test target configured in
the project, so a round-trip test (write → read → verify content) cannot be run
in CI. Current validation relies on `compileKotlinIosArm64` compilation success
and code review only.

`PlatformVectorStorePersistenceTest` (in `commonTest`) exercises the fail-safe
behavior of the iOS actual (write + delete + read = null, no crash), but this test
runs on `androidHostTest` — not on the iOS Kotlin/Native runtime. The test does not
verify that `NSData.dataWithBytes` actually produces readable output on iOS.

Future improvement: configure a `nativeTest` or `iosSimulatorArm64` Kotlin/Native
test target and add a `PlatformVectorStorePersistence` round-trip test there.

### Snapshot format (unchanged from Task 034/035)

```json
{ "version": 1, "items": [...VectorStoreItem...], "embeddingDimensions": 64 }
```

Pre-existing snapshots with `embeddingDimensions: null` are compatible (treated as
"unknown" → no mismatch detected → items loaded normally).
