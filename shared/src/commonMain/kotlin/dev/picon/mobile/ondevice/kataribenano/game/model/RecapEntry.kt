package dev.picon.mobile.ondevice.kataribenano.game.model

/**
 * A single short-term narrative recap event.
 *
 * Recap entries are written by the game system, not by the narrator.
 * They capture factual, summarized events for short-term prompt continuity.
 *
 * @property id Stable identifier (UUID or slug). Must be unique within a [RecapState].
 * @property summary Summarized factual event in plain prose. Should be concise (40–80 tokens).
 * @property importance Weight in [0.0, 1.0]. Governs retention priority when recap exceeds
 *   [RecapState.maxEntries]. Must be in range; construction fails otherwise.
 * @property sourceSceneId Scene ID where this event occurred.
 * @property sourceTurn Turn number where this event occurred.
 * @property tags Optional classification labels (e.g. "npc", "quest", "location").
 * @property createdAtTurn Turn number when this entry was first added to recap.
 * @property shouldPromoteToMemory When true, this entry is a candidate for lore extraction
 *   at the next checkpoint boundary (Task 029).
 */
data class RecapEntry(
    val id: String,
    val summary: String,
    val importance: Float = 0.5f,
    val sourceSceneId: String? = null,
    val sourceTurn: Int? = null,
    val tags: List<String> = emptyList(),
    val createdAtTurn: Int? = null,
    val shouldPromoteToMemory: Boolean = false,
) {
    init {
        require(importance in 0.0f..1.0f) {
            "importance must be in 0.0..1.0, was $importance"
        }
    }
}
