package dev.picon.mobile.ondevice.kataribenano.memory.engine

import dev.picon.mobile.ondevice.kataribenano.memory.model.MemoryQuery
import dev.picon.mobile.ondevice.kataribenano.memory.model.RetrievedMemory

/**
 * Keyword-based [RetrievalEngine] for MVP architecture validation.
 *
 * Wraps a [VectorStore] and adds a minimum score threshold so that entries with
 * no meaningful keyword overlap are excluded from retrieval results. Without the
 * threshold, entries that barely pass the zero-score cutoff in the store could
 * still surface as low-quality lore.
 *
 * Scoring is performed by the underlying [VectorStore] (keyword overlap ×
 * importance). This engine applies a minimum relevance gate and delegates
 * result ordering and capping to the store.
 *
 * This is NOT semantic retrieval. The same entity name must appear in both the
 * query and the memory content for a match to occur. Synonym resolution,
 * embedding-based similarity, and re-ranking models are deferred to a future
 * task once a real embedding service is available.
 */
class DeterministicRetrievalEngine(
    private val store: VectorStore,
) : RetrievalEngine {

    override suspend fun retrieve(query: MemoryQuery): List<RetrievedMemory> {
        return store.search(query).filter { it.relevanceScore >= MINIMUM_SCORE }
    }

    companion object {
        // Entries must score at least this high to surface as retrieved lore.
        // With importance ≥ 0.5 and one token match (score = 1.0 × importance ≥ 0.5),
        // any single meaningful word overlap passes this gate.
        //
        // CALIBRATION NOTE: This value is tuned for keyword-based scoring only.
        // Cosine similarity scores (−1..1) or normalized semantic scores (0..1) use
        // a fundamentally different scale. Recalibrate when real embeddings land.
        const val MINIMUM_SCORE = 0.1f
    }
}
