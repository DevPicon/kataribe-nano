package dev.picon.mobile.ondevice.kataribenano

import android.os.Build
import android.os.Debug
import android.os.SystemClock
import androidx.test.platform.app.InstrumentationRegistry
import dev.picon.mobile.ondevice.kataribenano.character.model.CharacterClass
import dev.picon.mobile.ondevice.kataribenano.character.model.CharacterStats
import dev.picon.mobile.ondevice.kataribenano.character.model.PlayerCharacter
import dev.picon.mobile.ondevice.kataribenano.dice.engine.DefaultDiceEngine
import dev.picon.mobile.ondevice.kataribenano.dice.engine.DiceEngine
import dev.picon.mobile.ondevice.kataribenano.dice.model.D20CheckResult
import dev.picon.mobile.ondevice.kataribenano.dice.model.DiceCheck
import dev.picon.mobile.ondevice.kataribenano.dice.model.DieRoll
import dev.picon.mobile.ondevice.kataribenano.game.engine.DefaultActionResolver
import dev.picon.mobile.ondevice.kataribenano.memory.embedding.AndroidEmbeddingSessionFactory
import dev.picon.mobile.ondevice.kataribenano.memory.embedding.EmbeddingGemma2
import dev.picon.mobile.ondevice.kataribenano.memory.embedding.LiteRtTextEmbedder
import dev.picon.mobile.ondevice.kataribenano.memory.engine.DeterministicEmbeddingStrategy
import dev.picon.mobile.ondevice.kataribenano.memory.engine.DeterministicMemoryExtractionEngine
import dev.picon.mobile.ondevice.kataribenano.memory.engine.DeterministicRetrievalEngine
import dev.picon.mobile.ondevice.kataribenano.memory.model.MemoryEntry
import dev.picon.mobile.ondevice.kataribenano.memory.model.MemoryExtractionRequest
import dev.picon.mobile.ondevice.kataribenano.memory.model.MemoryQuery
import dev.picon.mobile.ondevice.kataribenano.memory.model.RetrievedMemory
import dev.picon.mobile.ondevice.kataribenano.memory.model.VectorStoreItem
import dev.picon.mobile.ondevice.kataribenano.memory.nativebridge.NativeSqlConnection
import dev.picon.mobile.ondevice.kataribenano.memory.semantic.EmbeddingModelAssets
import dev.picon.mobile.ondevice.kataribenano.memory.semantic.MemoryBackendPhase
import dev.picon.mobile.ondevice.kataribenano.memory.semantic.SQLiteMemoryService
import dev.picon.mobile.ondevice.kataribenano.memory.semantic.SqlConnectionFactory
import dev.picon.mobile.ondevice.kataribenano.memory.store.InMemoryVectorStore
import dev.picon.mobile.ondevice.kataribenano.story.engine.SceneTargetResolver
import dev.picon.mobile.ondevice.kataribenano.story.model.ActionType
import dev.picon.mobile.ondevice.kataribenano.story.model.PlayerAction
import dev.picon.mobile.ondevice.kataribenano.story.model.SceneResolutionRequest
import dev.picon.mobile.ondevice.kataribenano.ui.model.StoryUiState
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.encodeToJsonElement
import kotlinx.serialization.json.float
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.security.MessageDigest

/** Opt-in instrumentation: requires pinned model bytes already in the QA app sandbox. */
class SemanticMemoryDeviceTest {
    @Test
    fun evaluateActualGameplayFacts() =
        runBlocking {
            org.junit.Assume.assumeTrue(
                "Opt-in native model evaluation",
                InstrumentationRegistry.getArguments().getString("semanticMemoryValidation") == "true",
            )
            val instrumentation = InstrumentationRegistry.getInstrumentation()
            val context = instrumentation.targetContext
            val assets = verifiedAssets(context)
            val embedder = LiteRtTextEmbedder(assets, AndroidEmbeddingSessionFactory(context.cacheDir.path))
            val directory = File(context.filesDir, "semantic-device-evaluation").apply { mkdirs() }
            val database = File(directory, "memory.sqlite")
            listOf(database, File(database.path + "-wal"), File(database.path + "-shm")).forEach { it.delete() }
            val service =
                SQLiteMemoryService(
                    SqlConnectionFactory { NativeSqlConnection(database.path) },
                    embedder,
                    { null },
                    minimumSimilarity = 0f,
                )
            val scene = StoryUiState.createMock().scene
            val facts = gameplayFacts(scene)
            val owned = facts.map { it.copy(id = it.id + ":own", memoryScopeId = "own") }
            val foreign = facts.map { it.copy(id = it.id + ":foreign", memoryScopeId = "foreign") }
            val keyOnly =
                facts
                    .filter { "sigil-floor-warning" !in it.id }
                    .map { it.copy(id = it.id + ":key-only", memoryScopeId = "key-only") }
            val all = owned + foreign + keyOnly
            val hash = DeterministicEmbeddingStrategy()
            val legacyStore = InMemoryVectorStore()
            legacyStore.upsertAll(all.map { VectorStoreItem(it, hash.computeFor(it.content)) })
            val legacy = DeterministicRetrievalEngine(legacyStore)
            val initialPss = Debug.getPss()
            val indexStart = SystemClock.elapsedRealtime()
            service.remember(all)
            val indexMillis = SystemClock.elapsedRealtime() - indexStart
            assertEquals(MemoryBackendPhase.SEMANTIC, service.state.value.phase)
            val cases =
                Json
                    .parseToJsonElement(
                        instrumentation.context.assets
                            .open("semantic-gameplay-cases.json")
                            .bufferedReader()
                            .use { it.readText() },
                    ).jsonArray
            val traces = mutableListOf<JsonObject>()

            for (test in cases.filter {
                it.jsonObject
                    .getValue(
                        "split",
                    ).jsonPrimitive.content == "calibration"
            }) {
                traces += evaluateCase(test, scene, service, legacy)
            }
            val threshold = calibrate(traces)
            // Evaluation begins only after calibration has selected the threshold.
            for (test in cases.filter {
                it.jsonObject
                    .getValue(
                        "split",
                    ).jsonPrimitive.content == "evaluation"
            }) {
                traces += evaluateCase(test, scene, service, legacy)
            }
            writeReport(context, embedder, indexMillis, initialPss, threshold, all, traces)
            verifyReopenAndDelete(database, embedder, service, threshold, owned)
        }

    private suspend fun verifyReopenAndDelete(
        database: File,
        embedder: LiteRtTextEmbedder,
        service: SQLiteMemoryService,
        threshold: Float,
        owned: List<MemoryEntry>,
    ) {
        val reopened =
            SQLiteMemoryService(
                SqlConnectionFactory { NativeSqlConnection(database.path) },
                embedder,
                { error("must not reimport") },
                minimumSimilarity = threshold.coerceAtMost(1f),
            )
        assertTrue(
            reopened
                .retrieve(
                    MemoryQuery("Does the brass key unlock the gate?", memoryScopeId = "new-campaign"),
                ).isEmpty(),
        )
        service.delete(owned.first { "brass-key" in it.id }.id)
        assertTrue(
            service.retrieve(MemoryQuery("brass key", memoryScopeId = "own")).none { "brass-key" in it.entry.id },
        )
        service.clear()
        assertTrue(service.retrieve(MemoryQuery("floor runes", memoryScopeId = "own")).isEmpty())
    }

    private suspend fun verifiedAssets(context: android.content.Context): EmbeddingModelAssets {
        val model = File(context.filesDir, "models/" + EmbeddingGemma2.FILENAME)
        assertTrue("Prepare the pinned embedding model before this device test", model.isFile)
        val digest = MessageDigest.getInstance("SHA-256")
        model.inputStream().use { stream ->
            val buffer = ByteArray(65536)
            while (true) {
                val size = stream.read(buffer)
                if (size < 0) break
                digest.update(buffer, 0, size)
            }
        }
        assertEquals(EmbeddingGemma2.SHA256, digest.digest().joinToString("") { "%02x".format(it.toInt() and 255) })
        val assets =
            object : EmbeddingModelAssets {
                override suspend fun verifiedPath(): String = model.path

                override suspend fun download(onProgress: (Float) -> Unit) {
                    error("Device evaluation must never download")
                }
            }
        return assets
    }

    private suspend fun gameplayFacts(
        scene: dev.picon.mobile.ondevice.kataribenano.story.model.Scene,
    ): List<MemoryEntry> {
        val character =
            PlayerCharacter.create(
                name = "Memory QA",
                characterClass = CharacterClass.FIGHTER,
                stats = CharacterStats(10, 10, 10, 10, 10, 10),
            )
        val dice =
            object : DiceEngine by DefaultDiceEngine() {
                override fun resolve(check: DiceCheck): D20CheckResult =
                    D20CheckResult(
                        DieRoll(20, 20),
                        check.modifier,
                        20 + check.modifier,
                        check.difficultyClass,
                        true,
                    )
            }
        val resolver = DefaultActionResolver(dice)
        val extractor = DeterministicMemoryExtractionEngine()
        val facts =
            listOf(
                "Ask the Whispering custodian about the brass key",
                "Ask the Whispering custodian about the floor",
            ).flatMap { text ->
                val target = scene.suggestedTargets.first { it.displayName.contains("custodian", true) }
                val result =
                    resolver.resolve(
                        SceneResolutionRequest(
                            scene,
                            PlayerAction(type = ActionType.TALK, rawInput = text, target = target),
                            character,
                        ),
                    )
                extractor.extract(MemoryExtractionRequest(result, character))
            }.distinctBy { it.id }
        assertEquals(2, facts.count { "authored-fact" in it.tags })
        return facts
    }

    private suspend fun evaluateCase(
        test: JsonElement,
        scene: dev.picon.mobile.ondevice.kataribenano.story.model.Scene,
        service: SQLiteMemoryService,
        legacy: DeterministicRetrievalEngine,
    ): JsonObject {
        val c = test.jsonObject
        val text = c.getValue("text").jsonPrimitive.content
        val target = SceneTargetResolver().resolveTarget(text, ActionType.CUSTOM, scene)
        // Same raw input/target/scene recipe as NarrationOrchestrator.buildMemoryQuery.
        val query =
            MemoryQuery(
                listOfNotNull(text, target?.displayName, scene.title).joinToString(" "),
                memoryScopeId = c.getValue("scope").jsonPrimitive.content,
                semanticText = text,
            )
        val start = SystemClock.elapsedRealtime()
        val actual = service.retrieve(query)
        val elapsed = SystemClock.elapsedRealtime() - start
        val baseline = legacy.retrieve(query)
        assertTrue(actual.all { it.entry.memoryScopeId == query.memoryScopeId })
        return buildJsonObject {
            c.forEach { (key, value) -> put(key, value) }
            put("effective_query", query.text)
            put("semantic_ms", elapsed)
            put("semantic", hits(actual))
            put("legacy", hits(baseline))
        }
    }

    private fun writeReport(
        context: android.content.Context,
        embedder: LiteRtTextEmbedder,
        indexMillis: Long,
        initialPss: Long,
        threshold: Float,
        all: List<MemoryEntry>,
        traces: List<JsonObject>,
    ) {
        val report =
            buildJsonObject {
                put("device", Build.MODEL)
                put("android_api", Build.VERSION.SDK_INT)
                put("runtime", "LiteRT-LM 0.20.0 CPU")
                put("model_sha256", EmbeddingGemma2.SHA256)
                put("profile", embedder.profile.id)
                put("index_ms", indexMillis)
                put("process_pss_before_kib", initialPss)
                put("process_pss_after_kib", Debug.getPss())
                put("calibration_threshold", threshold)
                put("facts", JsonArray(all.map { Json.encodeToJsonElement(MemoryEntry.serializer(), it) }))
                put("traces", JsonArray(traces))
                put(
                    "limits",
                    "Two authored facts; hand-labeled queries; real native embeddings and SQLite, " +
                        "no narrator calls in this test.",
                )
            }
        File(context.filesDir, "semantic-device-evaluation.json").writeText(report.toString())
        println("SEMANTIC_DEVICE_EVALUATION " + report.toString())
    }

    private fun hits(entries: List<RetrievedMemory>): JsonArray =
        JsonArray(
            entries.map {
                buildJsonObject {
                    put("id", it.entry.id)
                    put("score", it.relevanceScore)
                }
            },
        )

    private fun calibrate(traces: List<JsonObject>): Float {
        val candidates =
            (
                listOf(0f, 1f) +
                    traces.flatMap { row ->
                        row.getValue("semantic").jsonArray.map {
                            (
                                it.jsonObject
                                    .getValue("score")
                                    .jsonPrimitive.float + 0.00001f
                            ).coerceAtMost(1f)
                        }
                    }
            ).distinct().sorted()

        fun retained(
            row: JsonObject,
            t: Float,
        ) = row
            .getValue("semantic")
            .jsonArray
            .filter {
                it.jsonObject
                    .getValue("score")
                    .jsonPrimitive.float >= t
            }
        return candidates
            .filter { t ->
                traces.filter { it["expected"] == JsonNull }.all { retained(it, t).isEmpty() }
            }.maxWithOrNull(
                compareBy<Float> { t ->
                    traces.count { row ->
                        val expected = row["expected"]?.jsonPrimitive?.contentOrNull
                        expected != null &&
                            retained(row, t).any {
                                expected in
                                    it.jsonObject
                                        .getValue("id")
                                        .jsonPrimitive.content
                            }
                    }
                }.thenByDescending { it },
            ) ?: 1f
    }
}
