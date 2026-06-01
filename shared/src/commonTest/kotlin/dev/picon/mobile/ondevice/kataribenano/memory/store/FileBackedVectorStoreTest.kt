package dev.picon.mobile.ondevice.kataribenano.memory.store

import dev.picon.mobile.ondevice.kataribenano.memory.engine.CosineSimilarity
import dev.picon.mobile.ondevice.kataribenano.memory.engine.DeterministicEmbeddingStrategy
import dev.picon.mobile.ondevice.kataribenano.memory.store.InMemoryVectorStore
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

    // --- Scenario H: Embedding values are preserved in persisted JSON (strengthened) ---
    //
    // Uses integer-valued floats to avoid binary precision issues in string assertions.
    // Verifies:
    //   1. Specific known float values appear verbatim in the raw JSON.
    //   2. The loaded store still retrieves the entry — embedding load did not crash.
    //   3. The stored entry content matches — correct item was restored.

    @Test
    fun embeddingValuesArePreservedInPersistedJson() {
        val persistence = InMemoryFilePersistence()
        val storeA = FileBackedVectorStore(persistence)

        // Use (index+1).toFloat() → 1.0, 2.0, 3.0 ... 16.0 — exact in binary float,
        // safe to assert as string literals in JSON output.
        val distinctEmbedding = EmbeddingVector(values = List(16) { index -> (index + 1).toFloat() })
        val entry = npcEntry("npc-seraphine", "Spoke with Seraphine in Ashwood Crossing.")

        runSuspend {
            storeA.upsert(VectorStoreItem(entry = entry, embedding = distinctEmbedding))
        }

        val raw = runSuspend { persistence.read() }
        assertNotNull(raw)

        // Specific float values from the embedding must appear in the serialized JSON.
        // "1.0" is index=0 (value=1.0f), "8.0" is index=7, "16.0" is index=15.
        assertTrue(raw.contains("1.0"), "Serialized JSON must contain embedding value 1.0, got: $raw")
        assertTrue(raw.contains("8.0"), "Serialized JSON must contain embedding value 8.0, got: $raw")
        assertTrue(raw.contains("16.0"), "Serialized JSON must contain embedding value 16.0, got: $raw")
        assertFalse(raw.contains("\"values\":[]"), "Persisted embedding must not be empty")

        // Verify the restored store can load the entry — embedding deserialization did not crash.
        val storeB = FileBackedVectorStore(persistence)
        val results = runSuspend { storeB.search(query("Seraphine Ashwood")) }
        assertEquals(1, results.size)
        assertEquals("npc-seraphine", results.first().entry.id)
        assertEquals(
            "Spoke with Seraphine in Ashwood Crossing.",
            results.first().entry.content,
            "Restored entry content must match original",
        )
    }

    // --- Scenario I: clear() leaves persisted data intact if delete() fails (N3) ---
    //
    // If persistence.delete() throws, _items and _loaded must be unchanged.
    // The old persisted data must still be accessible via a new store instance.

    @Test
    fun clearDoesNotOrphanPersistedDataIfDeleteFails() {
        val persistence = InMemoryFilePersistence()
        val storeA = FileBackedVectorStore(persistence)

        runSuspend {
            storeA.upsert(item(npcEntry("npc-mira", "Spoke with Mira in the vaults.")))
        }

        // Wrap the persistence in a decorator that makes delete() throw.
        val failingPersistence = object : VectorStorePersistence {
            override suspend fun read(): String? = persistence.read()
            override suspend fun write(content: String) = persistence.write(content)
            override suspend fun delete(): Unit = throw RuntimeException("Simulated delete failure")
        }

        val storeB = FileBackedVectorStore(failingPersistence)
        // Load the store so it knows about existing data.
        runSuspend { storeB.search(query("Mira")) }

        // Attempt clear() — delete() will throw; _items and _loaded must be unaffected.
        try {
            runSuspend { storeB.clear() }
        } catch (_: RuntimeException) {
            // Expected — the delete failure propagates.
        }

        // The original persistence still has the data.
        val raw = runSuspend { persistence.read() }
        assertNotNull(raw, "Persisted data must not be erased when delete() throws")
        assertTrue(raw.contains("npc-mira"), "Original entry must still be present in persistence after failed clear")

        // A fresh store from the original persistence can still recover the item.
        val storeC = FileBackedVectorStore(persistence)
        val results = runSuspend { storeC.search(query("Mira vaults")) }
        assertEquals(1, results.size, "Item must be recoverable from persistence after failed clear")
        assertEquals("npc-mira", results.first().entry.id)
    }

    // --- Scenario J: empty string from read() is treated as malformed ---

    @Test
    fun emptyStringFromReadInitializesEmpty() {
        val persistence = InMemoryFilePersistence()
        runSuspend { persistence.write("") }

        val store = FileBackedVectorStore(persistence)
        val results = runSuspend { store.search(query("anything")) }

        assertTrue(results.isEmpty(), "Empty string from read() must result in an empty store, not a crash")
    }

    // --- Scenario K: dimension mismatch clears persisted snapshot ---
    //
    // A snapshot written with 16-dimensional embeddings must be discarded when the store
    // is reopened expecting 64-dimensional vectors. The mismatch triggers a silent
    // empty-store initialization without crashing.

    @Test
    fun dimensionMismatchClearsPersistedContent() {
        val persistence = InMemoryFilePersistence()
        val store16 = FileBackedVectorStore(persistence, expectedEmbeddingDimensions = 16)

        runSuspend {
            store16.upsert(VectorStoreItem(
                entry = npcEntry("npc-seraphine", "Spoke with Seraphine in Ashwood Crossing."),
                embedding = EmbeddingVector(values = List(16) { 1.0f }),
            ))
        }

        // Reopen with mismatched expected dimensions — old 16-dim snapshot is discarded.
        val store64 = FileBackedVectorStore(persistence, expectedEmbeddingDimensions = 64)
        val results = runSuspend { store64.search(query("Seraphine Ashwood")) }

        assertTrue(
            results.isEmpty(),
            "Dimension mismatch (persisted=16, expected=64) must result in an empty runtime store",
        )
    }

    // --- Scenario L: null persisted dimension restores successfully (backward compat) ---
    //
    // Old snapshots (written without embeddingDimensions) have null in that field.
    // A store expecting a specific dimension must treat persisted null as compatible
    // and restore the snapshot normally.

    @Test
    fun nullPersistedDimensionRestoresSuccessfully() {
        val persistence = InMemoryFilePersistence()
        // Write without dimension metadata (old-format snapshot: expectedEmbeddingDimensions = null).
        val storeNoMeta = FileBackedVectorStore(persistence, expectedEmbeddingDimensions = null)

        runSuspend {
            storeNoMeta.upsert(item(npcEntry("npc-seraphine", "Spoke with Seraphine in Ashwood Crossing.")))
        }

        // Open with a specific expectation — persisted null means "unknown", not a mismatch.
        val store64 = FileBackedVectorStore(persistence, expectedEmbeddingDimensions = 64)
        val results = runSuspend { store64.search(query("Seraphine Ashwood")) }

        assertEquals(1, results.size, "Null persisted dimension must be treated as backward-compatible")
        assertEquals("npc-seraphine", results.first().entry.id)
    }

    // --- Scenario N: dimension mismatch discard followed by upsert writes new dimension ---
    //
    // After a dimension mismatch causes empty initialization, the stale snapshot survives
    // in persistence until the next persist() call. A subsequent upsert must overwrite it
    // with the correct dimension, so a new store instance sees only the new data.

    @Test
    fun dimensionMismatchDiscardThenUpsertWritesNewDimension() {
        val persistence = InMemoryFilePersistence()

        // Write a 16-dim snapshot.
        val store16 = FileBackedVectorStore(persistence, expectedEmbeddingDimensions = 16)
        runSuspend {
            store16.upsert(VectorStoreItem(
                entry = npcEntry("npc-old", "Old Harlan from the 16-dim era."),
                embedding = EmbeddingVector(values = List(16) { 1.0f }),
            ))
        }

        // Open with 64-dim expectation — snapshot is discarded, store starts empty.
        val store64 = FileBackedVectorStore(persistence, expectedEmbeddingDimensions = 64)
        val emptyResults = runSuspend { store64.search(query("Harlan")) }
        assertTrue(emptyResults.isEmpty(), "Dimension mismatch must produce empty store before upsert")

        // Upsert a new item — this must overwrite the stale 16-dim snapshot.
        runSuspend {
            store64.upsert(VectorStoreItem(
                entry = npcEntry("npc-new", "Seraphine from the 64-dim era."),
                embedding = EmbeddingVector(values = List(64) { 1.0f }),
            ))
        }

        // A fresh store64 must find only the new item.
        val store64B = FileBackedVectorStore(persistence, expectedEmbeddingDimensions = 64)
        val results = runSuspend { store64B.search(query("Seraphine")) }

        assertEquals(1, results.size, "New store must find only the newly upserted item")
        assertEquals("npc-new", results.first().entry.id)

        val absentResults = runSuspend { store64B.search(query("Harlan")) }
        assertTrue(absentResults.isEmpty(), "Old item from 16-dim era must be absent after upsert overwrites snapshot")

        // Persisted JSON must record embeddingDimensions = 64.
        val raw = runSuspend { persistence.read() }
        assertNotNull(raw)
        assertTrue(raw.contains("\"embeddingDimensions\":64"), "Snapshot must record the new dimension=64, got: $raw")
    }

    // --- Scenario M: matching dimensions restore correctly ---

    @Test
    fun matchingDimensionsRestoreCorrectly() {
        val persistence = InMemoryFilePersistence()
        val store64A = FileBackedVectorStore(persistence, expectedEmbeddingDimensions = 64)

        runSuspend {
            store64A.upsert(VectorStoreItem(
                entry = npcEntry("npc-seraphine", "Spoke with Seraphine in Ashwood Crossing."),
                embedding = EmbeddingVector(values = List(64) { 1.0f }),
            ))
        }

        val store64B = FileBackedVectorStore(persistence, expectedEmbeddingDimensions = 64)
        val results = runSuspend { store64B.search(query("Seraphine Ashwood")) }

        assertEquals(1, results.size, "Matching dimensions must restore persisted content")
        assertEquals("npc-seraphine", results.first().entry.id)
    }

    // --- Scenario O: semantic retrieval parity with InMemoryVectorStore ---
    //
    // When both stores hold identical items and receive the same query embedding,
    // they must produce identical result order and relevance scores.
    // Also verifies the hybrid formula against independently computed expected scores.

    @Test
    fun semanticRetrievalParityWithInMemoryVectorStore() {
        val persistence = InMemoryFilePersistence()
        val fileStore = FileBackedVectorStore(persistence)
        val memStore = InMemoryVectorStore()
        val strategy = DeterministicEmbeddingStrategy()

        val entries = listOf(
            npcEntry("npc-vael", "Spoke with Commander Vael in Iron Keep."),
            eventEntry("event-skeleton", "Defeated Armored Skeleton in Dungeon Depths."),
            worldLoreEntry("lore-altar", "Examined the Ancient Altar in Ruined Sanctum."),
        )
        val items = entries.map { entry ->
            VectorStoreItem(entry = entry, embedding = strategy.computeFor(entry.content))
        }

        runSuspend {
            fileStore.upsertAll(items)
            memStore.upsertAll(items)
        }

        val queryText = "Commander Vael Iron Keep"
        val queryEmbedding = strategy.computeFor(queryText)
        val enrichedQuery = MemoryQuery(text = queryText, queryEmbedding = queryEmbedding)

        val fileResults = runSuspend { fileStore.search(enrichedQuery) }
        val memResults = runSuspend { memStore.search(enrichedQuery) }

        assertEquals(
            memResults.map { it.entry.id },
            fileResults.map { it.entry.id },
            "FileBackedVectorStore result order must match InMemoryVectorStore under hybrid scoring",
        )
        assertEquals(
            memResults.map { it.relevanceScore },
            fileResults.map { it.relevanceScore },
            "FileBackedVectorStore relevance scores must match InMemoryVectorStore under hybrid scoring",
        )

        // N3: verify the top result's score against an independently computed expected value.
        // "Commander Vael Iron Keep" vs "Spoke with Commander Vael in Iron Keep."
        // Word overlap: {commander, vael, iron, keep} → 4 tokens. Tag overlap: 0.
        // kwScore = 4.0 × 0.7 (importance) = 2.8
        // semScore = CosineSimilarity.compute(queryEmbedding, vaelEmbed) — computed directly.
        // This validates the hybrid formula, not just store parity.
        val vaelItem = items.first { it.entry.id == "npc-vael" }
        val semScore = CosineSimilarity.compute(queryEmbedding, vaelItem.embedding).coerceAtLeast(0f)
        val expectedScore = semScore * HybridScoringWeights.SEMANTIC_WEIGHT + 2.8f * HybridScoringWeights.KEYWORD_WEIGHT
        assertTrue(
            kotlin.math.abs(memResults.first().relevanceScore - expectedScore) < 1e-5f,
            "Top result score must match hybrid formula: " +
                "semScore($semScore) × ${HybridScoringWeights.SEMANTIC_WEIGHT} + " +
                "kwScore(2.8) × ${HybridScoringWeights.KEYWORD_WEIGHT} = $expectedScore, " +
                "got ${memResults.first().relevanceScore}",
        )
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
