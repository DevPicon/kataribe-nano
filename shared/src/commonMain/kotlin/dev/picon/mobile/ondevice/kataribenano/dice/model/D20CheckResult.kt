package dev.picon.mobile.ondevice.kataribenano.dice.model

data class D20CheckResult(
    val dieRoll: DieRoll = DieRoll(),
    val modifier: Int = 0,
    val total: Int = 0,
    val difficultyClass: Int? = null,
    val success: Boolean? = null,
)
