package dev.picon.mobile.ondevice.kataribenano.story.model

import dev.picon.mobile.ondevice.kataribenano.dice.model.DiceResolution

internal const val CONFIRMED_CLUE_ENTRY_PREFIX = "confirmed-clue:"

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

    internal val isConfirmedClue: Boolean
        get() = type == StoryEntryType.SYSTEM_PROMPT && id.startsWith(CONFIRMED_CLUE_ENTRY_PREFIX)

    private fun isPlaceholder(): Boolean {
        return id.isBlank() &&
            type == StoryEntryType.NARRATION &&
            text.isBlank() &&
            action == null &&
            diceResolution == null
    }
}
