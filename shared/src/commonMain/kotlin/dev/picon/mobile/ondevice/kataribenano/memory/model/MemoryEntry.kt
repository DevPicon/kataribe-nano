package dev.picon.mobile.ondevice.kataribenano.memory.model

import kotlinx.serialization.Serializable

/**
 * A single stored memory fact.
 *
 * @property id Unique identifier for this entry.
 * @property content The stored fact as a plain string. Should be a concise, self-contained
 *   statement rather than a full transcript excerpt.
 * @property tags Descriptive labels for this entry. Used for optional tag-based filtering
 *   in [MemoryQuery]. Tag matching uses OR semantics: an entry matches a query if it shares
 *   at least one tag with the query's tag list.
 * @property category Broad category for this memory. Defaults to [MemoryCategory.GENERAL].
 * @property importance Static importance weight in the range [0.0, 1.0]. Higher values signal
 *   that this entry should be preferred when there is competition for limited prompt space.
 *   Must be in 0.0..1.0; construction fails with [IllegalArgumentException] otherwise.
 * @property timestamp Optional creation timestamp in milliseconds. Null means unknown or unset.
 *   A value of 0L is a valid timestamp (Unix epoch) and is distinct from null.
 * @property sourceSceneId Optional ID of the scene from which this memory originated.
 * @property memoryScopeId Owning campaign. A blank ID represents the legacy save scope.
 */
@Serializable
data class MemoryEntry(
    val id: String,
    val content: String,
    val tags: List<String> = emptyList(),
    val category: MemoryCategory = MemoryCategory.GENERAL,
    val importance: Float = 1.0f,
    val timestamp: Long? = null,
    val sourceSceneId: String? = null,
    val memoryScopeId: String = "",
) {
    init {
        require(importance in 0.0f..1.0f) {
            "importance must be in 0.0..1.0, was $importance"
        }
    }
}
