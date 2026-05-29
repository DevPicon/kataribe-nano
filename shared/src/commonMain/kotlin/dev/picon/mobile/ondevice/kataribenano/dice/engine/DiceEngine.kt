package dev.picon.mobile.ondevice.kataribenano.dice.engine

import dev.picon.mobile.ondevice.kataribenano.dice.model.AttributeRollResult
import dev.picon.mobile.ondevice.kataribenano.dice.model.D20CheckResult
import dev.picon.mobile.ondevice.kataribenano.dice.model.DiceCheck
import dev.picon.mobile.ondevice.kataribenano.dice.model.DiceRoll
import dev.picon.mobile.ondevice.kataribenano.dice.model.DiceRollResult

interface DiceEngine {
    fun roll(roll: DiceRoll): DiceRollResult

    fun resolve(check: DiceCheck): D20CheckResult

    fun rollD20(modifier: Int = 0, difficultyClass: Int? = null): D20CheckResult

    fun rollAttributeScore(): AttributeRollResult
}
