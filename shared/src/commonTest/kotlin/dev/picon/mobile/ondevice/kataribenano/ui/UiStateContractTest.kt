package dev.picon.mobile.ondevice.kataribenano.ui

import dev.picon.mobile.ondevice.kataribenano.app.navigation.AppScreen
import dev.picon.mobile.ondevice.kataribenano.app.navigation.KataribeNanoNavigationState
import dev.picon.mobile.ondevice.kataribenano.modelsetup.model.ModelReadinessState
import dev.picon.mobile.ondevice.kataribenano.ui.model.CharacterCreationUiState
import dev.picon.mobile.ondevice.kataribenano.ui.model.ModelSetupUiState
import dev.picon.mobile.ondevice.kataribenano.ui.model.StoryUiState
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class UiStateContractTest {
    @Test
    fun onlyReadyModelWithCharacterUnlocksStoryNavigation() {
        val base =
            KataribeNanoNavigationState(
                modelReadinessState = ModelReadinessState.READY,
                hasCreatedCharacter = true,
            )

        assertEquals(AppScreen.STORY_GAMEPLAY, base.navigateTo(AppScreen.STORY_GAMEPLAY).currentScreen)
        assertEquals(
            AppScreen.MAIN_MENU,
            base.copy(hasCreatedCharacter = false).navigateTo(AppScreen.STORY_GAMEPLAY).currentScreen,
        )
        assertEquals(
            AppScreen.MAIN_MENU,
            base
                .copy(modelReadinessState = ModelReadinessState.MISSING)
                .navigateTo(AppScreen.STORY_GAMEPLAY)
                .currentScreen,
        )
    }

    @Test
    fun modelSetupExposesBusyAndRetryContracts() {
        val loading = ModelSetupUiState.createMock(null, ModelReadinessState.LOADING)
        val error = ModelSetupUiState.createMock(null, ModelReadinessState.ERROR)
        val ready = ModelSetupUiState.createMock(null, ModelReadinessState.READY)

        assertTrue(loading.isModelBusy)
        assertFalse(loading.canDownloadModel)
        assertTrue(error.canDownloadModel)
        assertTrue(ready.isStartGameEnabled)
    }

    @Test
    fun characterInputIsBoundedAndIncompleteStateCannotCreate() {
        val state = CharacterCreationUiState().withName("x".repeat(100))

        assertEquals(40, state.characterName.length)
        assertFalse(state.canCreateCharacter)
    }

    @Test
    fun busyStoryStateCannotSubmitAnotherActionAtUiBoundary() {
        val state =
            StoryUiState(
                actionInput = "Inspect the gate",
                turnWork =
                    dev.picon.mobile.ondevice.kataribenano.ui.model.TurnWork(
                        dev.picon.mobile.ondevice.kataribenano.ui.model.PreparedStoryTurn(
                            StoryUiState(),
                            dev.picon.mobile.ondevice.kataribenano.character.model
                                .PlayerCharacter(),
                            dev.picon.mobile.ondevice.kataribenano.story.model
                                .PlayerAction(),
                            dev.picon.mobile.ondevice.kataribenano.story.model
                                .SceneResolutionResult(),
                        ),
                        dev.picon.mobile.ondevice.kataribenano.ui.model.TurnPhase.NARRATING,
                        kotlin.time.TimeSource.Monotonic
                            .markNow(),
                    ),
            )

        assertFalse(state.canSubmitAction)
        assertTrue(state.isGeneratingNarration)
    }
}
