package dev.picon.mobile.ondevice.kataribenano.game.model

/**
 * Short-term narrative recap for prompt continuity.
 *
 * [RecapState] is stored as part of [GameSnapshot] and restored on session resume.
 * It is NOT the full story log and NOT raw narration output. It is a bounded,
 * curated list of summarized factual events written by the game system.
 *
 * **Storage vs rendering order:**
 * Entries in [entries] are stored in importance-descending order (highest importance
 * first, then creation turn descending for ties). This ordering maximises retention
 * value when the list must be trimmed. Rendering via [toRecapString] sorts
 * chronologically by [RecapEntry.createdAtTurn] so the assembled prompt reads as a
 * natural narrative sequence rather than a relevance ranking.
 *
 * @property entries Stored by importance descending, then creation turn descending.
 *   Rendered chronologically by [toRecapString]. Capped at [maxEntries].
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
     *
     * [lastUpdatedTurn] and [lastUpdatedSceneId] are updated only when the new
     * entry carries non-null values; existing metadata is preserved otherwise.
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
     * Builds a prompt-ready recap string by joining entry summaries in
     * **chronological order** for natural narrative flow.
     *
     * Storage order (importance descending) is preserved in [entries] for
     * retention priority decisions. Rendering always uses chronological order
     * (ascending [RecapEntry.createdAtTurn], nulls last) so the prompt reads
     * "You met Seraphine, recovered the Moon Sigil, and escaped the crypt."
     * rather than a relevance-ranked list.
     *
     * Compression format:
     * - 0 entries → `""`
     * - 1 entry  → `"Summary."`
     * - 2 entries → `"Summary and summary."`
     * - 3+ entries → `"Summary, summary, and summary."`
     *
     * Returns an empty string when [entries] is empty.
     */
    fun toRecapString(): String {
        if (entries.isEmpty()) return ""
        val fragments = entries
            .sortedWith(compareBy { it.createdAtTurn ?: Int.MAX_VALUE })
            .map { it.summary.asSentenceFragment() }
        return when (fragments.size) {
            1 -> "${fragments[0]}."
            2 -> "${fragments[0]} and ${fragments[1].lowercaseFirst()}."
            else -> {
                val first = fragments[0]
                val middle = fragments.drop(1).dropLast(1).joinToString(", ") { it.lowercaseFirst() }
                val tail = fragments.last().lowercaseFirst()
                val head = if (middle.isEmpty()) first else "$first, $middle"
                "$head, and $tail."
            }
        }
    }
}

private fun String.asSentenceFragment(): String = trimEnd().trimEnd('.')

private fun String.lowercaseFirst(): String =
    if (isEmpty()) this else first().lowercaseChar() + drop(1)
