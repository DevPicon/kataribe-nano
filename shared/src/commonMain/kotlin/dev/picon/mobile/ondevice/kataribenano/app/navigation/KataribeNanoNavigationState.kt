package dev.picon.mobile.ondevice.kataribenano.app.navigation

import dev.picon.mobile.ondevice.kataribenano.modelsetup.model.ModelReadinessState

data class KataribeNanoNavigationState(
    val currentScreen: AppScreen = AppScreen.MAIN_MENU,
    val modelReadinessState: ModelReadinessState = ModelReadinessState.UNKNOWN,
    val hasCreatedCharacter: Boolean = false,
    val isModelSheetOpen: Boolean = false,
    val isCharacterSheetOpen: Boolean = false,
) {
    val isStartGameEnabled: Boolean
        get() = modelReadinessState == ModelReadinessState.READY && hasCreatedCharacter

    fun navigateTo(destination: AppScreen): KataribeNanoNavigationState {
        return if (destination == AppScreen.STORY_GAMEPLAY && !isStartGameEnabled) {
            this
        } else {
            copy(currentScreen = destination)
        }
    }

    fun withModelReadiness(readinessState: ModelReadinessState): KataribeNanoNavigationState {
        val destination = if (
            currentScreen == AppScreen.STORY_GAMEPLAY &&
                readinessState != ModelReadinessState.READY
        ) {
            AppScreen.MAIN_MENU
        } else {
            currentScreen
        }
        return copy(
            currentScreen = destination,
            modelReadinessState = readinessState,
        )
    }

    fun withCharacterAvailability(hasCharacter: Boolean): KataribeNanoNavigationState {
        val destination = if (currentScreen == AppScreen.STORY_GAMEPLAY && !hasCharacter) {
            AppScreen.MAIN_MENU
        } else {
            currentScreen
        }
        return copy(
            currentScreen = destination,
            hasCreatedCharacter = hasCharacter,
        )
    }

    fun openModelSheet(): KataribeNanoNavigationState = copy(isModelSheetOpen = true)
    fun closeModelSheet(): KataribeNanoNavigationState = copy(isModelSheetOpen = false)
    fun openCharacterSheet(): KataribeNanoNavigationState = copy(isCharacterSheetOpen = true)
    fun closeCharacterSheet(): KataribeNanoNavigationState = copy(isCharacterSheetOpen = false)
}
