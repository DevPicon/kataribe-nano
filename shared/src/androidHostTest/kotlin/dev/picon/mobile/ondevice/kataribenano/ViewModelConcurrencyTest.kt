package dev.picon.mobile.ondevice.kataribenano

import dev.picon.mobile.ondevice.kataribenano.character.model.CharacterClass
import dev.picon.mobile.ondevice.kataribenano.narration.engine.LocalNarrator
import dev.picon.mobile.ondevice.kataribenano.narration.model.NarrationInput
import dev.picon.mobile.ondevice.kataribenano.narration.model.NarrationOutput
import dev.picon.mobile.ondevice.kataribenano.persistence.InMemoryGameSnapshotStore
import dev.picon.mobile.ondevice.kataribenano.story.model.ActionType
import dev.picon.mobile.ondevice.kataribenano.story.model.StoryEntryType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalCoroutinesApi::class)
class ViewModelConcurrencyTest {
    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun rapidActionSubmissionsProduceOneNarration() =
        runTest {
            val narrator = CountingSlowNarrator()
            val viewModel =
                KataribeNanoAppViewModel(
                    localNarrator = narrator,
                    modelManager = null,
                    snapshotStore = InMemoryGameSnapshotStore(),
                )

            viewModel.onCharacterNameChange("Mira")
            viewModel.onCharacterClassSelected(CharacterClass.WIZARD)
            viewModel.onRollCharacterStats()
            viewModel.onCreateCharacter()
            advanceUntilIdle()

            viewModel.onQuickActionSelected(ActionType.ATTACK)
            viewModel.onPendingActionChange("Strike the custodian.")
            viewModel.onSubmitAction()
            viewModel.onSubmitAction()
            advanceUntilIdle()

            assertEquals(1, narrator.callCount)
            assertEquals(
                2,
                viewModel.storyState.value.storyLog
                    .count { it.type == StoryEntryType.NARRATION },
            )
        }

    private class CountingSlowNarrator : LocalNarrator {
        var callCount = 0

        override suspend fun narrate(input: NarrationInput): NarrationOutput {
            callCount++
            delay(100)
            return NarrationOutput(text = "recorded")
        }
    }
}
