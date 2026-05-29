package dev.picon.mobile.ondevice.kataribenano.narration.model

import dev.picon.mobile.ondevice.kataribenano.character.model.CharacterClass
import dev.picon.mobile.ondevice.kataribenano.character.model.CharacterStats
import dev.picon.mobile.ondevice.kataribenano.character.model.PlayerCharacter
import dev.picon.mobile.ondevice.kataribenano.narration.prompt.PromptFormat
import dev.picon.mobile.ondevice.kataribenano.story.model.ActionTarget
import dev.picon.mobile.ondevice.kataribenano.story.model.ActionTargetType
import dev.picon.mobile.ondevice.kataribenano.story.model.ActionType
import dev.picon.mobile.ondevice.kataribenano.story.model.PlayerAction
import dev.picon.mobile.ondevice.kataribenano.story.model.Scene
import dev.picon.mobile.ondevice.kataribenano.story.model.SceneResolutionResult
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class NarrationContractTest {

    @Test
    fun narrationInputCentersResolvedFactsForNarrator() {
        val character = PlayerCharacter.create(
            name = "Mira",
            characterClass = CharacterClass.ROGUE,
            stats = CharacterStats(
                strength = 10,
                dexterity = 16,
                constitution = 12,
                intelligence = 13,
                wisdom = 11,
                charisma = 9,
            ),
        )
        val resolution = SceneResolutionResult(
            scene = Scene.create(
                id = "gate",
                title = "North Gate",
                description = "Rain darkens the old stone archway.",
            ),
            action = PlayerAction.create(
                type = ActionType.SNEAK,
                rawInput = "Slip past the guard and hug the wall",
                target = ActionTarget(
                    type = ActionTargetType.NPC,
                    id = "guard",
                    displayName = "Half-asleep guard",
                ),
            ),
            difficultyClass = 14,
            success = true,
            mechanicalSummary = "Sneak check on Half-asleep guard succeeds (15 vs DC 14).",
        )

        val input = NarrationInput(
            resolution = resolution,
            character = character,
            recap = "The courtyard has gone quiet after the bell.",
        )

        assertEquals(resolution, input.resolution)
        assertEquals(ActionType.SNEAK, input.resolution.action.type)
        assertEquals("Slip past the guard and hug the wall", input.resolution.action.rawInput)
        assertTrue(input.resolution.success)
        assertEquals("", input.prompt)
        assertEquals(PromptFormat.MARKDOWN_SECTIONS, input.promptFormat)
    }
}
