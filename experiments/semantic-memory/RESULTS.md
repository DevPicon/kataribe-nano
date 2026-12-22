# E-MEM-01 — Results, 2026-11-17

**Decision: continue with the text-only embedder as a candidate; do not integrate it into gameplay yet.** Improve the fact/event contract first. SQLite+sqlite-vec exact search is a viable host candidate and the C core links for iOS, but mobile integration remains unproven. This experiment does not close Task 051 or establish production readiness.

## What ran

- Real EmbeddingGemma 2 text-only 270M bundle, revision `9be6e8b90982095dc05c2bd162e4b954ee4dbac7`, SHA-256 `2d079ee2f6f066b1f368e8d7c819f55214eaef1d0513b312321901f30ab286fb`, 164,626,432 bytes. Apache 2.0. LiteRT-LM Python/API 0.19.2, CPU on macOS arm64; app runtime pins unchanged.
- Real sqlite-vec 0.1.9 and FTS5 in Python SQLite 3.53.1. Independent static-core native smoke uses checksum-pinned SQLite 3.54.1 and sqlite-vec 0.1.9. No ANN.
- 25 authored NPC situations, 975 generated distractors, 25 foreign-campaign duplicates. 180 queries in EN/ES/PT-BR: 60 calibration, 120 evaluation (102 positive, 18 negative). Entity IDs are disjoint across calibration/evaluation; language/template reuse and easy distractors limit generalization.
- Baseline hash port checked against actual Kotlin source through five golden vectors. Current score/threshold preserved, with a campaign filter applied consistently across methods. The target resolver is not reproduced.
- Final reports share the committed runner SHA-256. Final quality reruns use explicitly reported embedding caches from the real model runs. Thirty fresh model calls measure warm inference separately. Embedding generation timing for cached runs is intentionally empty; it is not zero-cost inference.

## Quality on held-out synthetic queries

Numbers below use calibration-selected abstention thresholds except `hash-current` (.25). Recall labels one relevant entity ID per positive query. In the **minimal corpus**, this measures entity linkage only: the paraphrased details were never stored, so recovering that entity does not answer the question. The rich corpus is authored upper-bound data, not current extraction output.

| Corpus / recipe | Method | Recall@5 | MRR@5 | nDCG@5 | Negative FPR |
| --- | --- | ---: | ---: | ---: | ---: |
| minimal | hash-current | 65.7% | 0.560 | 0.583 | 100.0% |
| minimal | fts5 | 50.0% | 0.500 | 0.500 | 16.7% |
| minimal | vec-256 | 51.0% | 0.502 | 0.504 | 5.6% |
| minimal | vec-768 | 51.0% | 0.505 | 0.506 | 22.2% |
| minimal | hybrid-256 | 50.0% | 0.500 | 0.500 | 5.6% |
| rich | hash-current | 37.3% | 0.245 | 0.278 | 100.0% |
| rich | fts5 | 2.0% | 0.015 | 0.016 | 0.0% |
| rich | vec-256 | 98.0% | 0.966 | 0.970 | 0.0% |
| rich | vec-768 | 98.0% | 0.975 | 0.977 | 5.6% |
| rich | hybrid-256 | 95.1% | 0.869 | 0.889 | 0.0% |
| guide | hash-current | 37.3% | 0.245 | 0.278 | 100.0% |
| guide | fts5 | 2.0% | 0.015 | 0.016 | 0.0% |
| guide | vec-256 | 91.2% | 0.902 | 0.905 | 0.0% |
| guide | vec-768 | 100.0% | 0.985 | 0.989 | 16.7% |
| guide | hybrid-256 | 88.2% | 0.794 | 0.816 | 0.0% |

The main observations:

1. With rich facts and model-card prefixes, 256d vector search reaches 100/102 positives and 0/18 false positives. Per-language Recall@5 is 100% EN, 97.1% ES, 97.1% PT-BR. Paraphrase Recall@5 is 100%, versus 15.7% for the current hash baseline on the same rich corpus.
2. With current TALK-style minimal facts, embeddings cannot recover absent details. A better retrieval algorithm is not a substitute for a factual event/alias contract. Do not describe this result as richer memory already working in Kataribe.
3. Equal-weight RRF hybrid is worse than vector-only on this fixture. This does not establish that hybrid retrieval is undesirable; it rejects assuming that this simple fusion automatically helps.
4. FTS5 without abstention has 58.8% rich-corpus Recall@5. The calibrated threshold reduces this to 2.0% to avoid unrelated matches. This shows a weak global abstention policy on this tiny fixture, not a general indictment of FTS5.
5. Prefix choice matters: the alternative LiteRT guide recipe yields 91.2% Recall@5 at 256d with zero observed negative false positives. Both recipes were predetermined; thresholds were calibrated independently, without tuning on evaluation. Comparing their evaluation results is exploratory and requires a fresh corpus for confirmation. This does not prove full-precision conversion parity or resolve upstream documentation authoritatively.
6. Zero errors in only 18 negative queries cannot establish a population FPR <=5% (one-sided 95% upper bound is approximately 15.3%). More human-labelled negatives and real gameplay queries are required.

## Host resources and exact-search scale

- minimal: engine construction 525 ms; warm query embedding p95 94.1 ms (30 fresh calls); whole-process peak RSS 530.5 MiB. Peak RSS includes the harness, caches, SQLite and runtime and is **not incremental model RAM**. Engine construction is not full first-result cold latency.
- rich: engine construction 435 ms; warm query embedding p95 84.0 ms (30 fresh calls); whole-process peak RSS 605.0 MiB. Peak RSS includes the harness, caches, SQLite and runtime and is **not incremental model RAM**. Engine construction is not full first-result cold latency.
- guide: engine construction 409 ms; warm query embedding p95 92.3 ms (30 fresh calls); whole-process peak RSS 608.5 MiB. Peak RSS includes the harness, caches, SQLite and runtime and is **not incremental model RAM**. Engine construction is not full first-result cold latency.

Vector timings exclude model inference. Python hash-loop timing is not Kotlin app timing. Final 1k quality runs report each method’s own host retrieval timings; the following isolated load probe uses seeded random vectors, not 10k/50k real semantic memories.

| Main records | Dimensions | Query p95, ms | DB size, MiB |
| ---: | ---: | ---: | ---: |
| 1000 | 256 | 0.45 | 1.30 |
| 1000 | 768 | 1.75 | 3.30 |
| 10000 | 256 | 5.45 | 12.36 |
| 10000 | 768 | 19.68 | 32.38 |
| 50000 | 256 | 26.33 | 60.85 |
| 50000 | 768 | 85.33 | 158.98 |

No desktop result passes a physical-mobile latency, memory, battery or thermal gate. These measurements justify testing exact search before adopting ANN; they do not promise the same device performance or semantic quality at scale. Random-vector load results and the first model passes overlapped some host work; treat load timings as exploratory, not controlled benchmarks.

## Verification and recovery

- PASS: five automated test cases covering corpus/split reproducibility, Kotlin baseline golden parity, metric formulas/abstention, normalization/prefix recipes, transaction rollback/reopen, campaign filtering before top-k, same-dimension profile rejection, stale publication rejection and source/FTS/vector deletion.
- PASS: 100 abrupt child-process exits distributed before commit, after commit and after delete; all source/FTS/vector IDs consistent after reopen, SQLite integrity checks passed. 100 online backup snapshots restored with searchable indexes.
- PASS: real model finite unit 768d vectors, truncation/renormalization and sqlite-vec cosine agreement with normalized dot products (tolerance 1e-4).
- PASS: own single SQLite C core executed FTS5 and vec0 on Mac through static extension registration; compiled and linked for iOS arm64 device and simulator with Xcode 26.5 SDKs. Not run on either iOS target and not bound to a KMP driver.
- PASS: Python unit tests, compileall, Ruff 0.14.8 format and F-rule checks, and existing Android `./gradlew :androidApp:assembleDebug` (BUILD SUCCESSFUL; 57 tasks, 56 up-to-date).
- NOT RUN: Android extension compilation/16KB alignment because an NDK was not installed/supplied; `adb devices -l` had no connected device. iOS physical execution was unavailable (CoreDevice service error). No model/narrator coexistence or mobile lifecycle validation.

Crash tests cover the experimental SQLite path, not current game saves, JSON import, index-generation switching, hardware power failure, mobile process lifecycle or backup deletion retention. Those tests remain prerequisites to migration. The experiment preserves and never touches game save data.

## Next concrete scope

Define event IDs, campaign/knowledge scope, entity aliases, immutable event history versus current state, and the provenance of narrator-generated facts. Then collect a player-reviewed corpus from actual extraction, including richer factual events rather than unrestricted narration. Only after this should a KMP spike expose cancellable query/document embeddings and one native SQLite owner, with real Android/iOS registration, pinned profile migration, deletion, model scheduling and physical-device measurement. Do not upgrade the app's native runtime as part of interpreting these host results.

The 256d text model is the leading experimental candidate. Its observed quality passes the numeric synthetic quality targets; all production/mobile gates remain open. No generated corpus, benchmark database, model weights or machine-specific native binary is added to the app.
