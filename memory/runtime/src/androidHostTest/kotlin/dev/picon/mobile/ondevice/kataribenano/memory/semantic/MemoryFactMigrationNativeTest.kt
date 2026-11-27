package dev.picon.mobile.ondevice.kataribenano.memory.semantic

import dev.picon.mobile.ondevice.kataribenano.memory.model.EmbeddingVector
import dev.picon.mobile.ondevice.kataribenano.memory.model.MemoryEntry
import dev.picon.mobile.ondevice.kataribenano.memory.model.MemoryQuery
import dev.picon.mobile.ondevice.kataribenano.memory.nativebridge.NativeSqlConnection
import kotlinx.coroutines.test.runTest
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class MemoryFactMigrationNativeTest {
    @Test fun correctionBacksUpInvalidatesReindexesAndDoesNotRepeatOrResurrect() =
        runTest {
            Fixture().use { f ->
                f.service().remember(listOf(f.old))
                val originalPayload = f.sql("SELECT payload FROM facts").single()
                val migration = f.correction()
                val corrected = f.service(migration)
                corrected.initialize()
                assertEquals(listOf("new truth"), corrected.retrieve(f.query).map { it.entry.content })
                assertEquals(listOf("1"), f.sql("SELECT count(*) FROM fact_migration_backups"))
                assertEquals(originalPayload, f.sql("SELECT payload FROM fact_migration_backups").single())
                assertEquals(listOf("1"), f.sql("SELECT count(*) FROM vectors"))
                f.service(migration).initialize()
                assertEquals(1, f.calls)
                corrected.delete("fact")
                assertEquals(listOf("0"), f.sql("SELECT count(*) FROM fact_migration_backups"))
                assertTrue(f.service(migration).retrieve(f.query).isEmpty())
                f.service().remember(listOf(f.old.copy(id = "later")))
                val next = f.correction("fix-v2")
                val later = f.service(next)
                later.initialize()
                assertEquals(listOf("1"), f.sql("SELECT count(*) FROM fact_migration_backups"))
                later.clear()
                assertEquals(listOf("0"), f.sql("SELECT count(*) FROM fact_migration_backups"))
                assertTrue(f.service(next).retrieve(f.query).isEmpty())
            }
        }

    @Test fun failureRollsBackSourceVectorsBackupsAndReceiptAndCanRetry() =
        runTest {
            Fixture().use { f ->
                f.service().remember(listOf(f.old, f.old.copy(id = "second")))
                f.fail = true
                assertFailsWith<IllegalStateException> { f.service(f.correction()).initialize() }
                assertEquals(listOf("0"), f.sql("SELECT count(*) FROM fact_migration_backups"))
                assertEquals(listOf("2"), f.sql("SELECT count(*) FROM vectors"))
                assertEquals(listOf("0"), f.sql("SELECT count(*) FROM metadata WHERE key='fact_migration:fix-v1'"))
                assertEquals(
                    listOf("old claim", "old claim"),
                    f.service().retrieve(f.query.copy(text = "old claim")).map { it.entry.content },
                )
                f.fail = false
                f.service(f.correction()).initialize()
                assertEquals(listOf("new truth", "new truth"), f.service().retrieve(f.query).map { it.entry.content })
            }
        }

    @Test fun migrationCannotMoveFactsToAnotherCampaign() =
        runTest {
            Fixture().use { f ->
                f.service().remember(listOf(f.old))
                val wrong =
                    object : MemoryFactMigration {
                        override val id = "bad-scope"

                        override fun transform(entry: MemoryEntry) = entry.copy(memoryScopeId = "foreign")
                    }
                assertFailsWith<IllegalArgumentException> { f.service(wrong).initialize() }
                assertEquals(
                    "own",
                    f
                        .service()
                        .retrieve(f.query.copy(text = "old claim"))
                        .single()
                        .entry.memoryScopeId,
                )
            }
        }

    private class Fixture : AutoCloseable {
        val file = File.createTempFile("fact-migration", ".sqlite")
        val old = MemoryEntry("fact", "old claim", memoryScopeId = "own")
        val query = MemoryQuery("new truth", memoryScopeId = "own")
        var calls = 0
        var fail = false
        private val embedder =
            object : TextEmbedder {
                override val profile = EmbeddingProfile("migration-test", 2, "q:", "d:")

                override suspend fun isAvailable() = true

                override suspend fun embed(
                    texts: List<String>,
                    purpose: EmbeddingPurpose,
                ) = texts.map { EmbeddingVector(if (it == "new truth") listOf(0f, 1f) else listOf(1f, 0f)) }
            }

        fun service(vararg migration: MemoryFactMigration) =
            SQLiteMemoryService(
                SqlConnectionFactory { NativeSqlConnection(file.path) },
                embedder,
                { null },
                factMigrations = migration.toList(),
            )

        fun correction(revision: String = "fix-v1") =
            object : MemoryFactMigration {
                override val id = revision

                override fun transform(entry: MemoryEntry): MemoryEntry {
                    calls++
                    check(!fail || entry.id != "second") { "migration interrupted" }
                    return entry.copy(content = "new truth")
                }
            }

        fun sql(statement: String): List<String> {
            val db = NativeSqlConnection(file.path)
            return try {
                db.query(statement)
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
}
