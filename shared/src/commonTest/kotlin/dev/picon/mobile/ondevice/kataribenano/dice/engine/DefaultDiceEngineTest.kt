package dev.picon.mobile.ondevice.kataribenano.dice.engine

import dev.picon.mobile.ondevice.kataribenano.dice.model.DiceCheck
import dev.picon.mobile.ondevice.kataribenano.dice.model.DiceRoll
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class DefaultDiceEngineTest {

    @Test
    fun singleDieResultIsWithinRange() {
        val engine = DefaultDiceEngine(FakeRandomProvider(3))

        val result = engine.roll(DiceRoll(diceCount = 1, sides = 6))

        assertEquals(1, result.dice.size)
        assertTrue(result.dice.single().value in 1..6)
    }

    @Test
    fun multipleDiceResultCountIsCorrect() {
        val engine = DefaultDiceEngine(FakeRandomProvider(1, 2, 3))

        val result = engine.roll(DiceRoll(diceCount = 3, sides = 8))

        assertEquals(3, result.dice.size)
    }

    @Test
    fun multipleDiceTotalIsCorrectWithFakeRandomProvider() {
        val engine = DefaultDiceEngine(FakeRandomProvider(2, 5, 1))

        val result = engine.roll(DiceRoll(diceCount = 3, sides = 6, modifier = 4))

        assertEquals(listOf(2, 5, 1), result.dice.map { it.value })
        assertEquals(12, result.total)
    }

    @Test
    fun d20CheckReturnsRollPlusModifier() {
        val engine = DefaultDiceEngine(FakeRandomProvider(15))

        val result = engine.resolve(DiceCheck(modifier = 3, difficultyClass = 18))

        assertEquals(15, result.dieRoll.value)
        assertEquals(3, result.modifier)
        assertEquals(18, result.total)
        assertEquals(18, result.difficultyClass)
        assertEquals(true, result.success)
    }

    @Test
    fun fourD6DropLowestReturnsExpectedBreakdown() {
        val engine = DefaultDiceEngine(FakeRandomProvider(6, 5, 4, 1))

        val result = engine.rollAttributeScore()

        assertEquals(listOf(6, 5, 4, 1), result.rawRolls)
        assertEquals(1, result.droppedValue)
        assertEquals(listOf(6, 5, 4), result.keptValues)
        assertEquals(15, result.score)
    }

    @Test
    fun invalidDieSidesThrowsError() {
        val engine = DefaultDiceEngine(FakeRandomProvider(1))

        val error = assertFailsWith<IllegalArgumentException> {
            engine.roll(DiceRoll(diceCount = 1, sides = 0))
        }

        assertEquals("Dice sides must be greater than 0. Received: 0", error.message)
    }

    @Test
    fun invalidDiceCountThrowsError() {
        val engine = DefaultDiceEngine(FakeRandomProvider(1))

        val error = assertFailsWith<IllegalArgumentException> {
            engine.roll(DiceRoll(diceCount = 0, sides = 6))
        }

        assertEquals("Dice count must be greater than 0. Received: 0", error.message)
    }

    private class FakeRandomProvider(
        private vararg val values: Int,
    ) : RandomProvider {
        private var index: Int = 0

        override fun nextInt(fromInclusive: Int, untilExclusive: Int): Int {
            val nextValue = values.getOrNull(index)
                ?: error("No fake random value available at index $index")

            index += 1

            require(nextValue in fromInclusive until untilExclusive) {
                "Fake random value $nextValue is outside expected range [$fromInclusive, $untilExclusive)"
            }

            return nextValue
        }
    }
}
