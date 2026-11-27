package dev.picon.mobile.ondevice.kataribenano.memory.nativebridge

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class NativeSqlConnectionTest {
    @Test
    fun registersVecAndUsesPinnedCore() =
        connection { db ->
            assertEquals(listOf("3.54.1"), db.query("SELECT sqlite_version()"))
            assertEquals(listOf("v0.1.9"), db.query("SELECT vec_version()"))
        }

    @Test
    fun bindsQuotesUnicodeEmojiAndNullWithoutExecutingInput() =
        connection { db ->
            db.query("CREATE TABLE facts (value TEXT)")
            val text = "acción — ação 🐉\u0000 tail '; DROP TABLE facts; --"
            db.query("INSERT INTO facts VALUES (?)", listOf(text))
            db.query("INSERT INTO facts VALUES (?)", listOf(null))
            val rows = db.query("SELECT json_quote(value) FROM facts ORDER BY rowid")
            assertTrue(rows[0].contains("🐉"))
            assertTrue(rows[0].contains("DROP TABLE"))
            assertEquals("null", rows[1])
            assertEquals(listOf("2"), db.query("SELECT count(*) FROM facts"))
        }

    @Test
    fun rollsBackSourceAndVectorTogetherAndFiltersCampaignBeforeTopK() =
        connection { db ->
            db.query("CREATE TABLE facts(id INTEGER PRIMARY KEY, scope TEXT)")
            db.query(
                "CREATE VIRTUAL TABLE vectors USING vec0(embedding FLOAT[3] " +
                    "distance_metric=cosine, scope TEXT PARTITION KEY)",
            )
            db.query("BEGIN IMMEDIATE")
            db.query("INSERT INTO facts VALUES (?,?)", listOf("1", "own"))
            db.query(
                "INSERT INTO vectors(rowid,embedding,scope) VALUES (CAST(? AS INTEGER),vec_f32(?),?)",
                listOf("1", "[1,0,0]", "own"),
            )
            db.query("ROLLBACK")
            assertEquals(listOf("0"), db.query("SELECT count(*) FROM facts"))
            assertEquals(listOf("0"), db.query("SELECT count(*) FROM vectors"))
            db.query(
                "INSERT INTO vectors(rowid,embedding,scope) VALUES (CAST(? AS INTEGER),vec_f32(?),?)",
                listOf("1", "[1,0,0]", "foreign"),
            )
            db.query(
                "INSERT INTO vectors(rowid,embedding,scope) VALUES (CAST(? AS INTEGER),vec_f32(?),?)",
                listOf("2", "[0.8,0.2,0]", "own"),
            )
            assertEquals(
                listOf("2"),
                db.query(
                    "SELECT rowid FROM vectors WHERE embedding MATCH vec_f32(?) " +
                        "AND k=CAST(? AS INTEGER) AND scope=? ORDER BY distance",
                    listOf("[1,0,0]", "1", "own"),
                ),
            )
            db.query("DELETE FROM vectors WHERE rowid=CAST(? AS INTEGER)", listOf("2"))
            assertTrue(
                db
                    .query(
                        "SELECT rowid FROM vectors WHERE embedding MATCH vec_f32(?) " +
                            "AND k=CAST(? AS INTEGER) AND scope=? " +
                            "ORDER BY distance",
                        listOf("[1,0,0]", "1", "own"),
                    ).isEmpty(),
            )
        }

    @Test
    fun reopensFileAndRejectsClosedHandles() {
        val file = File.createTempFile("kataribe-memory", ".db")
        try {
            val first = NativeSqlConnection(file.path)
            first.query("CREATE TABLE facts(value TEXT)")
            first.query("INSERT INTO facts VALUES (?)", listOf("persisted"))
            first.close()
            first.close()
            assertFailsWith<IllegalStateException> { first.query("SELECT 1") }
            val second = NativeSqlConnection(file.path)
            try {
                assertEquals(listOf("persisted"), second.query("SELECT value FROM facts"))
            } finally {
                second.close()
            }
        } finally {
            file.delete()
        }
    }

    @Test
    fun malformedSqlFailsWithoutClosingTheOwner() =
        connection { db ->
            assertFailsWith<IllegalStateException> { db.query("not valid SQL") }
            assertEquals(listOf("1"), db.query("SELECT 1"))
        }

    private fun connection(block: (NativeSqlConnection) -> Unit) {
        val db = NativeSqlConnection(":memory:")
        try {
            block(db)
        } finally {
            db.close()
        }
    }
}
