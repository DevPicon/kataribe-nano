package dev.picon.mobile.ondevice.kataribenano.memory.store

import dev.picon.mobile.ondevice.kataribenano.memory.engine.FakeEmbeddingStrategy
import dev.picon.mobile.ondevice.kataribenano.memory.model.EmbeddingVector
import dev.picon.mobile.ondevice.kataribenano.memory.model.MemoryCategory
import dev.picon.mobile.ondevice.kataribenano.memory.model.MemoryEntry
import dev.picon.mobile.ondevice.kataribenano.memory.model.MemoryQuery
import dev.picon.mobile.ondevice.kataribenano.memory.model.VectorStoreItem
import kotlin.coroutines.Continuation
import kotlin.coroutines.CoroutineContext
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.coroutines.startCoroutine
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class InMemoryVectorStoreTest {

    private val store = InMemoryVectorStore()

    // --- Upsert ---

    @Test
    fun upsertStoresEntry() {
        val entry = npcEntry("seraphine-01", "Spoke with Seraphine in Ashwood Crossing.")
        runSuspend { store.upsert(item(entry)) }

        val results = runSuspend { store.search(query("Seraphine")) }
        assertEquals(1, results.size)
        assertEquals("seraphine-01", results.first().entry.id)
    }

    @Test
    fun upsertSameIdUpdatesExistingEntry() {
        val original = npcEntry("npc-harlan", "Spoke with Old Harlan in Tavern.")
        val updated = npcEntry("npc-harlan", "Defeated Old Harlan in the marketplace.")

        runSuspend {
            store.upsert(item(original))
            store.upsert(item(updated))
        }

        val results = runSuspend { store.search(query("Harlan")) }
        assertEquals(1, results.size)
        assertEquals("Defeated Old Harlan in the marketplace.", results.first().entry.content)
    }

    @Test
    fun upsertAllStoresMultipleEntries() {
        val entries = listOf(
            npcEntry("npc-a", "Spoke with Aldric in the gatehouse."),
            npcEntry("npc-b", "Spoke with Britta in the temple."),
        )
        runSuspend { store.upsertAll(entries.map { item(it) }) }

        val results = runSuspend { store.search(query("spoke gatehouse temple")) }
        assertEquals(2, results.size)
    }

    // --- Clear and delete ---

    @Test
    fun clearRemovesAllEntries() {
        runSuspend {
            store.upsert(item(npcEntry("e1", "Spoke with Mira in the inn.")))
            store.upsert(item(npcEntry("e2", "Spoke with Aldric in the keep.")))
            store.clear()
        }

        val results = runSuspend { store.search(query("Mira Aldric")) }
        assertTrue(results.isEmpty())
    }

    @Test
    fun deleteRemovesSpecificEntry() {
        runSuspend {
            store.upsert(item(npcEntry("npc-mira", "Spoke with Mira in the vaults.")))
            store.upsert(item(npcEntry("npc-aldric", "Spoke with Aldric in the keep.")))
            store.delete("npc-mira")
        }

        val results = runSuspend { store.search(query("Mira Aldric spoke")) }
        assertEquals(1, results.size)
        assertEquals("npc-aldric", results.first().entry.id)
    }

    // --- Search / Scoring ---

    @Test
    fun matchingEntityNameReturnsEntry() {
        runSuspend {
            store.upsert(item(npcEntry("npc-herald", "Spoke with Royal Herald in the throne room.")))
        }

        val results = runSuspend { store.search(query("Royal Herald throne")) }
        assertFalse(results.isEmpty())
        assertEquals("npc-herald", results.first().entry.id)
    }

    @Test
    fun unrelatedQueryReturnsEmpty() {
        runSuspend {
            store.upsert(item(eventEntry("event-torch", "Used torch in Forgotten Tunnel.")))
        }

        val results = runSuspend { store.search(query("attack goblin sword")) }
        assertTrue(results.isEmpty())
    }

    @Test
    fun searchIsScoreOrderedMostRelevantFirst() {
        // Two entries: one shares two tokens with query, one shares one.
        val highRelevance = npcEntry("npc-wolf", "Defeated Timber Wolf in Dark Forest.")
        val lowRelevance = npcEntry("npc-rat", "Defeated Giant Rat in warehouse.")

        runSuspend {
            store.upsert(item(highRelevance))
            store.upsert(item(lowRelevance))
        }

        val results = runSuspend { store.search(query("Timber Wolf Dark Forest")) }
        assertTrue(results.isNotEmpty())
        assertEquals("npc-wolf", results.first().entry.id)
    }

    @Test
    fun searchRespectsMaxResults() {
        runSuspend {
            repeat(5) { i ->
                store.upsert(item(npcEntry("npc-$i", "Spoke with Guard$i in the watchtower.")))
            }
        }

        val results = runSuspend { store.search(query("spoke watchtower Guard", maxResults = 3)) }
        assertEquals(3, results.size)
    }

    @Test
    fun tagOverlapIncludesEntryEvenWithWeakContentMatch() {
        val entry = MemoryEntry(
            id = "combat-event",
            content = "Defeated Greymantle in the ruins.",
            tags = listOf("combat", "creature"),
            category = MemoryCategory.EVENT,
            importance = 0.7f,
        )
        runSuspend { store.upsert(item(entry)) }

        // "combat" appears in tags but not content; "ruins" in content
        val results = runSuspend { store.search(query("combat ruins")) }
        assertFalse(results.isEmpty())
    }

    @Test
    fun categoryFilterExcludesNonMatchingEntries() {
        runSuspend {
            store.upsert(item(npcEntry("npc-seraphine", "Spoke with Seraphine in the village.")))
            store.upsert(item(eventEntry("event-rat", "Defeated Giant Rat in village.")))
        }

        val results = runSuspend {
            store.search(
                MemoryQuery(
                    text = "Seraphine village",
                    categories = listOf(MemoryCategory.NPC),
                )
            )
        }
        assertEquals(1, results.size)
        assertEquals("npc-seraphine", results.first().entry.id)
    }

    @Test
    fun tagFilterExcludesNonMatchingEntries() {
        runSuspend {
            store.upsert(item(npcEntry("npc-herald", "Spoke with Royal Herald in the village.")))
            store.upsert(item(eventEntry("event-rat", "Defeated Giant Rat in village.")))
        }

        val results = runSuspend {
            store.search(
                MemoryQuery(
                    text = "village",
                    tags = listOf("combat"),
                )
            )
        }
        assertEquals(1, results.size)
        assertEquals("event-rat", results.first().entry.id)
    }

    @Test
    fun searchIsDeterministicForSameQuery() {
        runSuspend {
            store.upsert(item(npcEntry("npc-mira", "Spoke with Mira in the vaults.")))
        }

        val first = runSuspend { store.search(query("Mira vaults")) }
        val second = runSuspend { store.search(query("Mira vaults")) }
        assertEquals(first.map { it.entry.id }, second.map { it.entry.id })
        assertEquals(first.map { it.relevanceScore }, second.map { it.relevanceScore })
    }

    @Test
    fun importanceWeightsDifferentiateTwoEntriesWithSameWordOverlap() {
        // Both entries share the same query word "Corridor" but differ in importance.
        val highImportance = MemoryEntry(
            id = "world-lore-corridor",
            content = "Examined the Corridor in South Gate.",
            tags = listOf("location"),
            category = MemoryCategory.WORLD_LORE,
            importance = 0.7f,
        )
        val lowImportance = MemoryEntry(
            id = "event-corridor",
            content = "Used lever in the Corridor.",
            tags = listOf("item"),
            category = MemoryCategory.EVENT,
            importance = 0.5f,
        )
        runSuspend {
            store.upsert(item(highImportance))
            store.upsert(item(lowImportance))
        }

        val results = runSuspend { store.search(query("Corridor")) }
        assertEquals(2, results.size)
        assertEquals("world-lore-corridor", results.first().entry.id)
    }

    // --- FakeEmbeddingStrategy ---

    @Test
    fun fakeEmbeddingStrategyProducesDeterministicVector() {
        val first = FakeEmbeddingStrategy.computeFor("Spoke with Seraphine in Ashwood Crossing.")
        val second = FakeEmbeddingStrategy.computeFor("Spoke with Seraphine in Ashwood Crossing.")
        assertEquals(first, second)
    }

    @Test
    fun fakeEmbeddingStrategyProducesDifferentVectorsForDifferentText() {
        val a = FakeEmbeddingStrategy.computeFor("Spoke with Seraphine in Ashwood Crossing.")
        val b = FakeEmbeddingStrategy.computeFor("Defeated Giant Rat in Dark Corridor.")
        assertFalse(a == b)
    }

    @Test
    fun fakeEmbeddingStrategyProducesCorrectDimensions() {
        val vector = FakeEmbeddingStrategy.computeFor("Some text")
        assertEquals(16, vector.dimensions)
    }

    // --- Helpers ---

    private fun npcEntry(id: String, content: String): MemoryEntry = MemoryEntry(
        id = id,
        content = content,
        tags = listOf("npc"),
        category = MemoryCategory.NPC,
        importance = 0.7f,
    )

    private fun eventEntry(id: String, content: String): MemoryEntry = MemoryEntry(
        id = id,
        content = content,
        tags = listOf("combat", "creature"),
        category = MemoryCategory.EVENT,
        importance = 0.7f,
    )

    private fun item(entry: MemoryEntry): VectorStoreItem = VectorStoreItem(
        entry = entry,
        embedding = EmbeddingVector(values = List(16) { 1.0f }),
    )

    private fun query(text: String, maxResults: Int = 5): MemoryQuery =
        MemoryQuery(text = text, maxResults = maxResults)

    private fun <T> runSuspend(block: suspend () -> T): T {
        var outcome: Result<T>? = null
        block.startCoroutine(
            object : Continuation<T> {
                override val context: CoroutineContext = EmptyCoroutineContext
                override fun resumeWith(result: Result<T>) { outcome = result }
            },
        )
        return checkNotNull(outcome).getOrThrow()
    }
}
