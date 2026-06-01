package dev.picon.mobile.ondevice.kataribenano.memory.engine

import dev.picon.mobile.ondevice.kataribenano.memory.model.EmbeddingVector
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class CosineSimilarityTest {

    // --- A: identical vectors → score ≈ 1.0 ---

    @Test
    fun identicalVectorsProduceScoreOfOne() {
        val v = EmbeddingVector(listOf(1f, 0f, 0f, 0f))
        val result = CosineSimilarity.compute(v, v)
        assertTrue(
            kotlin.math.abs(result - 1f) < 1e-5f,
            "Identical vectors must produce cosine similarity ≈ 1.0, got $result",
        )
    }

    @Test
    fun identicalNonUnitVectorsProduceScoreOfOne() {
        val v = EmbeddingVector(listOf(3f, 4f, 0f))
        val result = CosineSimilarity.compute(v, v)
        assertTrue(
            kotlin.math.abs(result - 1f) < 1e-5f,
            "Identical non-unit vectors must produce cosine similarity ≈ 1.0, got $result",
        )
    }

    // --- B: orthogonal vectors → score ≈ 0.0 ---

    @Test
    fun orthogonalVectorsProduceScoreOfZero() {
        val a = EmbeddingVector(listOf(1f, 0f))
        val b = EmbeddingVector(listOf(0f, 1f))
        val result = CosineSimilarity.compute(a, b)
        assertTrue(
            kotlin.math.abs(result) < 1e-5f,
            "Orthogonal vectors must produce cosine similarity ≈ 0.0, got $result",
        )
    }

    // --- C: zero vector → 0f ---

    @Test
    fun leftZeroVectorReturnsZero() {
        val zero = EmbeddingVector(listOf(0f, 0f, 0f))
        val nonZero = EmbeddingVector(listOf(1f, 2f, 3f))
        assertEquals(0f, CosineSimilarity.compute(zero, nonZero))
    }

    @Test
    fun rightZeroVectorReturnsZero() {
        val nonZero = EmbeddingVector(listOf(1f, 2f, 3f))
        val zero = EmbeddingVector(listOf(0f, 0f, 0f))
        assertEquals(0f, CosineSimilarity.compute(nonZero, zero))
    }

    @Test
    fun bothZeroVectorsReturnZero() {
        val zero = EmbeddingVector(listOf(0f, 0f))
        assertEquals(0f, CosineSimilarity.compute(zero, zero))
    }

    // --- D: mismatched dimensions → 0f ---

    @Test
    fun dimensionMismatchReturnsZero() {
        val dim4 = EmbeddingVector(listOf(1f, 0f, 0f, 0f))
        val dim3 = EmbeddingVector(listOf(1f, 0f, 0f))
        assertEquals(0f, CosineSimilarity.compute(dim4, dim3))
        assertEquals(0f, CosineSimilarity.compute(dim3, dim4))
    }

    // --- E: opposite vectors → negative score ---

    @Test
    fun oppositeVectorsProduceNegativeScore() {
        val a = EmbeddingVector(listOf(1f, 0f, 0f))
        val b = EmbeddingVector(listOf(-1f, 0f, 0f))
        val result = CosineSimilarity.compute(a, b)
        assertTrue(
            kotlin.math.abs(result - (-1f)) < 1e-5f,
            "Opposite vectors must produce cosine similarity ≈ -1.0, got $result",
        )
    }

    // --- F: NaN / Infinity safety ---

    @Test
    fun nanInputReturnsZero() {
        val nan = EmbeddingVector(listOf(Float.NaN, 1f, 0f))
        val normal = EmbeddingVector(listOf(1f, 0f, 0f))
        val result = CosineSimilarity.compute(nan, normal)
        assertTrue(result.isFinite(), "NaN input must produce a finite result, got $result")
    }

    @Test
    fun infinityInputReturnsZero() {
        val inf = EmbeddingVector(listOf(Float.POSITIVE_INFINITY, 1f))
        val normal = EmbeddingVector(listOf(1f, 1f))
        val result = CosineSimilarity.compute(inf, normal)
        assertTrue(result.isFinite(), "Infinity input must produce a finite result, got $result")
    }

    // --- Result is always in valid range ---

    @Test
    fun resultIsAlwaysInValidRange() {
        val a = EmbeddingVector(listOf(0.6f, 0.8f))
        val b = EmbeddingVector(listOf(-0.8f, 0.6f))
        val result = CosineSimilarity.compute(a, b)
        assertTrue(result in -1f..1f, "Result must be in [-1, 1], got $result")
    }
}
