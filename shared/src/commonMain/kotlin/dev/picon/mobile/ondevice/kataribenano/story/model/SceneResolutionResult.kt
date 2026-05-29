package dev.picon.mobile.ondevice.kataribenano.story.model

import dev.picon.mobile.ondevice.kataribenano.dice.model.DiceResolution

data class SceneResolutionResult(
    val diceResolution: DiceResolution? = null,
    val success: Boolean = false,
    val mechanicalSummary: String = "",
)
