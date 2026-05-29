package dev.picon.mobile.ondevice.kataribenano.ui.model

import dev.picon.mobile.ondevice.kataribenano.story.model.PlayerAction
import dev.picon.mobile.ondevice.kataribenano.story.model.StoryEntry

data class StoryUiState(
    val storyLog: List<StoryEntry> = emptyList(),
    val pendingAction: PlayerAction = PlayerAction(),
)
