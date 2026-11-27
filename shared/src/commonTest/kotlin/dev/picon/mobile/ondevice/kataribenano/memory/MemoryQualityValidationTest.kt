package dev.picon.mobile.ondevice.kataribenano.memory

import dev.picon.mobile.ondevice.kataribenano.character.model.CharacterClass
import dev.picon.mobile.ondevice.kataribenano.character.model.CharacterStats
import dev.picon.mobile.ondevice.kataribenano.character.model.PlayerCharacter
import dev.picon.mobile.ondevice.kataribenano.memory.engine.DeterministicMemoryExtractionEngine
import dev.picon.mobile.ondevice.kataribenano.memory.engine.DeterministicRetrievalEngine
import dev.picon.mobile.ondevice.kataribenano.memory.engine.FakeEmbeddingStrategy
import dev.picon.mobile.ondevice.kataribenano.memory.model.MemoryCategory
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
 * Memory quality validation scenarios (Task 033).
 *
 * Validates what memories are generated, whether they are useful, whether retrieval
 * returns relevant lore, and whether keyword retrieval is sufficient for MVP testing.
 *
 * Does NOT test real embeddings, semantic search, or cosine similarity.
 * All retrieval is keyword-based — entity names must appear verbatim in both
 * stored memory content and query text for a match to occur.
 *
 * Each @Test gets a fresh class instance (JUnit default), so the InMemoryVectorStore
 * is clean at the start of every test.
 */
class MemoryQualityValidationTest {

    private val extractionEngine = DeterministicMemoryExtractionEngine()
    private val vectorStore = InMemoryVectorStore()
    private val retrievalEngine = DeterministicRetrievalEngine(store = vectorStore)
    private val orchestrator = NarrationOrchestrator(
        narrator = FakeLocalNarrator(),
        retrievalEngine = retrievalEngine,
    )

    // --- Scenario A: NPC Continuity ---

    @Test
    fun scenarioA_npcMemoryFromTurn1IsRetrievableOnTurn2() {
        // Turn 1: talk to the commander → store NPC memory.
        storeMemoriesFor(talkResolution("Commander Vael"))

        // Turn 2: follow-up query naming the same NPC → retrieve prior memory.
        val results = runSuspend {
            retrievalEngine.retrieve(MemoryQuery(text = "Commander Vael Iron Keep"))
        }

        assertFalse(results.isEmpty(), "NPC memory from turn 1 must be retrievable on turn 2 follow-up.")
        assertContains(results.first().entry.content, "Commander Vael")
    }

    @Test
    fun scenarioA_npcMemoryAppearsAsRetrievedLoreInPrompt() {
        storeMemoriesFor(talkResolution("Commander Vael"))

        val output = runSuspend {
            orchestrator.narrate(
                resolution = talkResolution("Commander Vael", rawInput = "Ask Commander Vael about the siege plans."),
                character = testCharacter(),
            )
        }

        assertContains(
            output.prompt, "Commander Vael",
            message = "Stored NPC memory must appear verbatim in the assembled prompt.",
        )
        assertContains(
            output.prompt, "Retrieved Lore",
            message = "Prompt must include a Retrieved Lore section when lore is available.",
        )
    }

    // --- Scenario B: Object Discovery ---

    @Test
    fun scenarioB_inspectedPlaceStoredAndRetrievableOnFollowUp() {
        // Turn 1: inspect a named place → store WORLD_LORE memory.
        storeMemoriesFor(inspectResolution("Collapsed Bridge", targetType = ActionTargetType.PLACE))

        val results = runSuspend {
            retrievalEngine.retrieve(MemoryQuery(text = "Collapsed Bridge Iron Keep"))
        }

        assertFalse(results.isEmpty(), "Inspected place memory must be retrievable on follow-up.")
        assertContains(results.first().entry.content, "Collapsed Bridge")
        assertEquals(
            MemoryCategory.WORLD_LORE, results.first().entry.category,
            "Inspected place must produce a WORLD_LORE memory entry.",
        )
    }

    @Test
    fun scenarioB_inspectedObjectStoredAndRetrievable() {
        storeMemoriesFor(inspectResolution("Ancient Seal", targetType = ActionTargetType.OBJECT))

        val results = runSuspend {
            retrievalEngine.retrieve(MemoryQuery(text = "Ancient Seal Iron Keep"))
        }

        assertFalse(results.isEmpty(), "Inspected object memory must be retrievable.")
        assertContains(results.first().entry.content, "Ancient Seal")
        assertEquals(MemoryCategory.WORLD_LORE, results.first().entry.category)
    }

    @Test
    fun scenarioB_inspectFailureProducesNoRetrievableMemory() {
        // A failed inspect must not produce any stored entry.
        storeMemoriesFor(
            inspectResolution("Collapsed Bridge", targetType = ActionTargetType.PLACE, success = false),
        )

        val results = runSuspend {
            retrievalEngine.retrieve(MemoryQuery(text = "Collapsed Bridge Iron Keep"))
        }

        assertTrue(results.isEmpty(), "Failed inspect must not produce any retrievable memory.")
    }

    // --- Scenario C: Combat Continuity ---

    @Test
    fun scenarioC_successfulAttackStoredAndRetrievable() {
        storeMemoriesFor(attackResolution("Armored Skeleton", success = true))

        val results = runSuspend {
            retrievalEngine.retrieve(MemoryQuery(text = "Armored Skeleton Iron Keep combat"))
        }

        assertFalse(results.isEmpty(), "Successful attack memory must be retrievable.")
        assertContains(results.first().entry.content, "Attack check succeeded")
        assertContains(results.first().entry.content, "Armored Skeleton")
    }

    @Test
    fun scenarioC_failedAttackAlsoStoredAndRetrievable() {
        // Both success and failure are stored for ATTACK — combat events carry narrative weight.
        storeMemoriesFor(attackResolution("Armored Skeleton", success = false))

        val results = runSuspend {
            retrievalEngine.retrieve(MemoryQuery(text = "Armored Skeleton Iron Keep"))
        }

        assertFalse(results.isEmpty(), "Failed attack memory must also be retrievable.")
        assertContains(results.first().entry.content, "Attack check failed")
    }

    @Test
    fun scenarioC_combatVictoryAppearsInSubsequentPrompt() {
        storeMemoriesFor(attackResolution("Armored Skeleton", success = true))

        val output = runSuspend {
            orchestrator.narrate(
                resolution = attackResolution("Armored Skeleton", success = true),
                character = testCharacter(),
            )
        }

        assertContains(
            output.prompt, "Armored Skeleton",
            message = "Combat memory must surface in the prompt on a subsequent turn.",
        )
    }

    // --- Scenario D: Noise Rejection ---

    @Test
    fun scenarioD_repeatedSneakActionsDoNotAccumulateMemory() {
        repeat(5) { storeMemoriesFor(sneakResolution()) }

        // No entry in the store — any search returns empty.
        val results = runSuspend { vectorStore.search(MemoryQuery(text = "Iron Keep stealth sneak")) }
        assertTrue(results.isEmpty(), "Repeated SNEAK actions must not accumulate memory entries.")
    }

    @Test
    fun scenarioD_sneakWithNamedTargetStillProducesNoMemory() {
        // SNEAK never stores memory even when a named target is resolved.
        val sneakWithTarget = SceneResolutionResult(
            scene = scene(),
            action = PlayerAction.create(
                type = ActionType.SNEAK,
                rawInput = "Slip past Commander Vael unnoticed.",
                target = npcTarget("Commander Vael"),
            ),
            success = true,
        )
        storeMemoriesFor(sneakWithTarget)

        val results = runSuspend { vectorStore.search(MemoryQuery(text = "Commander Vael")) }
        assertTrue(results.isEmpty(), "SNEAK with a named target must not store any memory.")
    }

    @Test
    fun scenarioD_repeatedTargetlessActionsDoNotAccumulateMemory() {
        repeat(5) { storeMemoriesFor(customResolution()) }

        val results = runSuspend { vectorStore.search(MemoryQuery(text = "custom action Iron Keep")) }
        assertTrue(results.isEmpty(), "Repeated targetless CUSTOM actions must not accumulate memory entries.")
    }

    // --- Scenario E: Entry Update vs. Duplicate ---

    @Test
    fun scenarioE_repeatedNpcInteractionUpdatesNotDuplicates() {
        // Same entity name → same entry ID → upsert replaces the existing entry.
        storeMemoriesFor(talkResolution("Commander Vael", rawInput = "Ask about the northern wall."))
        storeMemoriesFor(talkResolution("Commander Vael", rawInput = "Ask about the gate reinforcements."))
        storeMemoriesFor(talkResolution("Commander Vael", rawInput = "Ask about the supply status."))

        val results = runSuspend {
            retrievalEngine.retrieve(MemoryQuery(text = "Commander Vael Iron Keep"))
        }

        assertEquals(
            1, results.size,
            "Repeated interaction with the same NPC must not create duplicate memory entries.",
        )
    }

    @Test
    fun scenarioE_distinctNpcsStoredAsDistinctEntries() {
        storeMemoriesFor(talkResolution("Commander Vael"))
        storeMemoriesFor(talkResolution("Ancient Archivist"))

        val vaelResults = runSuspend { retrievalEngine.retrieve(MemoryQuery(text = "Commander Vael")) }
        val archivistResults = runSuspend { retrievalEngine.retrieve(MemoryQuery(text = "Ancient Archivist")) }

        assertFalse(vaelResults.isEmpty(), "Commander Vael must have an independently retrievable memory entry.")
        assertFalse(archivistResults.isEmpty(), "Ancient Archivist must have an independently retrievable memory entry.")
        assertTrue(
            vaelResults.first().entry.id != archivistResults.first().entry.id,
            "Distinct NPCs must have distinct memory entry IDs.",
        )
    }

    // --- Scenario F: Irrelevant Retrieval Rejection ---

    @Test
    fun scenarioF_unrelatedEntityDoesNotSurfaceOnUnrelatedQuery() {
        // Store memory for an object (Ancient Seal).
        storeMemoriesFor(inspectResolution("Ancient Seal", targetType = ActionTargetType.OBJECT))

        // Query about a completely unrelated NPC — no match should occur.
        val results = runSuspend {
            retrievalEngine.retrieve(MemoryQuery(text = "Commander Vael dialogue npc"))
        }

        assertTrue(
            results.isEmpty(),
            "Memory for 'Ancient Seal' must not surface when querying about 'Commander Vael'.",
        )
    }

    @Test
    fun scenarioF_promptDoesNotInjectUnrelatedLore() {
        // Use a different scene for the stored combat memory. "Armored Skeleton in Iron Keep"
        // shares "iron" and "keep" tokens with the Commander Vael query (which also appends
        // the Iron Keep scene title), producing a spurious keyword match. A distinct scene
        // has zero token overlap with the Commander Vael query.
        val skeletonResolution = SceneResolutionResult(
            scene = Scene.create(
                id = "dungeon-depths",
                title = "Dungeon Depths",
                description = "Dark tunnels beneath the keep.",
            ),
            action = PlayerAction.create(
                type = ActionType.ATTACK,
                rawInput = "Attack Armored Skeleton.",
                target = creatureTarget("Armored Skeleton"),
            ),
            success = true,
        )
        storeMemoriesFor(skeletonResolution)

        val output = runSuspend {
            orchestrator.narrate(
                resolution = talkResolution("Commander Vael"),
                character = testCharacter(),
            )
        }

        val prompt = output.prompt
        assertFalse(
            prompt.contains("Armored Skeleton"),
            "Unrelated combat memory must not appear in a TALK prompt about a different entity.",
        )
        assertFalse(
            prompt.contains("Retrieved Lore"),
            "No retrieved lore section should appear when no relevant memory exists for the current action.",
        )
    }

    // --- Memory Content Quality ---

    @Test
    fun contentIsConciseForAllExtractableActionTypes() {
        val resolutions = listOf(
            talkResolution("Commander Vael"),
            attackResolution("Armored Skeleton", success = true),
            attackResolution("Armored Skeleton", success = false),
            inspectResolution("Collapsed Bridge", targetType = ActionTargetType.PLACE),
            inspectResolution("Ancient Seal", targetType = ActionTargetType.OBJECT),
        )

        resolutions.forEach { resolution ->
            val entries = extractionEngine.extract(
                MemoryExtractionRequest(resolution = resolution, character = testCharacter()),
            )
            entries.forEach { entry ->
                assertTrue(
                    entry.content.length <= 200,
                    "Memory content must be concise (≤200 chars): '${entry.content}' (${entry.content.length} chars).",
                )
            }
        }
    }

    @Test
    fun contentDoesNotContainDiceNotation() {
        val resolutions = listOf(
            talkResolution("Commander Vael"),
            attackResolution("Armored Skeleton", success = true),
        )
        val dicePatterns = listOf("d20", "d6", "d8", "d12", "vs DC", "rolled", "modifier", "DC ")

        resolutions.forEach { resolution ->
            val entries = extractionEngine.extract(
                MemoryExtractionRequest(resolution = resolution, character = testCharacter()),
            )
            entries.forEach { entry ->
                dicePatterns.forEach { pattern ->
                    assertFalse(
                        entry.content.contains(pattern, ignoreCase = true),
                        "Memory content must not contain dice notation '$pattern': '${entry.content}'.",
                    )
                }
            }
        }
    }

    @Test
    fun contentDoesNotContainNarrationOrTranscriptMarkers() {
        val entries = extractionEngine.extract(
            MemoryExtractionRequest(resolution = talkResolution("Commander Vael"), character = testCharacter()),
        )
        val forbiddenMarkers = listOf("Player:", "Narrator:", "System:", "AI:", "The narrator said")

        entries.forEach { entry ->
            forbiddenMarkers.forEach { marker ->
                assertFalse(
                    entry.content.contains(marker, ignoreCase = true),
                    "Memory content must not contain transcript/narration preamble '$marker': '${entry.content}'.",
                )
            }
        }
    }

    @Test
    fun contentDoesNotEchoFullPlayerInput() {
        // The player's raw input may be long and narrative. Memory should be a derived fact, not the transcript.
        val longInput = "Ask Commander Vael in great detail about the supply lines, the northern wall condition, " +
            "and whether the reinforcements from the eastern garrison have arrived yet."
        val resolution = talkResolution("Commander Vael", rawInput = longInput)
        val entries = extractionEngine.extract(
            MemoryExtractionRequest(resolution = resolution, character = testCharacter()),
        )

        entries.forEach { entry ->
            assertFalse(
                entry.content == longInput,
                "Memory content must not be a verbatim echo of the player's raw input.",
            )
            assertTrue(
                entry.content.length < longInput.length,
                "Memory content must be shorter than the raw input (concise fact, not transcript).",
            )
        }
    }

    @Test
    fun sourceSceneIdMatchesResolutionSceneId() {
        val resolutions = listOf(
            talkResolution("Commander Vael"),
            attackResolution("Armored Skeleton", success = true),
            inspectResolution("Collapsed Bridge", targetType = ActionTargetType.PLACE),
        )

        resolutions.forEach { resolution ->
            val entries = extractionEngine.extract(
                MemoryExtractionRequest(resolution = resolution, character = testCharacter()),
            )
            entries.forEach { entry ->
                assertEquals(
                    "iron-keep", entry.sourceSceneId,
                    "Memory entry sourceSceneId must match the scene ID from the resolution.",
                )
            }
        }
    }

    @Test
    fun importanceIsAlwaysInValidRange() {
        val resolutions = listOf(
            talkResolution("Commander Vael"),
            attackResolution("Armored Skeleton", success = true),
            attackResolution("Armored Skeleton", success = false),
            inspectResolution("Collapsed Bridge", targetType = ActionTargetType.PLACE),
            inspectResolution("Ancient Seal", targetType = ActionTargetType.OBJECT),
        )

        resolutions.forEach { resolution ->
            val entries = extractionEngine.extract(
                MemoryExtractionRequest(resolution = resolution, character = testCharacter()),
            )
            entries.forEach { entry ->
                assertTrue(
                    entry.importance in 0.0f..1.0f,
                    "Memory importance must be in [0.0, 1.0], was ${entry.importance}.",
                )
            }
        }
    }

    @Test
    fun categoryIsNpcForTalkAction() {
        val entries = extractionEngine.extract(
            MemoryExtractionRequest(resolution = talkResolution("Commander Vael"), character = testCharacter()),
        )
        assertEquals(MemoryCategory.NPC, entries.first().category, "TALK memory must use category NPC.")
    }

    @Test
    fun categoryIsEventForAttackAction() {
        val entries = extractionEngine.extract(
            MemoryExtractionRequest(
                resolution = attackResolution("Armored Skeleton", success = true),
                character = testCharacter(),
            ),
        )
        assertEquals(MemoryCategory.EVENT, entries.first().category, "ATTACK memory must use category EVENT.")
    }

    @Test
    fun categoryIsWorldLoreForInspectPlace() {
        val entries = extractionEngine.extract(
            MemoryExtractionRequest(
                resolution = inspectResolution("Collapsed Bridge", targetType = ActionTargetType.PLACE),
                character = testCharacter(),
            ),
        )
        assertEquals(
            MemoryCategory.WORLD_LORE, entries.first().category,
            "INSPECT place memory must use category WORLD_LORE.",
        )
    }

    @Test
    fun tagsContainNpcAndDialogueForTalkMemory() {
        val entries = extractionEngine.extract(
            MemoryExtractionRequest(resolution = talkResolution("Commander Vael"), character = testCharacter()),
        )
        assertContains(entries.first().tags, "npc", message = "TALK memory must be tagged 'npc'.")
        assertContains(entries.first().tags, "dialogue", message = "TALK memory must be tagged 'dialogue'.")
    }

    @Test
    fun tagsContainCombatForAttackMemory() {
        val entries = extractionEngine.extract(
            MemoryExtractionRequest(
                resolution = attackResolution("Armored Skeleton", success = true),
                character = testCharacter(),
            ),
        )
        assertContains(entries.first().tags, "combat", message = "ATTACK memory must be tagged 'combat'.")
    }

    @Test
    fun tagsContainLocationAndDiscoveryForInspectPlaceMemory() {
        val entries = extractionEngine.extract(
            MemoryExtractionRequest(
                resolution = inspectResolution("Collapsed Bridge", targetType = ActionTargetType.PLACE),
                character = testCharacter(),
            ),
        )
        assertContains(
            entries.first().tags, "location",
            message = "Inspected place memory must be tagged 'location'.",
        )
        assertContains(
            entries.first().tags, "discovery",
            message = "Inspected place memory must be tagged 'discovery'.",
        )
    }

    // --- Known Limitations (keyword retrieval) ---

    @Test
    fun knownLimitation_synonymQueryDoesNotMatchVerbatimStoredEntry() {
        // Keyword retrieval requires verbatim entity name overlap.
        // "witch" does not match a stored entry about "Seraphine".
        storeMemoriesFor(talkResolution("Seraphine", sceneId = "ashwood-crossing", sceneTitle = "Ashwood Crossing"))

        val results = runSuspend { retrievalEngine.retrieve(MemoryQuery(text = "the witch")) }
        assertTrue(
            results.isEmpty(),
            "Known limitation: synonym 'witch' does not retrieve a stored entry about 'Seraphine'." +
                " Real embeddings (future task) are required for synonym-aware retrieval.",
        )
    }

    @Test
    fun knownLimitation_verbatimNameDoesRetrieve() {
        // Positive control: verbatim name retrieves correctly (the synonym test above is the limitation).
        storeMemoriesFor(talkResolution("Seraphine", sceneId = "ashwood-crossing", sceneTitle = "Ashwood Crossing"))

        val results = runSuspend { retrievalEngine.retrieve(MemoryQuery(text = "Seraphine Ashwood")) }
        assertFalse(results.isEmpty(), "Verbatim entity name 'Seraphine' must retrieve its stored memory entry.")
    }

    @Test
    fun knownLimitation_caseInsensitiveRetrievalWorks() {
        // Tokenization is case-insensitive, so "commander" matches "Commander Vael".
        storeMemoriesFor(talkResolution("Commander Vael"))

        val results = runSuspend { retrievalEngine.retrieve(MemoryQuery(text = "commander vael")) }
        assertFalse(results.isEmpty(), "Lowercase query must still match a stored entry via case-insensitive tokenization.")
    }

    // --- Helpers ---

    private fun scene(sceneId: String = "iron-keep", sceneTitle: String = "Iron Keep"): Scene =
        Scene.create(
            id = sceneId,
            title = sceneTitle,
            description = "A fortified keep with ancient stonework and guarded corridors.",
        )

    private fun npcTarget(name: String): ActionTarget =
        ActionTarget(
            type = ActionTargetType.NPC,
            id = name.lowercase().replace(' ', '-'),
            displayName = name,
        )

    private fun creatureTarget(name: String): ActionTarget =
        ActionTarget(
            type = ActionTargetType.CREATURE,
            id = name.lowercase().replace(' ', '-'),
            displayName = name,
        )

    private fun talkResolution(
        npcName: String,
        rawInput: String = "Talk to $npcName about the situation.",
        sceneId: String = "iron-keep",
        sceneTitle: String = "Iron Keep",
    ): SceneResolutionResult = SceneResolutionResult(
        scene = scene(sceneId, sceneTitle),
        action = PlayerAction.create(
            type = ActionType.TALK,
            rawInput = rawInput,
            target = npcTarget(npcName),
        ),
        success = true,
    )

    private fun attackResolution(
        creatureName: String,
        success: Boolean,
        rawInput: String = "Attack $creatureName.",
    ): SceneResolutionResult = SceneResolutionResult(
        scene = scene(),
        action = PlayerAction.create(
            type = ActionType.ATTACK,
            rawInput = rawInput,
            target = creatureTarget(creatureName),
        ),
        success = success,
    )

    private fun inspectResolution(
        targetName: String,
        targetType: ActionTargetType,
        success: Boolean = true,
        rawInput: String = "Inspect $targetName.",
    ): SceneResolutionResult = SceneResolutionResult(
        scene = scene(),
        action = PlayerAction.create(
            type = ActionType.INSPECT,
            rawInput = rawInput,
            target = ActionTarget(
                type = targetType,
                id = targetName.lowercase().replace(' ', '-'),
                displayName = targetName,
            ),
        ),
        success = success,
    )

    private fun sneakResolution(): SceneResolutionResult = SceneResolutionResult(
        scene = scene(),
        action = PlayerAction.create(type = ActionType.SNEAK, rawInput = "Move quietly through the keep."),
        success = true,
    )

    private fun customResolution(): SceneResolutionResult = SceneResolutionResult(
        scene = scene(),
        action = PlayerAction.create(type = ActionType.CUSTOM, rawInput = "Do something unusual."),
        success = true,
    )

    private fun storeMemoriesFor(resolution: SceneResolutionResult) {
        val entries = extractionEngine.extract(
            MemoryExtractionRequest(resolution = resolution, character = testCharacter()),
        )
        runSuspend {
            vectorStore.upsertAll(
                entries.map { VectorStoreItem(it, FakeEmbeddingStrategy.computeFor(it.content)) },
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

    private fun testCharacter(): PlayerCharacter = PlayerCharacter.create(
        name = "Kira",
        characterClass = CharacterClass.ROGUE,
        stats = CharacterStats(
            strength = 10,
            dexterity = 15,
            constitution = 12,
            intelligence = 13,
            wisdom = 11,
            charisma = 9,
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
