package dev.picon.mobile.ondevice.kataribenano.memory.embedding

import dev.picon.mobile.ondevice.kataribenano.memory.semantic.EmbeddingModelAssets
import dev.picon.mobile.ondevice.kataribenano.memory.semantic.EmbeddingPurpose
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class LiteRtTextEmbedderTest {
    @Test
    fun distinguishesQueryAndDocumentsAndClosesEachBatch() =
        runTest {
            val calls = mutableListOf<String>()
            val embedder = LiteRtTextEmbedder(assets, factory(calls))
            val docs = embedder.embed(listOf("one", "two"), EmbeddingPurpose.DOCUMENT)
            val query = embedder.embed(listOf("find"), EmbeddingPurpose.QUERY)
            assertEquals(
                listOf(
                    "load",
                    "title: none | text: one",
                    "title: none | text: two",
                    "close",
                    "load",
                    "task: search result | query: find",
                    "close",
                ),
                calls,
            )
            assertEquals(256, docs.first().dimensions)
            assertEquals(1f, query.single().values.first())
        }

    @Test
    fun failuresAndCooperativeCancellationReleaseTheNativeSession() =
        runTest {
            for (failure in listOf(IllegalStateException("native failure"), CancellationException("cancelled"))) {
                val calls = mutableListOf<String>()
                val embedder = LiteRtTextEmbedder(assets, factory(calls) { throw failure })
                val caught = assertFailsWith<Exception> { embedder.embed(listOf("one"), EmbeddingPurpose.QUERY) }
                assertEquals(failure::class, caught::class)
                assertEquals(failure.message, caught.message)
                assertEquals(listOf("load", "task: search result | query: one", "close"), calls)
            }
        }

    @Test
    fun rejectsOversizedRequestsAndNonFiniteOutputs() =
        runTest {
            val calls = mutableListOf<String>()
            val embedder = LiteRtTextEmbedder(assets, factory(calls) { List(768) { Float.NaN } })
            assertFailsWith<IllegalArgumentException> { embedder.embed(List(33) { "x" }, EmbeddingPurpose.QUERY) }
            assertFailsWith<IllegalArgumentException> { embedder.embed(listOf(""), EmbeddingPurpose.QUERY) }
            assertEquals(emptyList(), calls)
            assertFailsWith<IllegalArgumentException> { embedder.embed(listOf("x"), EmbeddingPurpose.QUERY) }
            assertEquals("close", calls.last())
        }

    private val assets =
        object : EmbeddingModelAssets {
            override suspend fun verifiedPath(): String = "/verified/model"

            override suspend fun download(onProgress: (Float) -> Unit) = error("No implicit downloads")
        }

    private fun factory(
        calls: MutableList<String>,
        output: () -> List<Float> = { List(768) { if (it == 0) 1f else 0f } },
    ) = BlockingEmbeddingSessionFactory {
        object : BlockingEmbeddingSession {
            override fun load() {
                calls += "load"
            }

            override fun compute(formattedText: String): List<Float> {
                calls += formattedText
                return output()
            }

            override fun close() {
                calls += "close"
            }
        }
    }
}
