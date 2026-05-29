package dev.picon.mobile.ondevice.kataribenano.story.model

data class PlayerAction(
    val type: ActionType = ActionType.CUSTOM,
    val rawInput: String = "",
    val target: ActionTarget? = null,
    val metadata: Map<String, String> = emptyMap(),
) {
    init {
        if (!isPlaceholder()) {
            require(rawInput.isNotBlank()) {
                "Player action raw input must not be blank."
            }
        }
    }

    private fun isPlaceholder(): Boolean {
        return type == ActionType.CUSTOM &&
            rawInput.isBlank() &&
            target == null &&
            metadata.isEmpty()
    }

    companion object {
        fun create(
            type: ActionType,
            rawInput: String,
            target: ActionTarget? = null,
            metadata: Map<String, String> = emptyMap(),
        ): PlayerAction = PlayerAction(
            type = type,
            rawInput = rawInput.trim(),
            target = target,
            metadata = metadata,
        )
    }
}
