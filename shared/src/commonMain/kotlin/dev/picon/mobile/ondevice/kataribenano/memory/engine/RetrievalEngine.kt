package dev.picon.mobile.ondevice.kataribenano.memory.engine

import dev.picon.mobile.ondevice.kataribenano.memory.model.MemoryQuery
import dev.picon.mobile.ondevice.kataribenano.memory.model.RetrievedMemory

interface RetrievalEngine {
    suspend fun retrieve(query: MemoryQuery): List<RetrievedMemory>
}
