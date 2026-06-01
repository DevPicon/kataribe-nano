package dev.picon.mobile.ondevice.kataribenano.memory.engine

import dev.picon.mobile.ondevice.kataribenano.memory.model.EmbeddingVector

/**
 * Contract for computing an [EmbeddingVector] from raw text.
 *
 * Implementations may use any strategy: hash-based placeholders for MVP,
 * on-device ML models for semantic retrieval, or remote services (if ever
 * allowed by the offline-first constraint).
 *
 * The [VectorStore] does not generate embeddings. Callers (or a future
 * EmbeddingService) must compute the vector before constructing a
 * [dev.picon.mobile.ondevice.kataribenano.memory.model.VectorStoreItem].
 *
 * See [DeterministicEmbeddingStrategy] for the current production default.
 * [FakeEmbeddingStrategy] remains available for test injection.
 */
interface EmbeddingStrategy {
    fun computeFor(text: String): EmbeddingVector
}
