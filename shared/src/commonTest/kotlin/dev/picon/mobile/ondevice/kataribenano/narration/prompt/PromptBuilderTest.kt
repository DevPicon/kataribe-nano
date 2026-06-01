package dev.picon.mobile.ondevice.kataribenano.narration.prompt

import dev.picon.mobile.ondevice.kataribenano.character.model.CharacterClass
import dev.picon.mobile.ondevice.kataribenano.character.model.CharacterStats
import dev.picon.mobile.ondevice.kataribenano.character.model.PlayerCharacter
import dev.picon.mobile.ondevice.kataribenano.dice.model.DiceRoll
import dev.picon.mobile.ondevice.kataribenano.dice.model.DiceRollResult
import dev.picon.mobile.ondevice.kataribenano.dice.model.DieRoll
import dev.picon.mobile.ondevice.kataribenano.narration.model.NarrationInput
import dev.picon.mobile.ondevice.kataribenano.narration.model.PromptBuildInput
import dev.picon.mobile.ondevice.kataribenano.story.model.ActionTarget
import dev.picon.mobile.ondevice.kataribenano.story.model.ActionTargetType
import dev.picon.mobile.ondevice.kataribenano.story.model.ActionType
import dev.picon.mobile.ondevice.kataribenano.story.model.PlayerAction
import dev.picon.mobile.ondevice.kataribenano.story.model.Scene
import dev.picon.mobile.ondevice.kataribenano.story.model.SceneResolutionResult
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class PromptBuilderTest {

    @Test
    fun eachFormatIncludesAllRequiredSections() {
        val input = promptBuildInput()

        buildersByFormat().forEach { (format, builder) ->
            val prompt = builder.build(input)

            requiredMarkersFor(format).forEach { marker ->
                assertTrue(prompt.contains(marker), "Expected $format prompt to contain section marker: $marker")
            }
        }
    }

    @Test
    fun eachFormatIncludesResolvedDiceResultData() {
        val input = promptBuildInput()

        buildersByFormat().forEach { (format, builder) ->
            val prompt = builder.build(input)

            assertTrue(
                prompt.contains("Sneak check on Half-asleep guard succeeds (15 vs DC 14)."),
                "Expected $format prompt to include the resolved mechanical summary.",
            )
            assertTrue(prompt.contains("15"), "Expected $format prompt to include the resolved total.")
            assertTrue(prompt.contains("14"), "Expected $format prompt to include the difficulty class.")
            assertTrue(prompt.contains("1d20+3"), "Expected $format prompt to include dice notation.")
        }
    }

    @Test
    fun eachFormatPreservesRawPlayerInput() {
        val input = promptBuildInput(rawInput = "Slip past the guard, then hide behind the cart!")

        buildersByFormat().forEach { (format, builder) ->
            val prompt = builder.build(input)

            assertTrue(
                prompt.contains("Slip past the guard, then hide behind the cart!"),
                "Expected $format prompt to preserve the raw player input.",
            )
        }
    }

    @Test
    fun promptBuildingDoesNotRequireFullTranscriptHistory() {
        val input = PromptBuildInput(
            resolution = SceneResolutionResult(
                scene = Scene.create(
                    id = "ruins",
                    title = "Ruined Chapel",
                    description = "Broken pews lie beneath a sagging roof.",
                ),
                action = PlayerAction.create(
                    type = ActionType.INSPECT,
                    rawInput = "Inspect the altar for symbols",
                ),
                success = false,
                mechanicalSummary = "Inspect result is unresolved because no dice data was provided yet.",
            ),
        )

        buildersByFormat().forEach { (format, builder) ->
            val prompt = builder.build(input)

            assertTrue(prompt.isNotBlank(), "Expected $format prompt to build without transcript history.")
            assertTrue(prompt.contains("No recap provided."), "Expected $format prompt to include recap fallback.")
            assertTrue(
                prompt.contains("No dice resolution provided."),
                "Expected $format prompt to build without dice history entries.",
            )
        }
    }

    @Test
    fun promptBuildInputCanBeCreatedFromNarrationInput() {
        val narrationInput = NarrationInput(
            resolution = promptBuildInput().resolution,
            character = promptBuildInput().character,
            recap = promptBuildInput().recap,
        )

        val promptInput = PromptBuildInput.from(narrationInput)

        assertEquals(narrationInput.resolution, promptInput.resolution)
        assertEquals(narrationInput.character, promptInput.character)
        assertEquals(narrationInput.recap, promptInput.recap)
    }

    private fun buildersByFormat(): Map<PromptFormat, PromptBuilder> = mapOf(
        PromptFormat.MARKDOWN_SECTIONS to MarkdownPromptBuilder(),
        PromptFormat.XML_TAGS to XmlPromptBuilder(),
        PromptFormat.JSON_BLOCK to JsonPromptBuilder(),
    )

    @Test
    fun markdownSectionsFollowCanonicalOrder() {
        val prompt = MarkdownPromptBuilder().build(promptBuildInput())
        val diceIndex = prompt.indexOf("## Resolved Dice/Result Data")
        val intentIndex = prompt.indexOf("## Narrative Intent")
        val rulesIndex = prompt.indexOf("## Output Rules")
        assertTrue(diceIndex < intentIndex, "Narrative Intent must follow Resolved Dice/Result Data.")
        assertTrue(intentIndex < rulesIndex, "Output Rules must follow Narrative Intent.")
    }

    private fun requiredMarkersFor(format: PromptFormat): List<String> = when (format) {
        PromptFormat.MARKDOWN_SECTIONS -> listOf(
            "## System Rules",
            "## Character State",
            "## Current Scene",
            "## Player Action",
            "## Resolved Dice/Result Data",
            "## Narrative Intent",
            "## Short Recap",
            "## Output Rules",
        )
        PromptFormat.XML_TAGS -> listOf(
            "<system_rules>",
            "<character_state>",
            "<current_scene>",
            "<player_action>",
            "<resolved_dice_result_data>",
            "<narrative_intent>",
            "<short_recap>",
            "<output_rules>",
        )
        PromptFormat.JSON_BLOCK -> listOf(
            "\"system_rules\":",
            "\"character_state\":",
            "\"current_scene\":",
            "\"player_action\":",
            "\"resolved_dice_result_data\":",
            "\"narrative_intent\":",
            "\"short_recap\":",
            "\"output_rules\":",
        )
    }

    private fun promptBuildInput(
        rawInput: String = "Slip past the guard and hug the wall",
    ): PromptBuildInput {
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
                availableActions = listOf(ActionType.SNEAK, ActionType.TALK, ActionType.INSPECT),
                suggestedTargets = listOf(
                    ActionTarget(
                        type = ActionTargetType.NPC,
                        id = "guard",
                        displayName = "Half-asleep guard",
                    ),
                ),
            ),
            action = PlayerAction.create(
                type = ActionType.SNEAK,
                rawInput = rawInput,
                target = ActionTarget(
                    type = ActionTargetType.NPC,
                    id = "guard",
                    displayName = "Half-asleep guard",
                ),
            ),
            diceResolution = DiceRollResult(
                roll = DiceRoll(diceCount = 1, sides = 20, modifier = 3),
                dice = listOf(DieRoll(sides = 20, value = 12)),
                total = 15,
            ),
            difficultyClass = 14,
            success = true,
            mechanicalSummary = "Sneak check on Half-asleep guard succeeds (15 vs DC 14).",
        )

        return PromptBuildInput(
            resolution = resolution,
            character = character,
            recap = "The courtyard has gone quiet after the bell.",
        )
    }
}
