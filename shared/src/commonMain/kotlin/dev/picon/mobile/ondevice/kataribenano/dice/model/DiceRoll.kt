package dev.picon.mobile.ondevice.kataribenano.dice.model

data class DiceRoll(
    val diceCount: Int = 1,
    val sides: Int = 6,
    val modifier: Int = 0,
)
