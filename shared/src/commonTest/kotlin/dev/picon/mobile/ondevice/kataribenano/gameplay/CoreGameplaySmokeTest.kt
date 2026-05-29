package dev.picon.mobile.ondevice.kataribenano.gameplay

import dev.picon.mobile.ondevice.kataribenano.character.model.CharacterClass
import dev.picon.mobile.ondevice.kataribenano.character.model.CharacterStats
import dev.picon.mobile.ondevice.kataribenano.character.model.PlayerCharacter
import dev.picon.mobile.ondevice.kataribenano.dice.engine.DefaultDiceEngine
import dev.picon.mobile.ondevice.kataribenano.dice.engine.RandomProvider
import dev.picon.mobile.ondevice.kataribenano.game.engine.DefaultActionResolver
import dev.picon.mobile.ondevice.kataribenano.narration.engine.FakeLocalNarrator
import dev.picon.mobile.ondevice.kataribenano.narration.model.NarrationInput
import dev.picon.mobile.ondevice.kataribenano.narration.model.PromptBuildInput
import dev.picon.mobile.ondevice.kataribenano.narration.prompt.PromptBuilderFactory
import dev.picon.mobile.ondevice.kataribenano.narration.prompt.PromptFormat
import dev.picon.mobile.ondevice.kataribenano.story.model.ActionTarget
import dev.picon.mobile.ondevice.kataribenano.story.model.ActionTargetType
import dev.picon.mobile.ondevice.kataribenano.story.model.ActionType
import dev.picon.mobile.ondevice.kataribenano.story.model.PlayerAction
import dev.picon.mobile.ondevice.kataribenano.story.model.Scene
import dev.picon.mobile.ondevice.kataribenano.story.model.SceneResolutionRequest
import dev.picon.mobile.ondevice.kataribenano.story.model.SceneResolutionResult
import dev.picon.mobile.ondevice.kataribenano.story.model.StoryEntryType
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

class CoreGameplaySmokeTest {

    private val narrator = FakeLocalNarrator()
    private val promptBuilderFactory = PromptBuilderFactory()

    @Test
    fun successfulEndToEndGameplayFlow() {
        val scenario = smokeScenario(
            rollValue = 13,
            action = PlayerAction.create(
                type = ActionType.INSPECT,
                rawInput = "I inspect the ancient stone gate for hidden symbols.",
                target = gateTarget(),
            ),
        )

        val resolution = runSuspend {
            scenario.resolver.resolve(
                SceneResolutionRequest(
                    scene = scenario.scene,
                    action = scenario.action,
                    character = scenario.character,
                )
            )
        }
        val narrationInput = NarrationInput(
            resolution = resolution,
            character = scenario.character,
            recap = scenario.recap,
        )
        val promptInput = PromptBuildInput.from(narrationInput)
        val prompt = promptBuilderFactory.create().build(promptInput)
        val narration = runSuspend { narrator.narrate(narrationInput) }

        assertEquals(ActionType.INSPECT, resolution.action.type)
        assertEquals("I inspect the ancient stone gate for hidden symbols.", resolution.action.rawInput)
        assertTrue(resolution.success)
        assertEquals(11, resolution.difficultyClass)
        assertEquals(13, resolution.diceResolution?.dice?.single()?.value)
        assertEquals(14, resolution.diceResolution?.total)
        assertEquals(StoryEntryType.DICE_RESULT, resolution.storyEntries.single().type)
        assertEquals("Inspect check 14 vs DC 11", resolution.storyEntries.single().text)
        assertEquals(
            "Inspect check on Ancient stone gate succeeds (14 vs DC 11).",
            resolution.mechanicalSummary,
        )

        assertEquals(resolution, narrationInput.resolution)
        assertEquals(resolution, promptInput.resolution)
        assertEquals(scenario.character, narrationInput.character)
        assertEquals(scenario.recap, narrationInput.recap)
        assertContains(prompt, "Raw input: I inspect the ancient stone gate for hidden symbols.")
        assertContains(prompt, "Mechanical summary: Inspect check on Ancient stone gate succeeds (14 vs DC 11).")
        assertFalse(prompt.contains("unresolved", ignoreCase = true))

        assertTrue(narration.text.isNotBlank())
        assertContains(narration.text, "Intent: I inspect the ancient stone gate for hidden symbols.")
        assertContains(narration.text, "Outcome: success.")
        assertContains(narration.text, "Mechanics: Inspect check on Ancient stone gate succeeds (14 vs DC 11).")
        assertFalse(narration.text.contains("DC 12"))
        assertFalse(narration.text.contains("critical", ignoreCase = true))
    }

    @Test
    fun failedActionFlow() {
        val scenario = smokeScenario(
            rollValue = 8,
            action = PlayerAction.create(
                type = ActionType.SNEAK,
                rawInput = "I slip between the torch shadows and try to pass the sentry unseen.",
                target = sentryTarget(),
            ),
        )

        val resolution = runSuspend {
            scenario.resolver.resolve(
                SceneResolutionRequest(
                    scene = scenario.scene,
                    action = scenario.action,
                    character = scenario.character,
                )
            )
        }
        val narration = runSuspend {
            narrator.narrate(
                NarrationInput(
                    resolution = resolution,
                    character = scenario.character,
                    recap = scenario.recap,
                )
            )
        }

        assertFalse(resolution.success)
        assertEquals(14, resolution.difficultyClass)
        assertEquals(10, resolution.diceResolution?.total)
        assertEquals(
            "Sneak check on Lantern sentry fails (10 vs DC 14).",
            resolution.mechanicalSummary,
        )
        assertContains(narration.text, "Outcome: failure.")
        assertContains(narration.text, "Intent: I slip between the torch shadows and try to pass the sentry unseen.")
        assertFalse(narration.text.contains("damage", ignoreCase = true))
        assertFalse(narration.text.contains("invent", ignoreCase = true))
    }

    @Test
    fun allPromptFormatsGenerateOutput() {
        val resolution = resolvedInspectScenario().resolution
        val promptInput = PromptBuildInput.from(
            NarrationInput(
                resolution = resolution,
                character = smokeCharacter(),
                recap = smokeRecap(),
            )
        )

        PromptFormat.entries.forEach { format ->
            val builder = promptBuilderFactory.create(format)
            val prompt = builder.build(promptInput)
            println("[${format.name}] $prompt")

            assertTrue(prompt.isNotBlank())
            assertEquals(prompt, builder.build(promptInput))
            assertContains(prompt, "I inspect the ancient stone gate for hidden symbols.")
            assertContains(prompt, "14")
            assertContains(prompt, "11")
            assertContains(prompt, smokeRecap())
            requiredMarkersFor(format).forEach { marker ->
                assertContains(prompt, marker)
            }
        }
    }

    @Test
    fun promptIncludesDiceResult() {
        val resolution = resolvedInspectScenario().resolution
        val prompt = promptBuilderFactory.create().build(
            PromptBuildInput(
                resolution = resolution,
                character = smokeCharacter(),
                recap = smokeRecap(),
            )
        )

        assertContains(prompt, "Dice data:")
        assertContains(prompt, "- Roll: 1d20+1")
        assertContains(prompt, "- Individual dice: d20=13")
        assertContains(prompt, "- Total: 14")
        assertContains(prompt, "Difficulty class: 11")
    }

    @Test
    fun fakeNarratorPreservesPlayerIntent() {
        val scenario = resolvedInspectScenario()
        val narrationInput = NarrationInput(
            resolution = scenario.resolution,
            character = scenario.character,
            recap = scenario.recap,
        )

        val first = runSuspend { narrator.narrate(narrationInput) }
        val second = runSuspend { narrator.narrate(narrationInput) }

        assertEquals(first.text, second.text)
        assertContains(first.text, "Intent: I inspect the ancient stone gate for hidden symbols.")
        assertContains(first.text, "Action: INSPECT.")
        assertContains(first.text, "Outcome: success.")
    }

    @Test
    fun noComponentRequiresFullStoryHistory() {
        val resolution = runSuspend {
            smokeScenario(
                rollValue = 13,
                action = PlayerAction.create(
                    type = ActionType.INSPECT,
                    rawInput = "I inspect the ancient stone gate for hidden symbols.",
                    target = gateTarget(),
                ),
            ).resolver.resolve(
                SceneResolutionRequest(
                    scene = smokeScene(),
                    action = PlayerAction.create(
                        type = ActionType.INSPECT,
                        rawInput = "I inspect the ancient stone gate for hidden symbols.",
                        target = gateTarget(),
                    ),
                    character = smokeCharacter(),
                    recentEntries = emptyList(),
                )
            )
        }
        val prompt = promptBuilderFactory.create(PromptFormat.JSON_BLOCK).build(
            PromptBuildInput(
                resolution = resolution,
                character = smokeCharacter(),
                recap = "",
            )
        )
        val narration = runSuspend {
            narrator.narrate(
                NarrationInput(
                    resolution = resolution,
                    character = smokeCharacter(),
                    recap = "",
                )
            )
        }

        assertNotNull(resolution.scene)
        assertTrue(resolution.storyEntries.isNotEmpty())
        assertContains(prompt, "No recap provided.")
        assertContains(narration.text, "Outcome: success.")
    }

    private fun resolvedInspectScenario(): ResolvedScenario {
        val scenario = smokeScenario(
            rollValue = 13,
            action = PlayerAction.create(
                type = ActionType.INSPECT,
                rawInput = "I inspect the ancient stone gate for hidden symbols.",
                target = gateTarget(),
            ),
        )
        val resolution = runSuspend {
            scenario.resolver.resolve(
                SceneResolutionRequest(
                    scene = scenario.scene,
                    action = scenario.action,
                    character = scenario.character,
                )
            )
        }

        return ResolvedScenario(
            resolution = resolution,
            character = scenario.character,
            recap = scenario.recap,
        )
    }

    private fun smokeScenario(
        rollValue: Int,
        action: PlayerAction,
    ): SmokeScenario = SmokeScenario(
        resolver = DefaultActionResolver(
            diceEngine = DefaultDiceEngine(
                randomProvider = FixedRandomProvider(rollValue),
            ),
        ),
        character = smokeCharacter(),
        scene = smokeScene(),
        action = action,
        recap = smokeRecap(),
    )

    private fun smokeCharacter(): PlayerCharacter = PlayerCharacter.create(
        id = "wizard-elyn",
        name = "Elyn",
        characterClass = CharacterClass.WIZARD,
        stats = CharacterStats(
            strength = 8,
            dexterity = 14,
            constitution = 12,
            intelligence = 16,
            wisdom = 13,
            charisma = 10,
        ),
    )

    private fun smokeScene(): Scene = Scene.create(
        id = "ancient-gate",
        title = "Ancient Gate",
        description = "A weathered stone gate rises from the mist, its arch lined with worn carvings.",
        availableActions = listOf(ActionType.INSPECT, ActionType.TALK, ActionType.SNEAK, ActionType.ATTACK),
        suggestedTargets = listOf(gateTarget(), sentryTarget()),
    )

    private fun gateTarget(): ActionTarget = ActionTarget(
        type = ActionTargetType.OBJECT,
        id = "stone-gate",
        displayName = "Ancient stone gate",
    )

    private fun sentryTarget(): ActionTarget = ActionTarget(
        type = ActionTargetType.NPC,
        id = "lantern-sentry",
        displayName = "Lantern sentry",
    )

    private fun smokeRecap(): String = "Elyn reached the ruin at dawn and found the outer path strangely quiet."

    private fun requiredMarkersFor(format: PromptFormat): List<String> = when (format) {
        PromptFormat.MARKDOWN_SECTIONS -> listOf(
            "## System Rules",
            "## Character State",
            "## Current Scene",
            "## Player Action",
            "## Resolved Dice/Result Data",
            "## Short Recap",
            "## Output Rules",
        )
        PromptFormat.XML_TAGS -> listOf(
            "<system_rules>",
            "<character_state>",
            "<current_scene>",
            "<player_action>",
            "<resolved_dice_result_data>",
            "<short_recap>",
            "<output_rules>",
        )
        PromptFormat.JSON_BLOCK -> listOf(
            "\"system_rules\":",
            "\"character_state\":",
            "\"current_scene\":",
            "\"player_action\":",
            "\"resolved_dice_result_data\":",
            "\"short_recap\":",
            "\"output_rules\":",
        )
    }

    private fun <T> runSuspend(block: suspend () -> T): T {
        var outcome: Result<T>? = null

        block.startCoroutine(
            object : Continuation<T> {
                override val context: CoroutineContext = EmptyCoroutineContext

                override fun resumeWith(result: Result<T>) {
                    outcome = result
                }
            }
        )

        return checkNotNull(outcome).getOrThrow()
    }

    private class FixedRandomProvider(
        private vararg val values: Int,
    ) : RandomProvider {
        private var index: Int = 0

        override fun nextInt(fromInclusive: Int, untilExclusive: Int): Int {
            val value = values.getOrElse(index) { values.lastOrNull() ?: error("No random values configured.") }
            index += 1
            require(value in fromInclusive until untilExclusive) {
                "Configured random value $value is outside [$fromInclusive, $untilExclusive)."
            }
            return value
        }
    }

    private data class SmokeScenario(
        val resolver: DefaultActionResolver,
        val character: PlayerCharacter,
        val scene: Scene,
        val action: PlayerAction,
        val recap: String,
    )

    private data class ResolvedScenario(
        val resolution: SceneResolutionResult,
        val character: PlayerCharacter,
        val recap: String,
    )
}
