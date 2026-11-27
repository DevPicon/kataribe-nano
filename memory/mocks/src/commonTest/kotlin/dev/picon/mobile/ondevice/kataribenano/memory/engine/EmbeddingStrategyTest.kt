package dev.picon.mobile.ondevice.kataribenano.memory.engine

import dev.picon.mobile.ondevice.kataribenano.memory.model.EmbeddingVector
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class EmbeddingStrategyTest {

    @Test
    fun fakeEmbeddingStrategyImplementsEmbeddingStrategy() {
        val strategy: EmbeddingStrategy = FakeEmbeddingStrategy
        val vector = strategy.computeFor("Spoke with Seraphine in Ashwood Crossing.")
        assertEquals(16, vector.dimensions)
    }

    @Test
    fun customStrategyCanReplaceDefault() {
        var called = false
        val custom = object : EmbeddingStrategy {
            override fun computeFor(text: String): EmbeddingVector {
                called = true
                return EmbeddingVector(values = List(16) { 0.5f })
            }
        }
        val vector = custom.computeFor("Defeated Giant Rat in The Cellar.")
        assertTrue(called, "Custom strategy must be invoked by computeFor.")
        assertEquals(16, vector.dimensions)
    }

    @Test
    fun fakeEmbeddingStrategyRemainsDeteministic() {
        val strategy: EmbeddingStrategy = FakeEmbeddingStrategy
        val first = strategy.computeFor("Defeated Timber Wolf in Dark Forest.")
        val second = strategy.computeFor("Defeated Timber Wolf in Dark Forest.")
        assertEquals(first, second)
    }

    @Test
    fun fakeEmbeddingStrategyProducesDifferentVectorsForDifferentInputs() {
        val strategy: EmbeddingStrategy = FakeEmbeddingStrategy
        val a = strategy.computeFor("Spoke with Seraphine.")
        val b = strategy.computeFor("Defeated Giant Rat.")
        assertFalse(a == b)
    }
}
