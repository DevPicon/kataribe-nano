# Memory 09 — On-device semantic memory integration

Date: 2026-11-26 (America/Santiago). Base: c5e6cec.
User authorization: complete the semantic-memory objective with progressive commits; evaluate api/impl/test/mocks module boundaries.
Status: delivered within the declared integration scope; see [validation and limits](memory-09-validation.md). Stories and acceptance were recorded before implementation.

## Stories, scope and acceptance

| Story | Definition and scope | Acceptance tests |
| --- | --- | --- |
| M9-1 | As a player, recall a learned fact using a paraphrase in EN/ES/PT-BR, scoped to the current campaign. Evaluate actual authored game facts, not invented richer substitutes. | Versioned calibration/evaluation queries; positives and unrelated/unlearned/foreign-game negatives; compare existing hash retrieval with real model vectors; preserve deterministic confirmed-clue delivery. Report limitations of small samples. |
| M9-2 | As a maintainer, depend on memory contracts without native libraries or test doubles. | KMP memory api module with pure contracts/models; impl contains concrete generic algorithms; mocks is test-only; tests stay in source sets, shared contract fixtures only when consumed by multiple implementations. Android/iOS builds and existing suite retain behavior after extraction. |
| M9-3 | As a player, compute query/document vectors locally without freezing interaction or treating hash vectors as semantic. | Suspend contract, explicit profile/model/hash/prefix/dimensions, finite normalized 256d vectors; bounded input; off-main inference and serialized lifecycle; cancellation propagates; missing/corrupt model has an explicit safe legacy fallback. |
| M9-4 | As a player, persist and query learned memories using SQLite with sqlite-vec without crossing campaign boundaries. | One native SQLite owner; bound inputs; vec extension registration in every connection; transactions cover source/index writes and deletion; filters before top-k; reopen/deletion/rollback/profile compatibility and 16KB Android packaging tests. |
| M9-5 | As a returning player, keep old memories when enabling the new backend. | Non-destructive JSON import, preserve source facts and scopes, build/publish index only after complete verification, retry interrupted migration without duplicates; never delete legacy source on failure. Profile changes cannot silently compare incompatible vectors. |
| M9-6 | As a mobile player, use semantic recall with the local narrator offline. | Integrate app composition on Android and iOS; checksummed asset acquisition; real physical Android inference, restart, recall/negatives and coexistence measurements; iOS compile/link and execution where available, explicitly separate mocks/simulator/physical evidence. |

## Delivery stages

1. Commit stories and acceptance; preserve the existing checkout.
2. Extract proven module boundaries and run baseline regression.
3. Add semantic contracts/policy and real-game quality corpus.
4. Bind real embedding runtime and SQLite/vec with migration.
5. Integrate and validate real offline mobile behavior.
6. Commit evidence, review findings and remaining gates.

No cloud chapters, additional playable routes, whole-project modular rewrite or replacement of deterministic rules.
No blanket test module: module tests belong with implementations; mocks/test utilities have explicit test consumers.
The current game/narrator behavior and saved campaign IDs must remain compatible.
Runtime upgrades required for EmbeddingGemma must be pinned, isolated in adapters and regression-tested for existing Gemma narration.
Missing device access is a validation limitation, not proof of parity or grounds to mark the objective completed.
Task 051 is not automatically closed by this work.

Build compatibility gate (M9-2/M9-4): retain the existing Ubuntu Android/host-test CI and macOS iOS build paths. Native tooling must resolve the configured SDK/NDK, not assume the developer machine layout.
