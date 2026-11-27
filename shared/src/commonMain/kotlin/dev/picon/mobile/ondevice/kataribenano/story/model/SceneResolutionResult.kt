package dev.picon.mobile.ondevice.kataribenano.story.model

import dev.picon.mobile.ondevice.kataribenano.character.model.InventoryItem
import dev.picon.mobile.ondevice.kataribenano.dice.model.DiceResolution

data class SceneResolutionResult(
    val scene: Scene? = null,
    val action: PlayerAction = PlayerAction(),
    val diceResolution: DiceResolution? = null,
    val difficultyClass: Int? = null,
    val success: Boolean = false,
    val mechanicalSummary: String = "",
    val storyEntries: List<StoryEntry> = emptyList(),
    val learnedDialogueFact: DialogueFact? = null,
    val grantedItem: InventoryItem? = null,
    val destinationScene: Scene? = null,
    val consumedItemId: String? = null,
    val authoredOutcome: AuthoredOutcome? = null,
)
