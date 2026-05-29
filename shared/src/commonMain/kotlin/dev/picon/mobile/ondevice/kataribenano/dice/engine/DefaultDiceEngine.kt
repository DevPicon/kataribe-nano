package dev.picon.mobile.ondevice.kataribenano.dice.engine

import dev.picon.mobile.ondevice.kataribenano.dice.model.AttributeRollResult
import dev.picon.mobile.ondevice.kataribenano.dice.model.D20CheckResult
import dev.picon.mobile.ondevice.kataribenano.dice.model.DiceCheck
import dev.picon.mobile.ondevice.kataribenano.dice.model.DiceRoll
import dev.picon.mobile.ondevice.kataribenano.dice.model.DiceRollResult
import dev.picon.mobile.ondevice.kataribenano.dice.model.DieRoll

class DefaultDiceEngine(
    private val randomProvider: RandomProvider = KotlinRandomProvider(),
) : DiceEngine {

    override fun roll(roll: DiceRoll): DiceRollResult {
        validate(roll)

        val dice = List(roll.diceCount) {
            DieRoll(
                sides = roll.sides,
                value = randomProvider.nextInt(
                    fromInclusive = 1,
                    untilExclusive = roll.sides + 1,
                ),
            )
        }

        return DiceRollResult(
            roll = roll,
            dice = dice,
            total = dice.sumOf { it.value } + roll.modifier,
        )
    }

    override fun resolve(check: DiceCheck): D20CheckResult {
        return rollD20(
            modifier = check.modifier,
            difficultyClass = check.difficultyClass,
        )
    }

    override fun rollD20(modifier: Int, difficultyClass: Int?): D20CheckResult {
        val result = roll(DiceRoll(diceCount = 1, sides = 20, modifier = modifier))
        val dieRoll = result.dice.single()

        return D20CheckResult(
            dieRoll = dieRoll,
            modifier = modifier,
            total = result.total,
            difficultyClass = difficultyClass,
            success = difficultyClass?.let { result.total >= it },
        )
    }

    override fun rollAttributeScore(): AttributeRollResult {
        val result = roll(DiceRoll(diceCount = 4, sides = 6))
        val rawRolls = result.dice.map { it.value }
        val droppedValue = rawRolls.minOrNull()
            ?: error("Attribute generation requires at least one die roll")
        val droppedIndex = rawRolls.indexOf(droppedValue)
        val keptValues = rawRolls.filterIndexed { index, _ -> index != droppedIndex }

        return AttributeRollResult(
            rawRolls = rawRolls,
            droppedValue = droppedValue,
            keptValues = keptValues,
            score = keptValues.sum(),
        )
    }

    private fun validate(roll: DiceRoll) {
        require(roll.sides > 0) {
            "Dice sides must be greater than 0. Received: ${roll.sides}"
        }
        require(roll.diceCount > 0) {
            "Dice count must be greater than 0. Received: ${roll.diceCount}"
        }
    }
}
