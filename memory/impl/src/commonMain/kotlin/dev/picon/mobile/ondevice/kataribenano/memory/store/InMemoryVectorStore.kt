package dev.picon.mobile.ondevice.kataribenano.memory.store

import dev.picon.mobile.ondevice.kataribenano.memory.engine.CosineSimilarity
import dev.picon.mobile.ondevice.kataribenano.memory.engine.MemoryTokenizer
import dev.picon.mobile.ondevice.kataribenano.memory.engine.VectorStore
import dev.picon.mobile.ondevice.kataribenano.memory.model.MemoryEntry
import dev.picon.mobile.ondevice.kataribenano.memory.model.MemoryQuery
import dev.picon.mobile.ondevice.kataribenano.memory.model.RetrievalExplanation
import dev.picon.mobile.ondevice.kataribenano.memory.model.RetrievalMode
import dev.picon.mobile.ondevice.kataribenano.memory.model.RetrievedMemory
import dev.picon.mobile.ondevice.kataribenano.memory.model.VectorStoreItem

/**
 * Process-scoped, in-memory [VectorStore] for architecture validation.
 *
 * Storage survives only for the process lifetime. There is no persistence across
 * app relaunch. This implementation is intended for MVP validation of the full
 * RAG pipeline before a file-backed or platform-native store is introduced.
 *
 * **Scoring — two paths depending on [MemoryQuery.queryEmbedding]:**
 *
 * - When `queryEmbedding` is **null**: pure keyword scoring.
 *   `score = keywordScore(query, entry)` where keyword score is importance-weighted
 *   token overlap (content + 0.5× tag bonus) against the query text.
 *
 * - When `queryEmbedding` is **non-null**: hybrid scoring via [HybridScoringWeights].
 *   `score = semScore × 0.7 + kwScore × 0.3`
 *   where `semScore = CosineSimilarity.compute(queryEmbedding, item.embedding).coerceAtLeast(0f)`.
 *   If stored and query embeddings have mismatched dimensions, [CosineSimilarity] returns `0f`
 *   and the result degrades to `kwScore × 0.3` (keyword-only contribution).
 *
 * Entries with a combined score of `0f` are excluded from results. The
 * [dev.picon.mobile.ondevice.kataribenano.memory.engine.DeterministicRetrievalEngine]
 * applies an additional minimum-score threshold on top of what the store returns.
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
        val queryEmbedding = query.queryEmbedding
        return _items.values
            .filter { matchesFilters(query, it.entry) }
            .mapNotNull { item ->
                val mode = when {
                    queryEmbedding == null -> RetrievalMode.KEYWORD_ONLY
                    queryEmbedding.dimensions != item.embedding.dimensions -> RetrievalMode.SEMANTIC_FALLBACK_KEYWORD
                    else -> RetrievalMode.HYBRID
                }
                val semScore: Float
                val kwScore: Float
                val score: Float
                if (queryEmbedding != null) {
                    semScore = CosineSimilarity.compute(queryEmbedding, item.embedding).coerceAtLeast(0f)
                    kwScore = keywordScore(query.text, item.entry)
                    score = semScore * HybridScoringWeights.SEMANTIC_WEIGHT + kwScore * HybridScoringWeights.KEYWORD_WEIGHT
                } else {
                    semScore = 0f
                    kwScore = keywordScore(query.text, item.entry)
                    score = kwScore
                }
                if (score > 0f) {
                    RetrievedMemory(
                        entry = item.entry,
                        relevanceScore = score,
                        explanation = RetrievalExplanation(
                            entryId = item.entry.id,
                            keywordScore = kwScore,
                            semanticScore = semScore,
                            finalScore = score,
                            mode = mode,
                        ),
                    )
                } else null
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
        if (query.memoryScopeId != null && query.memoryScopeId != entry.memoryScopeId) return false
        if (query.tags.isNotEmpty() && entry.tags.none { it in query.tags }) return false
        if (query.categories.isNotEmpty() && entry.category !in query.categories) return false
        return true
    }

    private fun tokenize(text: String): Set<String> = MemoryTokenizer.tokenize(text)

}
