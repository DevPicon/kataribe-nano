package dev.picon.mobile.ondevice.kataribenano.memory.semantic

import dev.picon.mobile.ondevice.kataribenano.memory.embedding.EmbeddingGemma2
import dev.picon.mobile.ondevice.kataribenano.modelsetup.model.LocalModelDescriptor

internal val embeddingModelDescriptor =
    LocalModelDescriptor(
        id = "embeddinggemma-2-text-270m",
        displayName = "EmbeddingGemma 2 text",
        version = "270M",
        engine = "LiteRT-LM",
        backend = "CPU",
        format = "litertlm",
        localFilename = EmbeddingGemma2.FILENAME,
        expectedSizeBytes = EmbeddingGemma2.SIZE_BYTES,
        sha256 = EmbeddingGemma2.SHA256,
        downloadUrl = EmbeddingGemma2.URL,
    )
