package dev.picon.mobile.ondevice.kataribenano.memory.store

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
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class FileBackedVectorStoreTest {

    // --- Scenario A: Persisted items are restored after store recreation ---

    @Test
    fun persistedItemsAreRestoredAfterRecreation() {
        val persistence = InMemoryFilePersistence()
        val storeA = FileBackedVectorStore(persistence)

        runSuspend {
            storeA.upsert(item(npcEntry("npc-seraphine", "Spoke with Seraphine in Ashwood Crossing.")))
        }

        val storeB = FileBackedVectorStore(persistence)
        val results = runSuspend { storeB.search(query("Seraphine Ashwood")) }

        assertEquals(1, results.size)
        assertEquals("npc-seraphine", results.first().entry.id)
    }

    // --- Scenario B: Upsert overwrite survives recreation ---

    @Test
    fun upsertOverwriteSurvivesRecreation() {
        val persistence = InMemoryFilePersistence()
        val storeA = FileBackedVectorStore(persistence)

        runSuspend {
            storeA.upsert(item(npcEntry("npc-harlan", "Spoke with Old Harlan in Tavern.")))
            storeA.upsert(item(npcEntry("npc-harlan", "Defeated Old Harlan in the marketplace.")))
        }

        val storeB = FileBackedVectorStore(persistence)
        val results = runSuspend { storeB.search(query("Harlan")) }

        assertEquals(1, results.size)
        assertEquals("Defeated Old Harlan in the marketplace.", results.first().entry.content)
    }

    // --- Scenario C: Clear survives recreation ---

    @Test
    fun clearSurvivesRecreation() {
        val persistence = InMemoryFilePersistence()
        val storeA = FileBackedVectorStore(persistence)

        runSuspend {
            storeA.upsert(item(npcEntry("npc-mira", "Spoke with Mira in the inn.")))
            storeA.upsert(item(npcEntry("npc-aldric", "Spoke with Aldric in the keep.")))
            storeA.clear()
        }

        val storeB = FileBackedVectorStore(persistence)
        val results = runSuspend { storeB.search(query("Mira Aldric spoke")) }

        assertTrue(results.isEmpty())
    }

    // --- Scenario D: Delete survives recreation ---

    @Test
    fun deleteSurvivesRecreation() {
        val persistence = InMemoryFilePersistence()
        val storeA = FileBackedVectorStore(persistence)

        runSuspend {
            storeA.upsert(item(npcEntry("npc-mira", "Spoke with Mira in the vaults.")))
            storeA.upsert(item(npcEntry("npc-aldric", "Spoke with Aldric in the keep.")))
            storeA.delete("npc-mira")
        }

        val storeB = FileBackedVectorStore(persistence)
        val results = runSuspend { storeB.search(query("Mira Aldric spoke")) }

        assertEquals(1, results.size)
        assertEquals("npc-aldric", results.first().entry.id)
    }

    // --- Scenario E: Malformed JSON initializes empty ---

    @Test
    fun malformedJsonInitializesEmpty() {
        val persistence = InMemoryFilePersistence()
        runSuspend { persistence.write("not valid json {{{{") }

        val store = FileBackedVectorStore(persistence)
        val results = runSuspend { store.search(query("anything")) }

        assertTrue(results.isEmpty())
    }

    // --- Scenario F: Serialized JSON includes version field ---

    @Test
    fun serializedJsonIncludesVersionField() {
        val persistence = InMemoryFilePersistence()
        val store = FileBackedVectorStore(persistence)

        runSuspend {
            store.upsert(item(npcEntry("npc-seraphine", "Spoke with Seraphine in Ashwood Crossing.")))
        }

        val raw = runSuspend { persistence.read() }
        assertNotNull(raw)
        assertTrue(raw.contains("\"version\":1"), "Persisted JSON must include \"version\":1, got: $raw")
    }

    // --- Scenario G: Retrieval parity with InMemoryVectorStore ---

    @Test
    fun retrievalParityWithInMemoryVectorStore() {
        val persistence = InMemoryFilePersistence()
        val fileStore = FileBackedVectorStore(persistence)
        val memStore = InMemoryVectorStore()

        val entries = listOf(
            npcEntry("npc-vael", "Spoke with Commander Vael in Iron Keep."),
            eventEntry("event-skeleton", "Defeated Armored Skeleton in Dungeon Depths."),
            worldLoreEntry("lore-altar", "Examined the Ancient Altar in Ruined Sanctum."),
        )
        val items = entries.map { item(it) }

        runSuspend {
            fileStore.upsertAll(items)
            memStore.upsertAll(items)
        }

        val queryText = "Commander Vael Iron Keep"
        val fileResults = runSuspend { fileStore.search(query(queryText)) }
        val memResults = runSuspend { memStore.search(query(queryText)) }

        assertEquals(
            memResults.map { it.entry.id },
            fileResults.map { it.entry.id },
            "FileBackedVectorStore result order must match InMemoryVectorStore",
        )
        assertEquals(
            memResults.map { it.relevanceScore },
            fileResults.map { it.relevanceScore },
            "FileBackedVectorStore relevance scores must match InMemoryVectorStore",
        )
    }

    // --- Scenario H: Embedding values are preserved in persisted JSON ---

    @Test
    fun embeddingValuesArePreservedInPersistedJson() {
        val persistence = InMemoryFilePersistence()
        val store = FileBackedVectorStore(persistence)
        val distinctEmbedding = EmbeddingVector(values = List(16) { index -> index * 0.1f })

        runSuspend {
            store.upsert(VectorStoreItem(
                entry = npcEntry("npc-seraphine", "Spoke with Seraphine in Ashwood Crossing."),
                embedding = distinctEmbedding,
            ))
        }

        val raw = runSuspend { persistence.read() }
        assertNotNull(raw)
        // The embedding values (0.0, 0.1, 0.2 ...) must be present in the serialized form
        assertTrue(raw.contains("values"), "Persisted JSON must contain embedding values field")
        assertFalse(raw.contains("\"values\":[]"), "Persisted embedding must not be empty")
    }

    // --- Helpers ---

    private fun npcEntry(id: String, content: String): MemoryEntry = MemoryEntry(
        id = id,
        content = content,
        tags = listOf("npc", "dialogue"),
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

    private fun worldLoreEntry(id: String, content: String): MemoryEntry = MemoryEntry(
        id = id,
        content = content,
        tags = listOf("location", "lore"),
        category = MemoryCategory.WORLD_LORE,
        importance = 0.6f,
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
