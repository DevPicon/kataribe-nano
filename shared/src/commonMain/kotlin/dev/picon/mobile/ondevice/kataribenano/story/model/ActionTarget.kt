package dev.picon.mobile.ondevice.kataribenano.story.model

data class ActionTarget(
    val type: ActionTargetType = ActionTargetType.UNKNOWN,
    val id: String? = null,
    val displayName: String = "",
) {
    init {
        if (!isPlaceholder()) {
            require(displayName.isNotBlank()) {
                "Action target display name must not be blank."
            }
        }
    }

    private fun isPlaceholder(): Boolean {
        return type == ActionTargetType.UNKNOWN &&
            id == null &&
            displayName.isBlank()
    }
}
