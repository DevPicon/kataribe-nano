package dev.picon.mobile.ondevice.kataribenano.game.model

import dev.picon.mobile.ondevice.kataribenano.character.model.PlayerCharacter
import dev.picon.mobile.ondevice.kataribenano.modelsetup.model.ModelReadinessState
import dev.picon.mobile.ondevice.kataribenano.story.model.Scene
import dev.picon.mobile.ondevice.kataribenano.story.model.StoryEntry

/**
 * Complete persisted state for an in-progress campaign session.
 *
 * **Boundary between [GameProgress] and [recapState]:**
 * - [GameProgress] holds resumable gameplay metadata (scene ID, legacy recap string).
 *   It is the minimal contract for knowing "where the player was."
 * - [recapState] holds the structured short-term narrative recap used for prompt
 *   continuity. It is the authoritative source for recap entries (Task 026+).
 *   [progress.recap] is kept in sync as a convenience string for backward compat.
 *
 * **What is never persisted here:**
 * - Full story transcript (UI-display only)
 * - Prior narration outputs (not authoritative)
 * - Vector store / long-term lore (separate persistence concern)
 */
data class GameSnapshot(
    val character: PlayerCharacter? = null,
    val currentScene: Scene? = null,
    val storyLog: List<StoryEntry> = emptyList(),
    val progress: GameProgress = GameProgress(),
    val recapState: RecapState = RecapState(),
    val modelReadinessState: ModelReadinessState = ModelReadinessState.UNKNOWN,
    val memoryScopeId: String = "",
) {
    /** Convenience accessor for backward compatibility. Delegates to [progress.recap]. */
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
