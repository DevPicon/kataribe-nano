# E-MEM-01 — Isolated semantic memory experiment

Authorized branch: `codex/semantic-memory-experiment`. Baseline app revision: `cc4ee81`.
Read [SPEC.md](SPEC.md) for stories, scope and acceptance criteria defined before code, and [RESULTS.md](RESULTS.md) for measured evidence and pending gates.

This directory is a host research harness. It does not change the game's memory implementation, model download, Gradle dependencies or Android/iOS runtime pins. Pure host Python is intentional: it isolates model quality and SQLite behavior before a KMP integration decision. Shared gameplay orchestration remains in `commonMain`; no platform logic has been duplicated into application targets.

## Reproduce on macOS arm64

Tested with Python 3.14.5, Java/Kotlin CLI, SQLite from the Python wheel/environment, Xcode 26.5 SDKs, and the exact packages in `requirements.lock`. This lock pins versions, not wheel hashes, and is not a portable mobile dependency lock. Install into an isolated virtual environment:

```sh
cd experiments/semantic-memory
python3 -m venv work/venv
work/venv/bin/python -m pip install -r requirements.lock
work/venv/bin/python verify_baseline.py --repository ../..
work/venv/bin/python -m unittest discover -v
work/venv/bin/python download_model.py work/model.litertlm
work/venv/bin/python experiment.py --model work/model.litertlm --output work/minimal --content minimal
work/venv/bin/python experiment.py --model work/model.litertlm --output work/rich --content rich
work/venv/bin/python experiment.py --model work/model.litertlm --output work/guide --content rich --recipe litert-guide
work/venv/bin/python scale.py --output work/scale
work/venv/bin/python crash_test.py --output work/crashes.json
work/venv/bin/python native_smoke.py --output work/native
```

Use a fresh output directory per benchmark invocation. Each run writes its corpus, report, compact per-query trace, vector databases and a model/prefix-bound embedding cache. Caches are explicit and uncached warm inference is measured separately; retrieval timings exclude embedding generation. Cache keys cover exact formatted text, model revision/hash, runtime version and prefix recipe. Do not treat desktop measurements as mobile budgets.

Optional native Android compilation, when an NDK is installed:

```sh
work/venv/bin/python native_smoke.py --output work/native-android --ndk /absolute/path/to/ndk
```

The native smoke build vendors checksum-pinned sources only into `work/`, compiles its own single SQLite core with FTS5 and sqlite-vec statically registered, and links C smoke binaries for iOS device and simulator. It does not bind the extension into AndroidX's bundled SQLite, prove iOS signing, or run the result on a phone. NDK mode compiles an arm64 shared core and checks ELF LOAD alignment >=16KB; it is not an APK/AAB integration test.

Setup downloads a 164,626,432-byte text model (Apache 2.0), verified against the pinned SHA-256 before atomic activation. Source downloads for the native test are checksum-verified separately. Normal corpus benchmarks use local model bytes and contain no cloud inference. Model caches, weights and databases are ignored by Git. No game saves are imported or modified.

## Interpretation

- 25 authored NPC scenarios, 975 mechanically generated catalogue distractors, and 25 duplicate records in a foreign campaign: 1,025 total rows. The default is 1,000 main-campaign facts, not 1,000 independent authored situations.
- 180 queries: 150 positive target-entity labels and 30 unanswerable. Calibration has 60 queries; evaluation has 120 (102 positive, 18 unanswerable). Positive entity IDs are disjoint between splits. Shared query templates and synthetic distractors limit independence/generalization.
- `minimal` retains only the current TALK-style fact. Its labels measure **target-entity retrieval**, not answer support: details asked by paraphrases do not exist in these minimal records. `rich` stores authored details and is an upper-bound fixture, not what current gameplay extraction produces.
- The Kotlin baseline port uses actual tokenizer rules, Int32 hashing, Float32 accumulation and the current .7/.3 score. `verify_baseline.py` compiles the actual Kotlin strategy/tokenizer into a temporary CLI and checks the committed golden fixture. The harness applies a campaign filter uniformly; the baseline app's entity-target resolver is not reproduced. Only exact-name queries supply a resolved entity target.
- `hash-current` keeps the current .25 per-result threshold. Other methods select an abstention threshold using calibration only, maximizing Recall@5 with calibration negative FPR <=.05. No evaluation query is used for tuning. The small negative sample forces zero calibration false positives and can overfit badly; raw top-k metrics are reported as well.
- `vec-*` uses sqlite-vec cosine search. `hybrid-*` uses equal-weight RRF over 50 FTS and vector candidates, with vector confidence for query-level abstention. This is one simple policy, not an optimized production retriever. Strong exact names and gameplay knowledge filters may warrant different rules.
- Prefix recipes `model-card` and `litert-guide` deliberately compare the two official documentation recipes. This is not full-precision conversion parity validation. Exact-vector ranking is checked against normalized dot products. Dimensions are truncated from real 768d outputs and re-normalized.
- No-input-fact scenarios are essential. High Recall@5 while always returning something is not sufficient. MRR and nDCG use a single binary relevant entity per positive query; more nuanced gameplay judgments require multi-relevance labels and human review.
- `scale.py` uses seeded random normalized vectors for load only. It measures exact vector query latency/database size, excludes embedding inference and does not establish relevance at 10k/50k facts. The Python hash port's latency is not Kotlin app performance.
- Crash tests use `os._exit` around transaction boundaries, reopen the DB, check source/FTS/vector IDs and integrity, and restore a SQLite online backup. They do not cover hardware power failure, migration/publication interruption, mobile lifecycle or a backup deletion-retention policy.

## Pending integration gates

Before app integration: choose a fact/event/alias contract; demonstrate real extraction quality; implement cancellable suspend embeddings with query/document distinction; establish model/narrator memory scheduling; select one SQLite owner and prove extension registration in its connections; import JSON without data loss; profile-version/reindex/cancellation and campaign/knowledge filters; measure physical Android/iOS quality, latency, memory, thermal behavior, deletion and recovery. The Task 051 safety gates remain open unless separately verified.
