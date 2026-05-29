package dev.picon.mobile.ondevice.kataribenano.memory.model

data class MemoryEntry(
    val id: String = "",
    val content: String = "",
    val tags: List<String> = emptyList(),
)
