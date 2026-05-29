package dev.picon.mobile.ondevice.kataribenano.game.model

import dev.picon.mobile.ondevice.kataribenano.character.model.PlayerCharacter
import dev.picon.mobile.ondevice.kataribenano.modelsetup.model.ModelReadinessState
import dev.picon.mobile.ondevice.kataribenano.story.model.Scene
import dev.picon.mobile.ondevice.kataribenano.story.model.StoryEntry

data class GameSnapshot(
    val character: PlayerCharacter? = null,
    val currentScene: Scene? = null,
    val storyLog: List<StoryEntry> = emptyList(),
    val recap: String = "",
    val modelReadinessState: ModelReadinessState = ModelReadinessState.UNKNOWN,
)
