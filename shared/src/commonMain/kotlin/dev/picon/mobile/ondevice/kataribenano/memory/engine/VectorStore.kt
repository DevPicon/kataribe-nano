package dev.picon.mobile.ondevice.kataribenano.memory.engine

import dev.picon.mobile.ondevice.kataribenano.memory.model.MemoryEntry
import dev.picon.mobile.ondevice.kataribenano.memory.model.MemoryQuery
import dev.picon.mobile.ondevice.kataribenano.memory.model.RetrievedMemory

interface VectorStore {
    suspend fun upsert(entries: List<MemoryEntry>)
    suspend fun search(query: MemoryQuery): List<RetrievedMemory>
    suspend fun delete(id: String)
    suspend fun clear()
}
