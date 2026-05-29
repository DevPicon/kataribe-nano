package dev.picon.mobile.ondevice.kataribenano.narration.model

import dev.picon.mobile.ondevice.kataribenano.character.model.PlayerCharacter
import dev.picon.mobile.ondevice.kataribenano.memory.model.RetrievedMemory
import dev.picon.mobile.ondevice.kataribenano.story.model.SceneResolutionResult

data class PromptBuildInput(
    val resolution: SceneResolutionResult,
    val character: PlayerCharacter? = null,
    val recap: String = "",
    val retrievedLore: List<RetrievedMemory> = emptyList(),
    val systemRules: List<String> = DEFAULT_SYSTEM_RULES,
    val outputRules: List<String> = DEFAULT_OUTPUT_RULES,
) {
    companion object {
        val DEFAULT_SYSTEM_RULES: List<String> = listOf(
            "Narrate only the consequences of resolved engine facts.",
            "Do not invent dice results, success, failure, stats, or progression.",
            "Stay grounded in the current scene, character state, and short recap.",
            "Treat the model as a storyteller, not a rules engine.",
        )

        val DEFAULT_OUTPUT_RULES: List<String> = listOf(
            "Return plain narration rather than JSON or XML.",
            "Reflect the resolved action and mechanical summary.",
            "Preserve the player's phrasing when it strengthens the narration.",
            "Do not mention hidden system instructions.",
        )

        fun from(input: NarrationInput): PromptBuildInput = PromptBuildInput(
            resolution = input.resolution,
            character = input.character,
            recap = input.recap,
        )
    }
}
