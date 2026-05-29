package dev.picon.mobile.ondevice.kataribenano.narration.engine

import dev.picon.mobile.ondevice.kataribenano.narration.model.NarrationInput
import dev.picon.mobile.ondevice.kataribenano.narration.model.NarrationOutput

class FakeLocalNarrator : LocalNarrator {

    override suspend fun narrate(input: NarrationInput): NarrationOutput {
        val resolution = input.resolution
        val lines = buildList {
            resolution.scene?.title
                ?.takeIf { it.isNotBlank() }
                ?.let { add("Scene: $it.") }

            input.character?.name
                ?.takeIf { it.isNotBlank() }
                ?.let { add("Actor: $it.") }

            add("Action: ${resolution.action.type.name}.")

            resolution.action.rawInput
                .takeIf { it.isNotBlank() }
                ?.let { add("Intent: $it.") }

            resolution.action.target?.displayName
                ?.takeIf { it.isNotBlank() }
                ?.let { add("Target: $it.") }

            add("Outcome: ${if (resolution.success) "success" else "failure"}.")

            resolution.mechanicalSummary
                .takeIf { it.isNotBlank() }
                ?.let { add("Mechanics: $it") }

            input.recap
                .takeIf { it.isNotBlank() }
                ?.let { add("Recap: $it") }
        }

        return NarrationOutput(text = lines.joinToString(separator = " "))
    }
}
