package dev.picon.mobile.ondevice.kataribenano

import android.content.Context
import android.content.ContextWrapper
import android.os.Build
import android.os.SystemClock
import androidx.test.platform.app.InstrumentationRegistry
import dev.picon.mobile.ondevice.kataribenano.memory.embedding.AndroidEmbeddingSessionFactory
import dev.picon.mobile.ondevice.kataribenano.memory.embedding.EmbeddingGemma2
import dev.picon.mobile.ondevice.kataribenano.memory.embedding.LiteRtTextEmbedder
import dev.picon.mobile.ondevice.kataribenano.memory.model.EmbeddingVector
import dev.picon.mobile.ondevice.kataribenano.memory.model.MemoryCategory
import dev.picon.mobile.ondevice.kataribenano.memory.model.MemoryEntry
import dev.picon.mobile.ondevice.kataribenano.memory.model.MemoryQuery
import dev.picon.mobile.ondevice.kataribenano.memory.nativebridge.NativeSqlConnection
import dev.picon.mobile.ondevice.kataribenano.memory.semantic.EmbeddingModelAssets
import dev.picon.mobile.ondevice.kataribenano.memory.semantic.MemoryBackendPhase
import dev.picon.mobile.ondevice.kataribenano.memory.semantic.MemoryService
import dev.picon.mobile.ondevice.kataribenano.memory.semantic.SQLiteMemoryService
import dev.picon.mobile.ondevice.kataribenano.memory.semantic.SqlConnectionFactory
import dev.picon.mobile.ondevice.kataribenano.memory.semantic.createAndroidMemoryService
import dev.picon.mobile.ondevice.kataribenano.memory.store.PlatformVectorStorePersistence
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.encodeToJsonElement
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File
import java.security.MessageDigest

/** Actual legacy import, domain correction and native reindex in a disposable QA directory. */
class MemoryCorrectionDeviceTest {
    private val own =
        MemoryEntry(
            "event-whispering-custodian:correction-own",
            "Defeated Whispering custodian in Vault Antechamber.",
            tags = listOf("combat", "npc"),
            category = MemoryCategory.EVENT,
            sourceSceneId = "vault-antechamber",
            memoryScopeId = "correction-own",
        )
    private val foreign =
        own.copy(
            id = "event-whispering-custodian:correction-foreign",
            memoryScopeId = "correction-foreign",
        )
    private val authored =
        own.copy(
            id = "authored-history",
            tags = listOf("authored-fact"),
            category = MemoryCategory.WORLD_LORE,
            content = "Defeated a tyrant in an authored historical account.",
        )
    private val expected =
        own.copy(
            content = "Attack check succeeded against Whispering custodian in Vault Antechamber.",
        )

    @Test(timeout = 180_000)
    fun correctsLegacyFactsAndRealVectorsWithoutChangingOwnershipOrBackup() =
        runBlocking {
            assumeTrue(InstrumentationRegistry.getArguments().getString("narrativeFidelityValidation") == "true")
            val context = InstrumentationRegistry.getInstrumentation().targetContext
            val isolated = isolated(context)
            PlatformVectorStorePersistence.init(isolated)
            try {
                exercise(context, isolated)
            } finally {
                PlatformVectorStorePersistence.init(context)
            }
        }

    private suspend fun exercise(
        context: Context,
        isolated: Context,
    ) {
        val source = legacy()
        val persistence = PlatformVectorStorePersistence()
        persistence.write(source)
        bootstrapPreviousBackend(isolated)
        val vectorsBefore = vectorHashes(isolated)
        val service = createAndroidMemoryService(isolated)
        service.initialize()
        assertEquals(MemoryBackendPhase.SEMANTIC, service.state.value.phase)
        assertEquals(source, persistence.read())
        val db = NativeSqlConnection(File(isolated.filesDir, "kataribe_memory.sqlite").path)
        val corrected =
            try {
                val all =
                    db
                        .query(
                            "SELECT payload FROM facts ORDER BY id",
                        ).map { Json.decodeFromString<MemoryEntry>(it) }
                assertEquals(expected, all.single { it.id == own.id })
                assertEquals(expected.content, all.single { it.id == foreign.id }.content)
                assertEquals(foreign.memoryScopeId, all.single { it.id == foreign.id }.memoryScopeId)
                assertEquals(authored, all.single { it.id == authored.id })
                val backup =
                    db
                        .query(
                            "SELECT payload FROM fact_migration_backups",
                        ).map { Json.decodeFromString<MemoryEntry>(it) }
                assertEquals(setOf(own, foreign), backup.toSet())
                assertEquals(listOf("3"), db.query("SELECT count(*) FROM vectors"))
                all
            } finally {
                db.close()
            }
        val hits = service.retrieve(MemoryQuery(expected.content, memoryScopeId = own.memoryScopeId))
        assertTrue(hits.any { it.entry == expected })
        assertTrue(hits.all { it.entry.memoryScopeId == own.memoryScopeId })
        assertTrue(service.retrieve(MemoryQuery(expected.content, memoryScopeId = "unlearned")).isEmpty())
        val vectorsAfter = vectorHashes(isolated)
        assertTrue(vectorsBefore.getValue(own.id) != vectorsAfter.getValue(own.id))
        assertTrue(vectorsBefore.getValue(foreign.id) != vectorsAfter.getValue(foreign.id))
        assertEquals(vectorsBefore.getValue(authored.id), vectorsAfter.getValue(authored.id))
        verifyReopenAndDelete(isolated, service)
        assertEquals(source, persistence.read())
        File(context.filesDir, "memory-correction-mobile.json").writeText(
            buildJsonObject {
                put("device", Build.MODEL)
                put("android_api", Build.VERSION.SDK_INT)
                put("runtime", "LiteRT-LM 0.20.0 CPU; real EmbeddingGemma2 and SQLite/vec")
                put("embedding_sha256", EmbeddingGemma2.SHA256)
                put("legacy_sha256_before_and_after", sha(source))
                put("canonical_before_deletion", Json.encodeToJsonElement(corrected))
                put("own_query_hits", Json.encodeToJsonElement(hits.map { it.entry }))
                put("vectors_before", Json.encodeToJsonElement(vectorsBefore))
                put("vectors_after", Json.encodeToJsonElement(vectorsAfter))
                put("preexisting_real_vectors_reindexed_selectively", true)
                put("backup_payloads_match_originals", true)
                put("reopen_idempotent", true)
                put("delete_and_clear_removed_backups", true)
                put("legacy_import_did_not_resurrect_deleted_facts", true)
            }.toString(),
        )
    }

    private suspend fun bootstrapPreviousBackend(context: Context) {
        val model = File(context.filesDir, "models/" + EmbeddingGemma2.FILENAME)
        val digest = MessageDigest.getInstance("SHA-256")
        model.inputStream().use { input ->
            val buffer = ByteArray(65536)
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                digest.update(buffer, 0, count)
            }
        }
        assertEquals(EmbeddingGemma2.SHA256, digest.digest().joinToString("") { "%02x".format(it.toInt() and 255) })
        val assets =
            object : EmbeddingModelAssets {
                override suspend fun verifiedPath(): String = model.path

                override suspend fun download(onProgress: (Float) -> Unit) {
                    error("No downloads in native QA")
                }
            }
        val previous =
            SQLiteMemoryService(
                SqlConnectionFactory { NativeSqlConnection(File(context.filesDir, "kataribe_memory.sqlite").path) },
                LiteRtTextEmbedder(assets, AndroidEmbeddingSessionFactory(context.cacheDir.path)),
                { PlatformVectorStorePersistence().read() },
            )
        previous.initialize() // Reproduce the pre-domain-correction backend, including actual old vectors.
        assertEquals(MemoryBackendPhase.SEMANTIC, previous.state.value.phase)
    }

    private fun vectorHashes(context: Context): Map<String, String> {
        val db = NativeSqlConnection(File(context.filesDir, "kataribe_memory.sqlite").path)
        return try {
            db
                .query(
                    "SELECT json_object('id',f.id,'vector',hex(v.embedding)) " +
                        "FROM facts f JOIN vectors v ON f.rowid=v.rowid",
                ).associate {
                    val row = Json.parseToJsonElement(it).jsonObject
                    row.getValue("id").jsonPrimitive.content to sha(row.getValue("vector").jsonPrimitive.content)
                }
        } finally {
            db.close()
        }
    }

    private suspend fun verifyReopenAndDelete(
        context: Context,
        service: MemoryService,
    ) {
        val reopened = createAndroidMemoryService(context)
        reopened.initialize()
        val file = File(context.filesDir, "kataribe_memory.sqlite")
        var db = NativeSqlConnection(file.path)
        try {
            assertEquals(listOf("2"), db.query("SELECT count(*) FROM fact_migration_backups"))
        } finally {
            db.close()
        }
        service.delete(own.id)
        db = NativeSqlConnection(file.path)
        try {
            assertEquals(listOf("1"), db.query("SELECT count(*) FROM fact_migration_backups"))
        } finally {
            db.close()
        }
        reopened.clear()
        val after = createAndroidMemoryService(context)
        after.initialize()
        assertTrue(after.retrieve(MemoryQuery(expected.content, memoryScopeId = own.memoryScopeId)).isEmpty())
        db = NativeSqlConnection(file.path)
        try {
            assertEquals(listOf("0"), db.query("SELECT count(*) FROM facts"))
            assertEquals(listOf("0"), db.query("SELECT count(*) FROM fact_migration_backups"))
        } finally {
            db.close()
        }
    }

    private fun legacy(): String =
        buildJsonObject {
            put("version", 1)
            put(
                "items",
                JsonArray(
                    listOf(own, foreign, authored).map { entry ->
                        buildJsonObject {
                            put("entry", Json.encodeToJsonElement(entry))
                            put("embedding", Json.encodeToJsonElement(EmbeddingVector(List(64) { 0f })))
                        }
                    },
                ),
            )
        }.toString()

    private fun sha(text: String): String =
        MessageDigest
            .getInstance("SHA-256")
            .digest(text.toByteArray())
            .joinToString("") { "%02x".format(it.toInt() and 255) }

    private fun isolated(context: Context): Context {
        val directory = File(context.filesDir, "correction-" + SystemClock.elapsedRealtime()).apply { mkdirs() }
        val models = File(directory, "models").apply { mkdirs() }
        File(context.filesDir, "models/" + EmbeddingGemma2.FILENAME).copyTo(File(models, EmbeddingGemma2.FILENAME))
        return object : ContextWrapper(context) {
            override fun getFilesDir(): File = directory

            override fun getCacheDir(): File = File(directory, "cache").apply { mkdirs() }
        }
    }
}
