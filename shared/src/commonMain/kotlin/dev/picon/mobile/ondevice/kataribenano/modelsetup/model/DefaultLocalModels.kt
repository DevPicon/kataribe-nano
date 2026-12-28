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
        sha256 = "181938105e0eefd105961417e8da75903eacda102c4fce9ce90f50b97139a63c",
        defaultContextLength = 4096,
        downloadUrl =
            "https://huggingface.co/litert-community/gemma-4-E2B-it-litert-lm/" +
                "resolve/0cf3bf1bda4b23e529296ca85ea8ba97807e027c/gemma-4-E2B-it.litertlm",
        supportsStreaming = true,
        supportsSpeculativeDecoding = true,
        requiresPromptTemplateFormatting = false,
    )
}
