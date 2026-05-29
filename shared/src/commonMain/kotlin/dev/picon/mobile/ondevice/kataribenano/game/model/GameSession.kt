package dev.picon.mobile.ondevice.kataribenano.game.model

import dev.picon.mobile.ondevice.kataribenano.character.model.PlayerCharacter
import dev.picon.mobile.ondevice.kataribenano.story.model.Scene
import dev.picon.mobile.ondevice.kataribenano.story.model.StoryEntry

data class GameSession(
    val character: PlayerCharacter? = null,
    val scene: Scene? = null,
    val storyLog: List<StoryEntry> = emptyList(),
    val progress: GameProgress = GameProgress(),
)
