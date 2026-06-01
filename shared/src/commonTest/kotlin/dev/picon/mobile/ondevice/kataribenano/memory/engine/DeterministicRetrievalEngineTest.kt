package dev.picon.mobile.ondevice.kataribenano.memory.engine

import dev.picon.mobile.ondevice.kataribenano.memory.model.EmbeddingVector
import dev.picon.mobile.ondevice.kataribenano.memory.model.MemoryCategory
import dev.picon.mobile.ondevice.kataribenano.memory.model.MemoryEntry
import dev.picon.mobile.ondevice.kataribenano.memory.model.MemoryQuery
import dev.picon.mobile.ondevice.kataribenano.memory.model.VectorStoreItem
import dev.picon.mobile.ondevice.kataribenano.memory.store.InMemoryVectorStore
import kotlin.coroutines.Continuation
import kotlin.coroutines.CoroutineContext
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.coroutines.startCoroutine
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DeterministicRetrievalEngineTest {

    private val store = InMemoryVectorStore()
    private val engine = DeterministicRetrievalEngine(store = store)

    @Test
    fun relevantMemoryRetrievedWhenEntityNameMatches() {
        store("npc-seraphine", "Spoke with Seraphine in Ashwood Crossing.", listOf("npc", "dialogue"))

        val results = runSuspend { engine.retrieve(query("Seraphine Ashwood")) }

        assertFalse(results.isEmpty())
        assertEquals("npc-seraphine", results.first().entry.id)
    }

    @Test
    fun unrelatedMemoryExcludedByZeroScore() {
        store("event-torch", "Used torch in Forgotten Tunnel.", listOf("item"))

        val results = runSuspend { engine.retrieve(query("attack goblin sword")) }

        assertTrue(results.isEmpty())
    }

    @Test
    fun scoreOrderingMostRelevantFirst() {
        store("npc-wolf", "Defeated Timber Wolf in Dark Forest.", listOf("combat", "creature"))
        store("npc-rat", "Defeated Giant Rat in the cellar.", listOf("combat", "creature"))

        val results = runSuspend { engine.retrieve(query("Timber Wolf Dark Forest")) }

        assertTrue(results.size >= 1)
        assertEquals("npc-wolf", results.first().entry.id)
    }

    @Test
    fun minimumThresholdExcludesVeryLowScores() {
        // importance = 0.09. A single token overlap gives rawScore = 1.0, weighted = 0.09 < 0.1 threshold.
        val lowImportanceEntry = MemoryEntry(
            id = "low-importance",
            content = "Shimmer detected near the chamber.",
            tags = emptyList(),
            category = MemoryCategory.GENERAL,
            importance = 0.09f,
        )
        runSuspend {
            store.upsert(VectorStoreItem(entry = lowImportanceEntry, embedding = fakeEmbed()))
        }

        // "shimmer" → 1 token overlap, rawScore = 1.0, weighted = 1.0 × 0.09 = 0.09 < MINIMUM_SCORE
        val results = runSuspend { engine.retrieve(query("shimmer")) }

        assertTrue(results.isEmpty(), "Entry with relevanceScore < 0.1 must be excluded by threshold.")
    }

    @Test
    fun deterministicSameQueryReturnsSameResult() {
        store("npc-aldric", "Spoke with Aldric in the keep.", listOf("npc", "dialogue"))

        val first = runSuspend { engine.retrieve(query("Aldric keep")) }
        val second = runSuspend { engine.retrieve(query("Aldric keep")) }

        assertEquals(first.map { it.entry.id }, second.map { it.entry.id })
        assertEquals(first.map { it.relevanceScore }, second.map { it.relevanceScore })
    }

    @Test
    fun resultsRespectMaxResults() {
        repeat(6) { i ->
            store("npc-guard-$i", "Spoke with Guard$i in the watchtower.", listOf("npc"))
        }

        val results = runSuspend {
            engine.retrieve(MemoryQuery(text = "spoke watchtower Guard", maxResults = 3))
        }

        assertTrue(results.size <= 3)
    }

    @Test
    fun duplicateEntriesAreNotReturned() {
        // Upsert the same ID twice — should still appear only once.
        store("npc-mira", "Spoke with Mira in the vault.", listOf("npc"))
        store("npc-mira", "Spoke with Mira in the vault.")

        val results = runSuspend { engine.retrieve(query("Mira vault")) }

        val ids = results.map { it.entry.id }
        assertEquals(ids.distinct(), ids, "Same entry must not appear more than once in results.")
    }

    @Test
    fun emptyStoreReturnsEmptyList() {
        val results = runSuspend { engine.retrieve(query("anything at all")) }
        assertTrue(results.isEmpty())
    }

    @Test
    fun blankQueryReturnsEmptyList() {
        store("npc-herald", "Spoke with Royal Herald in the throne room.", listOf("npc"))

        val results = runSuspend { engine.retrieve(query("")) }
        assertTrue(results.isEmpty())
    }

    // --- Helpers ---

    private fun store(id: String, content: String, tags: List<String> = emptyList()) {
        val entry = MemoryEntry(
            id = id,
            content = content,
            tags = tags,
            category = MemoryCategory.NPC,
            importance = 0.7f,
        )
        runSuspend {
            store.upsert(VectorStoreItem(entry = entry, embedding = fakeEmbed()))
        }
    }

    private fun fakeEmbed(): EmbeddingVector = EmbeddingVector(values = List(16) { 1.0f })

    private fun query(text: String): MemoryQuery = MemoryQuery(text = text)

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
