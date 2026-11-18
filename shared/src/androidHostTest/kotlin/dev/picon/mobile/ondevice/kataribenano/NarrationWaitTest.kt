package dev.picon.mobile.ondevice.kataribenano

import dev.picon.mobile.ondevice.kataribenano.app.navigation.AppScreen
import dev.picon.mobile.ondevice.kataribenano.character.model.CharacterClass
import dev.picon.mobile.ondevice.kataribenano.dice.engine.DefaultDiceEngine
import dev.picon.mobile.ondevice.kataribenano.dice.engine.DiceEngine
import dev.picon.mobile.ondevice.kataribenano.dice.model.D20CheckResult
import dev.picon.mobile.ondevice.kataribenano.dice.model.DiceCheck
import dev.picon.mobile.ondevice.kataribenano.game.model.GameSnapshot
import dev.picon.mobile.ondevice.kataribenano.memory.engine.MemoryExtractionEngine
import dev.picon.mobile.ondevice.kataribenano.memory.model.MemoryEntry
import dev.picon.mobile.ondevice.kataribenano.memory.model.MemoryExtractionRequest
import dev.picon.mobile.ondevice.kataribenano.memory.store.InMemoryVectorStore
import dev.picon.mobile.ondevice.kataribenano.narration.engine.LocalNarrator
import dev.picon.mobile.ondevice.kataribenano.narration.model.NarrationInput
import dev.picon.mobile.ondevice.kataribenano.narration.model.NarrationOutput
import dev.picon.mobile.ondevice.kataribenano.persistence.GameSnapshotStore
import dev.picon.mobile.ondevice.kataribenano.story.model.ActionType
import dev.picon.mobile.ondevice.kataribenano.story.model.StoryEntryType
import dev.picon.mobile.ondevice.kataribenano.ui.model.TurnPhase
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TestTimeSource

@OptIn(ExperimentalCoroutinesApi::class)
class NarrationWaitTest {
    @BeforeTest fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @AfterTest fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test fun draftAndTypeSurviveCompletionWithoutAnAutomaticSend() =
        runTest {
            val f = Fixture()
            f.send()
            val original =
                f.vm.storyState.value.turnWork!!
                    .prepared
            f.vm.onPendingActionChange("Speak to the custodian next")
            f.vm.onQuickActionSelected(ActionType.TALK)
            f.vm.onSubmitAction()
            f.vm.onRetryPendingTurn()
            assertEquals(1, f.dice.checks)
            assertEquals(1, f.narrator.inputs.size)
            assertEquals("Inspect the floor", original.action.rawInput)
            f.narrator.complete()
            assertNull(f.vm.storyState.value.turnWork)
            assertEquals("Speak to the custodian next", f.vm.storyState.value.actionInput)
            assertEquals(ActionType.TALK, f.vm.storyState.value.selectedActionType)
            assertEquals(1, f.narrator.inputs.size)
            assertEquals(
                1,
                f.store.saved!!
                    .storyLog
                    .count { it.type == StoryEntryType.PLAYER_ACTION },
            )
            assertTrue(f.vm.storyState.value.canSubmitAction)
        }

    @Test fun repeatedNarrationErrorsReuseResolutionAndNeverAppend() =
        runTest {
            val f = Fixture()
            f.send()
            val prepared =
                f.vm.storyState.value.turnWork!!
                    .prepared
            val oldLog = f.vm.storyState.value.storyLog
            f.vm.onPendingActionChange("My next draft")
            repeat(2) {
                f.narrator.fail()
                assertEquals(
                    TurnPhase.NARRATION_FAILED,
                    f.vm.storyState.value.turnWork!!
                        .phase,
                )
                assertEquals(oldLog, f.vm.storyState.value.storyLog)
                assertFalse(f.vm.storyState.value.canSubmitAction)
                assertTrue(f.vm.storyState.value.canChangeModel)
                f.vm.onRetryPendingTurn()
                f.vm.onRetryPendingTurn()
                assertSame(
                    prepared,
                    f.vm.storyState.value.turnWork!!
                        .prepared,
                )
            }
            f.narrator.complete()
            assertEquals(1, f.dice.checks)
            assertEquals(3, f.narrator.inputs.size)
            f.narrator.inputs.forEach { assertSame(prepared.resolution, it.resolution) }
            assertEquals("My next draft", f.vm.storyState.value.actionInput)
            assertEquals(1, f.extractions)
        }

    @Test fun snapshotFailuresBeforeWriteReuseCompletedSnapshot() = runTest { verifySaveRetry(false) }

    @Test fun snapshotFailuresAfterWriteReuseCompletedSnapshot() = runTest { verifySaveRetry(true) }

    private suspend fun verifySaveRetry(afterWrite: Boolean) {
        val f = Fixture()
        f.send()
        f.store.fail = true
        f.store.writeBeforeFailure = afterWrite
        f.narrator.complete()
        val failed = f.vm.storyState.value
        val snapshot = failed.turnWork!!.snapshot
        assertEquals(TurnPhase.SAVE_FAILED, failed.turnWork.phase)
        assertEquals(0, f.extractions)
        assertFalse(failed.canChangeModel)
        f.vm.onPendingActionChange("Draft during save failure")
        f.vm.onSubmitAction()
        f.vm.onRetryPendingTurn()
        assertEquals(failed.storyLog, f.vm.storyState.value.storyLog)
        assertSame(snapshot, f.store.attempts.last())
        assertEquals(0, f.extractions)
        f.store.fail = false
        f.vm.onRetryPendingTurn()
        f.vm.onRetryPendingTurn()
        assertNull(f.vm.storyState.value.turnWork)
        assertEquals(1, f.narrator.inputs.size)
        assertEquals(1, f.dice.checks)
        assertEquals(1, f.extractions)
        assertEquals("Draft during save failure", f.vm.storyState.value.actionInput)
        assertSame(snapshot, f.store.saved)
    }

    @Test fun elapsedTimeSurvivesNavigationAndFreezesOnFailure() =
        runTest {
            val f = Fixture()
            f.send()
            f.clock += 65.seconds
            f.vm.navigateTo(AppScreen.MAIN_MENU)
            f.vm.navigateTo(AppScreen.STORY_GAMEPLAY)
            assertEquals(
                65,
                f.vm.storyState.value.turnWork!!
                    .elapsedSeconds(),
            )
            f.narrator.fail()
            f.clock += 20.seconds
            assertEquals(
                65,
                f.vm.storyState.value.turnWork!!
                    .elapsedSeconds(),
            )
            f.vm.onRetryPendingTurn()
            assertEquals(
                0,
                f.vm.storyState.value.turnWork!!
                    .elapsedSeconds(),
            )
            f.clock += 3.seconds
            f.narrator.complete()
            assertNull(f.vm.storyState.value.turnWork)
        }

    @Test fun pendingTurnBlocksCharacterReplacementAndModelMutation() =
        runTest {
            val f = Fixture()
            f.send()
            val character = f.vm.characterCreationState.value
            val model = f.vm.modelSetupState.value
            f.vm.onOpenCharacterSheet()
            f.vm.onCharacterNameChange("Replacement")
            f.vm.onCharacterClassSelected(CharacterClass.FIGHTER)
            f.vm.onRollCharacterStats()
            f.vm.onCreateCharacter()
            f.vm.onCancelCharacterCreation()
            f.vm.onOpenModelSheet()
            f.vm.onScanModel()
            f.vm.loadModel()
            f.vm.downloadModel()
            f.vm.deleteModel()
            assertEquals(character, f.vm.characterCreationState.value)
            assertEquals(model, f.vm.modelSetupState.value)
            f.narrator.fail()
            f.vm.onCharacterNameChange("Still blocked")
            assertEquals(character, f.vm.characterCreationState.value)
            f.vm.onScanModel()
            assertTrue(f.vm.storyState.value.canChangeModel)
            f.vm.onRetryPendingTurn()
            f.narrator.complete()
        }

    @Test fun savingSuspensionBlocksDuplicateRetryAndRetainsDraft() =
        runTest {
            val f = Fixture()
            f.send()
            val gate = CompletableDeferred<Unit>()
            f.store.gate = gate
            f.narrator.complete()
            assertEquals(
                TurnPhase.SAVING,
                f.vm.storyState.value.turnWork!!
                    .phase,
            )
            f.vm.onRetryPendingTurn()
            f.vm.onSubmitAction()
            f.vm.onPendingActionChange("Still editing")
            assertEquals(0, f.extractions)
            gate.complete(Unit)
            assertEquals(1, f.extractions)
            assertEquals("Still editing", f.vm.storyState.value.actionInput)
        }

    @Test fun cancelledNarrationDoesNotAppendOrSaveATurn() =
        runTest {
            val f = Fixture()
            f.send()
            val oldLog = f.vm.storyState.value.storyLog
            f.narrator.replies.send(Result.failure(CancellationException("runtime cancelled")))
            assertEquals(oldLog, f.vm.storyState.value.storyLog)
            assertEquals(1, f.store.attempts.size) // character only
            assertEquals(0, f.extractions)
        }

    @Test fun emptyAndCharacterlessSubmissionsDoNotRollOrNarrate() =
        runTest {
            val f = Fixture(createCharacter = false)
            f.vm.onSubmitAction()
            f.vm.onPendingActionChange("Inspect without a character")
            f.vm.onSubmitAction()
            assertEquals(0, f.dice.checks)
            assertTrue(f.narrator.inputs.isEmpty())
            assertNull(f.vm.storyState.value.turnWork)
        }

    @Test fun clearedNextDraftStaysEmptyAfterCompletion() =
        runTest {
            val f = Fixture()
            f.send()
            f.vm.onPendingActionChange("Temporary")
            f.vm.onPendingActionChange("")
            f.narrator.complete()
            assertEquals("", f.vm.storyState.value.actionInput)
            assertFalse(f.vm.storyState.value.canSubmitAction)
        }

    private class Fixture(
        createCharacter: Boolean = true,
        cancelExtraction: Boolean = false,
    ) {
        val narrator = ControlledNarrator()
        val store = RecordingStore()
        val dice = CountingDice()
        val clock = TestTimeSource()
        var extractions = 0
        val vm =
            KataribeNanoAppViewModel(
                localNarrator = narrator,
                modelManager = null,
                snapshotStore = store,
                vectorStore = InMemoryVectorStore(),
                diceEngine = dice,
                timeSource = clock,
                memoryExtractionEngine =
                    object : MemoryExtractionEngine {
                        override fun extract(request: MemoryExtractionRequest): List<MemoryEntry> {
                            assertNotNull(store.saved)
                            assertEquals(request.recapState, store.saved!!.recapState)
                            if (cancelExtraction) throw CancellationException("memory cancelled")
                            extractions++
                            return emptyList()
                        }
                    },
            )

        init {
            if (createCharacter) {
                vm.onCharacterNameChange("Mira")
                vm.onCharacterClassSelected(CharacterClass.WIZARD)
                vm.onRollCharacterStats()
                vm.onCreateCharacter()
            }
        }

        fun send() {
            vm.onQuickActionSelected(ActionType.INSPECT)
            vm.onPendingActionChange("Inspect the floor")
            vm.onSubmitAction()
        }
    }

    private class ControlledNarrator : LocalNarrator {
        val inputs = mutableListOf<NarrationInput>()
        val replies = Channel<Result<NarrationOutput>>(Channel.UNLIMITED)

        override suspend fun narrate(input: NarrationInput): NarrationOutput {
            inputs += input
            return replies.receive().getOrThrow()
        }

        suspend fun complete() {
            replies.send(Result.success(NarrationOutput(text = "The floor is marked.")))
        }

        suspend fun fail() {
            replies.send(Result.failure(IllegalStateException("local runtime failed")))
        }
    }

    private class CountingDice(
        private val delegate: DiceEngine = DefaultDiceEngine(),
    ) : DiceEngine by delegate {
        var checks = 0

        override fun resolve(check: DiceCheck): D20CheckResult {
            checks++
            return delegate.resolve(check)
        }
    }

    private class RecordingStore : GameSnapshotStore {
        var saved: GameSnapshot? = null
        val attempts = mutableListOf<GameSnapshot>()
        var fail = false
        var cancelSave = false
        var writeBeforeFailure = false
        var gate: CompletableDeferred<Unit>? = null

        override suspend fun load(): GameSnapshot? = saved

        override suspend fun save(snapshot: GameSnapshot) {
            attempts += snapshot
            gate?.await()
            if (cancelSave) throw CancellationException("save cancelled")
            if (writeBeforeFailure) saved = snapshot
            check(!fail) { "disk failed" }
            saved = snapshot
        }

        override suspend fun clear() {
            saved = null
        }

        override suspend fun hasSnapshot(): Boolean = saved != null
    }

    @Test
    fun cancelledSaveCanRetryWithoutNarratingAgain() =
        runTest {
            val f = Fixture()
            f.send()
            f.store.cancelSave = true
            f.narrator.complete()
            assertEquals(
                TurnPhase.SAVE_FAILED,
                f.vm.storyState.value.turnWork!!
                    .phase,
            )
            f.store.cancelSave = false
            f.vm.onRetryPendingTurn()
            assertNull(f.vm.storyState.value.turnWork)
            assertEquals(1, f.dice.checks)
            assertEquals(1, f.narrator.inputs.size)
            assertEquals(1, f.extractions)
        }

    @Test
    fun cancelledDerivedMemoryDoesNotBlockAnAlreadySavedTurn() =
        runTest {
            val f = Fixture(cancelExtraction = true)
            f.send()
            f.vm.onPendingActionChange("Next manual draft")
            f.narrator.complete()
            assertNull(f.vm.storyState.value.turnWork)
            assertTrue(f.vm.storyState.value.canSubmitAction)
            assertEquals(
                1,
                f.store.saved!!
                    .storyLog
                    .count { it.type == StoryEntryType.PLAYER_ACTION },
            )
        }
}
