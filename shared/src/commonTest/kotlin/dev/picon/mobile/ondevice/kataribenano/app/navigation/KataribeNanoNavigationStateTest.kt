package dev.picon.mobile.ondevice.kataribenano.app.navigation

import dev.picon.mobile.ondevice.kataribenano.modelsetup.model.ModelReadinessState
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class KataribeNanoNavigationStateTest {
    @Test
    fun storyGameplayRemainsLockedUntilModelIsReady() {
        val initialState = KataribeNanoNavigationState(
            currentScreen = AppScreen.MAIN_MENU,
            modelReadinessState = ModelReadinessState.LOADING,
            hasCreatedCharacter = true,
        )

        val nextState = initialState.navigateTo(AppScreen.STORY_GAMEPLAY)

        assertEquals(AppScreen.MAIN_MENU, nextState.currentScreen)
    }

    @Test
    fun storyGameplayOpensWhenModelIsReady() {
        val initialState = KataribeNanoNavigationState(
            currentScreen = AppScreen.MAIN_MENU,
            modelReadinessState = ModelReadinessState.READY,
            hasCreatedCharacter = true,
        )

        val nextState = initialState.navigateTo(AppScreen.STORY_GAMEPLAY)

        assertEquals(AppScreen.STORY_GAMEPLAY, nextState.currentScreen)
    }

    @Test
    fun leavingReadyStateWhilePlayingReturnsToMainMenu() {
        val initialState = KataribeNanoNavigationState(
            currentScreen = AppScreen.STORY_GAMEPLAY,
            modelReadinessState = ModelReadinessState.READY,
            hasCreatedCharacter = true,
        )

        val nextState = initialState.withModelReadiness(ModelReadinessState.ERROR)

        assertEquals(AppScreen.MAIN_MENU, nextState.currentScreen)
        assertEquals(ModelReadinessState.ERROR, nextState.modelReadinessState)
    }

    @Test
    fun startGameGateTracksModelReadiness() {
        val lockedState = KataribeNanoNavigationState(
            modelReadinessState = ModelReadinessState.MISSING,
            hasCreatedCharacter = true,
        )
        val readyState = lockedState.withModelReadiness(ModelReadinessState.READY)

        assertFalse(lockedState.isStartGameEnabled)
        assertTrue(readyState.isStartGameEnabled)
    }

    @Test
    fun storyGameplayRemainsLockedUntilCharacterExists() {
        val initialState = KataribeNanoNavigationState(
            currentScreen = AppScreen.MAIN_MENU,
            modelReadinessState = ModelReadinessState.READY,
            hasCreatedCharacter = false,
        )

        val nextState = initialState.navigateTo(AppScreen.STORY_GAMEPLAY)

        assertEquals(AppScreen.MAIN_MENU, nextState.currentScreen)
    }

    @Test
    fun losingCharacterWhilePlayingReturnsToMainMenu() {
        val initialState = KataribeNanoNavigationState(
            currentScreen = AppScreen.STORY_GAMEPLAY,
            modelReadinessState = ModelReadinessState.READY,
            hasCreatedCharacter = true,
        )

        val nextState = initialState.withCharacterAvailability(false)

        assertEquals(AppScreen.MAIN_MENU, nextState.currentScreen)
        assertFalse(nextState.hasCreatedCharacter)
    }

    @Test
    fun openModelSheetSetsFlag() {
        val state = KataribeNanoNavigationState()
        assertFalse(state.isModelSheetOpen)

        val opened = state.openModelSheet()
        assertTrue(opened.isModelSheetOpen)
    }

    @Test
    fun closeModelSheetClearsFlag() {
        val state = KataribeNanoNavigationState(isModelSheetOpen = true)
        val closed = state.closeModelSheet()
        assertFalse(closed.isModelSheetOpen)
    }

    @Test
    fun openCharacterSheetSetsFlag() {
        val state = KataribeNanoNavigationState()
        assertFalse(state.isCharacterSheetOpen)

        val opened = state.openCharacterSheet()
        assertTrue(opened.isCharacterSheetOpen)
    }

    @Test
    fun closeCharacterSheetClearsFlag() {
        val state = KataribeNanoNavigationState(isCharacterSheetOpen = true)
        val closed = state.closeCharacterSheet()
        assertFalse(closed.isCharacterSheetOpen)
    }

    @Test
    fun backNavigationFromStoryGameplayGoesToMainMenu() {
        val state = KataribeNanoNavigationState(
            currentScreen = AppScreen.STORY_GAMEPLAY,
            modelReadinessState = ModelReadinessState.READY,
            hasCreatedCharacter = true,
        )
        val nextState = state.navigateTo(AppScreen.MAIN_MENU)
        assertEquals(AppScreen.MAIN_MENU, nextState.currentScreen)
    }

    @Test
    fun startGameGateRequiresBothModelReadyAndCharacter() {
        val noModelNoCharacter = KataribeNanoNavigationState(
            modelReadinessState = ModelReadinessState.MISSING,
            hasCreatedCharacter = false,
        )
        val modelReadyNoCharacter = KataribeNanoNavigationState(
            modelReadinessState = ModelReadinessState.READY,
            hasCreatedCharacter = false,
        )
        val noModelWithCharacter = KataribeNanoNavigationState(
            modelReadinessState = ModelReadinessState.MISSING,
            hasCreatedCharacter = true,
        )
        val bothReady = KataribeNanoNavigationState(
            modelReadinessState = ModelReadinessState.READY,
            hasCreatedCharacter = true,
        )

        assertFalse(noModelNoCharacter.isStartGameEnabled)
        assertFalse(modelReadyNoCharacter.isStartGameEnabled)
        assertFalse(noModelWithCharacter.isStartGameEnabled)
        assertTrue(bothReady.isStartGameEnabled)
    }
}
