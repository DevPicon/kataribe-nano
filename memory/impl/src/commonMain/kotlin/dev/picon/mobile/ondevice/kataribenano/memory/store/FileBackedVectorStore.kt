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
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * JSON-backed [VectorStore] that survives process death via [VectorStorePersistence].
 *
 * Items are loaded lazily on the first mutating or reading operation and flushed to
 * the persistence layer after every write. The store delegates search and scoring to
 * the same keyword-based algorithm used by [InMemoryVectorStore], ensuring retrieval
 * parity between the in-memory and file-backed implementations.
 *
 * The serialized format is:
 * ```json
 * { "version": 1, "items": [ ...VectorStoreItem... ] }
 * ```
 *
 * If the persisted content is missing or malformed, the store initializes empty and
 * continues without error. Note: if any single [MemoryEntry] in the snapshot fails
 * validation (for example, an importance value outside 0.0..1.0), the entire snapshot
 * is discarded and the store initializes empty. Entry-level quarantine is not
 * implemented — one corrupt record causes total snapshot loss for that session.
 *
 * **Multi-instance isolation:** Two [FileBackedVectorStore] instances sharing the same
 * [VectorStorePersistence] do not observe each other's writes after initialization.
 * Each instance keeps its own in-memory cache. Use one store instance per owner.
 *
 * **Embedding dimension compatibility:** If [expectedEmbeddingDimensions] is provided
 * and the persisted snapshot records a different (non-null) dimension, the snapshot is
 * discarded and the store initializes empty. This is intentional MVP behavior — changing
 * the embedding strategy is treated as an incompatible state boundary. No migration or
 * automatic re-indexing is performed. The caller is responsible for re-populating the
 * store after a strategy upgrade.
 *
 * **Thread safety:** Same constraints as [InMemoryVectorStore] — safe for a single
 * coroutine write path; requires a Mutex if concurrent write paths are introduced.
 */
class FileBackedVectorStore(
    private val persistence: VectorStorePersistence,
    private val expectedEmbeddingDimensions: Int? = null,
) : VectorStore {

    private val _items = mutableMapOf<String, VectorStoreItem>()
    private var _loaded = false

    override suspend fun upsert(item: VectorStoreItem) {
        ensureLoaded()
        _items[item.entry.id] = item
        persist()
    }

    override suspend fun upsertAll(items: List<VectorStoreItem>) {
        ensureLoaded()
        items.forEach { _items[it.entry.id] = it }
        persist()
    }

    override suspend fun search(query: MemoryQuery): List<RetrievedMemory> {
        ensureLoaded()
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
        ensureLoaded()
        _items.remove(id)
        persist()
    }

    override suspend fun clear() {
        // Delete from persistence first. If delete() throws, _items and _loaded are
        // unchanged, leaving the store in a consistent state with old data still accessible.
        persistence.delete()
        _items.clear()
        _loaded = true
    }

    // --- Load / persist ---

    private suspend fun ensureLoaded() {
        if (_loaded) return
        val raw = persistence.read()
        if (raw != null) {
            try {
                val snapshot = json.decodeFromString<VectorStoreSnapshot>(raw)
                if (isDimensionMismatch(snapshot.embeddingDimensions)) {
                    // Embedding strategy changed — persisted vectors are incompatible.
                    // Start empty; the snapshot is NOT overwritten until the next persist().
                } else {
                    snapshot.items.forEach { _items[it.entry.id] = it }
                }
            } catch (_: Exception) {
                // Malformed JSON — start empty
            }
        }
        _loaded = true
    }

    private fun isDimensionMismatch(persistedDimensions: Int?): Boolean {
        return expectedEmbeddingDimensions != null
            && persistedDimensions != null
            && persistedDimensions != expectedEmbeddingDimensions
    }

    private suspend fun persist() {
        val snapshot = VectorStoreSnapshot(
            version = 1,
            items = _items.values.toList(),
            embeddingDimensions = expectedEmbeddingDimensions,
        )
        persistence.write(json.encodeToString(snapshot))
    }

    // --- Scoring (mirrors InMemoryVectorStore) ---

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

    // --- Serialization ---

    @Serializable
    private data class VectorStoreSnapshot(
        val version: Int = 1,
        val items: List<VectorStoreItem> = emptyList(),
        val embeddingDimensions: Int? = null,
    )

    companion object {
        private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    }
}
