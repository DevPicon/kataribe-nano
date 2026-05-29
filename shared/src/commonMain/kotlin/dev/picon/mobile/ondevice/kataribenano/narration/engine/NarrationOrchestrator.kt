package dev.picon.mobile.ondevice.kataribenano.narration.engine

import dev.picon.mobile.ondevice.kataribenano.character.model.PlayerCharacter
import dev.picon.mobile.ondevice.kataribenano.memory.model.RetrievedMemory
import dev.picon.mobile.ondevice.kataribenano.narration.model.NarrationInput
import dev.picon.mobile.ondevice.kataribenano.narration.model.NarrationOutput
import dev.picon.mobile.ondevice.kataribenano.narration.model.PromptBuildInput
import dev.picon.mobile.ondevice.kataribenano.narration.prompt.PromptBuilderFactory
import dev.picon.mobile.ondevice.kataribenano.narration.prompt.PromptFormat
import dev.picon.mobile.ondevice.kataribenano.story.model.SceneResolutionResult

class NarrationOrchestrator(
    private val narrator: LocalNarrator,
    private val promptBuilderFactory: PromptBuilderFactory = PromptBuilderFactory(),
    private val defaultPromptFormat: PromptFormat = PromptFormat.DEFAULT,
) {
    suspend fun narrate(
        resolution: SceneResolutionResult,
        character: PlayerCharacter? = null,
        recap: String = "",
        retrievedLore: List<RetrievedMemory> = emptyList(),
        promptFormat: PromptFormat = defaultPromptFormat,
    ): NarrationOutput {
        val prompt = promptBuilderFactory.create(promptFormat).build(
            PromptBuildInput(
                resolution = resolution,
                character = character,
                recap = recap,
                retrievedLore = retrievedLore,
            ),
        )
        val narrationInput = NarrationInput(
            resolution = resolution,
            character = character,
            recap = recap,
            prompt = prompt,
            promptFormat = promptFormat,
        )
        val output = narrator.narrate(narrationInput)

        return output.copy(prompt = prompt)
    }
}
