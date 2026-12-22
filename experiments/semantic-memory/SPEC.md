# Semantic memory experiment (2026-11-17)

Status: authorized isolated experiment on `codex/semantic-memory-experiment`. This is not a gameplay integration or a closure of Task 051. Application sources, Gradle dependencies and native runtime pins stay unchanged.

## User stories defined before implementation

| ID | Definition | Scope | Acceptance cases |
| --- | --- | --- | --- |
| E1 | As a player, I want memories found by meaning across EN/ES/PT-BR so narration can recall confirmed facts. | Offline retrieval benchmark; current hash baseline, FTS5, EmbeddingGemma 2 exact and hybrid; 256/768 dimensions. | Exact names, paraphrases, cross-language, negation, same-scene distractors, known/unknown aliases, unanswerable queries; Recall@5, nDCG@5, MRR and false positives by split/language. |
| E2 | As a player, I want campaign memories isolated and recoverable. | SQLite facts, FTS5, vec0, profile metadata, transactional writes and deletion in an isolated database. | Campaign filters applied before candidate limit; rollback/reopen; delete; stale index job; incompatible profile rejected; source facts preserved. |
| E3 | As a developer, I want reproducible evidence before changing the app. | Fixed synthetic corpus and queries, revision/checksum, package pins, measured latency/storage, explicit device gates. | Repeatable corpus hash; no train/evaluation leakage in tuning; no network during benchmark after setup; baseline parity fixtures; report missing mobile measurements. |

## Boundaries and prerequisites

The current extraction only stores minimal events; synthetic richer facts are a separate upper-bound corpus and cannot be represented as current gameplay output. Hash baseline must follow current Kotlin tokenizer, Int32 hashing and Float32 arithmetic; check golden values against Kotlin. The corpus is a curated synthetic development fixture, not evidence of player usefulness. No alias inference without stored evidence. No production-ready claim.

## Proposed gates (not measured outcomes)

- Evaluation Recall@5 >= .85 overall, >= .80 per language; >= .10 absolute improvement on paraphrase/cross-language over current hash baseline; exact-name regression <= .02.
- Unanswerable false-positive rate <= .05; no foreign-campaign result.
- At 10k short facts, hot end-to-end p95 <= 300ms and cold availability <= 2s on identified physical mobile devices; recovery memory overhead <= 350 MiB; database <= 100 MiB excluding model.
- Crash/interruption matrix: preserve committed facts; never expose mixed profiles or resurrect deleted records. Host rollback tests alone do not establish physical crash durability.

Thresholds selected only on calibration queries, frozen before evaluation. An always-top-k retriever must report its unanswerable failures; do not hide them by excluding negative queries. Report corpus completeness and counts. Mobile build, packaging, memory, thermal, battery, lifecycle and coexistence with Gemma narrator remain independent gates until executed.

## Planned experiment stages

1. Host corpus/metric harness and exact Kotlin-compatible hash baseline.
2. Real SQLite FTS5/sqlite-vec and real pinned EmbeddingGemma 2 text bundle; verify finite normalized embeddings, sqlite distance agreement, revision and hash. Compare documented prefix recipes without calling one canonical until verified.
3. Native Android/iOS packaging and physical-device matrix after host findings. No automatic app runtime upgrade.

Sources checked: https://ai.google.dev/gemma/docs/embeddinggemma/model_card_2 ; https://developers.google.com/edge/litert-lm/embedding_models ; https://github.com/asg017/sqlite-vec/releases . Exact package availability is checked from PyPI at execution time; runtime distribution may be newer than the documentation inspected during research.
