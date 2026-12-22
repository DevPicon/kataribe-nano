package dev.picon.mobile.ondevice.kataribenano.memory.model

import kotlinx.serialization.Serializable

/**
 * Pairs a [MemoryEntry] with its pre-computed [EmbeddingVector] for storage in a [VectorStore].
 *
 * The caller (or a future EmbeddingService) is responsible for computing the embedding before
 * calling [dev.picon.mobile.ondevice.kataribenano.memory.engine.VectorStore.upsert]. The
 * VectorStore does not generate embeddings; it only persists and searches them.
 */
@Serializable
data class VectorStoreItem(
    val entry: MemoryEntry,
    val embedding: EmbeddingVector,
)
