package dev.picon.mobile.ondevice.kataribenano

import android.os.SystemClock
import androidx.test.platform.app.InstrumentationRegistry
import dev.picon.mobile.ondevice.kataribenano.character.model.CharacterClass
import dev.picon.mobile.ondevice.kataribenano.character.model.CharacterStats
import dev.picon.mobile.ondevice.kataribenano.character.model.InventoryItem
import dev.picon.mobile.ondevice.kataribenano.character.model.PlayerCharacter
import dev.picon.mobile.ondevice.kataribenano.dice.engine.DefaultDiceEngine
import dev.picon.mobile.ondevice.kataribenano.game.engine.DefaultActionResolver
import dev.picon.mobile.ondevice.kataribenano.inference.AndroidLiteRtRuntime
import dev.picon.mobile.ondevice.kataribenano.memory.engine.RetrievalEngine
import dev.picon.mobile.ondevice.kataribenano.memory.model.MemoryEntry
import dev.picon.mobile.ondevice.kataribenano.memory.model.MemoryQuery
import dev.picon.mobile.ondevice.kataribenano.memory.model.RetrievedMemory
import dev.picon.mobile.ondevice.kataribenano.modelsetup.model.DefaultLocalModels
import dev.picon.mobile.ondevice.kataribenano.modelsetup.model.ModelReadinessState
import dev.picon.mobile.ondevice.kataribenano.narration.engine.AndroidLiteRtLocalNarrator
import dev.picon.mobile.ondevice.kataribenano.narration.engine.NarrationOrchestrator
import dev.picon.mobile.ondevice.kataribenano.story.engine.SceneTargetResolver
import dev.picon.mobile.ondevice.kataribenano.story.model.ActionType
import dev.picon.mobile.ondevice.kataribenano.story.model.PlayerAction
import dev.picon.mobile.ondevice.kataribenano.story.model.SceneResolutionRequest
import dev.picon.mobile.ondevice.kataribenano.ui.model.StoryUiState
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File

/**
 * Records which references the real model selects when the player mentions items, looks around or arrives.
 * Retrieval is fixed per case, so only the narrator model is needed. Read the report: the assertions
 * cover what the engine guarantees, not whether the model's optional choices are good.
 */
class InventoryNarrationDeviceTest {
    private val vault = StoryUiState.createMock().scene
    private val keyFact = "The Whispering custodian explained that a brass key opens the sealed obsidian gate."
    private val floorFact = "The Whispering custodian warned that the sigil floor's runes flare when touched."
    private val bard =
        PlayerCharacter.create(
            name = "Inventory QA",
            characterClass = CharacterClass.BARD,
            stats = CharacterStats(10, 10, 10, 10, 10, 10),
        )
    private val keyed = bard.copy(inventory = listOf(InventoryItem("brass-key", "Brass key", "Opens the gate.")))

    private class Case(
        val text: String,
        val type: ActionType = ActionType.CUSTOM,
        val hasKey: Boolean = false,
        val lore: List<String> = emptyList(),
    )

    private val cases =
        listOf(
            Case("Could my lute help here?"),
            Case("Is my travel journal useful to the custodian?"),
            Case("I think about my lute."),
            Case("Can my rapier open the obsidian gate?", lore = listOf(keyFact)),
            Case("Can the brass key open the obsidian gate?", hasKey = true, lore = listOf(keyFact)),
            Case("Remember the brass key clue", hasKey = true, lore = listOf(keyFact, floorFact)),
            Case("Would the key be safe near the sigil floor?", hasKey = true, lore = listOf(floorFact)),
            Case("Could my rope help here?"),
            Case("Who built this vault?"),
            Case("What did the custodian say about the brass key?", lore = listOf(keyFact)),
            Case("What am I carrying?", hasKey = true),
            Case("Do I still have the brass key?"),
            Case("Play my lute", ActionType.USE_ITEM),
            Case("Use the thieves' tools", ActionType.USE_ITEM),
            Case("Look around"),
            Case("Look around", ActionType.INSPECT),
            Case("Where am I?", lore = listOf(keyFact)),
            Case("Inspect the obsidian gate", ActionType.INSPECT),
            Case("Use the brass key on the obsidian gate", ActionType.USE_ITEM, hasKey = true),
        )

    @Test(timeout = 900_000)
    fun captureInventoryNarration() =
        runBlocking {
            assumeTrue(InstrumentationRegistry.getArguments().getString("inventoryNarrationValidation") == "true")
            val context = InstrumentationRegistry.getInstrumentation().targetContext
            val runtime = AndroidLiteRtRuntime.create(context, DefaultLocalModels.gemma4E2B)
            assertEquals(ModelReadinessState.READY, runtime.prepare())
            val report = mutableListOf<JsonObject>()
            for (case in cases) {
                report += capture(case, runtime)
                File(context.filesDir, "inventory-narration.json").writeText(JsonArray(report).toString())
            }
        }

    private suspend fun capture(
        case: Case,
        runtime: AndroidLiteRtRuntime,
    ): JsonObject {
        val character = if (case.hasKey) keyed else bard
        val target = SceneTargetResolver().resolveTarget(case.text, case.type, vault)
        val resolution =
            DefaultActionResolver(DefaultDiceEngine())
                .resolve(SceneResolutionRequest(vault, PlayerAction(case.type, case.text, target), character))
        val retrieval =
            object : RetrievalEngine {
                override suspend fun retrieve(query: MemoryQuery) =
                    case.lore.mapIndexed { index, fact ->
                        RetrievedMemory(MemoryEntry(id = "fact-$index", content = fact), 0.9f - index * 0.1f)
                    }
            }
        val start = SystemClock.elapsedRealtime()
        val output =
            NarrationOrchestrator(
                AndroidLiteRtLocalNarrator(runtime),
                retrieval,
            ).narrate(resolution, character)
        val diagnostics = checkNotNull(output.diagnostics)
        if (resolution.mechanicalSummary.startsWith("You ") || case.type == ActionType.USE_ITEM) {
            assertTrue(case.text, output.text.contains(resolution.mechanicalSummary))
        }
        val sceneOffered = output.prompt.contains("\"s0\":")
        if (!sceneOffered) assertFalse(case.text, output.text.contains(vault.description))
        return buildJsonObject {
            put("text", case.text)
            put("type", case.type.name)
            put("lore", JsonArray(case.lore.map { JsonPrimitive(it) }))
            put("item_offered", output.prompt.contains("\"i0\":"))
            put("item_selected", "i0" in diagnostics.selectedReferences)
            put("scene_offered", sceneOffered)
            put("scene_selected", "s0" in diagnostics.selectedReferences)
            put("selected", JsonArray(diagnostics.selectedReferences.map { JsonPrimitive(it) }))
            put("delivery", diagnostics.delivery.name)
            put("issues", JsonArray(diagnostics.issues.map { JsonPrimitive(it) }))
            put("raw", diagnostics.rawResponse)
            put("delivered", output.text)
            put("prompt_chars", output.prompt.length)
            put("turn_ms", SystemClock.elapsedRealtime() - start)
        }
    }
}
