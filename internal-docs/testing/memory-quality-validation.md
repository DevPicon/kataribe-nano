# Memory Quality Validation

## Purpose

> **Historical baseline (Tasks 029–030).** This document records the pre-persistence,
> keyword-only behavior used to evaluate later retrieval work. The current runtime uses
> `DeterministicEmbeddingStrategy` (64-dimensional hash vectors), `FileBackedVectorStore`, and
> the durable platform adapter; statements below that say “process-scoped” or “FakeEmbedding”
> describe the historical fixture, not the production default.

This document defines the memory quality validation framework for Kataribe Nano's RAG
pipeline. It establishes what memories should be generated, what retrieval quality looks
like under keyword-based scoring, and the criteria that must be met before replacing the
current deterministic pipeline with real embeddings and a file-backed vector store.

Before implementing real embeddings or persistent storage (Tasks 034–036), the quality
of what is stored and retrieved must be systematically understood. This phase surfaces
failure modes, documents known limitations, and establishes a baseline against which
semantic retrieval improvements can be measured.

---

## Current Deterministic Memory Pipeline

All components are deterministic. No ML model is involved in extraction, storage, or
retrieval. The pipeline operates as follows:

```
PlayerAction (with resolved ActionTarget via SceneTargetResolver)
→ DeterministicMemoryExtractionEngine.extract()   [rule-based, pure computation]
→ FakeEmbeddingStrategy.computeFor(entry.content) [placeholder hash, no semantics]
→ InMemoryVectorStore.upsertAll()                 [process-scoped, keyword-scored]
→ DeterministicRetrievalEngine.retrieve(query)    [keyword overlap + importance weight]
→ NarrationOrchestrator → PromptBuildInput.retrievedLore
→ Assembled prompt ("Retrieved Lore" section)
```

**Key constraints:**
- Memory survives only for the process lifetime (no cross-session persistence yet).
- Retrieval is keyword-based: entity names must appear verbatim in both the stored
  memory content and the retrieval query text.
- `FakeEmbeddingStrategy` produces stable float arrays from text hashing — no semantic
  information is encoded. The `InMemoryVectorStore` ignores these values during search.
- Upsert is keyed by `MemoryEntry.id` (deterministic from category + entity name). Same
  entity → same ID → prior entry is replaced, not duplicated.

---

## Test Scenarios

Implemented in `MemoryQualityValidationTest.kt`.

### Scenario A — NPC Continuity

**Setup:** Turn 1 talks to a named NPC; turn 2 queries the same NPC.

**Expected:**
- Memory stored after turn 1 with category `NPC`.
- Turn 2 retrieval returns the stored entry.
- Assembled prompt includes `Retrieved Lore` section containing the NPC name.

**Status:** Validated ✓

---

### Scenario B — Object/Place Discovery

**Setup:** Turn 1 successfully inspects a named place or object; turn 2 queries the same entity.

**Expected:**
- Successful inspect stores a `WORLD_LORE` entry.
- Failed inspect produces no entry.
- Entry is retrievable on follow-up by verbatim name.

**Status:** Validated ✓

---

### Scenario C — Combat Continuity

**Setup:** Turn 1 attacks a named creature (success or failure); turn 2 queries the creature.

**Expected:**
- Both attack success ("Defeated X") and failure ("Failed to defeat X") are stored as `EVENT` entries.
- Entry retrievable on follow-up by verbatim creature name.
- Assembled prompt includes the creature name as retrieved lore on subsequent turn.

**Status:** Validated ✓

---

### Scenario D — Noise Rejection

**Setup:** Multiple SNEAK and targetless CUSTOM actions, repeated many times.

**Expected:**
- No entries accumulated in the vector store.
- SNEAK produces no memory even when a named target is resolved.
- Store remains empty after repeated noise actions.

**Status:** Validated ✓

---

### Scenario E — Entry Update vs. Duplicate

**Setup:** Same NPC interacted with three times; then two distinct NPCs each interacted once.

**Expected:**
- Same entity (same entry ID) → upsert replaces, never duplicates. Exactly 1 entry.
- Distinct entity names → distinct entry IDs. Independently retrievable.

**Status:** Validated ✓

---

### Scenario F — Irrelevant Retrieval Rejection

**Setup:** Memory stored for entity A; retrieval query names entity B (unrelated).

**Expected:**
- Entity A memory does not surface in entity B query.
- Prompt injection is relevance-gated: unrelated lore is excluded.

**Status:** Validated ✓

---

## Gameplay Memory Validation Harness (Task 039A)

A separate end-to-end harness exercises the full pipeline under simulated gameplay
conditions, including app-restart simulation and multi-turn sequences. Unlike unit
tests, the harness validates behavior through the real `KataribeNanoAppViewModel`
with `FileBackedVectorStore(InMemoryFilePersistence)` as the persistence layer.

**Location:** `shared/src/androidHostTest/.../memory/scenario/`

**Key types:**
- `MemoryValidationScenario` — named scenario with a list of steps and expectations
- `MemoryValidationStep` — either `SubmitAction(type, text)` or `RestartApp`
- `MemoryValidationExpectation` — assertion on final VM state
- `MemoryValidationScenarioRunner` — executes a scenario, evaluates expectations
- `MemoryValidationResult` — pass/fail with descriptive failure messages

**How restart simulation works:**
- `RestartApp` creates a new `FileBackedVectorStore(same InMemoryFilePersistence)` and
  a new `KataribeNanoAppViewModel(same InMemoryGameSnapshotStore)`.
- The new VM's `init` block calls `restoreFromSnapshot()`, restoring the character.
- The new store lazy-loads memories from the shared `InMemoryFilePersistence` on first
  operation, simulating process death and relaunch with persisted state intact.

**Retrieval query design note:**
`NarrationOrchestrator.buildMemoryQuery` always appends the scene title to the query
text. Stored memories always include the scene name in their content. This means any
prior memory from the same scene shares scene-title keyword overlap with any subsequent
retrieval query — custodian memory stored in "Vault Antechamber" will score above zero
on any later query that also includes "Vault Antechamber". Scenario assertions account
for this: isolation assertions only hold when no prior memory of the target entity exists.

### Harness Scenarios (A–H)

| Scenario | Name | Actions | Key Assertion |
|---|---|---|---|
| A | NPC continuity after restart | TALK custodian → RESTART → TALK custodian | `LoreContains("custodian")`, `PromptContains("Retrieved Lore")` |
| B | Object discovery continuity | INSPECT sigil floor → TALK about sigils | `LoreDoesNotContain("custodian")` |
| C | Combat memory continuity | ATTACK custodian → TALK about custodian | `LoreContains("custodian")`, `PromptContains("Retrieved Lore")` |
| D | Attack + inspect pipeline stability | ATTACK custodian → INSPECT sigil floor | `NoValidationError` |
| E | No duplicate lore on repeated target | TALK custodian × 2 → TALK query | `NoDuplicateLoreContent` |
| F | Targetless actions do not pollute store | CUSTOM "Look around" × 3 | `MemoryCountAtMost(0)` |
| G | Retrieval debug populated after RAG hit | TALK custodian → TALK query | `DebugNotEmpty` |
| H | Memory survives two restarts | TALK → RESTART → TALK → RESTART → TALK | `LoreContains("custodian")` |

**What the harness validates:**
- Cross-session memory persistence via `FileBackedVectorStore`
- Upsert deduplication (same entity → same ID → no duplicates)
- Targetless actions produce zero memory entries
- `lastRetrievalDebug` is populated when retrieval returns results
- Pipeline stability (no validation errors or crashes) across all action types

**What the harness does NOT validate:**
- Dice outcomes — `DefaultDiceEngine` is non-deterministic; INSPECT/USE_ITEM/CAST_SPELL
  scenarios use loose assertions that do not depend on dice success
- Real embedding similarity — `DeterministicEmbeddingStrategy` is token-hash-based, not
  semantic; synonym queries are not covered
- iOS persistence — `InMemoryFilePersistence` is used; real `NSFileManager` behavior
  is exercised by `PlatformVectorStorePersistenceTest`

---

## Memory Content Quality Assertions

All assertions validated in `MemoryQualityValidationTest.kt`:

| Signal | Assertion | Status |
|---|---|---|
| Conciseness | Content ≤ 200 characters | ✓ |
| No dice data | Content contains no "d20", "vs DC", "rolled", "modifier" | ✓ |
| No transcript echo | Content is not verbatim player input | ✓ |
| No narration preamble | Content contains no "Player:", "Narrator:", "System:" | ✓ |
| Scene provenance | `sourceSceneId` matches resolution scene ID | ✓ |
| Valid importance | `importance` ∈ [0.0, 1.0] | ✓ |
| Correct category | TALK → NPC; ATTACK → EVENT; INSPECT place → WORLD_LORE | ✓ |
| Meaningful tags | TALK has "npc","dialogue"; ATTACK has "combat" | ✓ |

---

## Manual Validation Checklist

For sessions with on-device Gemma 4 E2B inference, validate the following manually:

**Memory generation:**
- [ ] TALK action naming a scene entity produces a TALK memory entry after the turn.
- [ ] INSPECT (success) on a named place/object produces a WORLD_LORE entry.
- [ ] ATTACK on a named creature produces an EVENT entry (both success and failure).
- [ ] SNEAK produces no entry, even when a target is resolved.
- [ ] No memory spam: 10 turns of targetless actions leave the store empty.

**Retrieval quality:**
- [ ] On turn N+1, if a named entity from turn N is referenced again, "Retrieved Lore"
      appears in the narration prompt (visible via debug output or story log inspection).
- [ ] Retrieved lore content is a concise fact ("Spoke with X in Y."), not a transcript.
- [ ] Unrelated entity queries produce no lore injection.

**Prompt impact:**
- [ ] NPC continuity: the narrator references prior NPC interaction in follow-up turns.
- [ ] Combat history: the narrator acknowledges prior combat outcome when creature is
      referenced again.
- [ ] No hallucination inflation: retrieved lore does not cause the narrator to invent
      facts beyond what was stored.

---

## Expected Prompt Behavior

When memory is present and relevant:
```
## Retrieved Lore
- Spoke with Commander Vael in Iron Keep.
```

When no relevant memory exists (empty store or unrelated query):
- The `Retrieved Lore` section is omitted entirely from the assembled prompt.
- No placeholder text or empty section is shown.

The prompt token budget for retrieved lore is 5 entries × 40–80 tokens each ≈ 200–400
tokens maximum, bounded by `PromptBuildInput.maxRetrievedLore = 5`.

---

## Known Limitations

### 1. Synonym queries fail
A query for "the witch" does not retrieve a stored entry about "Seraphine".
Keyword retrieval requires verbatim token overlap. Synonym resolution requires semantic
embeddings (Task 035) or explicit alias mapping (not planned for MVP).

### 2. Keyword retrieval is literal
Token overlap scoring is case-insensitive but otherwise exact. Partial names ("Vael"
may not retrieve "Commander Vael" reliably depending on tokenization). Compound names
generally work because both tokens ("commander", "vael") appear in both query and content.

### 3. FakeEmbeddingStrategy carries no semantics
The placeholder strategy produces stable float arrays from hashing. Cosine similarity
on these values is meaningless. The `InMemoryVectorStore` correctly ignores embedding
values during search. No real vector similarity is performed.

### 4. Memory is process-scoped
`InMemoryVectorStore` is cleared on app relaunch. All stored memories are lost between
sessions. Cross-session persistence is Task 034.

### 5. No cross-session persistence yet
Players cannot benefit from memories from a previous play session. Each new process
starts with an empty vector store.

### 6. No semantic similarity yet
Two memories about the same entity written differently ("Spoke with X" vs "Talked to X")
are treated as separate entries only if they have the same ID (same entity name → same
ID → upsert merges). This is only partially correct — the ID scheme normalizes by entity
name, not by semantic equivalence.

### 7. High-importance entries do not override low-relevance retrieval
`DeterministicRetrievalEngine.MINIMUM_SCORE = 0.1f` is a keyword-score threshold. A
very important entry (importance = 1.0) with zero keyword overlap with the query still
scores zero and is excluded. Importance weighting only amplifies keyword matches — it
does not compensate for zero overlap.

---

## Failure Modes to Watch For

| Mode | Symptom | Root Cause |
|---|---|---|
| Memory spam | Store accumulates entries for every turn | Extraction engine rules too broad |
| Lore irrelevance | Wrong lore injected into prompt | Keyword overlap too broad (common words) |
| Lore absence | No lore despite prior interaction | Verbatim name mismatch between stored and queried text |
| Duplicate entries | Prompt contains same fact twice | ID collision or upsert not keyed by entity name |
| Empty lore section | `Retrieved Lore` appears with no content | Prompt builder includes empty section |
| Narration hallucination | Narrator invents facts beyond retrieved lore | Model ignores "do not invent" instructions |

---

## Criteria Before Implementing Real Embeddings (Task 035)

All of the following must be true before introducing real embeddings:

1. **Extraction quality is understood:** The quality assertions in `MemoryQualityValidationTest`
   pass. Content is concise, categorized correctly, and free of transcript noise.

2. **Keyword retrieval behavior is documented:** Known limitations (synonym failure,
   verbatim-only matching) are captured in tests and in this document.

3. **Deduplication behavior is verified:** Same entity → same ID → upsert replaces.
   No duplicate entries on repeated interaction.

4. **Cross-session persistence design is ready (Task 034):** The `VectorStoreItem`
   storage contract (entry + embedding) is stable before real embeddings are introduced.
   The store must be able to persist fake embeddings today and replace them with real
   embeddings tomorrow without data loss.

5. **Prompt budget is within bounds:** Retrieved lore stays within the 2048-token total
   prompt budget. Validated by `NarrativeIntentBuilderTest.narrativeIntentBudgetIsWithinBoundsForAllActionTypes`
   and manual token counting.

6. **On-device narration quality is observed:** At least one session with Gemma 4 E2B
   on-device confirms that retrieved lore actually improves narration (NPC continuity,
   combat follow-up). This cannot be verified by automated tests alone.

---

## Future Task Dependencies

| Task | Dependency on Quality Validation |
|---|---|
| Task 034 — File-Backed Memory Store | Storage contract must be stable; see above |
| Task 035 — Real Embedding Strategy | Baseline keyword behavior must be documented |
| Task 036 — Semantic Vector Retrieval | Task 035 complete; synonym limitation resolved |
