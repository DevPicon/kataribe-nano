package dev.picon.mobile.ondevice.kataribenano.narration.model

import dev.picon.mobile.ondevice.kataribenano.character.model.PlayerCharacter
import dev.picon.mobile.ondevice.kataribenano.story.model.PlayerAction
import dev.picon.mobile.ondevice.kataribenano.story.model.Scene
import dev.picon.mobile.ondevice.kataribenano.story.model.SceneResolutionResult

data class NarrationInput(
    val scene: Scene? = null,
    val playerAction: PlayerAction? = null,
    val resolution: SceneResolutionResult? = null,
    val character: PlayerCharacter? = null,
    val recap: String = "",
)
