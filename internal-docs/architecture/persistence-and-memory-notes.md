# Persistence And Memory Notes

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

### RetrievalEngine vs VectorStore

`VectorStore` is the low-level persistence and search contract.
`RetrievalEngine` is the higher-level read API used by prompt and context
assembly. It may wrap a `VectorStore` and apply additional filtering, re-ranking,
importance weighting, or result-count caps on top of raw similarity results.
Prompt assembly and the narration orchestrator depend only on `RetrievalEngine`,
never directly on `VectorStore`.
