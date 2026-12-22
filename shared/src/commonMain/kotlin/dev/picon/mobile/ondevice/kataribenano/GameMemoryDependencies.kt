package dev.picon.mobile.ondevice.kataribenano

import dev.picon.mobile.ondevice.kataribenano.memory.engine.DeterministicEmbeddingStrategy
import dev.picon.mobile.ondevice.kataribenano.memory.engine.DeterministicMemoryExtractionEngine
import dev.picon.mobile.ondevice.kataribenano.memory.engine.EmbeddingStrategy
import dev.picon.mobile.ondevice.kataribenano.memory.engine.MemoryExtractionEngine
import dev.picon.mobile.ondevice.kataribenano.memory.engine.VectorStore
import dev.picon.mobile.ondevice.kataribenano.memory.semantic.MemoryService
import dev.picon.mobile.ondevice.kataribenano.memory.store.FileBackedVectorStore
import dev.picon.mobile.ondevice.kataribenano.memory.store.PlatformVectorStorePersistence

/** App-domain composition; generic memory modules never depend on gameplay extraction. */
class GameMemoryDependencies(
    val vectorStore: VectorStore =
        FileBackedVectorStore(
            PlatformVectorStorePersistence(),
            DeterministicEmbeddingStrategy.DIMENSIONS,
        ),
    val embeddingStrategy: EmbeddingStrategy = DeterministicEmbeddingStrategy(),
    val extractionEngine: MemoryExtractionEngine = DeterministicMemoryExtractionEngine(),
    val service: MemoryService? = null,
)
