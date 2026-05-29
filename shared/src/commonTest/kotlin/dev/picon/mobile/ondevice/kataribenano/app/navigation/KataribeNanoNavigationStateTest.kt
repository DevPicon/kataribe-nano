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
        )

        val nextState = initialState.navigateTo(AppScreen.STORY_GAMEPLAY)

        assertEquals(AppScreen.MAIN_MENU, nextState.currentScreen)
    }

    @Test
    fun storyGameplayOpensWhenModelIsReady() {
        val initialState = KataribeNanoNavigationState(
            currentScreen = AppScreen.MAIN_MENU,
            modelReadinessState = ModelReadinessState.READY,
        )

        val nextState = initialState.navigateTo(AppScreen.STORY_GAMEPLAY)

        assertEquals(AppScreen.STORY_GAMEPLAY, nextState.currentScreen)
    }

    @Test
    fun leavingReadyStateWhilePlayingReturnsToMainMenu() {
        val initialState = KataribeNanoNavigationState(
            currentScreen = AppScreen.STORY_GAMEPLAY,
            modelReadinessState = ModelReadinessState.READY,
        )

        val nextState = initialState.withModelReadiness(ModelReadinessState.ERROR)

        assertEquals(AppScreen.MAIN_MENU, nextState.currentScreen)
        assertEquals(ModelReadinessState.ERROR, nextState.modelReadinessState)
    }

    @Test
    fun startGameGateTracksModelReadiness() {
        val lockedState = KataribeNanoNavigationState(
            modelReadinessState = ModelReadinessState.MISSING,
        )
        val readyState = lockedState.withModelReadiness(ModelReadinessState.READY)

        assertFalse(lockedState.isStartGameEnabled)
        assertTrue(readyState.isStartGameEnabled)
    }
}
