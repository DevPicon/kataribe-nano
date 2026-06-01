package dev.picon.mobile.ondevice.kataribenano.memory.engine

import dev.picon.mobile.ondevice.kataribenano.memory.model.MemoryQuery
import dev.picon.mobile.ondevice.kataribenano.memory.model.RetrievedMemory

/**
 * Default [RetrievalEngine] for the MVP. Always returns an empty list.
 *
 * Real semantic retrieval (embeddings, vector search) is future work. This implementation
 * keeps the retrieval pipeline end-to-end wired without requiring a vector store or
 * embedding service during the MVP phase.
 */
class NoOpRetrievalEngine : RetrievalEngine {
    override suspend fun retrieve(query: MemoryQuery): List<RetrievedMemory> = emptyList()
}
