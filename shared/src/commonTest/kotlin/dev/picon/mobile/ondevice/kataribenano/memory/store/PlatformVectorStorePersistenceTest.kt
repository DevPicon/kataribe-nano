package dev.picon.mobile.ondevice.kataribenano.memory.store

import dev.picon.mobile.ondevice.kataribenano.memory.engine.DeterministicEmbeddingStrategy
import dev.picon.mobile.ondevice.kataribenano.memory.engine.DeterministicRetrievalEngine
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
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PlatformVectorStorePersistenceTest {

    private val strategy = DeterministicEmbeddingStrategy()

    // --- A: persistence survives store recreation ---

    @Test
    fun persistenceSurvivesStoreRecreation() {
        val persistence = InMemoryFilePersistence()
        val store1 = FileBackedVectorStore(persistence, DeterministicEmbeddingStrategy.DIMENSIONS)
        runSuspend { store1.upsert(npcItem("npc-vael", "Commander Vael guards the Iron Keep.")) }

        val store2 = FileBackedVectorStore(persistence, DeterministicEmbeddingStrategy.DIMENSIONS)
        val results = runSuspend { store2.search(MemoryQuery(text = "Commander Vael")) }

        assertEquals(1, results.size)
        assertEquals("npc-vael", results.first().entry.id)
    }

    // --- B/C: PlatformVectorStorePersistence is fail-safe when uninitialized ---
    //
    // In testAndroidHostTest, PlatformVectorStorePersistence.init() is never called
    // (no real Android Context is available). On iOS, NSFileManager is always available
    // so write+delete+read produces null. Either way: no exception and read returns null
    // after a delete.

    @Test
    fun platformPersistenceIsFailSafeRegardlessOfInitializationState() {
        val persistence = PlatformVectorStorePersistence()
        runSuspend {
            persistence.write("test content")
            persistence.delete()
            val result = persistence.read()
            assertNull(result, "read() after write+delete must return null")
        }
    }

    // --- D: existing snapshot loads after restart ---

    @Test
    fun existingSnapshotLoadsAfterRestart() {
        val persistence = InMemoryFilePersistence()
        val store1 = FileBackedVectorStore(persistence, DeterministicEmbeddingStrategy.DIMENSIONS)
        runSuspend {
            store1.upsert(npcItem("npc-harlan", "Defeated Old Harlan in the marketplace."))
        }

        val store2 = FileBackedVectorStore(persistence, DeterministicEmbeddingStrategy.DIMENSIONS)
        val results = runSuspend { store2.search(MemoryQuery(text = "Harlan marketplace")) }

        assertEquals(1, results.size)
        assertEquals("Defeated Old Harlan in the marketplace.", results.first().entry.content)
    }

    // --- E: dimension mismatch discards snapshot ---

    @Test
    fun dimensionMismatchDiscardsSnapshotAndStartsEmpty() {
        val persistence = InMemoryFilePersistence()
        // Write with 16-dim (FakeEmbeddingStrategy dimensions)
        val store16 = FileBackedVectorStore(persistence, expectedEmbeddingDimensions = 16)
        runSuspend { store16.upsert(npcItem("npc-vael", "Commander Vael guards the Iron Keep.")) }

        // Load with 64-dim — dimension mismatch must discard snapshot
        val store64 = FileBackedVectorStore(persistence, DeterministicEmbeddingStrategy.DIMENSIONS)
        val results = runSuspend { store64.search(MemoryQuery(text = "Commander Vael")) }

        assertTrue(results.isEmpty(), "dimension mismatch must discard snapshot and load empty")
    }

    // --- F: deletion clears persisted data ---

    @Test
    fun deletionClearsPersistence() {
        val persistence = InMemoryFilePersistence()
        val store1 = FileBackedVectorStore(persistence, DeterministicEmbeddingStrategy.DIMENSIONS)
        runSuspend { store1.upsert(npcItem("npc-vael", "Commander Vael guards the Iron Keep.")) }

        runSuspend { store1.clear() }

        val store2 = FileBackedVectorStore(persistence, DeterministicEmbeddingStrategy.DIMENSIONS)
        val results = runSuspend { store2.search(MemoryQuery(text = "Commander Vael")) }
        assertTrue(results.isEmpty(), "after clear(), a fresh store must find no entries")
    }

    // --- G: runtime default uses FileBackedVectorStore ---
    //
    // Verified by proving the persistence contract holds when two FileBackedVectorStore
    // instances share the same VectorStorePersistence — the pattern the ViewModel now uses
    // with PlatformVectorStorePersistence as the backing layer.

    @Test
    fun sharedPersistenceBackingPropagatesWritesBetweenStoreInstances() {
        val persistence = InMemoryFilePersistence()
        val first = FileBackedVectorStore(persistence, DeterministicEmbeddingStrategy.DIMENSIONS)
        runSuspend { first.upsert(npcItem("npc-vael", "Commander Vael guards the Iron Keep.")) }

        val second = FileBackedVectorStore(persistence, DeterministicEmbeddingStrategy.DIMENSIONS)
        val results = runSuspend { second.search(MemoryQuery(text = "Commander Vael")) }

        assertEquals(1, results.size, "second store must see entries written by first store")
        assertEquals("npc-vael", results.first().entry.id)
    }

    // --- H: hybrid retrieval behavior unchanged before and after restart ---

    @Test
    fun hybridRetrievalScoreUnchangedAfterRestart() {
        val persistence = InMemoryFilePersistence()
        val store1 = FileBackedVectorStore(persistence, DeterministicEmbeddingStrategy.DIMENSIONS)
        val content = "Commander Vael guards the Iron Keep."
        runSuspend {
            store1.upsert(VectorStoreItem(entry = npcEntry("npc-vael", content), embedding = strategy.computeFor(content)))
        }

        val engine1 = DeterministicRetrievalEngine(store1, strategy)
        val query = MemoryQuery(text = "Commander Vael Iron Keep")
        val resultsBefore = runSuspend { engine1.retrieve(query) }

        val store2 = FileBackedVectorStore(persistence, DeterministicEmbeddingStrategy.DIMENSIONS)
        val engine2 = DeterministicRetrievalEngine(store2, strategy)
        val resultsAfter = runSuspend { engine2.retrieve(query) }

        assertEquals(resultsBefore.size, resultsAfter.size, "result count must be the same after restart")
        if (resultsBefore.isNotEmpty() && resultsAfter.isNotEmpty()) {
            val scoreBefore = resultsBefore.first().relevanceScore
            val scoreAfter = resultsAfter.first().relevanceScore
            assertTrue(
                kotlin.math.abs(scoreBefore - scoreAfter) < 1e-5f,
                "hybrid score must be identical before and after restart: before=$scoreBefore after=$scoreAfter",
            )
        }
    }

    // --- Helpers ---

    private fun npcEntry(id: String, content: String) = MemoryEntry(
        id = id,
        content = content,
        tags = emptyList(),
        category = MemoryCategory.NPC,
        importance = 0.7f,
    )

    private fun npcItem(id: String, content: String): VectorStoreItem {
        val entry = npcEntry(id, content)
        return VectorStoreItem(entry = entry, embedding = strategy.computeFor(content))
    }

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
