package dev.picon.mobile.ondevice.kataribenano.memory.engine

import dev.picon.mobile.ondevice.kataribenano.memory.model.MemoryQuery
import dev.picon.mobile.ondevice.kataribenano.memory.model.RetrievedMemory

/**
 * Hybrid [RetrievalEngine] combining cosine similarity and keyword scoring.
 *
 * For each retrieval call, this engine:
 * 1. Computes a 64-dimensional query embedding once via [embeddingStrategy].
 * 2. Passes the embedding to the [VectorStore] via [MemoryQuery.queryEmbedding].
 * 3. The store applies hybrid scoring: `(cosine × 0.7) + (keyword × 0.3)`.
 * 4. Results below [MINIMUM_SCORE] are excluded.
 *
 * **Hybrid formula:**
 * ```
 * finalScore = (semanticScore × 0.7) + (keywordScore × 0.3)
 * ```
 * - `semanticScore` = cosine similarity between query and stored entry embeddings, clamped to [0, 1].
 *   Negative cosine is treated as 0 — no penalty for low semantic alignment.
 * - `keywordScore` = importance-weighted token overlap (same formula as before Task 036).
 *   Keyword score is NOT multiplied by importance again — importance is already in the keyword formula.
 *
 * **Threshold calibration (Task 036):**
 * Raised from 0.1 (keyword-only) to 0.25 for hybrid scoring.
 * At threshold:
 * - A semantic-only score of ≥ 0.36 (cosine ≥ 0.36, no keyword overlap) surfaces an entry.
 * - A keyword-only contribution of ≥ 0.25/0.3 ≈ 0.833 (roughly two token overlaps at
 *   importance 0.5, or one overlap at importance 0.9) surfaces an entry without semantic help.
 * - In practice, stored items use DeterministicEmbeddingStrategy (64-dim). Items stored with
 *   16-dim placeholder embeddings produce dimension-mismatch → semantic = 0, so their effective
 *   threshold reduces to 0.3 × keywordScore ≥ 0.25 → keywordScore ≥ 0.833.
 *
 * **This is NOT true semantic search.** DeterministicEmbeddingStrategy embeds via token hashing,
 * not language understanding. Synonym resolution ("witch" ↔ "Seraphine") remains unsupported.
 * Real on-device embeddings are deferred to a later task.
 */
class DeterministicRetrievalEngine(
    private val store: VectorStore,
    private val embeddingStrategy: EmbeddingStrategy = DeterministicEmbeddingStrategy(),
    private val memoryScopeProvider: () -> String? = { null },
) : RetrievalEngine {

    override suspend fun retrieve(query: MemoryQuery): List<RetrievedMemory> {
        val queryEmbedding = embeddingStrategy.computeFor(query.text)
        val enrichedQuery =
            query.copy(
                queryEmbedding = queryEmbedding,
                memoryScopeId = memoryScopeProvider() ?: query.memoryScopeId,
            )
        return store.search(enrichedQuery).filter { it.relevanceScore >= MINIMUM_SCORE }
    }

    companion object {
        // Calibrated for hybrid scoring: (semantic × 0.7) + (keyword × 0.3).
        // Raised from 0.1 (keyword-only tuning) to 0.25.
        // With dimension mismatch (16-dim stored vs 64-dim query), semantic = 0 and the
        // effective gate is 0.3 × keywordScore ≥ 0.25 → two meaningful token overlaps at
        // importance ≥ 0.5 (keywordScore ≥ 0.833) pass the gate. Single-token matches at
        // typical importance no longer pass without semantic support.
        const val MINIMUM_SCORE = 0.25f
    }
}
