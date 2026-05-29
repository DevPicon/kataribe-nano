package dev.picon.mobile.ondevice.kataribenano.memory.engine

import dev.picon.mobile.ondevice.kataribenano.memory.model.MemoryEntry

interface VectorStore {
    suspend fun upsert(entries: List<MemoryEntry>)

    suspend fun search(query: String): List<MemoryEntry>
}
