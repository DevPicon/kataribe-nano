package dev.picon.mobile.ondevice.kataribenano.story.model

data class Scene(
    val id: String = "",
    val title: String = "",
    val description: String = "",
    val availableActions: List<ActionType> = emptyList(),
    val suggestedTargets: List<ActionTarget> = emptyList(),
) {
    init {
        if (!isPlaceholder()) {
            require(title.isNotBlank()) {
                "Scene title must not be blank."
            }
            require(description.isNotBlank()) {
                "Scene description must not be blank."
            }
        }
    }

    private fun isPlaceholder(): Boolean {
        return id.isBlank() &&
            title.isBlank() &&
            description.isBlank() &&
            availableActions.isEmpty() &&
            suggestedTargets.isEmpty()
    }

    companion object {
        fun create(
            id: String = "",
            title: String,
            description: String,
            availableActions: List<ActionType> = emptyList(),
            suggestedTargets: List<ActionTarget> = emptyList(),
        ): Scene = Scene(
            id = id,
            title = title.trim(),
            description = description.trim(),
            availableActions = availableActions,
            suggestedTargets = suggestedTargets,
        )
    }
}
