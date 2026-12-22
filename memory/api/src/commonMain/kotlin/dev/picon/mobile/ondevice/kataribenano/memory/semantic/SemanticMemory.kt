package dev.picon.mobile.ondevice.kataribenano.memory.semantic

import dev.picon.mobile.ondevice.kataribenano.memory.engine.RetrievalEngine
import dev.picon.mobile.ondevice.kataribenano.memory.model.EmbeddingVector
import dev.picon.mobile.ondevice.kataribenano.memory.model.MemoryEntry
import kotlinx.coroutines.flow.StateFlow
import kotlin.math.sqrt

enum class EmbeddingPurpose { QUERY, DOCUMENT }

data class EmbeddingProfile(
    val id: String,
    val dimensions: Int,
    val queryPrefix: String,
    val documentPrefix: String,
) {
    init {
        require(id.isNotBlank() && dimensions in 1..4096)
    }

    fun input(
        text: String,
        purpose: EmbeddingPurpose,
    ): String {
        require(text.isNotBlank() && text.length <= 2048) { "Memory input must contain 1–2048 characters" }
        return (if (purpose == EmbeddingPurpose.QUERY) queryPrefix else documentPrefix) + text.trim()
    }

    /** Truncate the full model output, then renormalize; never compare raw/truncated vectors. */
    fun normalize(values: List<Float>): EmbeddingVector {
        require(values.size >= dimensions && values.all { it.isFinite() })
        val selected = values.take(dimensions)
        val norm = sqrt(selected.sumOf { it.toDouble() * it })
        require(norm > 1e-10)
        return EmbeddingVector(selected.map { (it / norm).toFloat() })
    }
}

interface TextEmbedder {
    val profile: EmbeddingProfile

    suspend fun isAvailable(): Boolean

    suspend fun embed(
        texts: List<String>,
        purpose: EmbeddingPurpose,
    ): List<EmbeddingVector>
}

interface EmbeddingModelAssets {
    suspend fun verifiedPath(): String?

    /** Explicit preparation only. Query/remember operations must never download implicitly. */
    suspend fun download(onProgress: (Float) -> Unit)
}

enum class MemoryBackendPhase { UNINITIALIZED, DOWNLOADING, INDEXING, SEMANTIC, FALLBACK, ERROR }

data class MemoryBackendState(
    val phase: MemoryBackendPhase = MemoryBackendPhase.UNINITIALIZED,
    val indexedFacts: Int = 0,
    val progress: Float? = null,
    val diagnostic: String? = null,
)

interface MemoryService : RetrievalEngine {
    val state: StateFlow<MemoryBackendState>

    suspend fun initialize()

    suspend fun prepare()

    suspend fun remember(entries: List<MemoryEntry>)

    suspend fun delete(id: String)

    suspend fun clear()
}
