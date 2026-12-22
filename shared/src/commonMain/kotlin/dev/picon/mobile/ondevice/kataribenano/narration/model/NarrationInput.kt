package dev.picon.mobile.ondevice.kataribenano.narration.model

import dev.picon.mobile.ondevice.kataribenano.character.model.PlayerCharacter
import dev.picon.mobile.ondevice.kataribenano.narration.prompt.PromptFormat
import dev.picon.mobile.ondevice.kataribenano.story.model.SceneResolutionResult

data class NarrationInput(
    val resolution: SceneResolutionResult,
    val character: PlayerCharacter? = null,
    val recap: String = "",
    val prompt: String = "",
    val responseSchema: String? = null,
    val promptFormat: PromptFormat = PromptFormat.DEFAULT,
)
