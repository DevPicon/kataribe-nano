package dev.picon.mobile.ondevice.kataribenano.memory.engine

import dev.picon.mobile.ondevice.kataribenano.DebugBuild
import dev.picon.mobile.ondevice.kataribenano.memory.model.EmbeddingVector
import dev.picon.mobile.ondevice.kataribenano.memory.model.MemoryCategory
import dev.picon.mobile.ondevice.kataribenano.memory.model.MemoryEntry
import dev.picon.mobile.ondevice.kataribenano.memory.model.MemoryQuery
import dev.picon.mobile.ondevice.kataribenano.memory.model.RetrievalMode
import dev.picon.mobile.ondevice.kataribenano.memory.model.VectorStoreItem
import dev.picon.mobile.ondevice.kataribenano.memory.store.FileBackedVectorStore
import dev.picon.mobile.ondevice.kataribenano.memory.store.HybridScoringWeights
import dev.picon.mobile.ondevice.kataribenano.memory.store.InMemoryFilePersistence
import dev.picon.mobile.ondevice.kataribenano.memory.store.InMemoryVectorStore
import kotlin.coroutines.Continuation
import kotlin.coroutines.CoroutineContext
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.coroutines.startCoroutine
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class RetrievalExplanationTest {

    private val strategy = DeterministicEmbeddingStrategy()

    // --- A: explanation is non-null when query embedding is present ---

    @Test
    fun explanationIsNonNullWhenQueryEmbeddingPresent() {
        val store = InMemoryVectorStore()
        storeWithRealEmbedding(store, "npc-vael", "Spoke with Commander Vael in Iron Keep.")

        val queryText = "Commander Vael"
        val enrichedQuery = MemoryQuery(text = queryText, queryEmbedding = strategy.computeFor(queryText))
        val results = runSuspend { store.search(enrichedQuery) }

        assertTrue(results.isNotEmpty())
        assertNotNull(results.first().explanation, "explanation must be non-null when queryEmbedding is present")
    }

    // --- B: mode is HYBRID when embedding dimensions match ---

    @Test
    fun modeIsHybridWhenEmbeddingDimensionsMatch() {
        val store = InMemoryVectorStore()
        storeWithRealEmbedding(store, "npc-vael", "Spoke with Commander Vael in Iron Keep.")

        val queryText = "Commander Vael"
        val enrichedQuery = MemoryQuery(text = queryText, queryEmbedding = strategy.computeFor(queryText))
        val results = runSuspend { store.search(enrichedQuery) }

        val explanation = assertNotNull(results.firstOrNull()?.explanation)
        assertEquals(RetrievalMode.HYBRID, explanation.mode, "mode must be HYBRID when query and stored embeddings have matching dimensions")
    }

    // --- C: mode is KEYWORD_ONLY when no embedding provided ---

    @Test
    fun modeIsKeywordOnlyWhenNoEmbeddingProvided() {
        val store = InMemoryVectorStore()
        storeWithRealEmbedding(store, "npc-vael", "Spoke with Commander Vael in Iron Keep.")

        val results = runSuspend { store.search(MemoryQuery(text = "Commander Vael")) }

        val explanation = assertNotNull(results.firstOrNull()?.explanation)
        assertEquals(RetrievalMode.KEYWORD_ONLY, explanation.mode, "mode must be KEYWORD_ONLY when queryEmbedding is null")
    }

    // --- D: explanation scores match hybrid formula ---
    //
    // finalScore = semScore × SEMANTIC_WEIGHT + kwScore × KEYWORD_WEIGHT
    // semanticScore in explanation must equal CosineSimilarity.compute(queryEmbedding, storedEmbedding).coerceAtLeast(0f)

    @Test
    fun explanationScoresMatchHybridFormula() {
        val store = InMemoryVectorStore()
        val content = "Spoke with Commander Vael in Iron Keep."
        storeWithRealEmbedding(store, "npc-vael", content)

        val queryText = "Commander Vael Iron Keep"
        val queryEmbedding = strategy.computeFor(queryText)
        val enrichedQuery = MemoryQuery(text = queryText, queryEmbedding = queryEmbedding)
        val results = runSuspend { store.search(enrichedQuery) }

        val result = assertNotNull(results.firstOrNull { it.entry.id == "npc-vael" })
        val ex = assertNotNull(result.explanation)

        val storedEmbedding = strategy.computeFor(content)
        val expectedSem = CosineSimilarity.compute(queryEmbedding, storedEmbedding).coerceAtLeast(0f)
        val expectedFinal = expectedSem * HybridScoringWeights.SEMANTIC_WEIGHT + ex.keywordScore * HybridScoringWeights.KEYWORD_WEIGHT

        assertTrue(
            kotlin.math.abs(ex.semanticScore - expectedSem) < 1e-5f,
            "semanticScore in explanation must match CosineSimilarity.compute() output: expected $expectedSem, got ${ex.semanticScore}",
        )
        assertTrue(
            kotlin.math.abs(ex.finalScore - expectedFinal) < 1e-5f,
            "finalScore must equal semScore × SEMANTIC_WEIGHT + kwScore × KEYWORD_WEIGHT: expected $expectedFinal, got ${ex.finalScore}",
        )
        assertTrue(
            kotlin.math.abs(result.relevanceScore - ex.finalScore) < 1e-5f,
            "relevanceScore on RetrievedMemory must equal explanation.finalScore",
        )
    }

    // --- E: FileBackedVectorStore produces same explanation shape ---

    @Test
    fun fileBackedStoreProducesSameExplanationShape() {
        val memStore = InMemoryVectorStore()
        val fileStore = FileBackedVectorStore(InMemoryFilePersistence())

        val content = "Spoke with Commander Vael in Iron Keep."
        storeWithRealEmbedding(memStore, "npc-vael", content)
        storeWithRealEmbedding(fileStore, "npc-vael", content)

        val queryText = "Commander Vael"
        val enrichedQuery = MemoryQuery(text = queryText, queryEmbedding = strategy.computeFor(queryText))

        val memResults = runSuspend { memStore.search(enrichedQuery) }
        val fileResults = runSuspend { fileStore.search(enrichedQuery) }

        val memEx = assertNotNull(memResults.firstOrNull()?.explanation)
        val fileEx = assertNotNull(fileResults.firstOrNull()?.explanation)

        assertEquals(memEx.mode, fileEx.mode, "mode must match between InMemoryVectorStore and FileBackedVectorStore")
        assertTrue(
            kotlin.math.abs(memEx.semanticScore - fileEx.semanticScore) < 1e-5f,
            "semanticScore must match between stores",
        )
        assertTrue(
            kotlin.math.abs(memEx.keywordScore - fileEx.keywordScore) < 1e-5f,
            "keywordScore must match between stores",
        )
        assertTrue(
            kotlin.math.abs(memEx.finalScore - fileEx.finalScore) < 1e-5f,
            "finalScore must match between stores",
        )
    }

    // --- F: zero-score items are excluded; explanation is not reachable via results ---

    @Test
    fun zeroScoreItemsExcludedAndExplanationNotReachable() {
        val store = InMemoryVectorStore()
        storeWithRealEmbedding(store, "lore-altar", "Examined the Ancient Altar in the Ruined Sanctum.")

        // Query has no overlap with stored content — score will be 0 (or below threshold).
        val results = runSuspend { store.search(MemoryQuery(text = "goblin sword attack")) }

        // Zero-score items must not appear in results, so no explanation is reachable.
        val altarResult = results.firstOrNull { it.entry.id == "lore-altar" }
        assertNull(altarResult, "zero-score item must not appear in results; explanation is therefore not reachable")
    }

    // --- H: mode is SEMANTIC_FALLBACK_KEYWORD when stored/query embedding dimensions differ ---
    //
    // Store an item with a 16-dim embedding; query with a 64-dim embedding (DeterministicEmbeddingStrategy).
    // CosineSimilarity.compute() returns 0f on dimension mismatch → semScore = 0f,
    // finalScore = kwScore × KEYWORD_WEIGHT, mode = SEMANTIC_FALLBACK_KEYWORD.

    @Test
    fun modeIsSemanticFallbackKeywordWhenDimensionMismatch() {
        val store = InMemoryVectorStore()
        val entry = MemoryEntry(
            id = "npc-fallback",
            content = "Spoke with Commander Vael in Iron Keep.",
            tags = emptyList(),
            category = MemoryCategory.NPC,
            importance = 0.7f,
        )
        runSuspend {
            store.upsert(VectorStoreItem(entry = entry, embedding = EmbeddingVector(values = List(16) { 1.0f })))
        }

        val queryText = "Commander Vael"
        val enrichedQuery = MemoryQuery(text = queryText, queryEmbedding = strategy.computeFor(queryText))
        val results = runSuspend { store.search(enrichedQuery) }

        val result = assertNotNull(results.firstOrNull { it.entry.id == "npc-fallback" })
        val ex = assertNotNull(result.explanation)

        assertEquals(RetrievalMode.SEMANTIC_FALLBACK_KEYWORD, ex.mode,
            "mode must be SEMANTIC_FALLBACK_KEYWORD when stored and query embedding dimensions differ")
        assertTrue(
            kotlin.math.abs(ex.semanticScore) < 1e-5f,
            "semanticScore must be 0f on dimension mismatch, got ${ex.semanticScore}",
        )
        val expectedFinal = ex.keywordScore * HybridScoringWeights.KEYWORD_WEIGHT
        assertTrue(
            kotlin.math.abs(ex.finalScore - expectedFinal) < 1e-5f,
            "finalScore must equal kwScore × KEYWORD_WEIGHT on fallback: expected $expectedFinal, got ${ex.finalScore}",
        )
    }

    // --- G: DebugBuild gate suppresses explanation when disabled ---
    //
    // Both platform actuals use an injectable gate that defaults to false.
    // In test environments, DebugBuild.enabled is false, so the UI conditional
    // must produce null — confirming the gate correctly hides debug data.
    // The store still computes the explanation independently; the gate is the suppressor.

    @Test
    fun explanationIsHiddenByGateWhenDebugBuildDisabled() {
        val store = InMemoryVectorStore()
        storeWithRealEmbedding(store, "npc-vael", "Spoke with Commander Vael in Iron Keep.")

        val queryText = "Commander Vael"
        val enrichedQuery = MemoryQuery(text = queryText, queryEmbedding = strategy.computeFor(queryText))
        val results = runSuspend { store.search(enrichedQuery) }

        // DebugBuild.enabled defaults to false (injectable gate not initialized).
        val gated = if (DebugBuild.enabled) results.firstOrNull()?.explanation else null

        assertNull(gated, "gate must suppress explanation when DebugBuild.enabled is false")
        assertNotNull(
            results.firstOrNull()?.explanation,
            "store must still compute explanation regardless of DebugBuild gate",
        )
    }

    // --- Helpers ---

    private fun storeWithRealEmbedding(store: InMemoryVectorStore, id: String, content: String) {
        val entry = MemoryEntry(
            id = id,
            content = content,
            tags = emptyList(),
            category = MemoryCategory.NPC,
            importance = 0.7f,
        )
        runSuspend {
            store.upsert(VectorStoreItem(entry = entry, embedding = strategy.computeFor(content)))
        }
    }

    private fun storeWithRealEmbedding(store: FileBackedVectorStore, id: String, content: String) {
        val entry = MemoryEntry(
            id = id,
            content = content,
            tags = emptyList(),
            category = MemoryCategory.NPC,
            importance = 0.7f,
        )
        runSuspend {
            store.upsert(VectorStoreItem(entry = entry, embedding = strategy.computeFor(content)))
        }
    }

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
