# Memory increment 2: recall the right authored fact

The Vault Antechamber's Whispering custodian can reveal a second fact:
a brass key opens the sealed obsidian gate. This is based on the
[authored vault scenario](../../testing/cross-platform-tuning-notes.md#scenario-manifest-prepared-for-a),
not a claim extracted from narration. A successful Talk with the
custodian that mentions “brass key” reveals the gate fact. Other
successful Talk turns keep the existing floor warning behavior.

Acceptance cases:

- Only the authored scene and NPC can teach the new fact, and only on
  a successful Talk on the exact topic. It has its own durable entry ID.
- After learning both facts and reopening the saved game, the current
  retriever ranks the requested fact ahead of the other one for the
  two regression queries. An unrelated lantern query retrieves neither.
- Existing save files and retrieval scoring are unchanged. This does
  not add a key to inventory, open the gate, or introduce semantic search.

## Validation and limitations

Android debug build and 459 host tests passed. The existing lint
suppression coordinates moved with the source; no finding was added or
newly suppressed. The two independently persisted authored facts rank
first among authored facts for their respective queries after reopening.

This is a regression fixture, not a product acceptance result. Validate
authored facts across multiple scenes and restarts, measure retrieval
misses and false positives, and test that new games or profiles cannot
recall another game's facts. Confirm that narrator inventions never
become canon and measure prompt size and latency in longer sessions on
physical devices before considering a semantic model.
