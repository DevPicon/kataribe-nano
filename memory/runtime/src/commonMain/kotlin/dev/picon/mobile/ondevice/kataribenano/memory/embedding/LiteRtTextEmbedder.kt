package dev.picon.mobile.ondevice.kataribenano.memory.embedding

import dev.picon.mobile.ondevice.kataribenano.memory.model.EmbeddingVector
import dev.picon.mobile.ondevice.kataribenano.memory.semantic.EmbeddingModelAssets
import dev.picon.mobile.ondevice.kataribenano.memory.semantic.EmbeddingProfile
import dev.picon.mobile.ondevice.kataribenano.memory.semantic.EmbeddingPurpose
import dev.picon.mobile.ondevice.kataribenano.memory.semantic.TextEmbedder
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

interface BlockingEmbeddingSession {
    fun load()

    fun compute(formattedText: String): List<Float>

    fun close()
}

fun interface BlockingEmbeddingSessionFactory {
    fun create(modelPath: String): BlockingEmbeddingSession
}

object EmbeddingGemma2 {
    const val SHA256 = "2d079ee2f6f066b1f368e8d7c819f55214eaef1d0513b312321901f30ab286fb"
    const val SIZE_BYTES = 164626432L
    const val FILENAME = "embeddinggemma-2-text-270m.litertlm"
    const val URL =
        "https://huggingface.co/litert-community/embeddinggemma-2-text-270m-litert-lm/" +
            "resolve/9be6e8b90982095dc05c2bd162e4b954ee4dbac7/embeddinggemma-2-text-270m.litertlm"
    val profile =
        EmbeddingProfile(
            "embeddinggemma2:$SHA256:model-card:full768:truncate256:l2:litert0.20.0",
            256,
            "task: search result | query: ",
            "title: none | text: ",
        )
}

/** One bounded native session per batch. Never hold a second loaded model between operations. */
class LiteRtTextEmbedder(
    private val assets: EmbeddingModelAssets,
    private val factory: BlockingEmbeddingSessionFactory,
    private val dispatcher: CoroutineDispatcher = Dispatchers.Default,
) : TextEmbedder {
    override val profile = EmbeddingGemma2.profile
    private val mutex = Mutex()

    override suspend fun isAvailable(): Boolean = assets.verifiedPath() != null

    override suspend fun embed(
        texts: List<String>,
        purpose: EmbeddingPurpose,
    ): List<EmbeddingVector> =
        withContext(dispatcher) {
            require(texts.size in 1..32)
            val inputs = texts.map { profile.input(it, purpose) }
            mutex.withLock {
                currentCoroutineContext().ensureActive()
                val session = factory.create(checkNotNull(assets.verifiedPath()) { "Embedding model is not prepared" })
                try {
                    session.load()
                    inputs.map { input ->
                        currentCoroutineContext().ensureActive()
                        val output = session.compute(input)
                        currentCoroutineContext().ensureActive()
                        profile.normalize(output)
                    }
                } finally {
                    session.close()
                }
            }
        }
}
