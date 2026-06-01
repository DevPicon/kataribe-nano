package dev.picon.mobile.ondevice.kataribenano.memory.engine

import dev.picon.mobile.ondevice.kataribenano.memory.model.EmbeddingVector

/**
 * Placeholder embedding strategy for architecture validation only.
 *
 * Produces a stable, deterministic float array from a text string using integer
 * hashing. The resulting vector carries NO semantic information — it cannot be
 * used for cosine similarity or meaningful nearest-neighbour search.
 *
 * This exists solely to satisfy the [EmbeddingVector] field required by
 * [dev.picon.mobile.ondevice.kataribenano.memory.model.VectorStoreItem]. The
 * [InMemoryVectorStore] ignores embedding values during search and uses
 * keyword-based scoring instead.
 *
 * Replace with a real embedding model (e.g., LiteRT embedding) when semantic
 * retrieval is introduced in a future task.
 */
object FakeEmbeddingStrategy : EmbeddingStrategy {

    private const val DIMENSIONS = 16

    override fun computeFor(text: String): EmbeddingVector {
        val hash = text.lowercase().trim().hashCode()
        val values = (0 until DIMENSIONS).map { i ->
            val mixed = hash xor (i * 1664525 + 1013904223)
            (mixed.toFloat() / Int.MAX_VALUE.toFloat()).coerceIn(-1f, 1f)
        }
        return EmbeddingVector(values = values)
    }
}
