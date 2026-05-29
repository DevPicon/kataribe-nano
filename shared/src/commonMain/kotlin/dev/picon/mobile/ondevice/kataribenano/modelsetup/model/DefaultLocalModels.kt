package dev.picon.mobile.ondevice.kataribenano.modelsetup.model

object DefaultLocalModels {
    val gemma4E2B = LocalModelDescriptor(
        id = "gemma-4-e2b-it-litert-lm",
        displayName = "Gemma 4 E2B",
        version = "it",
        engine = "LiteRT-LM",
        backend = "CPU",
        format = ".litertlm",
        localFilename = "gemma-4-E2B-it.litertlm",
        expectedSizeBytes = 2_588_147_712,
    )
}
