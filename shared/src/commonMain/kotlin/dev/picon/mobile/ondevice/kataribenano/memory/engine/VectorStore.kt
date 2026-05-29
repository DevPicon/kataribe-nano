package dev.picon.mobile.ondevice.kataribenano.memory.engine

import dev.picon.mobile.ondevice.kataribenano.memory.model.MemoryQuery
import dev.picon.mobile.ondevice.kataribenano.memory.model.RetrievedMemory
import dev.picon.mobile.ondevice.kataribenano.memory.model.VectorStoreItem

/**
 * Low-level vector persistence and similarity search contract.
 *
 * Responsibilities:
 * - Persist [VectorStoreItem] pairs (entry + pre-computed embedding).
 * - Return similarity-ranked [RetrievedMemory] results for a given [MemoryQuery].
 * - Manage the lifecycle of stored entries (delete, clear).
 *
 * This interface does NOT generate embeddings. Callers must supply pre-computed
 * [dev.picon.mobile.ondevice.kataribenano.memory.model.EmbeddingVector] values via
 * [VectorStoreItem]. A future EmbeddingService will bridge raw text to vectors before
 * invoking this contract.
 *
 * Relationship to [RetrievalEngine]: [RetrievalEngine] is the higher-level read API used by
 * prompt and context assembly. It may wrap this store and apply additional filtering, re-ranking,
 * or summarization policy on top of the raw similarity results returned here.
 */
interface VectorStore {
    /** Persist or update a single entry with its pre-computed embedding. */
    suspend fun upsert(item: VectorStoreItem)

    /** Persist or update a batch of entries with their pre-computed embeddings. */
    suspend fun upsertAll(items: List<VectorStoreItem>)

    /** Return similarity-ranked results for the given query. */
    suspend fun search(query: MemoryQuery): List<RetrievedMemory>

    /** Remove the entry with the given [id], if present. */
    suspend fun delete(id: String)

    /** Remove all stored entries. */
    suspend fun clear()
}
