package dev.picon.mobile.ondevice.kataribenano.memory.semantic

import dev.picon.mobile.ondevice.kataribenano.memory.engine.DeterministicEmbeddingStrategy
import dev.picon.mobile.ondevice.kataribenano.memory.engine.DeterministicRetrievalEngine
import dev.picon.mobile.ondevice.kataribenano.memory.model.MemoryEntry
import dev.picon.mobile.ondevice.kataribenano.memory.model.MemoryQuery
import dev.picon.mobile.ondevice.kataribenano.memory.model.RetrievalExplanation
import dev.picon.mobile.ondevice.kataribenano.memory.model.RetrievalMode
import dev.picon.mobile.ondevice.kataribenano.memory.model.RetrievedMemory
import dev.picon.mobile.ondevice.kataribenano.memory.model.VectorStoreItem
import dev.picon.mobile.ondevice.kataribenano.memory.store.InMemoryVectorStore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.float
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/** SQLite is the source of truth after import. Vectors are replaceable, profile-bound indexes. */
class SQLiteMemoryService(
    private val connections: SqlConnectionFactory,
    private val embedder: TextEmbedder,
    private val legacySource: suspend () -> String?,
    private val assets: EmbeddingModelAssets? = null,
    private val dispatcher: CoroutineDispatcher = Dispatchers.Default,
    private val minimumSimilarity: Float = 0.6871511f,
    private val factMigrations: List<MemoryFactMigration> = emptyList(),
) : MemoryService {
    private val mutex = Mutex()
    private val preparationMutex = Mutex()
    private val preparing = MutableStateFlow(false)
    private val mutableState = MutableStateFlow(MemoryBackendState())
    override val state = mutableState.asStateFlow()
    private val json = Json { ignoreUnknownKeys = true }

    init {
        require(minimumSimilarity in 0f..1f)
        require(factMigrations.map { it.id }.distinct().size == factMigrations.size)
        require(factMigrations.all { it.id.isNotBlank() && it.id.length <= 128 })
    }

    override suspend fun initialize() {
        access { ensureIndex(it) }
    }

    override suspend fun prepare() =
        withContext(dispatcher) {
            preparationMutex.withLock {
                val installer = checkNotNull(assets) { "No embedding asset installer configured" }
                preparing.value = true
                mutableState.value = MemoryBackendState(MemoryBackendPhase.DOWNLOADING, progress = 0f)
                try {
                    // Do not hold the database lock while downloading: gameplay can use the existing facts.
                    installer.download { progress ->
                        mutableState.value =
                            MemoryBackendState(
                                MemoryBackendPhase.DOWNLOADING,
                                progress = progress.coerceIn(0f, 1f),
                            )
                    }
                } catch (cancelled: CancellationException) {
                    preparing.value = false
                    markFallback(null)
                    throw cancelled
                } catch (failure: Exception) {
                    mutableState.value = MemoryBackendState(MemoryBackendPhase.ERROR, diagnostic = failure.message)
                    throw failure
                } finally {
                    preparing.value = false
                }
                initialize()
            }
        }

    override suspend fun remember(entries: List<MemoryEntry>) {
        if (entries.isEmpty()) return
        require(entries.all { it.id.isNotBlank() && it.content.isNotBlank() })
        access { db ->
            transaction(db) {
                entries.forEach { entry ->
                    val payload = json.encodeToString(entry)
                    db.query(
                        "INSERT INTO facts(id,scope,payload,indexed_profile) VALUES (?,?,?,NULL) " +
                            "ON CONFLICT(id) DO UPDATE SET " +
                            "scope=excluded.scope,payload=excluded.payload,indexed_profile=NULL",
                        listOf(entry.id, entry.memoryScopeId, payload),
                    )
                    if (vectorTableExists(db)) {
                        db.query(
                            "DELETE FROM vectors WHERE rowid=(SELECT rowid FROM facts WHERE id=?)",
                            listOf(entry.id),
                        )
                    }
                }
            }
            ensureIndex(db)
        }
    }

    override suspend fun retrieve(query: MemoryQuery): List<RetrievedMemory> {
        if (query.text.isBlank() || query.maxResults <= 0) return emptyList()
        return access { db ->
            // Null means the legacy campaign here, never all campaigns.
            val scoped =
                query.copy(
                    memoryScopeId = query.memoryScopeId ?: "",
                    maxResults = query.maxResults.coerceAtMost(20),
                )
            if (!ensureIndex(db)) return@access fallback(db, scoped)
            val vector =
                try {
                    embedder.embed(listOf(scoped.semanticText ?: scoped.text), EmbeddingPurpose.QUERY).single()
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (failure: Exception) {
                    markFallback(failure)
                    return@access fallback(db, scoped)
                }
            val encoded = json.encodeToString(vector.values)
            val rows =
                if (scoped.tags.isEmpty() && scoped.categories.isEmpty()) {
                    db.query(
                        "SELECT json_object('entry',json(f.payload),'distance',v.distance) " +
                            "FROM (SELECT rowid,distance FROM vectors WHERE embedding MATCH vec_f32(?) AND " +
                            "k=CAST(? AS INTEGER) AND scope=? " +
                            "ORDER BY distance) v JOIN facts f ON f.rowid=v.rowid ORDER BY v.distance,f.id",
                        listOf(encoded, scoped.maxResults.toString(), scoped.memoryScopeId),
                    )
                } else {
                    filteredRows(db, scoped, encoded)
                }
            rows.mapNotNull { row ->
                val item = json.parseToJsonElement(row).jsonObject
                val score = (1f - item.getValue("distance").jsonPrimitive.float).coerceIn(-1f, 1f)
                val entry = json.decodeFromJsonElement<MemoryEntry>(item.getValue("entry"))
                if (score < minimumSimilarity) {
                    null
                } else {
                    RetrievedMemory(
                        entry,
                        score,
                        RetrievalExplanation(entry.id, 0f, score, score, RetrievalMode.SEMANTIC),
                    )
                }
            }
        }
    }

    override suspend fun delete(id: String) {
        access { db ->
            transaction(db) {
                if (vectorTableExists(db)) {
                    db.query("DELETE FROM vectors WHERE rowid=(SELECT rowid FROM facts WHERE id=?)", listOf(id))
                }
                db.query("DELETE FROM fact_migration_backups WHERE fact_id=?", listOf(id))
                db.query("DELETE FROM facts WHERE id=?", listOf(id))
            }
        }
    }

    override suspend fun clear() {
        access { db ->
            transaction(db) {
                if (vectorTableExists(db)) db.query("DELETE FROM vectors")
                db.query("DELETE FROM fact_migration_backups")
                db.query("DELETE FROM facts")
            }
        }
    }

    private fun filteredRows(
        db: SqlConnection,
        query: MemoryQuery,
        vector: String,
    ): List<String> {
        val conditions = mutableListOf("f.scope=?")
        val args = mutableListOf<String?>(vector, query.memoryScopeId)
        if (query.categories.isNotEmpty()) {
            conditions +=
                "COALESCE(json_extract(f.payload,'$.category'),'GENERAL') IN (" + placeholders(query.categories.size) +
                ")"
            args += query.categories.map { it.name }
        }
        if (query.tags.isNotEmpty()) {
            conditions += "EXISTS (SELECT 1 FROM json_each(json_extract(f.payload,'$.tags')) WHERE value IN (" +
                placeholders(query.tags.size) + "))"
            args += query.tags
        }
        args += query.maxResults.toString()
        // Exact filtered scan: apply ALL metadata/knowledge filters before ordering and limiting.
        return db.query(
            "SELECT json_object('entry',json(f.payload),'distance',vec_distance_cosine(v.embedding,vec_f32(?))) " +
                "FROM facts f JOIN vectors v ON f.rowid=v.rowid WHERE " + conditions.joinToString(" AND ") +
                " ORDER BY vec_distance_cosine(v.embedding,vec_f32(?)) LIMIT ?",
            // The vector appears twice in the statement.
            args.dropLast(1) + vector + args.last(),
        )
    }

    private suspend fun ensureIndex(db: SqlConnection): Boolean {
        if (!embedder.isAvailable()) {
            markFallback(null)
            return false
        }
        return try {
            val profile = embedder.profile
            val replacement = metadata(db, "profile") != profile.id || !vectorTableExists(db)
            val entries = facts(db, if (replacement) null else profile.id)
            if (entries.isNotEmpty() || replacement) {
                mutableState.value = MemoryBackendState(MemoryBackendPhase.INDEXING)
                val vectors =
                    entries.chunked(32).flatMap { batch ->
                        currentCoroutineContext().ensureActive()
                        embedder
                            .embed(batch.map { it.content }, EmbeddingPurpose.DOCUMENT)
                            .also { require(it.size == batch.size) }
                    }
                require(
                    vectors.all {
                        it.dimensions == profile.dimensions && it.values.all { number -> number.isFinite() }
                    },
                )
                currentCoroutineContext().ensureActive()
                transaction(db) {
                    if (replacement) {
                        db.query("DROP TABLE IF EXISTS vectors")
                        db.query(
                            "CREATE VIRTUAL TABLE vectors USING vec0(embedding FLOAT[" +
                                profile.dimensions + "] distance_metric=cosine, scope TEXT PARTITION KEY)",
                        )
                    }
                    entries.zip(vectors).forEach { (entry, vector) ->
                        val row = db.query("SELECT rowid FROM facts WHERE id=?", listOf(entry.id)).single()
                        db.query("DELETE FROM vectors WHERE rowid=CAST(? AS INTEGER)", listOf(row))
                        db.query(
                            "INSERT INTO vectors(rowid,embedding,scope) VALUES (CAST(? AS INTEGER),vec_f32(?),?)",
                            listOf(row, json.encodeToString(vector.values), entry.memoryScopeId),
                        )
                        db.query("UPDATE facts SET indexed_profile=? WHERE id=?", listOf(profile.id, entry.id))
                    }
                    db.query("INSERT OR REPLACE INTO metadata(key,value) VALUES ('profile',?)", listOf(profile.id))
                }
            }
            val count =
                db
                    .query(
                        "SELECT count(*) FROM facts WHERE indexed_profile=?",
                        listOf(profile.id),
                    ).single()
                    .toInt()
            mutableState.value = MemoryBackendState(MemoryBackendPhase.SEMANTIC, indexedFacts = count)
            true
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            markFallback(failure)
            false
        }
    }

    private suspend fun fallback(
        db: SqlConnection,
        query: MemoryQuery,
    ): List<RetrievedMemory> {
        val store = InMemoryVectorStore()
        val strategy = DeterministicEmbeddingStrategy()
        val entries =
            db
                .query("SELECT payload FROM facts WHERE scope=?", listOf(query.memoryScopeId))
                .map { json.decodeFromString<MemoryEntry>(it) }
        store.upsertAll(entries.map { VectorStoreItem(it, strategy.computeFor(it.content)) })
        return DeterministicRetrievalEngine(store, strategy).retrieve(query)
    }

    private fun markFallback(failure: Exception?) {
        if (preparing.value) return
        mutableState.value = MemoryBackendState(MemoryBackendPhase.FALLBACK, diagnostic = failure?.message)
    }

    private fun facts(
        db: SqlConnection,
        alreadyIndexedProfile: String?,
    ): List<MemoryEntry> {
        val rows =
            if (alreadyIndexedProfile == null) {
                db.query("SELECT payload FROM facts ORDER BY rowid")
            } else {
                db.query(
                    "SELECT payload FROM facts WHERE indexed_profile IS NULL OR indexed_profile<>? ORDER BY rowid",
                    listOf(alreadyIndexedProfile),
                )
            }
        return rows.map { json.decodeFromString<MemoryEntry>(it) }
    }

    private suspend fun initializeSource(db: SqlConnection) {
        db.query("PRAGMA journal_mode=WAL")
        db.query("PRAGMA synchronous=FULL")
        db.query("CREATE TABLE IF NOT EXISTS metadata(key TEXT PRIMARY KEY,value TEXT NOT NULL)")
        db.query(
            "CREATE TABLE IF NOT EXISTS facts(rowid INTEGER PRIMARY KEY AUTOINCREMENT,id TEXT UNIQUE NOT NULL," +
                "scope TEXT NOT NULL,payload TEXT NOT NULL,indexed_profile TEXT)",
        )
        db.query(
            "CREATE TABLE IF NOT EXISTS fact_migration_backups(" +
                "migration TEXT NOT NULL,fact_id TEXT NOT NULL,payload TEXT NOT NULL,PRIMARY KEY(migration,fact_id))",
        )
        if (metadata(db, "legacy_imported") != null) return
        val raw = legacySource()
        val entries =
            if (raw == null) {
                emptyList()
            } else {
                val root = json.parseToJsonElement(raw).jsonObject
                require(root["version"]?.jsonPrimitive?.content == "1") { "Unsupported legacy memory version" }
                root
                    .getValue(
                        "items",
                    ).jsonArray
                    .map { json.decodeFromJsonElement<MemoryEntry>(it.jsonObject.getValue("entry")) }
            }
        transaction(db) {
            entries.forEach { entry ->
                require(entry.id.isNotBlank() && entry.content.isNotBlank())
                db.query(
                    "INSERT OR IGNORE INTO facts(id,scope,payload) VALUES (?,?,?)",
                    listOf(entry.id, entry.memoryScopeId, json.encodeToString(entry)),
                )
            }
            db.query("INSERT INTO metadata(key,value) VALUES ('legacy_imported','1')")
        }
    }

    private fun migrateFacts(db: SqlConnection) {
        factMigrations.forEach { migration ->
            val marker = "fact_migration:" + migration.id
            if (metadata(db, marker) == null) {
                transaction(db) {
                    facts(db, null).forEach { migrateFact(db, migration, it) }
                    db.query("INSERT INTO metadata(key,value) VALUES (?,?)", listOf(marker, "1"))
                }
            }
        }
    }

    private fun migrateFact(
        db: SqlConnection,
        migration: MemoryFactMigration,
        old: MemoryEntry,
    ) {
        val corrected = migration.transform(old)
        require(corrected.id == old.id && corrected.memoryScopeId == old.memoryScopeId)
        if (corrected == old) return
        db.query(
            "INSERT INTO fact_migration_backups(migration,fact_id,payload) VALUES (?,?,?)",
            listOf(migration.id, old.id, json.encodeToString(old)),
        )
        if (vectorTableExists(db)) {
            db.query("DELETE FROM vectors WHERE rowid=(SELECT rowid FROM facts WHERE id=?)", listOf(old.id))
        }
        db.query(
            "UPDATE facts SET payload=?,indexed_profile=NULL WHERE id=?",
            listOf(json.encodeToString(corrected), old.id),
        )
    }

    private suspend fun <T> access(block: suspend (SqlConnection) -> T): T =
        withContext(dispatcher) {
            mutex.withLock {
                val db = connections.open()
                try {
                    initializeSource(db)
                    migrateFacts(db)
                    block(db)
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (failure: Exception) {
                    mutableState.value = MemoryBackendState(MemoryBackendPhase.ERROR, diagnostic = failure.message)
                    throw failure
                } finally {
                    db.close()
                }
            }
        }

    private fun metadata(
        db: SqlConnection,
        key: String,
    ): String? =
        db
            .query("SELECT json_quote(value) FROM metadata WHERE key=?", listOf(key))
            .firstOrNull()
            ?.let { json.decodeFromString<String>(it) }

    private fun vectorTableExists(db: SqlConnection): Boolean =
        db.query("SELECT 1 FROM sqlite_master WHERE type='table' AND name='vectors'").isNotEmpty()

    private fun placeholders(count: Int): String = List(count) { "?" }.joinToString(",")

    private fun transaction(
        db: SqlConnection,
        block: () -> Unit,
    ) {
        db.query("BEGIN IMMEDIATE")
        try {
            block()
            db.query("COMMIT")
        } catch (failure: Throwable) {
            try {
                db.query("ROLLBACK")
            } catch (_: Exception) {
                // retain the original failure
            }
            throw failure
        }
    }
}
