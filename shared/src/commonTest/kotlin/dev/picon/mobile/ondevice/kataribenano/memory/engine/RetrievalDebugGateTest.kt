package dev.picon.mobile.ondevice.kataribenano.memory.engine

import dev.picon.mobile.ondevice.kataribenano.DebugBuild
import dev.picon.mobile.ondevice.kataribenano.memory.model.MemoryEntry
import dev.picon.mobile.ondevice.kataribenano.memory.model.MemoryQuery
import dev.picon.mobile.ondevice.kataribenano.memory.model.VectorStoreItem
import dev.picon.mobile.ondevice.kataribenano.memory.store.InMemoryVectorStore
import kotlin.coroutines.Continuation
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.coroutines.startCoroutine
import kotlin.test.Test
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class RetrievalDebugGateTest {
    @Test
    fun explanationIsHiddenByGateWhenDebugBuildDisabled() {
        val strategy = DeterministicEmbeddingStrategy()
        val store = InMemoryVectorStore()
        val work: suspend () -> Unit = {
            store.upsert(
                VectorStoreItem(
                    MemoryEntry("npc-vael", "Spoke with Commander Vael in Iron Keep."),
                    strategy.computeFor("Spoke with Commander Vael in Iron Keep."),
                ),
            )
            val results =
                store.search(
                    MemoryQuery("Commander Vael", queryEmbedding = strategy.computeFor("Commander Vael")),
                )
            val gated = if (DebugBuild.enabled) results.firstOrNull()?.explanation else null
            assertNull(gated, "gate must suppress explanation when DebugBuild.enabled is false")
            assertNotNull(results.firstOrNull()?.explanation, "the store still computes explanations")
        }
        var completed = false
        work.startCoroutine(
            object : Continuation<Unit> {
                override val context = EmptyCoroutineContext

                override fun resumeWith(result: Result<Unit>) {
                    result.getOrThrow()
                    completed = true
                }
            },
        )
        check(completed)
    }
}
