package dev.picon.mobile.ondevice.kataribenano.memory.engine

import dev.picon.mobile.ondevice.kataribenano.memory.model.MemoryEntry

interface RetrievalEngine {
    suspend fun retrieve(query: String): List<MemoryEntry>
}
