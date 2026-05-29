package dev.picon.mobile.ondevice.kataribenano.narration.engine

import dev.picon.mobile.ondevice.kataribenano.character.model.CharacterClass
import dev.picon.mobile.ondevice.kataribenano.character.model.CharacterStats
import dev.picon.mobile.ondevice.kataribenano.character.model.PlayerCharacter
import dev.picon.mobile.ondevice.kataribenano.narration.model.NarrationInput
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
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class FakeLocalNarratorTest {

    private val narrator = FakeLocalNarrator()

    @Test
    fun fakeNarratorReturnsDeterministicNarrationForSuccessfulResolution() {
        val output = runSuspend {
            narrator.narrate(
                NarrationInput(
                    resolution = successfulResolution(),
                    character = rogue(),
                    recap = "The courtyard has gone quiet after the bell.",
                )
            )
        }

        assertEquals(
            "Scene: North Gate. Actor: Mira. Action: SNEAK. Intent: Slip past the guard and hug the wall. " +
                "Target: Half-asleep guard. Outcome: success. " +
                "Mechanics: Sneak check on Half-asleep guard succeeds (15 vs DC 14). " +
                "Recap: The courtyard has gone quiet after the bell.",
            output.text,
        )
    }

    @Test
    fun fakeNarratorReflectsFailureFactsWithoutAddingMechanics() {
        val output = runSuspend {
            narrator.narrate(
                NarrationInput(
                    resolution = SceneResolutionResult(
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
                        difficultyClass = 12,
                        success = false,
                        mechanicalSummary = "Attack check on Hungry ghoul fails (6 vs DC 12).",
                    ),
                )
            )
        }

        assertTrue(output.text.contains("Outcome: failure."))
        assertTrue(output.text.contains("Mechanics: Attack check on Hungry ghoul fails (6 vs DC 12)."))
        assertFalse(output.text.contains("damage", ignoreCase = true))
        assertFalse(output.text.contains("critical", ignoreCase = true))
    }

    private fun successfulResolution(): SceneResolutionResult = SceneResolutionResult(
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
}
