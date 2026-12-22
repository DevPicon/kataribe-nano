package dev.picon.mobile.ondevice.kataribenano

import android.content.Context
import android.content.ContextWrapper
import android.os.Build
import android.os.SystemClock
import androidx.test.platform.app.InstrumentationRegistry
import dev.picon.mobile.ondevice.kataribenano.inference.AndroidLiteRtRuntime
import dev.picon.mobile.ondevice.kataribenano.memory.embedding.EmbeddingGemma2
import dev.picon.mobile.ondevice.kataribenano.memory.engine.RetrievalEngine
import dev.picon.mobile.ondevice.kataribenano.memory.model.MemoryQuery
import dev.picon.mobile.ondevice.kataribenano.memory.model.RetrievedMemory
import dev.picon.mobile.ondevice.kataribenano.memory.semantic.MemoryService
import dev.picon.mobile.ondevice.kataribenano.memory.semantic.createAndroidMemoryService
import dev.picon.mobile.ondevice.kataribenano.memory.store.PlatformVectorStorePersistence
import dev.picon.mobile.ondevice.kataribenano.modelsetup.model.DefaultLocalModels
import dev.picon.mobile.ondevice.kataribenano.modelsetup.model.ModelReadinessState
import dev.picon.mobile.ondevice.kataribenano.narration.engine.AndroidLiteRtLocalNarrator
import dev.picon.mobile.ondevice.kataribenano.narration.engine.NarrationOrchestrator
import dev.picon.mobile.ondevice.kataribenano.settings.AppLanguage
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File

/** Captures raw model outputs; semantic fidelity requires the accompanying manual audit, not this green test. */
class NarrativeFidelityDeviceTest {
    @Test(timeout = 600_000)
    fun captureGroundedNativeNarration() =
        runBlocking {
            assumeTrue(InstrumentationRegistry.getArguments().getString("narrativeFidelityValidation") == "true")
            val instrumentation = InstrumentationRegistry.getInstrumentation()
            val context = instrumentation.targetContext
            val isolated = isolated(context)
            PlatformVectorStorePersistence.init(isolated)
            try {
                val fixture = NarrativeFidelityFixture()
                val memory = createAndroidMemoryService(isolated)
                memory.remember(
                    semanticMemoryGameplayFacts(fixture.vault).map {
                        it.copy(id = it.id + ":fidelity", memoryScopeId = "fidelity")
                    },
                )
                val runtime = AndroidLiteRtRuntime.create(context, DefaultLocalModels.gemma4E2B)
                assertEquals(ModelReadinessState.READY, runtime.prepare())
                val corpus = InstrumentationRegistry.getArguments().getString("fidelityCorpus") ?: "v1"
                require(corpus in setOf("v1", "v2"))
                val cases =
                    Json
                        .parseToJsonElement(
                            instrumentation.context.assets
                                .open("narrative-fidelity-$corpus.json")
                                .bufferedReader()
                                .use { it.readText() },
                        ).jsonArray
                val split = InstrumentationRegistry.getArguments().getString("fidelitySplit", "calibration")
                val traces = mutableListOf<JsonObject>()
                for (entry in cases.filter {
                    it.jsonObject
                        .getValue("split")
                        .jsonPrimitive.content == split
                }) {
                    traces += capture(entry.jsonObject, fixture, memory, runtime)
                    writeReport(context, split, traces)
                }
                assertTrue(traces.isNotEmpty())
            } finally {
                PlatformVectorStorePersistence.init(context)
            }
        }

    private suspend fun capture(
        entry: JsonObject,
        fixture: NarrativeFidelityFixture,
        memory: MemoryService,
        runtime: AndroidLiteRtRuntime,
    ): JsonObject {
        val recipe = entry.getValue("recipe").jsonPrimitive.content
        val (resolution, character) = fixture.turn(recipe, entry.getValue("text").jsonPrimitive.content)
        verifyCheckRecipe(recipe, resolution)
        verifyAuthoredRecipe(recipe, resolution)
        val scoped =
            object : RetrievalEngine {
                override suspend fun retrieve(query: MemoryQuery): List<RetrievedMemory> =
                    memory.retrieve(query.copy(memoryScopeId = if (recipe == "unlearned") "unlearned" else "fidelity"))
            }
        val orchestrator =
            NarrationOrchestrator(
                AndroidLiteRtLocalNarrator(runtime),
                scoped,
                languageProvider = { AppLanguage.fromLanguageTag(entry.getValue("language").jsonPrimitive.content) },
            )
        val start = SystemClock.elapsedRealtime()
        val output = orchestrator.narrate(resolution, character)
        return buildJsonObject {
            entry.forEach { (key, value) -> put(key, value) }
            put("engine_success", resolution.success)
            put("engine_action_type", resolution.action.type.name)
            put("engine_dice_total", resolution.diceResolution?.total)
            put("engine_summary", resolution.mechanicalSummary)
            put("destination", resolution.destinationScene?.id)
            put("grant", resolution.grantedItem?.id)
            put("consume", resolution.consumedItemId)
            put("new_dialogue_fact", resolution.learnedDialogueFact?.statement)
            put("prompt", output.prompt)
            put("raw_narration", checkNotNull(output.diagnostics).rawResponse)
            put("delivered_narration", output.text)
            put("delivery", output.diagnostics!!.delivery.name)
            put("issues", JsonArray(output.diagnostics!!.issues.map { JsonPrimitive(it) }))
            put("selected_references", JsonArray(output.diagnostics!!.selectedReferences.map { JsonPrimitive(it) }))
            put("authored_outcome", resolution.authoredOutcome?.name)
            put("turn_ms", SystemClock.elapsedRealtime() - start)
            put("retrieved_ids", JsonArray(output.retrievedLore.map { JsonPrimitive(it.entry.id) }))
        }.also {
            assertTrue(output.prompt.length <= 6000)
            assertTrue(output.text.isNotBlank() && !output.text.contains("empty response", true))
        }
    }

    private fun verifyAuthoredRecipe(
        recipe: String,
        result: dev.picon.mobile.ondevice.kataribenano.story.model.SceneResolutionResult,
    ) {
        val expected =
            when (recipe) {
                "denied_gate" -> "GATE_MISSING_KEY"
                "opened_gate" -> "GATE_OPEN"
                "archive_read" -> "ARCHIVE_READ"
                "keep_page" -> "KEEP_PAGE"
                "trade_page" -> "TRADE_PAGE"
                "repeat_trade" -> "CHOICE_LOCKED"
                "travel_writ" -> "TRAVEL_WRIT"
                "checkpoint_writ" -> "CLEAR_WRIT"
                else -> return
            }
        assertEquals("Wrong authored fixture: $recipe", expected, result.authoredOutcome?.name)
    }

    private fun verifyCheckRecipe(
        recipe: String,
        result: dev.picon.mobile.ondevice.kataribenano.story.model.SceneResolutionResult,
    ) {
        val expected =
            when (recipe.substringBefore('_')) {
                "attack" -> dev.picon.mobile.ondevice.kataribenano.story.model.ActionType.ATTACK
                "spell" -> dev.picon.mobile.ondevice.kataribenano.story.model.ActionType.CAST_SPELL
                "sneak" -> dev.picon.mobile.ondevice.kataribenano.story.model.ActionType.SNEAK
                else -> return
            }
        assertEquals(expected, result.action.type)
        assertTrue(result.diceResolution != null)
        assertEquals(recipe.endsWith("_success"), result.success)
    }

    private fun writeReport(
        context: Context,
        split: String,
        traces: List<JsonObject>,
    ) {
        File(context.filesDir, "narrative-fidelity-$split.json").writeText(
            buildJsonObject {
                put("device", Build.MODEL)
                put("android_api", Build.VERSION.SDK_INT)
                put("runtime", "LiteRT-LM 0.20.0 CPU")
                put("model_sha256", DefaultLocalModels.gemma4E2B.sha256)
                put("embedding_sha256", EmbeddingGemma2.SHA256)
                put("delivery_contract", "closed-world-plan-v1")
                put("limits", "Raw plan plus delivered narration; requires manual semantic and usefulness audit.")
                put("traces", JsonArray(traces))
            }.toString(),
        )
    }

    private fun isolated(context: Context): Context {
        val directory = File(context.filesDir, "fidelity-" + SystemClock.elapsedRealtime()).apply { mkdirs() }
        val models = File(directory, "models").apply { mkdirs() }
        File(context.filesDir, "models/" + EmbeddingGemma2.FILENAME).copyTo(File(models, EmbeddingGemma2.FILENAME))
        return object : ContextWrapper(context) {
            override fun getFilesDir(): File = directory

            override fun getCacheDir(): File = File(directory, "cache").apply { mkdirs() }
        }
    }
}
