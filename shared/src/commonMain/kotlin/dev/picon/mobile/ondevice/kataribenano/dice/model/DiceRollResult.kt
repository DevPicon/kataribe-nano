package dev.picon.mobile.ondevice.kataribenano.dice.model

data class DiceRollResult(
    val roll: DiceRoll = DiceRoll(),
    val dice: List<DieRoll> = emptyList(),
    val total: Int = 0,
)
