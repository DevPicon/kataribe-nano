package dev.picon.mobile.ondevice.kataribenano.memory.engine

import dev.picon.mobile.ondevice.kataribenano.memory.model.MemoryCategory
import dev.picon.mobile.ondevice.kataribenano.memory.model.MemoryEntry
import kotlin.test.Test
import kotlin.test.assertEquals

class CombatCheckMemoryMigrationTest {
    private val old =
        MemoryEntry(
            "event-custodian:campaign-a",
            "Defeated Custodian in Vault.",
            tags = listOf("combat", "npc"),
            category = MemoryCategory.EVENT,
            sourceSceneId = "vault",
            memoryScopeId = "campaign-a",
        )

    @Test fun exactHistoricalProducerIsCorrectedWithoutChangingProvenance() {
        val fixed = CombatCheckMemoryMigration.transform(old)
        assertEquals(old.copy(content = "Attack check succeeded against Custodian in Vault."), fixed)
        assertEquals(fixed, CombatCheckMemoryMigration.transform(fixed))
        assertEquals(
            "Attack check failed against Custodian in Vault.",
            CombatCheckMemoryMigration
                .transform(
                    old.copy(content = "Failed to defeat Custodian in Vault."),
                ).content,
        )
    }

    @Test fun authoredLoreAndDifferentProducersAreUntouched() {
        for (entry in listOf(
            old.copy(category = MemoryCategory.WORLD_LORE),
            old.copy(tags = listOf("authored-fact")),
            old.copy(id = "dialogue:custodian"),
            old.copy(content = "Defeated no one."),
        )) {
            assertEquals(entry, CombatCheckMemoryMigration.transform(entry))
        }
    }
}
