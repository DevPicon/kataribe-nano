package dev.picon.mobile.ondevice.kataribenano.game.model

/**
 * Short-term narrative recap for prompt continuity.
 *
 * [RecapState] is stored as part of [GameSnapshot] and restored on session resume.
 * It is NOT the full story log and NOT raw narration output. It is a bounded,
 * curated list of summarized factual events written by the game system.
 *
 * @property entries Ordered by importance descending, then by creation turn descending when importance ties.
 *   Highest-importance entries appear first. Capped at [maxEntries].
 * @property maxEntries Hard cap on entry count. Default 5. Must be > 0.
 * @property currentSceneId Scene ID active when recap was last updated.
 * @property lastUpdatedTurn Turn number of the most recent recap update.
 * @property lastUpdatedSceneId Scene ID of the most recent recap update.
 */
data class RecapState(
    val entries: List<RecapEntry> = emptyList(),
    val maxEntries: Int = 5,
    val currentSceneId: String? = null,
    val lastUpdatedTurn: Int? = null,
    val lastUpdatedSceneId: String? = null,
) {
    init {
        require(maxEntries > 0) { "maxEntries must be > 0, was $maxEntries" }
    }

    /**
     * Returns a new [RecapState] with [entry] added and trimmed to [maxEntries].
     *
     * Tie-breaking when entries exceed [maxEntries]:
     * 1. Higher [RecapEntry.importance] wins.
     * 2. Among equal importance, more recent [RecapEntry.createdAtTurn] wins.
     * Entries with the lowest importance and oldest turns are dropped first.
     */
    fun withEntry(entry: RecapEntry): RecapState {
        val trimmed = (entries + entry)
            .sortedWith(
                compareByDescending<RecapEntry> { it.importance }
                    .thenByDescending { it.createdAtTurn ?: Int.MIN_VALUE }
            )
            .take(maxEntries)
        return copy(
            entries = trimmed,
            lastUpdatedTurn = entry.createdAtTurn ?: lastUpdatedTurn,
            lastUpdatedSceneId = entry.sourceSceneId ?: lastUpdatedSceneId,
        )
    }

    /**
     * Builds a prompt-ready recap string by joining all entry summaries.
     * Returns an empty string when [entries] is empty.
     */
    fun toRecapString(): String =
        entries.joinToString(separator = " ") { it.summary }.trim()
}
