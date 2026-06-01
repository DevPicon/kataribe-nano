package dev.picon.mobile.ondevice.kataribenano.memory.engine

/**
 * Single source of truth for memory tokenization across the retrieval and embedding pipeline.
 *
 * All tokenization in [InMemoryVectorStore], [FileBackedVectorStore], and
 * [DeterministicEmbeddingStrategy] must go through this object so that scoring and
 * embedding use an identical vocabulary.
 *
 * Rules:
 * - Lowercase the input.
 * - Split on runs of non-alphanumeric characters.
 * - Drop tokens shorter than 3 characters.
 * - Remove stopwords.
 * - Return a [Set]: duplicate tokens are deduplicated. Term frequency does not affect
 *   downstream scores or vectors — "Seraphine Seraphine" tokenizes identically to
 *   "Seraphine". Token order is also irrelevant (bag-of-words).
 *
 * **Forward compatibility:** Changing any of the above rules — adding stopwords, changing
 * the minimum length, or switching from Set to Bag — will alter both retrieval scores and
 * embedding vector values. Any such change invalidates persisted [FileBackedVectorStore]
 * snapshots even when the embedding dimension is unchanged. A strategy version bump or
 * store invalidation is required.
 */
internal object MemoryTokenizer {

    fun tokenize(text: String): Set<String> =
        text.lowercase()
            .split(Regex("[^a-z0-9]+"))
            .filter { it.length >= 3 && it !in STOPWORDS }
            .toSet()

    private val STOPWORDS = setOf(
        "the", "and", "was", "are", "for", "has", "had", "its",
        "but", "not", "this", "with", "from", "have", "that",
        "into", "will", "been", "were", "did", "can", "said",
        "also", "than", "then", "them", "they", "their",
        "she", "him", "his", "her", "our", "who", "one",
        "out", "all", "there", "when", "about",
    )
}
