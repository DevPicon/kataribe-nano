package dev.picon.mobile.ondevice.kataribenano.ui.model

import dev.picon.mobile.ondevice.kataribenano.character.model.CharacterClass
import dev.picon.mobile.ondevice.kataribenano.character.model.CharacterStats
import dev.picon.mobile.ondevice.kataribenano.character.model.PlayerCharacter
import dev.picon.mobile.ondevice.kataribenano.dice.engine.DiceEngine
import dev.picon.mobile.ondevice.kataribenano.game.model.GameProgress
import dev.picon.mobile.ondevice.kataribenano.game.model.GameSnapshot
import dev.picon.mobile.ondevice.kataribenano.game.model.RecapEntry
import dev.picon.mobile.ondevice.kataribenano.game.model.RecapState
import dev.picon.mobile.ondevice.kataribenano.dice.model.AttributeRollResult
import dev.picon.mobile.ondevice.kataribenano.dice.model.D20CheckResult
import dev.picon.mobile.ondevice.kataribenano.dice.model.DiceCheck
import dev.picon.mobile.ondevice.kataribenano.dice.model.DiceRoll
import dev.picon.mobile.ondevice.kataribenano.dice.model.DiceRollResult
import dev.picon.mobile.ondevice.kataribenano.dice.model.DieRoll
import dev.picon.mobile.ondevice.kataribenano.game.engine.DefaultActionResolver
import dev.picon.mobile.ondevice.kataribenano.memory.engine.RetrievalEngine
import dev.picon.mobile.ondevice.kataribenano.memory.model.MemoryCategory
import dev.picon.mobile.ondevice.kataribenano.memory.model.MemoryEntry
import dev.picon.mobile.ondevice.kataribenano.memory.model.MemoryQuery
import dev.picon.mobile.ondevice.kataribenano.memory.model.RetrievedMemory
import dev.picon.mobile.ondevice.kataribenano.narration.engine.FakeLocalNarrator
import dev.picon.mobile.ondevice.kataribenano.narration.engine.NarrationOrchestrator
import dev.picon.mobile.ondevice.kataribenano.story.model.ActionType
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
import kotlin.test.assertNull
import kotlin.test.assertTrue

class StoryUiStateTest {

    private val narrationOrchestrator = NarrationOrchestrator(FakeLocalNarrator())

    @Test
    fun actionTypeSelectionNeverInsertsOrReplacesDraftText() {
        for (type in ActionType.entries) {
            val empty = StoryUiState().withSelectedActionType(type)
            assertEquals("", empty.actionInput)
            assertFalse(empty.canSubmitAction)
            val draft = StoryUiState(actionInput = "Observo el piso").withSelectedActionType(type)
            assertEquals("Observo el piso", draft.actionInput)
            assertEquals(type, draft.selectedActionType)
        }
    }

    @Test
    fun actionTypeSelectionAndRawInputEditingRemainIndependent() {
        val state =
            StoryUiState
                .createMock()
                .withSelectedActionType(ActionType.ATTACK)
                .withActionInput("Strike the custodian with the pommel of my staff.")

        val pendingAction = assertNotNull(state.pendingAction)

        assertEquals(ActionType.ATTACK, state.selectedActionType)
        assertEquals(ActionType.ATTACK, pendingAction.type)
        assertEquals("Strike the custodian with the pommel of my staff.", pendingAction.rawInput)
    }

    @Test
    fun submitActionWithoutCharacterReturnsValidationMessage() {
        val state =
            StoryUiState
                .createMock()
                .withSelectedActionType(ActionType.TALK)
                .withActionInput("I ask the custodian what the gate protects.")

        val nextState =
            runSuspend {
                state.submitAction(
                    character = null,
                    actionResolver = DefaultActionResolver(FakeDiceEngine(12)),
                    narrationOrchestrator = narrationOrchestrator,
                )
            }

        assertEquals(
            "Create a character before entering story gameplay.",
            nextState.validationMessage,
        )
        assertEquals(state.storyLog, nextState.storyLog)
        assertNull(nextState.latestResolution)
    }

    @Test
    fun submitResolvedActionAppendsActionDiceAndNarrationEntries() {
        val state =
            StoryUiState
                .createMock()
                .withSelectedActionType(ActionType.INSPECT)
                .withActionInput("I inspect the obsidian gate for hidden sigils.")
        val character = storyCharacter()

        val nextState =
            runSuspend {
                state.submitAction(
                    character = character,
                    actionResolver = DefaultActionResolver(FakeDiceEngine(15)),
                    narrationOrchestrator = narrationOrchestrator,
                )
            }

        val resolution = assertNotNull(nextState.latestResolution)
        assertTrue(nextState.validationMessage == null)
        assertEquals("", nextState.actionInput)
        assertEquals(ActionType.INSPECT, resolution.action.type)
        assertEquals("I inspect the obsidian gate for hidden sigils.", resolution.action.rawInput)
        assertEquals(11, resolution.difficultyClass)
        assertTrue(resolution.success)
        assertEquals(16, resolution.diceResolution?.total)
        assertContains(nextState.latestPrompt, "## Player Action")
        assertContains(nextState.latestPrompt, "Raw input: I inspect the obsidian gate for hidden sigils.")

        val appendedEntries = nextState.storyLog.takeLast(3)
        assertEquals(StoryEntryType.PLAYER_ACTION, appendedEntries[0].type)
        assertEquals(StoryEntryType.DICE_RESULT, appendedEntries[1].type)
        assertEquals(StoryEntryType.NARRATION, appendedEntries[2].type)
        assertContains(appendedEntries[2].text, "Intent: I inspect the obsidian gate for hidden sigils.")
        assertContains(appendedEntries[2].text, "Outcome: success.")
    }

    @Test
    fun completedMeaningfulTurnAddsRecapEntry() {
        // ATTACK is an always-admitted action type.
        val state =
            StoryUiState
                .createMock()
                .withSelectedActionType(ActionType.ATTACK)
                .withActionInput("Strike the custodian.")

        val nextState =
            runSuspend {
                state.submitAction(
                    character = storyCharacter(),
                    actionResolver = DefaultActionResolver(FakeDiceEngine(15)),
                    narrationOrchestrator = narrationOrchestrator,
                )
            }

        assertNull(nextState.validationMessage)
        assertEquals(1, nextState.recapState.entries.size)
    }

    @Test
    fun trivialInspectWithLowDcDoesNotEnterRecap() {
        // INSPECT with DC=11 and no named target is excluded by RecapAdmissionFilter.
        val state =
            StoryUiState
                .createMock()
                .withSelectedActionType(ActionType.INSPECT)
                .withActionInput("I look at the wall.")

        val nextState =
            runSuspend {
                state.submitAction(
                    character = storyCharacter(),
                    actionResolver = DefaultActionResolver(FakeDiceEngine(15)),
                    narrationOrchestrator = narrationOrchestrator,
                )
            }

        assertNull(nextState.validationMessage)
        assertEquals(0, nextState.recapState.entries.size)
    }

    @Test
    fun promptReceivesChronologicalRecap() {
        // Two pre-existing entries: olderEntry at turn 1, newerEntry at turn 5.
        // Stored in importance order (newerEntry with 0.8f listed first).
        // The prompt should render them chronologically: older before newer.
        val olderEntry =
            RecapEntry(
                id = "older",
                summary = "Found the vault key",
                importance = 0.5f,
                createdAtTurn = 1,
            )
        val newerEntry =
            RecapEntry(
                id = "newer",
                summary = "Defeated the guard",
                importance = 0.8f,
                createdAtTurn = 5,
            )
        val state =
            StoryUiState
                .createMock()
                .copy(
                    recapState = RecapState(entries = listOf(newerEntry, olderEntry)),
                ).withSelectedActionType(ActionType.ATTACK)
                .withActionInput("Strike the sigil.")

        val nextState =
            runSuspend {
                state.submitAction(
                    character = storyCharacter(),
                    actionResolver = DefaultActionResolver(FakeDiceEngine(15)),
                    narrationOrchestrator = narrationOrchestrator,
                )
            }

        // The recap for this turn is chronological: "Found the vault key and defeated the guard."
        // "defeated" is lowercased because it follows "and" in the two-entry format.
        val promptText = nextState.latestPrompt
        assertContains(promptText, "Found the vault key")
        assertContains(promptText, "defeated the guard")
        val olderPos = promptText.indexOf("Found the vault key")
        val newerPos = promptText.indexOf("defeated the guard")
        assertTrue(olderPos < newerPos)
    }

    @Test
    fun castSpellFailureRecapIsVerbFirst() {
        // CAST_SPELL with DC=13 and roll=9 → failure. The recap summary must be verb-first
        // so that when it follows another entry in the compressed string it is grammatically
        // correct: "Attacked the adversary and failed to cast the spell."
        val state =
            StoryUiState
                .createMock()
                .copy(
                    recapState =
                        RecapState(
                            entries =
                                listOf(
                                    RecapEntry(
                                        id = "prior",
                                        summary = "Attacked the adversary",
                                        importance = 0.5f,
                                        createdAtTurn = 1,
                                    ),
                                ),
                        ),
                ).withSelectedActionType(ActionType.CAST_SPELL)
                .withActionInput("I cast a fire bolt at the gate.")

        val nextState =
            runSuspend {
                state.submitAction(
                    character = storyCharacter(),
                    actionResolver = DefaultActionResolver(FakeDiceEngine(9)),
                    narrationOrchestrator = narrationOrchestrator,
                )
            }

        // CAST_SPELL DC=13, roll=9+modifier. Spell fails.
        // The new recap should contain "failed to cast the spell" (verb-first, not "spell failed").
        val recapString = nextState.recapState.toRecapString()
        assertContains(recapString, "failed to cast the spell")
        assertFalse(recapString.contains("Spell failed"), "Recap must not use noun-first 'Spell failed'")
    }

    @Test
    fun incompleteTurnDoesNotAddRecapEntry() {
        val state =
            StoryUiState
                .createMock()
                .withActionInput("I try to open the gate.")

        // No character — triggers validation error.
        val nextState =
            runSuspend {
                state.submitAction(
                    character = null,
                    actionResolver = DefaultActionResolver(FakeDiceEngine(15)),
                    narrationOrchestrator = narrationOrchestrator,
                )
            }

        assertNotNull(nextState.validationMessage)
        assertEquals(0, nextState.recapState.entries.size)
    }

    @Test
    fun recapStringFromStateIsUsedInNarrationPrompt() {
        val existingEntry =
            RecapEntry(
                id = "prior",
                summary = "Mira found the vault key earlier.",
                importance = 0.6f,
            )
        val state =
            StoryUiState
                .createMock()
                .copy(
                    recapState = RecapState(entries = listOf(existingEntry)),
                ).withSelectedActionType(ActionType.INSPECT)
                .withActionInput("I inspect the gate.")

        val nextState =
            runSuspend {
                state.submitAction(
                    character = storyCharacter(),
                    actionResolver = DefaultActionResolver(FakeDiceEngine(15)),
                    narrationOrchestrator = narrationOrchestrator,
                )
            }

        // The prompt should include the prior recap text.
        assertContains(nextState.latestPrompt, "Mira found the vault key earlier.")
    }

    @Test
    fun fromSnapshotRestoresRecapState() {
        val recapState =
            RecapState(
                entries =
                    listOf(
                        RecapEntry(
                            id = "e1",
                            summary = "Mira crossed the bridge.",
                            importance = 0.7f,
                            createdAtTurn = 3,
                        ),
                    ),
            )
        val snapshot =
            GameSnapshot(
                progress = GameProgress(currentSceneId = "bridge"),
                recapState = recapState,
            )

        val restored = StoryUiState.fromSnapshot(snapshot)

        assertEquals(recapState, restored.recapState)
        assertEquals(1, restored.recapState.entries.size)
        assertEquals(
            "Mira crossed the bridge.",
            restored.recapState.entries
                .first()
                .summary,
        )
    }

    @Test
    fun fromSnapshotWithEmptyStoryLogUsesDefaultLog() {
        val snapshot = GameSnapshot()

        val restored = StoryUiState.fromSnapshot(snapshot)

        assertTrue(restored.storyLog.isNotEmpty())
    }

    @Test
    fun lastRetrievedLoreIsPopulatedFromNarrationOutput() {
        val knownEntry =
            MemoryEntry(
                id = "lore-vael",
                content = "Commander Vael guards the Iron Keep.",
                tags = emptyList(),
                category = MemoryCategory.NPC,
                importance = 0.8f,
            )
        val knownLore = listOf(RetrievedMemory(entry = knownEntry, relevanceScore = 0.9f))
        val orchestratorWithLore =
            NarrationOrchestrator(
                narrator = FakeLocalNarrator(),
                retrievalEngine = FakeRetrievalEngine(knownLore),
            )

        val state =
            StoryUiState
                .createMock()
                .withSelectedActionType(ActionType.ATTACK)
                .withActionInput("Strike the custodian.")

        val nextState =
            runSuspend {
                state.submitAction(
                    character = storyCharacter(),
                    actionResolver = DefaultActionResolver(FakeDiceEngine(15)),
                    narrationOrchestrator = orchestratorWithLore,
                )
            }

        assertEquals(
            knownLore,
            nextState.lastRetrievedLore,
            "lastRetrievedLore must carry the RetrievedMemory list from NarrationOutput.retrievedLore",
        )
    }

    @Test
    fun submitCustomActionSkipsDiceButStillAppendsNarration() {
        val state =
            StoryUiState
                .createMock()
                .withSelectedActionType(ActionType.CUSTOM)
                .withActionInput("I wait silently and listen for movement beyond the gate.")

        val nextState =
            runSuspend {
                state.submitAction(
                    character = storyCharacter(),
                    actionResolver = DefaultActionResolver(FakeDiceEngine(9)),
                    narrationOrchestrator = narrationOrchestrator,
                )
            }

        val resolution = assertNotNull(nextState.latestResolution)
        assertNull(resolution.diceResolution)
        assertFalse(nextState.storyLog.takeLast(2).any { it.type == StoryEntryType.DICE_RESULT })
        assertEquals(StoryEntryType.NARRATION, nextState.storyLog.last().type)
        assertContains(nextState.storyLog.last().text, "Outcome: success.")
    }

    private fun storyCharacter(): PlayerCharacter =
        PlayerCharacter.create(
            name = "Mira",
            characterClass = CharacterClass.WIZARD,
            stats =
                CharacterStats.fromValues(
                    mapOf(
                        dev.picon.mobile.ondevice.kataribenano.character.model.CharacterStat.STRENGTH to 10,
                        dev.picon.mobile.ondevice.kataribenano.character.model.CharacterStat.DEXTERITY to 14,
                        dev.picon.mobile.ondevice.kataribenano.character.model.CharacterStat.CONSTITUTION to 12,
                        dev.picon.mobile.ondevice.kataribenano.character.model.CharacterStat.INTELLIGENCE to 15,
                        dev.picon.mobile.ondevice.kataribenano.character.model.CharacterStat.WISDOM to 13,
                        dev.picon.mobile.ondevice.kataribenano.character.model.CharacterStat.CHARISMA to 11,
                    ),
                ),
        )

    private class FakeRetrievalEngine(
        private val items: List<RetrievedMemory>,
    ) : RetrievalEngine {
        override suspend fun retrieve(query: MemoryQuery): List<RetrievedMemory> = items
    }

    private class FakeDiceEngine(
        private val d20Value: Int,
    ) : DiceEngine {
        override fun roll(roll: DiceRoll): DiceRollResult =
            DiceRollResult(
                roll = roll,
                dice = List(roll.diceCount) { DieRoll(sides = roll.sides, value = d20Value) },
                total = (d20Value * roll.diceCount) + roll.modifier,
            )

        override fun resolve(check: DiceCheck): D20CheckResult {
            val total = d20Value + check.modifier
            return D20CheckResult(
                dieRoll = DieRoll(sides = 20, value = d20Value),
                modifier = check.modifier,
                total = total,
                difficultyClass = check.difficultyClass,
                success = check.difficultyClass?.let { total >= it },
            )
        }

        override fun rollD20(
            modifier: Int,
            difficultyClass: Int?,
        ): D20CheckResult {
            val total = d20Value + modifier
            return D20CheckResult(
                dieRoll = DieRoll(sides = 20, value = d20Value),
                modifier = modifier,
                total = total,
                difficultyClass = difficultyClass,
                success = difficultyClass?.let { total >= it },
            )
        }

        override fun rollAttributeScore(): AttributeRollResult {
            error("Not used in story UI state tests.")
        }
    }

    private fun <T> runSuspend(block: suspend () -> T): T {
        var value: T? = null
        var failure: Throwable? = null

        block.startCoroutine(
            object : Continuation<T> {
                override val context: CoroutineContext = EmptyCoroutineContext

                override fun resumeWith(result: Result<T>) {
                    result
                        .onSuccess { value = it }
                        .onFailure { failure = it }
                }
            },
        )

        failure?.let { throw it }
        return requireNotNull(value)
    }
}
