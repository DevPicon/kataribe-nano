package dev.picon.mobile.ondevice.kataribenano.memory

import dev.picon.mobile.ondevice.kataribenano.character.model.CharacterClass
import dev.picon.mobile.ondevice.kataribenano.character.model.CharacterStats
import dev.picon.mobile.ondevice.kataribenano.character.model.PlayerCharacter
import dev.picon.mobile.ondevice.kataribenano.memory.engine.DeterministicMemoryExtractionEngine
import dev.picon.mobile.ondevice.kataribenano.memory.engine.DeterministicRetrievalEngine
import dev.picon.mobile.ondevice.kataribenano.memory.engine.FakeEmbeddingStrategy
import dev.picon.mobile.ondevice.kataribenano.memory.model.MemoryExtractionRequest
import dev.picon.mobile.ondevice.kataribenano.memory.model.MemoryQuery
import dev.picon.mobile.ondevice.kataribenano.memory.model.VectorStoreItem
import dev.picon.mobile.ondevice.kataribenano.memory.store.InMemoryVectorStore
import dev.picon.mobile.ondevice.kataribenano.narration.engine.FakeLocalNarrator
import dev.picon.mobile.ondevice.kataribenano.narration.engine.NarrationOrchestrator
import dev.picon.mobile.ondevice.kataribenano.story.model.ActionTarget
import dev.picon.mobile.ondevice.kataribenano.story.model.ActionTargetType
import dev.picon.mobile.ondevice.kataribenano.story.model.ActionType
import dev.picon.mobile.ondevice.kataribenano.story.model.PlayerAction
import dev.picon.mobile.ondevice.kataribenano.story.model.Scene
import dev.picon.mobile.ondevice.kataribenano.story.model.SceneResolutionResult
import kotlin.coroutines.Continuation
import kotlin.coroutines.CoroutineContext
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.coroutines.startCoroutine
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * End-to-end integration tests for the memory pipeline:
 * extraction → storage → retrieval → prompt injection.
 *
 * These tests do NOT use embeddings, ML, or semantic search.
 * Retrieval relies on keyword overlap. Entity names must appear
 * verbatim in both the stored memory and the query.
 */
class MemoryStorageIntegrationTest {

    private val extractionEngine = DeterministicMemoryExtractionEngine()
    private val vectorStore = InMemoryVectorStore()
    private val retrievalEngine = DeterministicRetrievalEngine(store = vectorStore)
    private val narrator = FakeLocalNarrator()
    private val orchestrator = NarrationOrchestrator(
        narrator = narrator,
        retrievalEngine = retrievalEngine,
    )

    @Test
    fun completedTalkTurnStoresNpcMemory() {
        val resolution = talkResolution("Seraphine", "Ashwood Crossing")
        storeMemoriesFor(resolution)

        val results = runSuspend {
            vectorStore.search(MemoryQuery(text = "Seraphine Ashwood"))
        }

        assertEquals(1, results.size)
        assertContains(results.first().entry.content, "Seraphine")
    }

    @Test
    fun laterTurnWithSameEntityRetrievesPriorMemory() {
        // Turn 1: store memory for Seraphine
        val turn1 = talkResolution("Seraphine", "Ashwood Crossing")
        storeMemoriesFor(turn1)

        // Turn 2: query that names Seraphine in the action
        val turn2 = talkResolution("Seraphine", "Ashwood Crossing")
        val results = runSuspend { retrievalEngine.retrieve(queryFor(turn2)) }

        assertFalse(results.isEmpty(), "Stored memory for Seraphine must be retrieved on next turn.")
        assertContains(results.first().entry.content, "Seraphine")
    }

    @Test
    fun retrievedLoreAppearsInAssembledPrompt() {
        // Store NPC memory for Seraphine
        storeMemoriesFor(talkResolution("Seraphine", "Ashwood Crossing"))

        // Narrate a turn that names Seraphine — retrieval should surface the stored lore
        val resolution = talkResolution("Seraphine", "Ashwood Crossing")
        val output = runSuspend {
            orchestrator.narrate(
                resolution = resolution,
                character = testCharacter(),
                recap = "The village has grown quiet since last night.",
            )
        }

        assertContains(output.prompt, "Seraphine", ignoreCase = false,
            message = "Stored memory for Seraphine must surface in the prompt.")
        assertContains(output.prompt, "Retrieved Lore",
            message = "Prompt must include a Retrieved Lore section when lore is available.")
    }

    @Test
    fun unrelatedMemoryNotInjectedIntoPrompt() {
        // Store a memory about a torch in a tunnel — unrelated to Seraphine
        val torchEntry = extractionEngine.extract(
            MemoryExtractionRequest(
                resolution = useItemResolution("Torch", "Forgotten Tunnel"),
                character = testCharacter(),
            ),
        )
        runSuspend {
            vectorStore.upsertAll(torchEntry.map { VectorStoreItem(it, FakeEmbeddingStrategy.computeFor(it.content)) })
        }

        // Query about Seraphine — torch memory should not appear
        val resolution = talkResolution("Seraphine", "Ashwood Crossing")
        val output = runSuspend {
            orchestrator.narrate(
                resolution = resolution,
                character = testCharacter(),
                recap = "",
            )
        }

        assertFalse(
            output.prompt.contains("Torch") && output.prompt.contains("Retrieved Lore"),
            "Unrelated torch memory must not surface in a Seraphine-related prompt.",
        )
    }

    @Test
    fun upsertSameEntityDoesNotCreateDuplicateLore() {
        // Store the same NPC memory twice (same ID → upsert updates, not inserts)
        val resolution = talkResolution("Seraphine", "Ashwood Crossing")
        storeMemoriesFor(resolution)
        storeMemoriesFor(resolution)

        val results = runSuspend {
            retrievalEngine.retrieve(MemoryQuery(text = "Seraphine Ashwood"))
        }

        val ids = results.map { it.entry.id }
        assertEquals(ids.distinct(), ids, "Duplicate upsert must not produce duplicate entries in retrieval results.")
        assertEquals(1, results.size, "Only one memory entry for Seraphine must exist after two identical turns.")
    }

    @Test
    fun attackMemoryStoredAndRetrievedWhenEntityNamed() {
        storeMemoriesFor(attackResolution("Giant Rat", "The Cellar", success = true))

        val results = runSuspend {
            retrievalEngine.retrieve(MemoryQuery(text = "Giant Rat Cellar combat"))
        }

        assertFalse(results.isEmpty())
        assertContains(results.first().entry.content, "Giant Rat")
        assertContains(results.first().entry.content, "Attack check succeeded")
    }

    @Test
    fun noMemoryStoredForSneakAction() {
        storeMemoriesFor(sneakResolution("Gate Guard", "North Gate"))

        val results = runSuspend {
            retrievalEngine.retrieve(MemoryQuery(text = "Gate Guard North Gate"))
        }

        assertTrue(results.isEmpty(), "SNEAK action must not produce any stored memory.")
    }

    @Test
    fun emptyStoreProducesNoLoreInPrompt() {
        val resolution = talkResolution("Seraphine", "Ashwood Crossing")
        val output = runSuspend {
            orchestrator.narrate(resolution = resolution, character = testCharacter())
        }

        assertFalse(
            output.prompt.contains("Retrieved Lore"),
            "Prompt must not include a Retrieved Lore section when the store is empty.",
        )
    }

    // --- Helpers ---

    private fun storeMemoriesFor(resolution: SceneResolutionResult) {
        val entries = extractionEngine.extract(
            MemoryExtractionRequest(resolution = resolution, character = testCharacter()),
        )
        runSuspend {
            vectorStore.upsertAll(
                entries.map { VectorStoreItem(it, FakeEmbeddingStrategy.computeFor(it.content)) }
            )
        }
    }

    private fun queryFor(resolution: SceneResolutionResult): MemoryQuery {
        val text = buildString {
            append(resolution.action.rawInput)
            resolution.action.target?.let { append(" "); append(it.displayName) }
            resolution.scene?.title?.let { append(" "); append(it) }
        }.trim()
        return MemoryQuery(text = text.ifBlank { "" }, maxResults = 5)
    }

    private fun talkResolution(npcName: String, sceneTitle: String): SceneResolutionResult =
        SceneResolutionResult(
            scene = Scene.create(
                id = sceneTitle.lowercase().replace(' ', '-'),
                title = sceneTitle,
                description = "A quiet location.",
            ),
            action = PlayerAction.create(
                type = ActionType.TALK,
                rawInput = "Talk to $npcName about the situation.",
                target = ActionTarget(
                    type = ActionTargetType.NPC,
                    id = npcName.lowercase().replace(' ', '-'),
                    displayName = npcName,
                ),
            ),
            success = true,
        )

    private fun attackResolution(targetName: String, sceneTitle: String, success: Boolean): SceneResolutionResult =
        SceneResolutionResult(
            scene = Scene.create(
                id = sceneTitle.lowercase().replace(' ', '-'),
                title = sceneTitle,
                description = "A dangerous location.",
            ),
            action = PlayerAction.create(
                type = ActionType.ATTACK,
                rawInput = "Attack $targetName.",
                target = ActionTarget(
                    type = ActionTargetType.CREATURE,
                    id = targetName.lowercase().replace(' ', '-'),
                    displayName = targetName,
                ),
            ),
            success = success,
        )

    private fun useItemResolution(itemName: String, sceneTitle: String): SceneResolutionResult =
        SceneResolutionResult(
            scene = Scene.create(
                id = sceneTitle.lowercase().replace(' ', '-'),
                title = sceneTitle,
                description = "A dark passage.",
            ),
            action = PlayerAction.create(
                type = ActionType.USE_ITEM,
                rawInput = "Use the $itemName.",
                target = ActionTarget(
                    type = ActionTargetType.OBJECT,
                    id = itemName.lowercase().replace(' ', '-'),
                    displayName = itemName,
                ),
            ),
            success = true,
        )

    private fun sneakResolution(targetName: String, sceneTitle: String): SceneResolutionResult =
        SceneResolutionResult(
            scene = Scene.create(
                id = sceneTitle.lowercase().replace(' ', '-'),
                title = sceneTitle,
                description = "A guarded passage.",
            ),
            action = PlayerAction.create(
                type = ActionType.SNEAK,
                rawInput = "Sneak past $targetName.",
                target = ActionTarget(
                    type = ActionTargetType.NPC,
                    id = targetName.lowercase().replace(' ', '-'),
                    displayName = targetName,
                ),
            ),
            success = true,
        )

    private fun testCharacter(): PlayerCharacter = PlayerCharacter.create(
        name = "Elyn",
        characterClass = CharacterClass.WIZARD,
        stats = CharacterStats(
            strength = 8,
            dexterity = 14,
            constitution = 12,
            intelligence = 16,
            wisdom = 13,
            charisma = 10,
        ),
    )

    private fun <T> runSuspend(block: suspend () -> T): T {
        var outcome: Result<T>? = null
        block.startCoroutine(
            object : Continuation<T> {
                override val context: CoroutineContext = EmptyCoroutineContext
                override fun resumeWith(result: Result<T>) { outcome = result }
            },
        )
        return checkNotNull(outcome).getOrThrow()
    }
}
