package dev.picon.mobile.ondevice.kataribenano.memory.model

data class MemoryEntry(
    val id: String,
    val content: String,
    val tags: List<String> = emptyList(),
    val category: MemoryCategory = MemoryCategory.GENERAL,
    val importance: Float = 1.0f,
    val timestamp: Long = 0L,
    val sourceSceneId: String? = null,
)
