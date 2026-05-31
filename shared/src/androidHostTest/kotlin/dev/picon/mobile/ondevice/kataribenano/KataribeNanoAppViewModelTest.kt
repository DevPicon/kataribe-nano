package dev.picon.mobile.ondevice.kataribenano

import dev.picon.mobile.ondevice.kataribenano.character.model.CharacterClass
import dev.picon.mobile.ondevice.kataribenano.character.model.CharacterStats
import dev.picon.mobile.ondevice.kataribenano.character.model.PlayerCharacter
import dev.picon.mobile.ondevice.kataribenano.game.model.GameProgress
import dev.picon.mobile.ondevice.kataribenano.game.model.GameSnapshot
import dev.picon.mobile.ondevice.kataribenano.game.model.RecapEntry
import dev.picon.mobile.ondevice.kataribenano.game.model.RecapState
import dev.picon.mobile.ondevice.kataribenano.narration.engine.FakeLocalNarrator
import dev.picon.mobile.ondevice.kataribenano.persistence.GameSnapshotStore
import dev.picon.mobile.ondevice.kataribenano.persistence.InMemoryGameSnapshotStore
import dev.picon.mobile.ondevice.kataribenano.story.model.ActionType
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain

@OptIn(ExperimentalCoroutinesApi::class)
class KataribeNanoAppViewModelTest {

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun creatingCharacterSavesSnapshot() = runTest {
        val store = InMemoryGameSnapshotStore()
        val vm = viewModel(store)

        buildCharacter(vm)
        advanceUntilIdle()

        assertTrue(store.hasSnapshot())
        assertEquals("Mira", store.load()?.character?.name)
    }

    @Test
    fun incompleteActionDoesNotSaveSnapshot() = runTest {
        val store = InMemoryGameSnapshotStore()
        val vm = viewModel(store)

        // Submit without a character — triggers validation error, no autosave.
        vm.onPendingActionChange("I try to open the gate.")
        vm.onSubmitAction()
        advanceUntilIdle()

        assertFalse(store.hasSnapshot())
    }

    @Test
    fun completedTurnSavesSnapshotWithUpdatedRecapState() = runTest {
        val store = InMemoryGameSnapshotStore()
        val vm = viewModel(store)

        buildCharacter(vm)
        advanceUntilIdle()

        vm.onQuickActionSelected(ActionType.INSPECT)
        vm.onPendingActionChange("I inspect the gate for runes.")
        vm.onSubmitAction()
        advanceUntilIdle()

        val loaded = store.load()
        assertNotNull(loaded)
        assertEquals(1, loaded.recapState.entries.size)
    }

    @Test
    fun viewModelInitRestoresCharacterFromSnapshot() = runTest {
        val snapshot = GameSnapshot(
            character = testCharacter("Mira"),
            progress = GameProgress(currentSceneId = "bridge"),
        )
        val store = InMemoryGameSnapshotStore(initialSnapshot = snapshot)

        val vm = viewModel(store)
        advanceUntilIdle()

        assertEquals("Mira", vm.characterCreationState.value.createdCharacter?.name)
    }

    @Test
    fun viewModelInitRestoresRecapStateFromSnapshot() = runTest {
        val recapState = RecapState(
            entries = listOf(
                RecapEntry(
                    id = "e1",
                    summary = "Mira found the vault key.",
                    importance = 0.7f,
                    createdAtTurn = 3,
                ),
            ),
            currentSceneId = "vault",
            lastUpdatedTurn = 3,
        )
        val snapshot = GameSnapshot(
            character = testCharacter("Mira"),
            progress = GameProgress(currentSceneId = "vault"),
            recapState = recapState,
        )
        val store = InMemoryGameSnapshotStore(initialSnapshot = snapshot)

        val vm = viewModel(store)
        advanceUntilIdle()

        assertEquals(recapState, vm.storyState.value.recapState)
    }

    private fun viewModel(store: GameSnapshotStore): KataribeNanoAppViewModel =
        KataribeNanoAppViewModel(
            localNarrator = FakeLocalNarrator(),
            modelManager = null,
            snapshotStore = store,
        )

    private fun buildCharacter(vm: KataribeNanoAppViewModel) {
        vm.onCharacterNameChange("Mira")
        vm.onCharacterClassSelected(CharacterClass.WIZARD)
        vm.onRollCharacterStats()
        vm.onCreateCharacter()
    }

    private fun testCharacter(name: String): PlayerCharacter = PlayerCharacter.create(
        name = name,
        characterClass = CharacterClass.WIZARD,
        stats = CharacterStats(
            strength = 10,
            dexterity = 14,
            constitution = 12,
            intelligence = 15,
            wisdom = 13,
            charisma = 11,
        ),
    )
}
