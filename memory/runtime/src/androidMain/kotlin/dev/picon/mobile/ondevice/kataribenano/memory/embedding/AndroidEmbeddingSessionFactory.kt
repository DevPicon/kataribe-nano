package dev.picon.mobile.ondevice.kataribenano.memory.embedding

import com.google.ai.edge.litertlm.Backend
import com.google.ai.edge.litertlm.EmbeddingEngine
import com.google.ai.edge.litertlm.EmbeddingEngineConfig
import com.google.ai.edge.litertlm.EmbeddingOptions
import com.google.ai.edge.litertlm.InputData

class AndroidEmbeddingSessionFactory(
    private val cacheDirectory: String,
) : BlockingEmbeddingSessionFactory {
    override fun create(modelPath: String): BlockingEmbeddingSession =
        AndroidEmbeddingSession(
            EmbeddingEngine(
                EmbeddingEngineConfig(
                    modelPath = modelPath,
                    backend = Backend.CPU(),
                    cacheDir = cacheDirectory,
                    maxInputLength = 512,
                ),
            ),
        )
}

private class AndroidEmbeddingSession(
    private val engine: EmbeddingEngine,
) : BlockingEmbeddingSession {
    override fun load() {
        engine.initialize()
    }

    override fun compute(formattedText: String): List<Float> =
        engine
            .computeEmbedding(
                listOf(InputData.Text(formattedText)),
                EmbeddingOptions(
                    normalize = true,
                    outputSize = 768,
                ),
            ).embedding
            .toList()

    override fun close() {
        engine.close()
    }
}
