package dev.picon.mobile.ondevice.kataribenano.memory.engine

import dev.picon.mobile.ondevice.kataribenano.memory.model.EmbeddingVector
import kotlin.math.sqrt

/**
 * Deterministic, token-based embedding strategy that produces structured 64-dimensional
 * float vectors from input text.
 *
 * **Algorithm:**
 * 1. Tokenize the input text (lowercase, min length 3, stopwords removed).
 * 2. For each token, compute a deterministic float contribution per dimension using
 *    integer hashing (same mixing function as [FakeEmbeddingStrategy], applied per-token).
 * 3. Sum all token contributions into a 64-dimensional accumulator.
 * 4. L2-normalize the result to unit magnitude.
 *
 * Texts sharing tokens will produce vectors with partial alignment, making their cosine
 * similarity higher than completely unrelated texts. This prepares the pipeline for
 * Task 036 semantic retrieval without requiring any ML model or NLP library.
 *
 * **This is NOT semantic search.** Token overlap is literal and verbatim: "Seraphine"
 * and "the witch" produce unrelated vectors even if they refer to the same entity.
 * Synonym resolution requires real embeddings, deferred to Task 036+.
 *
 * Blank input or all-stopword input produces a zero vector (all 0.0f), which is stable
 * and deterministic but scores zero under cosine similarity.
 *
 * [FakeEmbeddingStrategy] remains available for test injection.
 */
class DeterministicEmbeddingStrategy : EmbeddingStrategy {

    override fun computeFor(text: String): EmbeddingVector {
        val tokens = tokenize(text)
        if (tokens.isEmpty()) {
            return EmbeddingVector(values = List(DIMENSIONS) { 0f })
        }

        val accumulated = FloatArray(DIMENSIONS) { 0f }
        for (token in tokens) {
            val tokenHash = token.hashCode()
            for (d in 0 until DIMENSIONS) {
                val mixed = tokenHash xor (d * 1664525 + 1013904223)
                accumulated[d] += (mixed.toFloat() / Int.MAX_VALUE.toFloat()).coerceIn(-1f, 1f)
            }
        }

        var magnitudeSq = 0f
        for (v in accumulated) {
            magnitudeSq += v * v
        }
        val magnitude = sqrt(magnitudeSq)

        return if (magnitude < 1e-10f) {
            EmbeddingVector(values = accumulated.toList())
        } else {
            EmbeddingVector(values = accumulated.map { it / magnitude })
        }
    }

    private fun tokenize(text: String): Set<String> =
        text.lowercase()
            .split(Regex("[^a-z0-9]+"))
            .filter { it.length >= 3 && it !in STOPWORDS }
            .toSet()

    companion object {
        const val DIMENSIONS = 64

        private val STOPWORDS = setOf(
            "the", "and", "was", "are", "for", "has", "had", "its",
            "but", "not", "this", "with", "from", "have", "that",
            "into", "will", "been", "were", "did", "can", "said",
            "also", "than", "then", "them", "they", "their",
            "she", "him", "his", "her", "our", "who", "one",
            "out", "all", "there", "when", "about",
        )
    }
}
