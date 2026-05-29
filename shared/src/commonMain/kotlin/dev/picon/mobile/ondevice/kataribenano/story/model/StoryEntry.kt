package dev.picon.mobile.ondevice.kataribenano.story.model

import dev.picon.mobile.ondevice.kataribenano.dice.model.DiceResolution

data class StoryEntry(
    val id: String = "",
    val type: StoryEntryType = StoryEntryType.NARRATION,
    val text: String = "",
    val action: PlayerAction? = null,
    val diceResolution: DiceResolution? = null,
) {
    init {
        if (!isPlaceholder()) {
            require(text.isNotBlank()) {
                "Story entry text must not be blank."
            }
            if (type == StoryEntryType.PLAYER_ACTION) {
                require(action != null) {
                    "Player action entries must include a player action."
                }
            }
            if (type == StoryEntryType.DICE_RESULT) {
                require(diceResolution != null) {
                    "Dice result entries must include dice resolution data."
                }
            }
        }
    }

    private fun isPlaceholder(): Boolean {
        return id.isBlank() &&
            type == StoryEntryType.NARRATION &&
            text.isBlank() &&
            action == null &&
            diceResolution == null
    }
}
