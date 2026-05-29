package dev.picon.mobile.ondevice.kataribenano.dice.model

data class AttributeRollResult(
    val rawRolls: List<Int> = emptyList(),
    val droppedValue: Int = 0,
    val keptValues: List<Int> = emptyList(),
    val score: Int = 0,
)
