package dev.picon.mobile.ondevice.kataribenano.memory.store

import dev.picon.mobile.ondevice.kataribenano.memory.engine.VectorStore
import dev.picon.mobile.ondevice.kataribenano.memory.model.MemoryEntry
import dev.picon.mobile.ondevice.kataribenano.memory.model.MemoryQuery
import dev.picon.mobile.ondevice.kataribenano.memory.model.RetrievedMemory
import dev.picon.mobile.ondevice.kataribenano.memory.model.VectorStoreItem

/**
 * Process-scoped, in-memory [VectorStore] for architecture validation.
 *
 * Storage survives only for the process lifetime. There is no persistence across
 * app relaunch. This implementation is intended for MVP validation of the full
 * RAG pipeline before a file-backed or platform-native store is introduced.
 *
 * Search uses keyword-based scoring rather than vector cosine similarity. The
 * [dev.picon.mobile.ondevice.kataribenano.memory.model.EmbeddingVector] values
 * stored alongside each entry are accepted but ignored during search. This allows
 * the [dev.picon.mobile.ondevice.kataribenano.memory.engine.FakeEmbeddingStrategy]
 * placeholder to satisfy the contract without affecting retrieval quality.
 *
 * Scoring: shared significant tokens between query and entry content, plus a
 * 0.5× bonus per matching tag token. Importance-weighted: final score =
 * keyword_score × entry.importance. Entries with no token overlap score zero
 * and are excluded from results.
 *
 * **Thread safety:** This store uses a plain [MutableMap] with no synchronization.
 * It is safe for the current ViewModel write path where all [upsert]/[upsertAll]
 * calls originate from a single `viewModelScope.launch` coroutine. If concurrent
 * write paths are added (e.g., background indexing or multi-scope access), protect
 * with a `Mutex` or replace the storage with a thread-safe data structure.
 *
 * TODO: Replace with a file-backed or platform-native store for cross-session
 * memory persistence (future task).
 */
class InMemoryVectorStore : VectorStore {

    private val _items = mutableMapOf<String, VectorStoreItem>()

    override suspend fun upsert(item: VectorStoreItem) {
        _items[item.entry.id] = item
    }

    override suspend fun upsertAll(items: List<VectorStoreItem>) {
        items.forEach { upsert(it) }
    }

    override suspend fun search(query: MemoryQuery): List<RetrievedMemory> {
        return _items.values
            .filter { matchesFilters(query, it.entry) }
            .mapNotNull { item ->
                val score = keywordScore(query.text, item.entry)
                if (score > 0f) RetrievedMemory(entry = item.entry, relevanceScore = score)
                else null
            }
            .sortedByDescending { it.relevanceScore }
            .take(query.maxResults)
    }

    override suspend fun delete(id: String) {
        _items.remove(id)
    }

    override suspend fun clear() {
        _items.clear()
    }

    // --- Scoring ---

    private fun keywordScore(queryText: String, entry: MemoryEntry): Float {
        val queryTokens = tokenize(queryText)
        if (queryTokens.isEmpty()) return 0f

        val contentTokens = tokenize(entry.content)
        val wordOverlap = queryTokens.intersect(contentTokens).size.toFloat()

        val tagTokens = entry.tags.flatMap { tokenize(it) }.toSet()
        val tagOverlap = queryTokens.intersect(tagTokens).size.toFloat() * 0.5f

        val rawScore = wordOverlap + tagOverlap
        return rawScore * entry.importance
    }

    private fun matchesFilters(query: MemoryQuery, entry: MemoryEntry): Boolean {
        if (query.tags.isNotEmpty() && entry.tags.none { it in query.tags }) return false
        if (query.categories.isNotEmpty() && entry.category !in query.categories) return false
        return true
    }

    private fun tokenize(text: String): Set<String> =
        text.lowercase()
            .split(Regex("[^a-z0-9]+"))
            .filter { it.length >= 3 && it !in STOPWORDS }
            .toSet()

    companion object {
        private val STOPWORDS = setOf(
            "the", "and", "was", "are", "for", "has", "had", "its",
            "but", "not", "this", "with", "from", "have", "that",
            "into", "will", "been", "were", "did", "can", "said",
            "also", "than", "then", "them", "they", "their",
            "she", "him", "his", "her", "our", "who", "one",
            "out", "all", "there", "when", "about",
        )
    }
}
