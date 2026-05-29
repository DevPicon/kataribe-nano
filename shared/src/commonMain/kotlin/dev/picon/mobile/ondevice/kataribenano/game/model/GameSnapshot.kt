package dev.picon.mobile.ondevice.kataribenano.game.model

import dev.picon.mobile.ondevice.kataribenano.character.model.PlayerCharacter
import dev.picon.mobile.ondevice.kataribenano.modelsetup.model.ModelReadinessState
import dev.picon.mobile.ondevice.kataribenano.story.model.Scene
import dev.picon.mobile.ondevice.kataribenano.story.model.StoryEntry

data class GameSnapshot(
    val character: PlayerCharacter? = null,
    val currentScene: Scene? = null,
    val storyLog: List<StoryEntry> = emptyList(),
    val progress: GameProgress = GameProgress(),
    val modelReadinessState: ModelReadinessState = ModelReadinessState.UNKNOWN,
) {
    val recap: String
        get() = progress.recap

    val currentSceneId: String
        get() = currentScene?.id?.ifBlank { progress.currentSceneId } ?: progress.currentSceneId

    val inventoryItemIds: List<String>
        get() = character?.inventory
            .orEmpty()
            .mapNotNull { item -> item.id.takeIf { it.isNotBlank() } }

    val loadoutItemIds: List<String>
        get() = character?.loadout?.inventoryItemIds.orEmpty()
}
