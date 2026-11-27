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

/** Authored facts extracted through the actual deterministic game engine, shared only by native QA tests. */
internal suspend fun semanticMemoryGameplayFacts(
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
