package dev.picon.mobile.ondevice.kataribenano.memory.model

data class RetrievedMemory(
    val entry: MemoryEntry,
    val relevanceScore: Float,
    val explanation: RetrievalExplanation? = null,
)
