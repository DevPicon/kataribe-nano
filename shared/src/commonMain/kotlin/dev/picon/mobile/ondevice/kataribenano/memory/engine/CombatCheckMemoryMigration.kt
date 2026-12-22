package dev.picon.mobile.ondevice.kataribenano.memory.engine

import dev.picon.mobile.ondevice.kataribenano.memory.model.MemoryCategory
import dev.picon.mobile.ondevice.kataribenano.memory.model.MemoryEntry
import dev.picon.mobile.ondevice.kataribenano.memory.semantic.MemoryFactMigration

/** Only the historical deterministic combat producer shape is corrected; authored lore is untouched. */
object CombatCheckMemoryMigration : MemoryFactMigration {
    override val id = "combat-check-not-defeat-v1"

    override fun transform(entry: MemoryEntry): MemoryEntry {
        val producerShape =
            entry.category == MemoryCategory.EVENT && entry.id.startsWith("event-") &&
                entry.tags.toSet() in setOf(setOf("combat", "npc"), setOf("combat", "creature"))
        if (!producerShape || !entry.content.endsWith(".") || " in " !in entry.content) return entry
        val content =
            when {
                entry.content.startsWith("Defeated ") -> {
                    "Attack check succeeded against " + entry.content.removePrefix("Defeated ")
                }

                entry.content.startsWith("Failed to defeat ") -> {
                    "Attack check failed against " + entry.content.removePrefix("Failed to defeat ")
                }

                else -> {
                    entry.content
                }
            }
        return if (content == entry.content) entry else entry.copy(content = content)
    }
}
