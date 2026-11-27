package dev.picon.mobile.ondevice.kataribenano

import android.content.Context
import android.content.ContextWrapper
import android.os.Build
import android.os.Debug
import android.os.SystemClock
import androidx.test.platform.app.InstrumentationRegistry
import dev.picon.mobile.ondevice.kataribenano.inference.AndroidLiteRtRuntime
import dev.picon.mobile.ondevice.kataribenano.memory.embedding.EmbeddingGemma2
import dev.picon.mobile.ondevice.kataribenano.memory.engine.RetrievalEngine
import dev.picon.mobile.ondevice.kataribenano.memory.model.MemoryQuery
import dev.picon.mobile.ondevice.kataribenano.memory.model.RetrievedMemory
import dev.picon.mobile.ondevice.kataribenano.memory.semantic.MemoryBackendPhase
import dev.picon.mobile.ondevice.kataribenano.memory.semantic.MemoryService
import dev.picon.mobile.ondevice.kataribenano.memory.semantic.createAndroidMemoryService
import dev.picon.mobile.ondevice.kataribenano.memory.store.PlatformVectorStorePersistence
import dev.picon.mobile.ondevice.kataribenano.modelsetup.model.DefaultLocalModels
import dev.picon.mobile.ondevice.kataribenano.modelsetup.model.ModelReadinessState
import dev.picon.mobile.ondevice.kataribenano.narration.engine.AndroidLiteRtLocalNarrator
import dev.picon.mobile.ondevice.kataribenano.narration.engine.NarrationOrchestrator
import dev.picon.mobile.ondevice.kataribenano.narration.model.NarrationOutput
import dev.picon.mobile.ondevice.kataribenano.story.model.ActionType
import dev.picon.mobile.ondevice.kataribenano.story.model.PlayerAction
import dev.picon.mobile.ondevice.kataribenano.story.model.SceneResolutionResult
import dev.picon.mobile.ondevice.kataribenano.ui.model.StoryUiState
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File

/** Real-model coexistence smoke; no Activity, downloader, cloud client or mock narrator. */
class SemanticMemoryCoexistenceTest {
    @Test(timeout = 180_000)
    fun semanticRecallWithLoadedGemma() =
        runBlocking {
            assumeTrue(InstrumentationRegistry.getArguments().getString("semanticMemoryValidation") == "true")
            val context = InstrumentationRegistry.getInstrumentation().targetContext
            val isolated = isolatedContext(context)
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
        val scene = StoryUiState.createMock().scene
        val memory = createAndroidMemoryService(isolated)
        memory.remember(
            semanticMemoryGameplayFacts(scene).map {
                it.copy(id = it.id + ":coexistence", memoryScopeId = "coexistence")
            },
        )
        assertEquals(MemoryBackendPhase.SEMANTIC, memory.state.value.phase)
        val runtime = AndroidLiteRtRuntime.create(context, DefaultLocalModels.gemma4E2B)
        val loadStart = SystemClock.elapsedRealtime()
        assertEquals(ModelReadinessState.READY, runtime.prepare())
        val loadMillis = SystemClock.elapsedRealtime() - loadStart
        val orchestrator = NarrationOrchestrator(AndroidLiteRtLocalNarrator(runtime), scoped(memory))
        val traces =
            listOf(
                "Can a brass key open the sealed obsidian gate?" to "brass-key",
                "¿Qué ocurre al tocar las runas del suelo?" to "sigil-floor-warning",
            ).map { (question, expected) ->
                val start = SystemClock.elapsedRealtime()
                val output =
                    orchestrator.narrate(
                        SceneResolutionResult(
                            scene = scene,
                            action = PlayerAction(ActionType.CUSTOM, question),
                            success = true,
                            mechanicalSummary =
                                "The player recalls a previously learned fact. " +
                                    "No new item or outcome is granted.",
                        ),
                    )
                assertTrue(output.retrievedLore.any { expected in it.entry.id })
                assertTrue(output.retrievedLore.all { it.entry.memoryScopeId == "coexistence" })
                assertTrue(output.text.isNotBlank())
                assertTrue(!output.text.contains("empty response", ignoreCase = true))
                assertTrue(output.retrievedLore.all { it.entry.content in output.prompt })
                trace(question, output, SystemClock.elapsedRealtime() - start)
            }
        assertTrue(memory.retrieve(MemoryQuery("brass key", memoryScopeId = "foreign")).isEmpty())
        val reopened = createAndroidMemoryService(isolated)
        assertTrue(
            reopened
                .retrieve(
                    MemoryQuery(
                        "Does the brass key unlock the gate?",
                        memoryScopeId = "coexistence",
                    ),
                ).any { "brass-key" in it.entry.id },
        )
        writeReport(context, loadMillis, traces)
    }

    private fun writeReport(
        context: Context,
        loadMillis: Long,
        traces: List<kotlinx.serialization.json.JsonObject>,
    ) {
        File(context.filesDir, "semantic-coexistence.json").writeText(
            buildJsonObject {
                put("device", Build.MODEL)
                put("android_api", Build.VERSION.SDK_INT)
                put("runtime", "LiteRT-LM 0.20.0 CPU")
                put("narrator_sha256", DefaultLocalModels.gemma4E2B.sha256)
                put("embedding_sha256", EmbeddingGemma2.SHA256)
                put("narrator_load_ms", loadMillis)
                put("process_pss_after_kib", Debug.getPss())
                put(
                    "airplane_mode",
                    android.provider.Settings.Global
                        .getInt(context.contentResolver, "airplane_mode_on", 0),
                )
                put("turns", JsonArray(traces))
            }.toString(),
        )
    }

    private fun scoped(memory: MemoryService) =
        object : RetrievalEngine {
            override suspend fun retrieve(query: MemoryQuery): List<RetrievedMemory> =
                memory.retrieve(query.copy(memoryScopeId = "coexistence"))
        }

    private fun trace(
        question: String,
        output: NarrationOutput,
        elapsed: Long,
    ) = buildJsonObject {
        put("question", question)
        put("turn_ms", elapsed)
        put("narration", output.text)
        put("prompt", output.prompt)
        put(
            "retrieved_ids",
            JsonArray(
                output.retrievedLore.map {
                    kotlinx.serialization.json.JsonPrimitive(it.entry.id)
                },
            ),
        )
    }

    private fun isolatedContext(context: Context): Context {
        val directory = File(context.filesDir, "coexistence-" + SystemClock.elapsedRealtime()).apply { mkdirs() }
        val models = File(directory, "models").apply { mkdirs() }
        val source = File(context.filesDir, "models/" + EmbeddingGemma2.FILENAME)
        assertTrue("Stage the pinned embedding model in the QA sandbox first", source.isFile)
        source.copyTo(File(models, source.name))
        return object : ContextWrapper(context) {
            override fun getFilesDir(): File = directory

            override fun getCacheDir(): File = File(directory, "cache").apply { mkdirs() }
        }
    }
}
