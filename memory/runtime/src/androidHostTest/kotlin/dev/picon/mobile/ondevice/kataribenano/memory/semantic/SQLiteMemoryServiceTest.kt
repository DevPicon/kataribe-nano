package dev.picon.mobile.ondevice.kataribenano.memory.semantic

import dev.picon.mobile.ondevice.kataribenano.memory.model.EmbeddingVector
import dev.picon.mobile.ondevice.kataribenano.memory.model.MemoryCategory
import dev.picon.mobile.ondevice.kataribenano.memory.model.MemoryEntry
import dev.picon.mobile.ondevice.kataribenano.memory.model.MemoryQuery
import dev.picon.mobile.ondevice.kataribenano.memory.model.VectorStoreItem
import dev.picon.mobile.ondevice.kataribenano.memory.nativebridge.NativeSqlConnection
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SQLiteMemoryServiceTest {
    @Test
    fun remembersReopensAndFiltersKnowledgeBeforeTopK() =
        runTest {
            Fixture().use { f ->
                f.service.remember(listOf(f.known, f.foreign, f.other))
                assertEquals(listOf("known"), f.service.retrieve(f.query).map { it.entry.id })
                val reopened = f.reopen()
                assertEquals(listOf("known"), reopened.retrieve(f.query.copy(maxResults = 1)).map { it.entry.id })
                assertTrue(reopened.retrieve(f.query.copy(memoryScopeId = "unlearned")).isEmpty())
                assertTrue(reopened.retrieve(f.query.copy(memoryScopeId = null)).isEmpty())
                assertEquals(MemoryBackendPhase.SEMANTIC, reopened.state.value.phase)
            }
        }

    @Test
    fun metadataFiltersRunBeforeLimitAndDeletionSurvivesReimport() =
        runTest {
            Fixture().use { f ->
                f.legacy = Json.encodeToString(mapOf("version" to 1)) // replaced below with a real legacy envelope
                f.legacy = """{"version":1,"items":[{"entry":""" +
                    Json.encodeToString(f.known) + ""","embedding":{"values":[1,0]}}]}"""
                f.service.initialize()
                f.service.remember(listOf(f.other))
                val filtered =
                    f.query.copy(
                        tags = listOf("confirmed"),
                        categories = listOf(MemoryCategory.NPC),
                        maxResults = 1,
                    )
                assertEquals(listOf("known"), f.service.retrieve(filtered).map { it.entry.id })
                f.service.delete("known")
                assertTrue(f.reopen().retrieve(filtered).isEmpty())
                f.service.clear()
                assertTrue(f.reopen().retrieve(f.query).isEmpty())
                assertEquals(1, f.imports)
            }
        }

    @Test
    fun defaultCategoryIsFilterableForNewAndLegacyPayloadsBeforeTopK() =
        runTest {
            for (importLegacy in listOf(false, true)) {
                Fixture().use { f ->
                    val general = f.known.copy(id = "z-general", category = MemoryCategory.GENERAL)
                    val competitor = f.known.copy(id = "a-npc")
                    if (importLegacy) {
                        f.legacy = """{"version":1,"items":[{"entry":""" +
                            Json.encodeToString(general) + ""","embedding":{"values":[1,0]}}]}"""
                        f.service.initialize()
                        f.service.remember(listOf(competitor))
                    } else {
                        f.service.remember(listOf(general, competitor))
                    }
                    val filtered = f.query.copy(categories = listOf(MemoryCategory.GENERAL))
                    assertEquals(listOf("z-general"), f.reopen().retrieve(filtered).map { it.entry.id })
                    assertEquals(
                        listOf("a-npc"),
                        f.service
                            .retrieve(
                                f.query.copy(categories = listOf(MemoryCategory.NPC)),
                            ).map { it.entry.id },
                    )
                }
            }
        }

    @Test
    fun corruptLegacyImportIsNotAcknowledgedAndCanRetry() =
        runTest {
            Fixture().use { f ->
                f.legacy = """{"version":1,"items":[{"entry":{"id":"broken"}}]}"""
                assertFailsWith<Exception> { f.service.initialize() }
                assertEquals(listOf("0"), f.sql("SELECT count(*) FROM facts"))
                f.legacy = """{"version":1,"items":[{"entry":""" +
                    Json.encodeToString(f.known) + ""","embedding":{"values":[1,0]}}]}"""
                f.service.initialize()
                assertEquals(listOf("known"), f.service.retrieve(f.query).map { it.entry.id })
                assertEquals(2, f.imports)
            }
        }

    @Test
    fun unavailableModelKeepsFactsAndDoesNotPretendToBeSemantic() =
        runTest {
            Fixture().use { f ->
                f.embedder.available = false
                f.service.remember(listOf(f.known, f.foreign))
                val hits = f.service.retrieve(f.query.copy(text = f.known.content))
                assertEquals(listOf("known"), hits.map { it.entry.id })
                assertEquals(MemoryBackendPhase.FALLBACK, f.service.state.value.phase)
                f.embedder.available = true
                f.service.initialize()
                assertEquals(MemoryBackendPhase.SEMANTIC, f.service.state.value.phase)
                assertEquals(listOf("known"), f.service.retrieve(f.query).map { it.entry.id })
            }
        }

    @Test
    fun failedProfileReplacementRollsBackAndKeepsCanonicalSource() =
        runTest {
            Fixture().use { f ->
                f.service.remember(listOf(f.known))
                val prior = f.sql("SELECT value FROM metadata WHERE key='profile'")
                f.embedder.profile = f.embedder.profile.copy(id = "v2", dimensions = 2)
                f.failVectorWrite = true
                f.service.initialize()
                assertEquals(MemoryBackendPhase.FALLBACK, f.service.state.value.phase)
                assertEquals(prior, f.sql("SELECT value FROM metadata WHERE key='profile'"))
                assertEquals(listOf("1"), f.sql("SELECT count(*) FROM facts"))
                assertEquals(listOf("1"), f.sql("SELECT count(*) FROM vectors"))
                f.failVectorWrite = false
                f.service.initialize()
                assertEquals(listOf("v2"), f.sql("SELECT value FROM metadata WHERE key='profile'"))
                assertEquals(listOf("known"), f.service.retrieve(f.query).map { it.entry.id })
            }
        }

    @Test
    fun cancellationKeepsSourceForLaterIndexing() =
        runTest {
            Fixture().use { f ->
                f.embedder.cancel = true
                assertFailsWith<CancellationException> { f.service.remember(listOf(f.known)) }
                assertEquals(listOf("1"), f.sql("SELECT count(*) FROM facts"))
                f.embedder.cancel = false
                f.service.initialize()
                assertEquals(listOf("known"), f.service.retrieve(f.query).map { it.entry.id })
            }
        }

    @Test
    fun profileRejectsEmptyNonFiniteAndOversizedInput() {
        val p = EmbeddingProfile("p", 2, "q:", "d:")
        assertFailsWith<IllegalArgumentException> { p.normalize(listOf(0f, 0f)) }
        assertFailsWith<IllegalArgumentException> { p.normalize(listOf(Float.NaN, 1f)) }
        assertFailsWith<IllegalArgumentException> { p.input("x".repeat(2049), EmbeddingPurpose.QUERY) }
        assertEquals("q:hello", p.input(" hello ", EmbeddingPurpose.QUERY))
        assertEquals("d:hello", p.input("hello", EmbeddingPurpose.DOCUMENT))
        assertEquals(listOf(1f, 0f), p.normalize(listOf(2f, 0f, 3f)).values)
    }

    @Test
    fun preparationDoesNotBlockGameplayReadsOrWritesWhileDownloading() =
        runTest {
            Fixture().use { f ->
                f.embedder.available = false
                val started = CompletableDeferred<Unit>()
                val finish = CompletableDeferred<Unit>()
                val assets =
                    object : EmbeddingModelAssets {
                        override suspend fun verifiedPath(): String? = null

                        override suspend fun download(onProgress: (Float) -> Unit) {
                            started.complete(Unit)
                            finish.await()
                            f.embedder.available = true
                        }
                    }
                val service = f.reopen(assets)
                val preparing = async { service.prepare() }
                started.await()
                withContext(Dispatchers.Default) {
                    withTimeout(3000) {
                        service.remember(listOf(f.known))
                        assertEquals(
                            listOf("known"),
                            service.retrieve(f.query.copy(text = f.known.content)).map { it.entry.id },
                        )
                    }
                }
                assertEquals(MemoryBackendPhase.DOWNLOADING, service.state.value.phase)
                finish.complete(Unit)
                preparing.await()
                assertEquals(MemoryBackendPhase.SEMANTIC, service.state.value.phase)
            }
        }

    private class Fixture : AutoCloseable {
        val file = File.createTempFile("semantic-memory", ".db")
        var imports = 0
        var legacy: String? = null
        var failVectorWrite = false
        val embedder = FakeEmbedder()
        val known =
            MemoryEntry(
                "known",
                "The brass key opens the gate.",
                tags = listOf("confirmed"),
                category = MemoryCategory.NPC,
                memoryScopeId = "own",
            )
        val foreign = known.copy(id = "foreign", memoryScopeId = "other")
        val other =
            known.copy(
                id = "other",
                content = "A torch burns blue.",
                tags = listOf("decoy"),
                category = MemoryCategory.EVENT,
            )
        val query = MemoryQuery("How can I unlock the door?", memoryScopeId = "own", maxResults = 1)
        val service = reopen()

        fun reopen(assets: EmbeddingModelAssets? = null) =
            SQLiteMemoryService(
                SqlConnectionFactory {
                    val native = NativeSqlConnection(file.path)
                    object : SqlConnection by native {
                        override fun query(
                            sql: String,
                            arguments: List<String?>,
                        ): List<String> {
                            if (failVectorWrite &&
                                sql.startsWith("INSERT INTO vectors")
                            ) {
                                error("simulated index write failure")
                            }
                            return native.query(sql, arguments)
                        }
                    }
                },
                embedder,
                {
                    imports++
                    legacy
                },
                assets = assets,
                minimumSimilarity = 0.7f,
            )

        fun sql(query: String): List<String> {
            val db = NativeSqlConnection(file.path)
            return try {
                db.query(query)
            } finally {
                db.close()
            }
        }

        override fun close() {
            file.delete()
            File(file.path + "-wal").delete()
            File(file.path + "-shm").delete()
        }
    }

    /** Controls ranking deterministically; this test does not claim real model quality. */
    private class FakeEmbedder : TextEmbedder {
        override var profile = EmbeddingProfile("v1", 3, "query:", "document:")
        var available = true
        var cancel = false

        override suspend fun isAvailable(): Boolean = available

        override suspend fun embed(
            texts: List<String>,
            purpose: EmbeddingPurpose,
        ): List<EmbeddingVector> {
            if (cancel) throw CancellationException("test cancellation")
            return texts.map {
                profile.normalize(if (it.contains("torch")) listOf(0f, 1f, 0f) else listOf(1f, 0f, 0f))
            }
        }
    }
}
