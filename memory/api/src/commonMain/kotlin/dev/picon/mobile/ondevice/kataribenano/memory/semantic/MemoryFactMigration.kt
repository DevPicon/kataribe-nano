package dev.picon.mobile.ondevice.kataribenano.memory.semantic

import dev.picon.mobile.ondevice.kataribenano.memory.model.MemoryEntry

/** Versioned application-owned correction. Pure and deterministic; IDs and campaign ownership cannot change. */
interface MemoryFactMigration {
    val id: String

    fun transform(entry: MemoryEntry): MemoryEntry
}
