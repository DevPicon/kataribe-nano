package dev.picon.mobile.ondevice.kataribenano.narration.prompt

import dev.picon.mobile.ondevice.kataribenano.story.model.ActionType
import dev.picon.mobile.ondevice.kataribenano.story.model.SceneResolutionResult

internal object NarrativeIntentBuilder {
    fun build(resolution: SceneResolutionResult): String {
        val subject = resolution.action.target?.displayName ?: "the scene"
        val lens =
            when (resolution.action.type) {
                ActionType.TALK -> {
                    "Use an in-character voice for the exchange with $subject; reveal only " +
                        "supplied knowledge."
                }

                ActionType.INSPECT -> {
                    "Describe the examination of $subject using known scene detail and supplied " +
                        "clues only."
                }

                ActionType.ATTACK -> {
                    "Describe the resolved attack on $subject, without adding injury, death or " +
                        "retaliation."
                }

                ActionType.CAST_SPELL -> {
                    "Describe the resolved casting attempt, without adding powers or world " +
                        "effects."
                }

                ActionType.USE_ITEM -> {
                    "Describe the engine-authorized interaction with $subject; do not assume " +
                        "item use succeeded."
                }

                ActionType.SNEAK -> {
                    "Convey the tension of the resolved stealth attempt without inventing " +
                        "discovery or pursuit."
                }

                ActionType.CUSTOM -> {
                    "Respond to the player's request within Engine Authority; a question is not " +
                        "an action."
                }
            }
        val outcome =
            if (resolution.success) {
                "The engine reports success for this resolution only."
            } else {
                "The engine reports failure; do not reverse it or add punishment."
            }
        return "$lens $outcome"
    }
}
