# Task 051 — Model interaction and retrieval architecture audit

**Date:** 2026-08-10  
**Reviewer posture:** independent KMP architecture review; analysis first, no production redesign performed.  
**Evidence boundary:** static source review, common/Android host tests, and the recorded Task 041 device blockers. A real Gemma session was not available in this environment: Android had no local model file and iOS physical-device/CoreDevice execution was unavailable.

## Current pipeline (as implemented)

```text
authoritative game resolution
  -> bounded prompt sections (rules, character, scene, recap, lore, action, dice result)
  -> one-shot LiteRT-LM conversation per turn
  -> narration output
  -> rule-based memory extraction
  -> deterministic 64-d hash vector
  -> file-backed JSON store
  -> next-turn hybrid score (hash cosine 0.7 + token overlap 0.3)
```

The boundary is conceptually sound for an offline MVP: the engine owns dice and state, while the model only verbalizes a resolved result. The vector pipeline is currently a deterministic lexical baseline, not a semantic vector database. That distinction is important for product claims and for deciding whether a model migration is justified.

## 1. Scope Compliance

- **PARTIAL:** The requested audit and migration assessment are complete.
- The review does not claim on-device quality, latency, first-token, or multilingual retrieval results that Task 041 could not measure. Those remain external validation gates.
- No production architecture was replaced based on intuition; recommendations below are staged behind evidence and an offline evaluation corpus.

## 2. Correctness Review

- **[S1] Over-limit and blank inference are converted into a successful-looking turn.** Android and iOS return an empty string when the prompt exceeds `MAX_PROMPT_CHARS` (`AndroidLiteRtRuntime.kt` and `IosLiteRtRuntime.kt`). The local narrators then substitute “The local narrator returned an empty response.” `StoryUiState` can append that text, clear the action, update recap, and save a snapshot. A prompt refusal is therefore indistinguishable from valid narration and can become durable story state.
- **[S1] Busy-submit state is not owner-scoped.** `KataribeNanoAppViewModel.onSubmitAction()` sets `isGeneratingNarration=true` in every launched coroutine. A duplicate call that loses `NarrationOrchestrator.narrateIfAvailable()` returns the current state and immediately writes a copy with `isGeneratingNarration=false`, while the first generation is still running. The mutex prevents concurrent model entry, but the UI gate can reopen early and a third submission can be accepted and dropped. Single-flight is not yet an end-to-end turn state machine.
- **[S1] Runtime failure state can disagree with the session.** `generate()` sets readiness to `ERROR` after a throwable but retains the loaded session. A later `prepare()` can see a non-null session and mark it `READY` without rebuilding or closing the failed native conversation.
- **[S2] Platform generation contracts are asymmetric.** Android requires a prior `prepare()` via model management; iOS calls `prepare()` inside `generate()`. Android and iOS also consume different LiteRT-LM versions (0.15.0 Android versus the local 0.12.0 Swift package). This is documented, but the same product descriptor does not imply equivalent runtime behavior.

## 3. Edge Cases

- **[S1] Prompt budget is a character heuristic, not a token contract.** The model descriptor says `defaultContextLength=4096`, while both runtimes only reject prompts over 6,000 characters. The iOS `EngineConfig` leaves `maxNumTokens=nil`; Android does not pass an explicit context/output budget. Unicode, JSON/XML overhead, and model tokenizer density can invalidate the ~3.5 chars/token assumption. There is no measured output cap or truncation policy.
- **[S2] Retrieval errors are swallowed as “no lore.”** `NarrationOrchestrator` catches every `Exception` around retrieval and returns an empty list. This preserves playability, but hides persistence corruption, dimension incompatibility, and implementation defects from diagnostics.
- **[S2] Scene-title leakage is known and structural.** The query always appends the current scene title, and extracted memories include that title. Any same-scene memory can therefore receive lexical overlap even when the entity is unrelated; the validation harness explicitly documents this limitation.
- **[S2] File-backed vector writes are not atomic on Android.** Android persistence uses a direct `writeText`; process death during serialization can leave malformed JSON, after which the store silently starts empty. GameSnapshot has atomic persistence, but vector memory does not share that durability contract.
- **[S2] Store compatibility is dimension-only.** The snapshot records `embeddingDimensions` but no tokenizer/embedding strategy fingerprint. A future algorithm can keep 64 dimensions and silently score old vectors with new query vectors. The source comments acknowledge invalidation, but the serialized contract cannot enforce it.
- **[S2] Multilingual retrieval is not ready.** `MemoryTokenizer` is ASCII-oriented (`a-z0-9`) and has English stopwords; extracted facts are English. The UI language prompt can be Spanish or Brazilian Portuguese, but a Portuguese/Spanish query can lose accented tokens and miss an English memory. This is a confirmed design gap, not a measured quality score.

## 4. Test Quality

- **PASS for deterministic contracts:** common tests cover prompt sections, language instructions, extraction categories, score thresholds, persistence round-trips, and concurrency at the orchestrator/ViewModel seam. Android host tests cover the real shared RAG wiring with fake narration; iOS has runtime/sidecar fakes.
- **[S2] No real-model proof exists.** Task 041 could not run the same five turns with a downloaded model on both physical devices. There is consequently no paired latency, first-token, output quality, memory pressure, cancellation, or cross-version comparison.
- **[S2] Missing negative assertions for inference failure semantics.** Tests prove an empty runtime response can be returned, but not that an over-limit, blank, cancellation, or native failure is rejected without appending a story entry or saving a recap.
- **[S2] Missing end-to-end duplicate-submit assertion.** Existing concurrency tests prove the narrator is not entered concurrently, but do not assert that the UI remains busy until the owner turn finishes and that a duplicate cannot clear the flag.
- **[S2] No multilingual retrieval corpus.** Language-selection tests verify the prompt rule, not recall/precision for Spanish or Portuguese entity references, accents, or cross-language memory.

## 5. Documentation Consistency

- **PASS:** README, model-management, context-management, memory-quality, validation, and CI notes now distinguish model download from offline inference, the 2.59 GB artifact, Android/iOS runtime versions, and deterministic hash vectors from true semantic embeddings.
- **PASS:** The Task 041 document records the missing model/device prerequisites rather than inventing timings or quality ratings.
- **[S2] Scope wording still needs a release decision:** Task 050A/050B now records the shared catalog and app-only Settings implementation, but also records that lower-level component copy and device visual/accessibility coverage remain incomplete. Store/release claims must keep that limitation visible until the component inventory is closed.

## 6. Architectural Risks

1. **Model interaction is a one-shot blocking adapter.** Android calls synchronous `conversation.sendMessage`; iOS bridges async Swift calls through `DispatchSemaphore` and uses `Task.detached`. There is no cancellation propagation, streaming path, generation timeout, or structured telemetry. This is acceptable for a deterministic MVP demo but is the main UX and lifecycle risk for a 2.59 GB CPU model.
2. **The “vector database” is a durable lexical baseline.** The 64-dimensional hash vector is useful as a deterministic seam and regression oracle, but it cannot resolve synonyms, paraphrase, multilingual equivalence, or entity aliases. Replacing only the cosine formula will not create semantic retrieval; the embedding model, tokenizer, index, metadata, and evaluation set must migrate together.
3. **Authoritative and generated memory are only partially separated.** Rule extraction avoids transcript echo, which is good, but same-ID upserts replace prior events and memory persistence is independent from snapshot persistence. A failed memory write leaves gameplay durable but long-term continuity degraded without user-visible status.
4. **Version drift is a product boundary.** Android LiteRT-LM 0.15.0 and the iOS 0.12.0 local package can differ in sampler defaults, streaming behavior, native errors, and supported model features. A shared Kotlin descriptor alone cannot certify parity.
5. **Observability is too weak for tuning.** Logs contain prompt/output character counts and some load timings, but no stable turn ID, token counts, retrieval outcome, selected memories, model version, cancellation reason, or memory-write result suitable for comparing five-turn runs.

## 7. Final Verdict

- **PARTIAL:** The current architecture is a sensible offline MVP baseline and the deterministic retrieval seam is well isolated, but it is not ready to claim robust model interaction, semantic multilingual memory, or cross-platform parity. The findings above must be addressed or explicitly accepted before treating Task 051 as a release-quality closure.

## 8. Required Fixes

1. **Make turn outcomes typed.** Distinguish `Success`, `Busy`, `OverBudget`, `BlankOutput`, `Cancelled`, and `NativeFailure`; append story/recap/snapshot only for `Success`. Add tests for each failure and a UI assertion that busy state is owned by the active turn.
2. **Define one generation contract for both platforms.** Set an explicit context/output budget, timeout, cancellation behavior, and session recovery policy. Close/recreate a failed session; do not infer readiness from a retained native handle. If streaming is not implemented, advertise `supportsStreaming=false` until paired first-token evidence exists.
3. **Make vector persistence crash-safe and versioned.** Use atomic replacement on Android, add an embedding/tokenizer strategy ID plus model/language metadata, and quarantine or migrate corrupt records rather than silently discarding the entire store.
4. **Create a multilingual retrieval evaluation set before choosing a new model.** At minimum use English, Spanish, and Brazilian Portuguese paraphrases, accents, aliases, same-scene distractors, and cross-session cases. Record recall@k, precision@k, MRR, false-positive rate, prompt size, latency, and memory-write success.
5. **Run the paired five-turn Task 041 matrix once the model is present on both identified devices.** Record exact runtime/package versions, model hash, load/verify/generate timings, first token if streaming is enabled, output ratings, failures, and thermal/battery observations. Do not approve a provider/runtime migration without this baseline.

## 9. Non-blocking Recommendations

- Replace scene-title-only query enrichment with structured entity/category filters and a small recency/diversity reranker.
- Keep canonical memory facts language-neutral or store a canonical entity ID plus localized display forms; never use translated UI text as the identity key.
- Add a stable turn ID to logs and `NarrationOutput`, and expose retrieval outcome/score details in debug builds only.
- Bound recap entries by both count and characters, then measure actual prompt-token counts with the target tokenizer instead of relying on a global character heuristic.
- Keep the deterministic hash strategy as a test oracle and fallback; introduce a real on-device embedding strategy behind the existing `EmbeddingStrategy` interface only after the evaluation set demonstrates a meaningful recall/quality gain relative to its cost.

## Recommended migration sequence

```text
typed turn outcome + lifecycle tests
  -> paired Android/iOS baseline (current model/runtime)
  -> crash-safe/versioned memory store
  -> multilingual retrieval corpus and metrics
  -> candidate on-device embedding model
  -> shadow retrieval comparison (deterministic vs candidate)
  -> opt-in migration and re-indexing policy
```

This sequence preserves the working MVP and makes every future model/vector decision reversible and evidence-backed.
