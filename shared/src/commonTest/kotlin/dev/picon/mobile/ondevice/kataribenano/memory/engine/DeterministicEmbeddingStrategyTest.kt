package dev.picon.mobile.ondevice.kataribenano.memory.engine

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DeterministicEmbeddingStrategyTest {

    private val strategy = DeterministicEmbeddingStrategy()

    // --- Determinism ---

    @Test
    fun sameInputProducesSameVector() {
        val first = strategy.computeFor("Spoke with Seraphine in Ashwood Crossing.")
        val second = strategy.computeFor("Spoke with Seraphine in Ashwood Crossing.")
        assertEquals(first, second)
    }

    @Test
    fun blankInputIsDeterministic() {
        val first = strategy.computeFor("")
        val second = strategy.computeFor("")
        assertEquals(first, second)
    }

    @Test
    fun allStopwordsInputIsDeterministic() {
        val first = strategy.computeFor("the and was are")
        val second = strategy.computeFor("the and was are")
        assertEquals(first, second)
    }

    @Test
    fun allStopwordsInputProducesZeroVector() {
        val vector = strategy.computeFor("the and was are for has had its but not")
        assertEquals(64, vector.dimensions, "All-stopwords input must produce a 64-dimensional vector")
        assertTrue(vector.values.all { it == 0f }, "All-stopwords input must produce all-zero values")
        assertTrue(vector.values.all { it.isFinite() }, "All-stopwords values must be finite (no NaN, no Infinity)")
    }

    @Test
    fun duplicateTokensProduceSameVectorAsSingleToken() {
        val single = strategy.computeFor("seraphine")
        val repeated = strategy.computeFor("seraphine seraphine seraphine")
        assertEquals(
            single,
            repeated,
            "Duplicate tokens are deduplicated (Set semantics) — term frequency does not affect the vector",
        )
    }

    // --- Dimensionality ---

    @Test
    fun vectorDimensionIs64() {
        val vector = strategy.computeFor("Spoke with Seraphine in Ashwood Crossing.")
        assertEquals(64, vector.dimensions)
    }

    @Test
    fun blankInputProduces64DimensionZeroVector() {
        val vector = strategy.computeFor("")
        assertEquals(64, vector.dimensions)
        assertTrue(vector.values.all { it == 0f }, "Blank input must produce a zero vector")
    }

    // --- Diversity ---

    @Test
    fun differentTextProducesDifferentVectors() {
        val a = strategy.computeFor("Spoke with Seraphine in Ashwood Crossing.")
        val b = strategy.computeFor("Defeated Giant Rat in the Dark Cellar.")
        assertFalse(a == b, "Different texts must produce different vectors")
    }

    @Test
    fun caseInsensitiveInput() {
        val lower = strategy.computeFor("spoke with seraphine")
        val upper = strategy.computeFor("SPOKE WITH SERAPHINE")
        assertEquals(lower, upper, "Tokenization is case-insensitive; vectors must be identical")
    }

    // --- Normalization ---

    @Test
    fun normalizedVectorHasUnitMagnitude() {
        val vector = strategy.computeFor("Spoke with Seraphine in Ashwood Crossing.")
        val magnitudeSq = vector.values.fold(0f) { sum, v -> sum + v * v }
        assertTrue(
            kotlin.math.abs(magnitudeSq - 1f) < 1e-5f,
            "Non-empty input must produce a unit-magnitude vector, got magnitude² = $magnitudeSq",
        )
    }

    // --- Token overlap produces partial similarity ---

    @Test
    fun tokenOverlapProducesHigherSimilarityThanUnrelatedText() {
        // Both A and B contain "Seraphine" and "Ashwood" — their vectors should align more
        // than A and C (which share no tokens).
        val a = strategy.computeFor("Spoke with Seraphine in Ashwood Crossing.")
        val b = strategy.computeFor("Talked to Seraphine near Ashwood Forest.")
        val c = strategy.computeFor("Defeated Giant Rat in the Dark Cellar.")

        val simAB = dotProduct(a, b)
        val simAC = dotProduct(a, c)

        assertTrue(
            simAB > simAC,
            "Texts sharing tokens (Seraphine, Ashwood) must have higher similarity than unrelated texts. " +
                "simAB=$simAB simAC=$simAC",
        )
    }

    @Test
    fun singleSharedTokenProducesHigherSimilarityThanZeroShared() {
        val withSharedToken = strategy.computeFor("Spoke with Seraphine in the keep.")
        val seraphineOnly = strategy.computeFor("Seraphine was seen in Thornvale.")
        val unrelated = strategy.computeFor("The rat gnawed through the rope.")

        val simShared = dotProduct(withSharedToken, seraphineOnly)
        val simNone = dotProduct(withSharedToken, unrelated)

        assertTrue(
            simShared > simNone,
            "One shared token must produce higher similarity than zero shared tokens. " +
                "simShared=$simShared simNone=$simNone",
        )
    }

    // --- Finite values ---

    @Test
    fun outputValuesAreFinite() {
        val vector = strategy.computeFor("Spoke with Seraphine in Ashwood Crossing.")
        assertTrue(
            vector.values.all { it.isFinite() },
            "All embedding values must be finite (no NaN, no Infinity)",
        )
    }

    @Test
    fun blankInputValuesAreFinite() {
        val vector = strategy.computeFor("")
        assertTrue(
            vector.values.all { it.isFinite() },
            "Blank input must produce finite (zero) values",
        )
    }

    @Test
    fun longInputValuesAreFinite() {
        val longText = "Seraphine Aldric Harlan Mira Vael skeleton rat goblin " +
            "dungeon keep vault tower forest cellar crossing ".repeat(10)
        val vector = strategy.computeFor(longText)
        assertEquals(64, vector.dimensions)
        assertTrue(
            vector.values.all { it.isFinite() },
            "Long input must still produce finite values",
        )
    }

    // --- Helpers ---

    private fun dotProduct(a: dev.picon.mobile.ondevice.kataribenano.memory.model.EmbeddingVector,
                           b: dev.picon.mobile.ondevice.kataribenano.memory.model.EmbeddingVector): Float =
        a.values.zip(b.values).fold(0f) { sum, (x, y) -> sum + x * y }
}
