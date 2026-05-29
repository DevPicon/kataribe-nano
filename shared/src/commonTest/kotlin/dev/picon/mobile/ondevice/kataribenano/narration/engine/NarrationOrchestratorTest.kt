package dev.picon.mobile.ondevice.kataribenano.narration.engine

import dev.picon.mobile.ondevice.kataribenano.character.model.CharacterClass
import dev.picon.mobile.ondevice.kataribenano.character.model.CharacterStats
import dev.picon.mobile.ondevice.kataribenano.character.model.PlayerCharacter
import dev.picon.mobile.ondevice.kataribenano.dice.model.DiceRoll
import dev.picon.mobile.ondevice.kataribenano.dice.model.DiceRollResult
import dev.picon.mobile.ondevice.kataribenano.dice.model.DieRoll
import dev.picon.mobile.ondevice.kataribenano.memory.model.MemoryEntry
import dev.picon.mobile.ondevice.kataribenano.memory.model.RetrievedMemory
import dev.picon.mobile.ondevice.kataribenano.narration.model.NarrationInput
import dev.picon.mobile.ondevice.kataribenano.narration.model.NarrationOutput
import dev.picon.mobile.ondevice.kataribenano.narration.prompt.PromptFormat
import dev.picon.mobile.ondevice.kataribenano.story.model.ActionTarget
import dev.picon.mobile.ondevice.kataribenano.story.model.ActionTargetType
import dev.picon.mobile.ondevice.kataribenano.story.model.ActionType
import dev.picon.mobile.ondevice.kataribenano.story.model.PlayerAction
import dev.picon.mobile.ondevice.kataribenano.story.model.Scene
import dev.picon.mobile.ondevice.kataribenano.story.model.SceneResolutionResult
import kotlin.coroutines.Continuation
import kotlin.coroutines.CoroutineContext
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.coroutines.startCoroutine
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class NarrationOrchestratorTest {

    @Test
    fun orchestratorUsesMarkdownSectionsByDefault() {
        val narrator = RecordingLocalNarrator()
        val output = runSuspend {
            NarrationOrchestrator(narrator = narrator).narrate(
                resolution = successfulResolution(),
                character = rogue(),
                recap = recap(),
            )
        }

        val input = assertNotNull(narrator.lastInput)

        assertEquals(PromptFormat.MARKDOWN_SECTIONS, input.promptFormat)
        assertContains(input.prompt, "## Player Action")
        assertContains(output.prompt, "## Resolved Dice/Result Data")
    }

    @Test
    fun orchestratorCanUseXmlTags() {
        val narrator = RecordingLocalNarrator()

        runSuspend {
            NarrationOrchestrator(narrator = narrator).narrate(
                resolution = successfulResolution(),
                character = rogue(),
                recap = recap(),
                promptFormat = PromptFormat.XML_TAGS,
            )
        }

        val input = assertNotNull(narrator.lastInput)
        assertEquals(PromptFormat.XML_TAGS, input.promptFormat)
        assertContains(input.prompt, "<player_action>")
    }

    @Test
    fun orchestratorCanUseJsonBlock() {
        val narrator = RecordingLocalNarrator()

        runSuspend {
            NarrationOrchestrator(narrator = narrator).narrate(
                resolution = successfulResolution(),
                character = rogue(),
                recap = recap(),
                promptFormat = PromptFormat.JSON_BLOCK,
            )
        }

        val input = assertNotNull(narrator.lastInput)
        assertEquals(PromptFormat.JSON_BLOCK, input.promptFormat)
        assertContains(input.prompt, "\"player_action\":")
    }

    @Test
    fun resolvedPlayerRawInputReachesNarrator() {
        val narrator = RecordingLocalNarrator()
        val resolution = successfulResolution(rawInput = "Slip past the guard, then hide behind the cart!")

        runSuspend {
            NarrationOrchestrator(narrator = narrator).narrate(
                resolution = resolution,
                character = rogue(),
                recap = recap(),
            )
        }

        assertEquals(
            "Slip past the guard, then hide behind the cart!",
            narrator.lastInput?.resolution?.action?.rawInput,
        )
    }

    @Test
    fun resolvedDiceAndResultDataReachPrompt() {
        val narrator = RecordingLocalNarrator()

        runSuspend {
            NarrationOrchestrator(narrator = narrator).narrate(
                resolution = successfulResolution(),
                character = rogue(),
                recap = recap(),
            )
        }

        val prompt = assertNotNull(narrator.lastInput).prompt
        assertContains(prompt, "Sneak check on Half-asleep guard succeeds (15 vs DC 14).")
        assertContains(prompt, "1d20+3")
        assertContains(prompt, "Total: 15")
        assertContains(prompt, "Difficulty class: 14")
    }

    @Test
    fun orchestratorDoesNotModifySuccessOrFailure() {
        val narrator = RecordingLocalNarrator()
        val resolution = failedResolution()

        runSuspend {
            NarrationOrchestrator(narrator = narrator).narrate(
                resolution = resolution,
                character = rogue(),
                recap = recap(),
            )
        }

        val input = assertNotNull(narrator.lastInput)
        assertFalse(input.resolution.success)
        assertEquals(resolution, input.resolution)
    }

    @Test
    fun orchestratorWorksWithFakeLocalNarrator() {
        val output = runSuspend {
            NarrationOrchestrator(narrator = FakeLocalNarrator()).narrate(
                resolution = successfulResolution(),
                character = rogue(),
                recap = recap(),
            )
        }

        assertTrue(output.text.isNotBlank())
        assertContains(output.text, "Intent: Slip past the guard and hug the wall.")
        assertContains(output.text, "Outcome: success.")
        assertContains(output.prompt, "## Output Rules")
    }

    @Test
    fun retrievedLorePassedToOrchestratorReachesGeneratedPrompt() {
        val narrator = RecordingLocalNarrator()
        val lore = listOf(
            RetrievedMemory(
                entry = MemoryEntry(
                    id = "lore1",
                    content = "The old well is cursed by a warding seal.",
                ),
                relevanceScore = 0.88f,
            ),
        )

        runSuspend {
            NarrationOrchestrator(narrator = narrator).narrate(
                resolution = successfulResolution(),
                character = rogue(),
                recap = recap(),
                retrievedLore = lore,
            )
        }

        val input = assertNotNull(narrator.lastInput)
        assertContains(input.prompt, "The old well is cursed by a warding seal.")
        assertContains(input.prompt, "Retrieved Lore")
    }

    @Test
    fun noLorePathRemainsBackwardCompatible() {
        val narrator = RecordingLocalNarrator()

        runSuspend {
            NarrationOrchestrator(narrator = narrator).narrate(
                resolution = successfulResolution(),
                character = rogue(),
                recap = recap(),
            )
        }

        val input = assertNotNull(narrator.lastInput)
        assertFalse(input.prompt.contains("Retrieved Lore"),
            "Prompt must not contain a Retrieved Lore section when no lore is provided.")
    }

    private class RecordingLocalNarrator : LocalNarrator {
        var lastInput: NarrationInput? = null

        override suspend fun narrate(input: NarrationInput): NarrationOutput {
            lastInput = input
            return NarrationOutput(text = "recorded")
        }
    }

    private fun successfulResolution(
        rawInput: String = "Slip past the guard and hug the wall",
    ): SceneResolutionResult = SceneResolutionResult(
        scene = Scene.create(
            id = "gate",
            title = "North Gate",
            description = "Rain darkens the old stone archway.",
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

    private fun failedResolution(): SceneResolutionResult = SceneResolutionResult(
        scene = Scene.create(
            id = "bridge",
            title = "Collapsed Bridge",
            description = "Wind howls through the broken span.",
        ),
        action = PlayerAction.create(
            type = ActionType.ATTACK,
            rawInput = "Lunge at the ghoul with a rusted spear",
            target = ActionTarget(
                type = ActionTargetType.CREATURE,
                id = "ghoul",
                displayName = "Hungry ghoul",
            ),
        ),
        diceResolution = DiceRollResult(
            roll = DiceRoll(diceCount = 1, sides = 20, modifier = 1),
            dice = listOf(DieRoll(sides = 20, value = 5)),
            total = 6,
        ),
        difficultyClass = 12,
        success = false,
        mechanicalSummary = "Attack check on Hungry ghoul fails (6 vs DC 12).",
    )

    private fun rogue(): PlayerCharacter = PlayerCharacter.create(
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

    private fun recap(): String = "The courtyard has gone quiet after the bell."

    private fun <T> runSuspend(block: suspend () -> T): T {
        var outcome: Result<T>? = null

        block.startCoroutine(
            object : Continuation<T> {
                override val context: CoroutineContext = EmptyCoroutineContext

                override fun resumeWith(result: Result<T>) {
                    outcome = result
                }
            },
        )

        return checkNotNull(outcome).getOrThrow()
    }
}
