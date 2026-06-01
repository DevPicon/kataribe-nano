package dev.picon.mobile.ondevice.kataribenano.memory.scenario

import dev.picon.mobile.ondevice.kataribenano.story.model.ActionType
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertTrue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain

@OptIn(ExperimentalCoroutinesApi::class)
class MemoryValidationScenarioRunnerTest {

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    // --- A: NPC memory survives app restart ---

    @Test
    fun npcContinuityAfterRestart() = runTest {
        val runner = MemoryValidationScenarioRunner(idle = { advanceUntilIdle() })
        val result = runner.run(
            MemoryValidationScenario(
                name = "A: NPC continuity after restart",
                steps = listOf(
                    MemoryValidationStep.SubmitAction(
                        ActionType.TALK,
                        "Talk to the Whispering custodian about the vault.",
                    ),
                    MemoryValidationStep.RestartApp,
                    MemoryValidationStep.SubmitAction(
                        ActionType.TALK,
                        "Ask the custodian what he remembers.",
                    ),
                ),
                expectations = listOf(
                    MemoryValidationExpectation.NoValidationError,
                    MemoryValidationExpectation.LoreContains("custodian"),
                    MemoryValidationExpectation.PromptContains("Retrieved Lore"),
                ),
            ),
        )
        assertTrue(result.passed, "Scenario A failures:\n${result.failures.joinToString("\n")}")
    }

    // --- B: Object discovery does not bleed into NPC lore ---

    @Test
    fun objectDiscoveryContinuity() = runTest {
        val runner = MemoryValidationScenarioRunner(idle = { advanceUntilIdle() })
        val result = runner.run(
            MemoryValidationScenario(
                name = "B: Object discovery continuity",
                steps = listOf(
                    MemoryValidationStep.SubmitAction(
                        ActionType.INSPECT,
                        "Inspect the Sigil floor for arcane patterns.",
                    ),
                    MemoryValidationStep.SubmitAction(
                        ActionType.TALK,
                        "Ask about the sigils.",
                    ),
                ),
                expectations = listOf(
                    MemoryValidationExpectation.NoValidationError,
                    MemoryValidationExpectation.LoreDoesNotContain("custodian"),
                ),
            ),
        )
        assertTrue(result.passed, "Scenario B failures:\n${result.failures.joinToString("\n")}")
    }

    // --- C: Combat memory creates retrievable NPC lore ---

    @Test
    fun combatMemoryContinuity() = runTest {
        val runner = MemoryValidationScenarioRunner(idle = { advanceUntilIdle() })
        val result = runner.run(
            MemoryValidationScenario(
                name = "C: Combat memory continuity",
                steps = listOf(
                    MemoryValidationStep.SubmitAction(
                        ActionType.ATTACK,
                        "Strike the Whispering custodian.",
                    ),
                    MemoryValidationStep.SubmitAction(
                        ActionType.TALK,
                        "Ask about the custodian.",
                    ),
                ),
                expectations = listOf(
                    MemoryValidationExpectation.NoValidationError,
                    MemoryValidationExpectation.LoreContains("custodian"),
                    MemoryValidationExpectation.PromptContains("Retrieved Lore"),
                ),
            ),
        )
        assertTrue(result.passed, "Scenario C failures:\n${result.failures.joinToString("\n")}")
    }

    // --- D: Attack followed by inspect completes without error ---
    //
    // The NarrationOrchestrator always appends the scene title to the retrieval query,
    // so memories from any prior action in the same scene will share scene-title keyword
    // overlap and may surface as retrieved lore. This scenario validates that the pipeline
    // handles existing memories gracefully without crashing or producing a validation error.

    @Test
    fun attackFollowedByInspectCompletesWithoutError() = runTest {
        val runner = MemoryValidationScenarioRunner(idle = { advanceUntilIdle() })
        val result = runner.run(
            MemoryValidationScenario(
                name = "D: Attack followed by inspect completes without error",
                steps = listOf(
                    MemoryValidationStep.SubmitAction(
                        ActionType.ATTACK,
                        "Strike the Whispering custodian.",
                    ),
                    MemoryValidationStep.SubmitAction(
                        ActionType.INSPECT,
                        "Inspect the Sigil floor.",
                    ),
                ),
                expectations = listOf(
                    MemoryValidationExpectation.NoValidationError,
                ),
            ),
        )
        assertTrue(result.passed, "Scenario D failures:\n${result.failures.joinToString("\n")}")
    }

    // --- E: Repeated talk to same target does not produce duplicate lore ---

    @Test
    fun duplicateTargetDoesNotCreateDuplicateLore() = runTest {
        val runner = MemoryValidationScenarioRunner(idle = { advanceUntilIdle() })
        val result = runner.run(
            MemoryValidationScenario(
                name = "E: Duplicate target does not create duplicate lore",
                steps = listOf(
                    MemoryValidationStep.SubmitAction(
                        ActionType.TALK,
                        "Talk to the Whispering custodian about the vault.",
                    ),
                    MemoryValidationStep.SubmitAction(
                        ActionType.TALK,
                        "Talk to the Whispering custodian about the vault.",
                    ),
                    MemoryValidationStep.SubmitAction(
                        ActionType.TALK,
                        "Ask the custodian what he remembers.",
                    ),
                ),
                expectations = listOf(
                    MemoryValidationExpectation.NoDuplicateLoreContent,
                    MemoryValidationExpectation.PromptContains("Retrieved Lore"),
                ),
            ),
        )
        assertTrue(result.passed, "Scenario E failures:\n${result.failures.joinToString("\n")}")
    }

    // --- F: Targetless actions do not pollute memory store ---

    @Test
    fun targetlessActionsDoNotSpamMemory() = runTest {
        val runner = MemoryValidationScenarioRunner(idle = { advanceUntilIdle() })
        val result = runner.run(
            MemoryValidationScenario(
                name = "F: Targetless actions do not spam memory",
                steps = listOf(
                    MemoryValidationStep.SubmitAction(ActionType.CUSTOM, "Look around carefully."),
                    MemoryValidationStep.SubmitAction(ActionType.CUSTOM, "Look around carefully."),
                    MemoryValidationStep.SubmitAction(ActionType.CUSTOM, "Look around carefully."),
                ),
                expectations = listOf(
                    MemoryValidationExpectation.NoValidationError,
                    MemoryValidationExpectation.MemoryCountAtMost(0),
                ),
            ),
        )
        assertTrue(result.passed, "Scenario F failures:\n${result.failures.joinToString("\n")}")
    }

    // --- G: Retrieval debug state is populated after a successful RAG retrieval ---

    @Test
    fun retrievalDebugIsPopulated() = runTest {
        val runner = MemoryValidationScenarioRunner(idle = { advanceUntilIdle() })
        val result = runner.run(
            MemoryValidationScenario(
                name = "G: Retrieval debug is populated",
                steps = listOf(
                    MemoryValidationStep.SubmitAction(
                        ActionType.TALK,
                        "Talk to the Whispering custodian about the vault.",
                    ),
                    MemoryValidationStep.SubmitAction(
                        ActionType.TALK,
                        "Ask the custodian what he remembers.",
                    ),
                ),
                expectations = listOf(
                    MemoryValidationExpectation.NoValidationError,
                    MemoryValidationExpectation.DebugNotEmpty,
                ),
            ),
        )
        assertTrue(result.passed, "Scenario G failures:\n${result.failures.joinToString("\n")}")
    }

    // --- H: Memory survives two sequential restarts ---

    @Test
    fun memorySurvivesTwoRestarts() = runTest {
        val runner = MemoryValidationScenarioRunner(idle = { advanceUntilIdle() })
        val result = runner.run(
            MemoryValidationScenario(
                name = "H: Memory survives two restarts",
                steps = listOf(
                    MemoryValidationStep.SubmitAction(
                        ActionType.TALK,
                        "Talk to the Whispering custodian about the vault.",
                    ),
                    MemoryValidationStep.RestartApp,
                    MemoryValidationStep.SubmitAction(
                        ActionType.TALK,
                        "Ask the custodian about the sigils.",
                    ),
                    MemoryValidationStep.RestartApp,
                    MemoryValidationStep.SubmitAction(
                        ActionType.TALK,
                        "Ask the custodian what he remembers.",
                    ),
                ),
                expectations = listOf(
                    MemoryValidationExpectation.LoreContains("custodian"),
                    MemoryValidationExpectation.PromptContains("Retrieved Lore"),
                ),
            ),
        )
        assertTrue(result.passed, "Scenario H failures:\n${result.failures.joinToString("\n")}")
    }
}
