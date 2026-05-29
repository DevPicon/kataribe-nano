package dev.picon.mobile.ondevice.kataribenano.memory.model

/**
 * Describes a retrieval query submitted to [dev.picon.mobile.ondevice.kataribenano.memory.engine.RetrievalEngine]
 * or [dev.picon.mobile.ondevice.kataribenano.memory.engine.VectorStore].
 *
 * @property text The natural-language query string. A future implementation will embed this text
 *   before performing similarity search.
 * @property tags Optional tag filter. Uses OR semantics: an entry matches if it contains at
 *   least one of the listed tags. An empty list means no tag filtering is applied.
 * @property categories Optional category filter. An entry matches if its [MemoryEntry.category]
 *   is in this list. An empty list means no category filtering is applied.
 * @property maxResults Maximum number of results to return. Defaults to 5. Implementations
 *   must respect this limit and return at most [maxResults] entries, ranked by relevance.
 */
data class MemoryQuery(
    val text: String,
    val tags: List<String> = emptyList(),
    val categories: List<MemoryCategory> = emptyList(),
    val maxResults: Int = 5,
)
