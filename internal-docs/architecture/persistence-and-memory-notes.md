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

## Architectural Constraint

The system should separate:

- Persisted gameplay state
- Short-lived prompt assembly data
- Future retrieval-backed memory sources

This separation will make it easier to introduce RAG and vector storage later
without rewriting the core deterministic game loop.
