package dev.picon.mobile.ondevice.kataribenano.app.state

import dev.picon.mobile.ondevice.kataribenano.app.navigation.AppScreen
import dev.picon.mobile.ondevice.kataribenano.character.model.PlayerCharacter
import dev.picon.mobile.ondevice.kataribenano.modelsetup.model.ModelReadinessState
import dev.picon.mobile.ondevice.kataribenano.story.model.StoryEntry

data class KataribeNanoAppState(
    val currentScreen: AppScreen = AppScreen.MAIN_MENU,
    val modelReadinessState: ModelReadinessState = ModelReadinessState.UNKNOWN,
    val currentCharacter: PlayerCharacter? = null,
    val storyLog: List<StoryEntry> = emptyList(),
)
