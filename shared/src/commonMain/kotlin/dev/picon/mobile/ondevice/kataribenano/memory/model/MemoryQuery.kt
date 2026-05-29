package dev.picon.mobile.ondevice.kataribenano.memory.model

data class MemoryQuery(
    val text: String,
    val tags: List<String> = emptyList(),
    val categories: List<MemoryCategory> = emptyList(),
    val maxResults: Int = 5,
)
