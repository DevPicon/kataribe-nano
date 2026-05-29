package dev.picon.mobile.ondevice.kataribenano.story.model

import dev.picon.mobile.ondevice.kataribenano.character.model.PlayerCharacter

data class SceneResolutionRequest(
    val scene: Scene? = null,
    val action: PlayerAction = PlayerAction(),
    val character: PlayerCharacter? = null,
    val recentEntries: List<StoryEntry> = emptyList(),
)
