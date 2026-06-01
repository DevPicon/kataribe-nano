package dev.picon.mobile.ondevice.kataribenano.memory.engine

import dev.picon.mobile.ondevice.kataribenano.memory.model.MemoryEntry
import dev.picon.mobile.ondevice.kataribenano.memory.model.MemoryExtractionRequest

interface MemoryExtractionEngine {
    fun extract(request: MemoryExtractionRequest): List<MemoryEntry>
}
