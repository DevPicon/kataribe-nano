package dev.picon.mobile.ondevice.kataribenano.memory.engine

import dev.picon.mobile.ondevice.kataribenano.memory.model.EmbeddingVector
import dev.picon.mobile.ondevice.kataribenano.memory.model.MemoryCategory
import dev.picon.mobile.ondevice.kataribenano.memory.model.MemoryEntry
import dev.picon.mobile.ondevice.kataribenano.memory.model.MemoryQuery
import dev.picon.mobile.ondevice.kataribenano.memory.model.VectorStoreItem
import dev.picon.mobile.ondevice.kataribenano.memory.store.InMemoryVectorStore
import kotlin.coroutines.Continuation
import kotlin.coroutines.CoroutineContext
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.coroutines.startCoroutine
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class DeterministicRetrievalEngineTest {

    private val store = InMemoryVectorStore()
    private val engine = DeterministicRetrievalEngine(store = store)

    // semanticEngine uses DeterministicEmbeddingStrategy explicitly for tests G–K.
    // Items stored via storeWithRealEmbedding() use the same strategy (64-dim), so
    // there is no dimension mismatch and both keyword and semantic scoring apply.
    private val embeddingStrategy = DeterministicEmbeddingStrategy()
    private val semanticEngine = DeterministicRetrievalEngine(store = store, embeddingStrategy = embeddingStrategy)

    @Test
    fun relevantMemoryRetrievedWhenEntityNameMatches() {
        store("npc-seraphine", "Spoke with Seraphine in Ashwood Crossing.", listOf("npc", "dialogue"))

        val results = runSuspend { engine.retrieve(query("Seraphine Ashwood")) }

        assertFalse(results.isEmpty())
        assertEquals("npc-seraphine", results.first().entry.id)
    }

    @Test
    fun unrelatedMemoryExcludedByZeroScore() {
        store("event-torch", "Used torch in Forgotten Tunnel.", listOf("item"))

        val results = runSuspend { engine.retrieve(query("attack goblin sword")) }

        assertTrue(results.isEmpty())
    }

    @Test
    fun scoreOrderingMostRelevantFirst() {
        store("npc-wolf", "Defeated Timber Wolf in Dark Forest.", listOf("combat", "creature"))
        store("npc-rat", "Defeated Giant Rat in the cellar.", listOf("combat", "creature"))

        val results = runSuspend { engine.retrieve(query("Timber Wolf Dark Forest")) }

        assertTrue(results.size >= 1)
        assertEquals("npc-wolf", results.first().entry.id)
    }

    @Test
    fun minimumThresholdExcludesVeryLowScores() {
        // importance = 0.09f. "shimmer" produces 1 token overlap with the content.
        // Stored embedding is 16-dim (fakeEmbed), query embedding is 64-dim → dimension mismatch →
        // semantic = 0f. Hybrid formula: finalScore = 0f × 0.7 + (1.0 × 0.09) × 0.3 = 0.027 < 0.25.
        val lowImportanceEntry = MemoryEntry(
            id = "low-importance",
            content = "Shimmer detected near the chamber.",
            tags = emptyList(),
            category = MemoryCategory.GENERAL,
            importance = 0.09f,
        )
        runSuspend {
            store.upsert(VectorStoreItem(entry = lowImportanceEntry, embedding = fakeEmbed()))
        }

        val results = runSuspend { engine.retrieve(query("shimmer")) }

        assertTrue(results.isEmpty(), "Entry with finalScore 0.027 must be excluded by threshold 0.25.")
    }

    @Test
    fun deterministicSameQueryReturnsSameResult() {
        store("npc-aldric", "Spoke with Aldric in the keep.", listOf("npc", "dialogue"))

        val first = runSuspend { engine.retrieve(query("Aldric keep")) }
        val second = runSuspend { engine.retrieve(query("Aldric keep")) }

        assertEquals(first.map { it.entry.id }, second.map { it.entry.id })
        assertEquals(first.map { it.relevanceScore }, second.map { it.relevanceScore })
    }

    @Test
    fun resultsRespectMaxResults() {
        repeat(6) { i ->
            store("npc-guard-$i", "Spoke with Guard$i in the watchtower.", listOf("npc"))
        }

        val results = runSuspend {
            engine.retrieve(MemoryQuery(text = "spoke watchtower Guard", maxResults = 3))
        }

        assertTrue(results.size <= 3)
    }

    @Test
    fun duplicateEntriesAreNotReturned() {
        // Upsert the same ID twice — should still appear only once.
        store("npc-mira", "Spoke with Mira in the vault.", listOf("npc"))
        store("npc-mira", "Spoke with Mira in the vault.")

        val results = runSuspend { engine.retrieve(query("Mira vault")) }

        val ids = results.map { it.entry.id }
        assertEquals(ids.distinct(), ids, "Same entry must not appear more than once in results.")
    }

    @Test
    fun emptyStoreReturnsEmptyList() {
        val results = runSuspend { engine.retrieve(query("anything at all")) }
        assertTrue(results.isEmpty())
    }

    @Test
    fun blankQueryReturnsEmptyList() {
        store("npc-herald", "Spoke with Royal Herald in the throne room.", listOf("npc"))

        val results = runSuspend { engine.retrieve(query("")) }
        assertTrue(results.isEmpty())
    }

    // --- G: Semantic score enables retrieval when keyword-alone hybrid contribution is below threshold ---
    //
    // With the hybrid formula: finalScore = semScore × 0.7 + kwScore × 0.3
    // 1 token overlap ("custodian") at importance 0.7: kwContribution = 0.3 × 0.7 = 0.21 < 0.25.
    // The semantic component (query and stored share "custodian" hash direction) pushes the total above 0.25.

    @Test
    fun semanticScoreEnablesRetrievalWhenKeywordContributionAloneIsBelowThreshold() {
        // Store with real 64-dim embedding matching the engine's query embedding dimension.
        storeWithRealEmbedding("npc-custodian", "Spoke with Whispering Custodian in the vault.")

        val results = runSuspend { semanticEngine.retrieve(query("custodian")) }

        assertFalse(
            results.isEmpty(),
            "Semantic contribution must enable retrieval when keyword-only hybrid contribution (0.21) is below threshold (0.25)",
        )
        assertEquals("npc-custodian", results.first().entry.id)
    }

    @Test
    fun dimensionMismatchReducesSemanticToZeroMakingThresholdStricter() {
        // Same entry stored with fake 16-dim embedding. Engine sends 64-dim query embedding.
        // Dimension mismatch → semantic = 0 → finalScore = 0.21 < 0.25 → excluded.
        store("npc-custodian", "Spoke with Whispering Custodian in the vault.")

        val results = runSuspend { engine.retrieve(query("custodian")) }

        assertTrue(
            results.isEmpty(),
            "Dimension mismatch (16-dim stored vs 64-dim query) must produce semantic=0, " +
                "leaving only keyword contribution 0.21 which is below threshold 0.25",
        )
    }

    // --- H: Hybrid ranking prefers semantic + keyword overlap over keyword overlap alone ---

    @Test
    fun hybridRankingPrefersSemanticPlusKeywordOverKeywordAlone() {
        // A has 2 keyword overlaps with query + matching semantic (shared "custodian", "vault").
        storeWithRealEmbedding("npc-custodian", "Spoke with Whispering Custodian in the vault.")
        // B has 0 keyword overlaps with query and near-zero semantic (different vocabulary).
        storeWithRealEmbedding("lore-altar", "Examined the Ancient Altar in the Ruined Sanctum.")

        val results = runSuspend { semanticEngine.retrieve(query("custodian vault")) }

        assertTrue(results.isNotEmpty(), "At least the keyword+semantic match must be returned")
        assertEquals(
            "npc-custodian", results.first().entry.id,
            "Entry with keyword+semantic overlap must rank above entry with neither",
        )
    }

    // --- I: Threshold excludes entries with no keyword and near-zero semantic ---

    @Test
    fun thresholdExcludesEntryWithNoKeywordAndNearZeroSemantic() {
        // Entry with entirely different vocabulary from the query.
        storeWithRealEmbedding("lore-altar", "Examined the Ancient Altar in the Ruined Sanctum.")

        // Query about completely unrelated entities — zero keyword overlap, negligible semantic.
        val results = runSuspend { semanticEngine.retrieve(query("goblin sword attack")) }

        assertTrue(
            results.none { it.entry.id == "lore-altar" },
            "Entry with no keyword overlap and near-zero semantic score must be excluded by threshold 0.25",
        )
    }

    // --- J: Retrieval remains deterministic ---

    @Test
    fun semanticRetrievalIsDeterministic() {
        storeWithRealEmbedding("npc-vael", "Spoke with Commander Vael in Iron Keep.")
        storeWithRealEmbedding("event-skeleton", "Defeated Armored Skeleton in the dungeon.")

        val first = runSuspend { semanticEngine.retrieve(query("Commander Vael Iron Keep")) }
        val second = runSuspend { semanticEngine.retrieve(query("Commander Vael Iron Keep")) }

        assertEquals(first.map { it.entry.id }, second.map { it.entry.id })
        assertEquals(first.map { it.relevanceScore }, second.map { it.relevanceScore })
    }

    // --- K: Query embedding computed exactly once per retrieve() call ---

    @Test
    fun queryEmbeddingComputedExactlyOncePerRetrieve() {
        storeWithRealEmbedding("npc-vael", "Spoke with Commander Vael in Iron Keep.")

        var callCount = 0
        val countingStrategy = object : EmbeddingStrategy {
            override fun computeFor(text: String): dev.picon.mobile.ondevice.kataribenano.memory.model.EmbeddingVector {
                callCount++
                return DeterministicEmbeddingStrategy().computeFor(text)
            }
        }
        val countingEngine = DeterministicRetrievalEngine(store = store, embeddingStrategy = countingStrategy)

        callCount = 0
        runSuspend { countingEngine.retrieve(query("Commander Vael")) }

        assertEquals(1, callCount, "computeFor must be called exactly once per retrieve() invocation")
    }

    // --- L: Negative cosine does not penalize below keyword-only contribution ---
    //
    // coerceAtLeast(0f) must floor semScore to 0 when the stored embedding is antipodal
    // to the query embedding. The item must still surface via its keyword contribution
    // and must score exactly kwScore × KEYWORD_WEIGHT (0.3f), not lower.

    @Test
    fun negativeCosineSimilarityDoesNotPenalizeBelowKeywordOnlyScore() {
        val content = "Spoke with Whispering Custodian in the vault."
        // Negate the real embedding to produce an antipodal vector (cosine ≈ negative).
        val antipodalEmbed = EmbeddingVector(
            values = embeddingStrategy.computeFor(content).values.map { -it },
        )
        val entry = MemoryEntry(
            id = "npc-antipodal",
            content = content,
            tags = emptyList(),
            category = MemoryCategory.NPC,
            importance = 1.0f,
        )
        runSuspend {
            store.upsert(VectorStoreItem(entry = entry, embedding = antipodalEmbed))
        }

        // Query "custodian": 1 token overlap, importance = 1.0f → kwScore = 1.0.
        // Query embedding (computeFor("custodian")) is positive w.r.t. "custodian" direction.
        // Antipodal stored embedding → cosine < 0 → coerceAtLeast(0f) → semScore = 0f.
        // Expected finalScore = 0f × 0.7 + 1.0f × 0.3 = 0.3f ≥ MINIMUM_SCORE (0.25f) → returned.
        val results = runSuspend { semanticEngine.retrieve(query("custodian")) }

        val result = results.firstOrNull { it.entry.id == "npc-antipodal" }
        assertNotNull(result, "Entry with antipodal embedding must still be retrieved via keyword overlap")
        assertTrue(result.relevanceScore >= 0f, "Negative cosine must not produce a penalty; score must be ≥ 0f")
        assertTrue(
            kotlin.math.abs(result.relevanceScore - 0.3f) < 1e-5f,
            "Score must equal pure keyword contribution (0.3f) when cosine is negative, got ${result.relevanceScore}",
        )
    }

    // --- Helpers ---

    private fun store(id: String, content: String, tags: List<String> = emptyList()) {
        val entry = MemoryEntry(
            id = id,
            content = content,
            tags = tags,
            category = MemoryCategory.NPC,
            importance = 0.7f,
        )
        runSuspend {
            store.upsert(VectorStoreItem(entry = entry, embedding = fakeEmbed()))
        }
    }

    private fun storeWithRealEmbedding(id: String, content: String, importance: Float = 0.7f) {
        val entry = MemoryEntry(
            id = id,
            content = content,
            tags = emptyList(),
            category = MemoryCategory.NPC,
            importance = importance,
        )
        runSuspend {
            store.upsert(VectorStoreItem(entry = entry, embedding = embeddingStrategy.computeFor(content)))
        }
    }

    private fun fakeEmbed(): EmbeddingVector = EmbeddingVector(values = List(16) { 1.0f })

    private fun query(text: String): MemoryQuery = MemoryQuery(text = text)

    private fun <T> runSuspend(block: suspend () -> T): T {
        var outcome: Result<T>? = null
        block.startCoroutine(
            object : Continuation<T> {
                override val context: CoroutineContext = EmptyCoroutineContext
                override fun resumeWith(result: Result<T>) { outcome = result }
            },
        )
        return checkNotNull(outcome).getOrThrow()
    }
}
