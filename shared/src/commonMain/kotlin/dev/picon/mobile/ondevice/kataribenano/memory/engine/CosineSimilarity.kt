package dev.picon.mobile.ondevice.kataribenano.memory.engine

import dev.picon.mobile.ondevice.kataribenano.memory.model.EmbeddingVector
import kotlin.math.sqrt

/**
 * Computes cosine similarity between two [EmbeddingVector] values.
 *
 * Result is in [-1f, +1f]. Gracefully handles zero vectors, dimension mismatches,
 * and non-finite inputs — all degenerate cases return 0f without throwing.
 */
internal object CosineSimilarity {

    fun compute(left: EmbeddingVector, right: EmbeddingVector): Float {
        if (left.dimensions != right.dimensions) return 0f

        var dot = 0f
        var magLeft = 0f
        var magRight = 0f

        for (i in left.values.indices) {
            val l = left.values[i]
            val r = right.values[i]
            dot += l * r
            magLeft += l * l
            magRight += r * r
        }

        val magnitude = sqrt(magLeft) * sqrt(magRight)

        if (!magnitude.isFinite() || magnitude < 1e-10f) return 0f

        val result = dot / magnitude
        return if (result.isFinite()) result.coerceIn(-1f, 1f) else 0f
    }
}
