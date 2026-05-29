package dev.picon.mobile.ondevice.kataribenano.memory.engine

import dev.picon.mobile.ondevice.kataribenano.memory.model.MemoryQuery
import dev.picon.mobile.ondevice.kataribenano.memory.model.RetrievedMemory

/**
 * Higher-level read contract for memory retrieval, used by prompt and context assembly.
 *
 * Responsibilities:
 * - Accept a [MemoryQuery] and return a relevance-ranked list of [RetrievedMemory].
 * - May delegate to a [VectorStore] for similarity search, then apply additional filtering,
 *   re-ranking, importance weighting, or result-count caps before returning.
 *
 * Relationship to [VectorStore]: [VectorStore] owns raw vector persistence and similarity search.
 * [RetrievalEngine] is the policy layer above it. Prompt assembly and the narration orchestrator
 * depend only on [RetrievalEngine], never directly on [VectorStore].
 *
 * No real retrieval is implemented at the MVP stage. Implementations must not block the offline
 * game loop.
 */
interface RetrievalEngine {
    suspend fun retrieve(query: MemoryQuery): List<RetrievedMemory>
}
