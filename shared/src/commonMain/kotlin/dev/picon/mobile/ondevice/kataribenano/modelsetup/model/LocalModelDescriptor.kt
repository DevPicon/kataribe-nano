package dev.picon.mobile.ondevice.kataribenano.modelsetup.model

data class LocalModelDescriptor(
    val id: String = "",
    val displayName: String = "",
    val version: String = "",
    val engine: String = "",
    val backend: String = "",
    val format: String = "",
    val localFilename: String = "",
    val expectedSizeBytes: Long? = null,
    val sha256: String? = null,
    val defaultContextLength: Int? = null,
    val downloadUrl: String? = null,
    val supportsStreaming: Boolean = false,
    val supportsSpeculativeDecoding: Boolean = false,
    val requiresPromptTemplateFormatting: Boolean = false,
)
