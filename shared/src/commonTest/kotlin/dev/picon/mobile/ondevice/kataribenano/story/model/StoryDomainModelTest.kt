package dev.picon.mobile.ondevice.kataribenano.story.model

import dev.picon.mobile.ondevice.kataribenano.character.model.CharacterClass
import dev.picon.mobile.ondevice.kataribenano.character.model.CharacterStats
import dev.picon.mobile.ondevice.kataribenano.character.model.PlayerCharacter
import dev.picon.mobile.ondevice.kataribenano.dice.model.DiceRoll
import dev.picon.mobile.ondevice.kataribenano.dice.model.DiceRollResult
import dev.picon.mobile.ondevice.kataribenano.dice.model.DieRoll
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class StoryDomainModelTest {

    @Test
    fun actionTypeIncludesRequiredMvpActions() {
        val expectedTypes = setOf(
            ActionType.ATTACK,
            ActionType.INSPECT,
            ActionType.TALK,
            ActionType.USE_ITEM,
            ActionType.CAST_SPELL,
            ActionType.SNEAK,
            ActionType.CUSTOM,
        )

        assertEquals(expectedTypes, ActionType.entries.toSet())
    }

    @Test
    fun playerActionPreservesStructuredTypeAndRawInput() {
        val target = ActionTarget(
            type = ActionTargetType.NPC,
            id = "innkeeper",
            displayName = "Innkeeper",
        )

        val action = PlayerAction.create(
            type = ActionType.TALK,
            rawInput = " Ask the innkeeper about the ruins ",
            target = target,
            metadata = mapOf("source" to "chip+text"),
        )

        assertEquals(ActionType.TALK, action.type)
        assertEquals("Ask the innkeeper about the ruins", action.rawInput)
        assertEquals(target, action.target)
        assertEquals("chip+text", action.metadata["source"])
    }

    @Test
    fun blankPlayerActionInputIsRejected() {
        val error = assertFailsWith<IllegalArgumentException> {
            PlayerAction(type = ActionType.ATTACK, rawInput = "   ")
        }

        assertEquals("Player action raw input must not be blank.", error.message)
    }

    @Test
    fun sceneCanBeConstructedWithExpectedFields() {
        val scene = Scene.create(
            id = "gate",
            title = "North Gate",
            description = "Rain darkens the old stone archway.",
            availableActions = listOf(ActionType.INSPECT, ActionType.TALK, ActionType.SNEAK),
            suggestedTargets = listOf(
                ActionTarget(
                    type = ActionTargetType.OBJECT,
                    id = "gate-chain",
                    displayName = "Gate chain",
                )
            ),
        )

        assertEquals("gate", scene.id)
        assertEquals("North Gate", scene.title)
        assertEquals(3, scene.availableActions.size)
        assertEquals("Gate chain", scene.suggestedTargets.single().displayName)
    }

    @Test
    fun sceneResolutionPlaceholdersCanBeConstructedForResolverWork() {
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
        val scene = Scene.create(
            id = "vault",
            title = "Hidden Vault",
            description = "A sealed chamber waits under the manor.",
        )
        val action = PlayerAction.create(
            type = ActionType.INSPECT,
            rawInput = "Check the lock for traps",
            target = ActionTarget(
                type = ActionTargetType.OBJECT,
                displayName = "Vault lock",
            ),
        )
        val request = SceneResolutionRequest(
            scene = scene,
            action = action,
            character = character,
            recentEntries = listOf(
                StoryEntry(
                    id = "n1",
                    type = StoryEntryType.NARRATION,
                    text = "The manor groans around you.",
                )
            ),
        )
        val diceResolution = DiceRollResult(
            roll = DiceRoll(diceCount = 1, sides = 20, modifier = 3),
            dice = listOf(DieRoll(sides = 20, value = 14)),
            total = 17,
        )

        val result = SceneResolutionResult(
            scene = scene,
            action = action,
            diceResolution = diceResolution,
            success = true,
            mechanicalSummary = "Trap detected before it triggers.",
            storyEntries = listOf(
                StoryEntry(
                    id = "d1",
                    type = StoryEntryType.DICE_RESULT,
                    text = "Investigation check 17 vs DC 15",
                    diceResolution = diceResolution,
                )
            ),
        )

        assertEquals(scene, request.scene)
        assertEquals(character, request.character)
        assertEquals(action, result.action)
        assertTrue(result.success)
        assertEquals(17, result.diceResolution?.total)
        assertEquals(StoryEntryType.DICE_RESULT, result.storyEntries.single().type)
    }

    @Test
    fun storyEntryTypesCoverRequiredUiCategories() {
        val expectedTypes = setOf(
            StoryEntryType.NARRATION,
            StoryEntryType.PLAYER_ACTION,
            StoryEntryType.SYSTEM_PROMPT,
            StoryEntryType.DICE_RESULT,
        )

        assertEquals(expectedTypes, StoryEntryType.entries.toSet())
    }

    @Test
    fun playerActionEntriesRequireEmbeddedAction() {
        val error = assertFailsWith<IllegalArgumentException> {
            StoryEntry(
                id = "p1",
                type = StoryEntryType.PLAYER_ACTION,
                text = "Open the chest.",
            )
        }

        assertEquals("Player action entries must include a player action.", error.message)
    }

    @Test
    fun diceResultEntriesRequireDiceResolution() {
        val error = assertFailsWith<IllegalArgumentException> {
            StoryEntry(
                id = "d1",
                type = StoryEntryType.DICE_RESULT,
                text = "Rolled for stealth.",
            )
        }

        assertEquals("Dice result entries must include dice resolution data.", error.message)
    }
}
