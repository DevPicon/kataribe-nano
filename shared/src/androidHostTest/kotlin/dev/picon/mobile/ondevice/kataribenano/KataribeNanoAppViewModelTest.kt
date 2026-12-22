package dev.picon.mobile.ondevice.kataribenano

import dev.picon.mobile.ondevice.kataribenano.app.navigation.AppScreen
import dev.picon.mobile.ondevice.kataribenano.character.model.CharacterClass
import dev.picon.mobile.ondevice.kataribenano.character.model.CharacterStats
import dev.picon.mobile.ondevice.kataribenano.character.model.PlayerCharacter
import dev.picon.mobile.ondevice.kataribenano.dice.engine.DefaultDiceEngine
import dev.picon.mobile.ondevice.kataribenano.dice.engine.RandomProvider
import dev.picon.mobile.ondevice.kataribenano.game.model.GameProgress
import dev.picon.mobile.ondevice.kataribenano.game.model.GameSnapshot
import dev.picon.mobile.ondevice.kataribenano.game.model.RecapEntry
import dev.picon.mobile.ondevice.kataribenano.game.model.RecapState
import dev.picon.mobile.ondevice.kataribenano.memory.engine.DeterministicEmbeddingStrategy
import dev.picon.mobile.ondevice.kataribenano.memory.engine.EmbeddingStrategy
import dev.picon.mobile.ondevice.kataribenano.memory.engine.FakeEmbeddingStrategy
import dev.picon.mobile.ondevice.kataribenano.memory.engine.MemoryExtractionEngine
import dev.picon.mobile.ondevice.kataribenano.memory.engine.VectorStore
import dev.picon.mobile.ondevice.kataribenano.memory.model.EmbeddingVector
import dev.picon.mobile.ondevice.kataribenano.memory.model.MemoryCategory
import dev.picon.mobile.ondevice.kataribenano.memory.model.MemoryEntry
import dev.picon.mobile.ondevice.kataribenano.memory.model.MemoryExtractionRequest
import dev.picon.mobile.ondevice.kataribenano.memory.model.MemoryQuery
import dev.picon.mobile.ondevice.kataribenano.memory.model.RetrievedMemory
import dev.picon.mobile.ondevice.kataribenano.memory.model.VectorStoreItem
import dev.picon.mobile.ondevice.kataribenano.memory.store.FileBackedVectorStore
import dev.picon.mobile.ondevice.kataribenano.memory.store.InMemoryVectorStore
import dev.picon.mobile.ondevice.kataribenano.memory.store.VectorStorePersistence
import dev.picon.mobile.ondevice.kataribenano.narration.engine.FakeLocalNarrator
import dev.picon.mobile.ondevice.kataribenano.narration.engine.LocalNarrator
import dev.picon.mobile.ondevice.kataribenano.narration.model.NarrationInput
import dev.picon.mobile.ondevice.kataribenano.narration.model.NarrationOutput
import dev.picon.mobile.ondevice.kataribenano.persistence.FileBackedGameSnapshotStore
import dev.picon.mobile.ondevice.kataribenano.persistence.GameSnapshotPersistence
import dev.picon.mobile.ondevice.kataribenano.persistence.GameSnapshotStore
import dev.picon.mobile.ondevice.kataribenano.persistence.InMemoryGameSnapshotStore
import dev.picon.mobile.ondevice.kataribenano.story.model.ActionType
import dev.picon.mobile.ondevice.kataribenano.story.model.Scene
import dev.picon.mobile.ondevice.kataribenano.story.model.StoryEntryType
import java.io.File
import kotlin.io.path.createTempDirectory
import kotlin.test.assertContains
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain

@OptIn(ExperimentalCoroutinesApi::class)
class KataribeNanoAppViewModelTest {

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun creatingCharacterSavesSnapshot() = runTest {
        val store = InMemoryGameSnapshotStore()
        val vm = viewModel(store)

        buildCharacter(vm)
        advanceUntilIdle()

        assertTrue(store.hasSnapshot())
        assertEquals("Mira", store.load()?.character?.name)
    }

    @Test
    fun incompleteActionDoesNotSaveSnapshot() = runTest {
        val store = InMemoryGameSnapshotStore()
        val vm = viewModel(store)

        // Submit without a character — triggers validation error, no autosave.
        vm.onPendingActionChange("I try to open the gate.")
        vm.onSubmitAction()
        advanceUntilIdle()

        assertFalse(store.hasSnapshot())
    }

    @Test
    fun completedTurnSavesSnapshotWithUpdatedRecapState() = runTest {
        val store = InMemoryGameSnapshotStore()
        val vm = viewModel(store)

        buildCharacter(vm)
        advanceUntilIdle()

        vm.onQuickActionSelected(ActionType.ATTACK)
        vm.onPendingActionChange("Strike the custodian.")
        vm.onSubmitAction()
        advanceUntilIdle()

        val loaded = store.load()
        assertNotNull(loaded)
        assertEquals(1, loaded.recapState.entries.size)
    }

    @Test
    fun viewModelInitRestoresCharacterFromSnapshot() = runTest {
        val snapshot = GameSnapshot(
            character = testCharacter("Mira"),
            progress = GameProgress(currentSceneId = "bridge"),
        )
        val store = InMemoryGameSnapshotStore(initialSnapshot = snapshot)

        val vm = viewModel(store)
        advanceUntilIdle()

        assertEquals("Mira", vm.characterCreationState.value.createdCharacter?.name)
    }

    @Test
    fun viewModelInitRestoresRecapStateFromSnapshot() = runTest {
        val recapState = RecapState(
            entries = listOf(
                RecapEntry(
                    id = "e1",
                    summary = "Mira found the vault key.",
                    importance = 0.7f,
                    createdAtTurn = 3,
                ),
            ),
            currentSceneId = "vault",
            lastUpdatedTurn = 3,
        )
        val snapshot = GameSnapshot(
            character = testCharacter("Mira"),
            progress = GameProgress(currentSceneId = "vault"),
            recapState = recapState,
        )
        val store = InMemoryGameSnapshotStore(initialSnapshot = snapshot)

        val vm = viewModel(store)
        advanceUntilIdle()

        assertEquals(recapState, vm.storyState.value.recapState)
    }

    @Test
    fun completedTurnWithoutNamedTargetStoresNoMemory() = runTest {
        // Input that names no scene entity → SceneTargetResolver returns null → extraction
        // produces no entries → vector store stays empty. Verifies the zero-entry path
        // completes gracefully without a validation error.
        val store = InMemoryGameSnapshotStore()
        val vectorStore = InMemoryVectorStore()
        val vm = KataribeNanoAppViewModel(
            localNarrator = FakeLocalNarrator(),
            modelManager = null,
            snapshotStore = store,
            vectorStore = vectorStore,
        )

        buildCharacter(vm)
        advanceUntilIdle()

        vm.onQuickActionSelected(ActionType.ATTACK)
        vm.onPendingActionChange("Strike with all my might!")
        vm.onSubmitAction()
        advanceUntilIdle()

        val results = vectorStore.search(MemoryQuery(text = "strike might"))
        assertTrue(results.isEmpty(), "Without a named target, no memory entry is produced.")
        assertNull(vm.storyState.value.validationMessage, "Turn must complete without a validation error.")
    }

    @Test
    fun sneakActionDoesNotStoreMemory() = runTest {
        val store = InMemoryGameSnapshotStore()
        val vectorStore = InMemoryVectorStore()
        val vm = KataribeNanoAppViewModel(
            localNarrator = FakeLocalNarrator(),
            modelManager = null,
            snapshotStore = store,
            vectorStore = vectorStore,
        )

        buildCharacter(vm)
        advanceUntilIdle()

        vm.onQuickActionSelected(ActionType.SNEAK)
        vm.onPendingActionChange("Slip past the custodian unnoticed.")
        vm.onSubmitAction()
        advanceUntilIdle()

        val results = vectorStore.search(MemoryQuery(text = "custodian sneak"))
        assertTrue(results.isEmpty(), "SNEAK action must not store any memory.")
    }

    // --- Target-aware memory generation (Task 031) ---

    @Test
    fun talkTurnWithNamedTargetStoresNpcMemory() = runTest {
        // Verifies the full pipeline: target resolution → extraction → memory stored.
        // Default scene has "Whispering custodian" (NPC) in suggestedTargets.
        // "custodian" token overlaps with "Whispering custodian" → target resolved.
        // DeterministicMemoryExtractionEngine.extractTalk() produces a memory entry.
        val vectorStore = InMemoryVectorStore()
        val vm = KataribeNanoAppViewModel(
            localNarrator = FakeLocalNarrator(),
            modelManager = null,
            snapshotStore = InMemoryGameSnapshotStore(),
            vectorStore = vectorStore,
        )

        buildCharacter(vm)
        advanceUntilIdle()

        vm.onQuickActionSelected(ActionType.TALK)
        vm.onPendingActionChange("Talk to the custodian about the vault.")
        vm.onSubmitAction()
        advanceUntilIdle()

        val results = vectorStore.search(MemoryQuery(text = "custodian"))
        assertFalse(results.isEmpty(), "TALK with resolved NPC target must store a memory entry.")
        assertContains(results.first().entry.content, "custodian", ignoreCase = true)
        assertNull(vm.storyState.value.validationMessage)
    }

    @Test
    fun laterTurnRetrievesLoreFromPreviousMemory() = runTest {
        // Verifies the full RAG pipeline: store memory → retrieve on next turn → prompt includes lore.
        // No fake extraction engines or fake vector stores — full real pipeline.
        val vectorStore = InMemoryVectorStore()
        val vm = KataribeNanoAppViewModel(
            localNarrator = FakeLocalNarrator(),
            modelManager = null,
            snapshotStore = InMemoryGameSnapshotStore(),
            vectorStore = vectorStore,
        )

        buildCharacter(vm)
        advanceUntilIdle()

        // Turn 1: TALK to the custodian — stores NPC memory.
        vm.onQuickActionSelected(ActionType.TALK)
        vm.onPendingActionChange("Talk to the custodian about the vault.")
        vm.onSubmitAction()
        advanceUntilIdle()

        // Turn 2: mention custodian again — retrieval engine should surface prior memory.
        vm.onQuickActionSelected(ActionType.TALK)
        vm.onPendingActionChange("Ask the custodian about the sigils.")
        vm.onSubmitAction()
        advanceUntilIdle()

        assertNull(vm.storyState.value.validationMessage)
        assertContains(
            vm.storyState.value.latestPrompt,
            "Retrieved Lore",
            message = "Prior NPC memory must appear in the prompt as retrieved lore on subsequent turns.",
        )
    }

    @Test
    fun custodianFactsSurviveReopeningAndRankByTopic() =
        runTest {
            val directory = createTempDirectory("kataribe-dialogue-memory").toFile()
            val warning = "The Whispering custodian warned that the sigil floor's runes flare when touched."
            val gateHint = "The Whispering custodian explained that a brass key opens the sealed obsidian gate."
            val factPrefix = "dialogue:vault-antechamber:whispering-custodian:"
            val warningId = "${factPrefix}sigil-floor-warning"
            val gateHintId = "${factPrefix}brass-key"

            fun openGame(d20: Int): KataribeNanoAppViewModel =
                KataribeNanoAppViewModel(
                    localNarrator = FakeLocalNarrator(),
                    modelManager = null,
                    snapshotStore = FileBackedGameSnapshotStore(HostJsonFile(directory.resolve("game.json"))),
                    vectorStore =
                        FileBackedVectorStore(
                            persistence = HostJsonFile(directory.resolve("memory.json")),
                            expectedEmbeddingDimensions = DeterministicEmbeddingStrategy.DIMENSIONS,
                        ),
                    diceEngine =
                        DefaultDiceEngine(
                            object : RandomProvider {
                                override fun nextInt(
                                    fromInclusive: Int,
                                    untilExclusive: Int,
                                ): Int = if (untilExclusive == 21) d20 else fromInclusive
                            },
                        ),
                )

            try {
                val before = openGame(d20 = 1)
                buildCharacter(before)
                before.onQuickActionSelected(ActionType.TALK)
                before.onPendingActionChange("Talk to the whispering custodian.")
                before.onSubmitAction()
                advanceUntilIdle()
                assertFalse(
                    before.storyState.value.latestPrompt
                        .contains(warning),
                )
                assertFalse(directory.resolve("memory.json").readText().contains(warning))

                val conversation = openGame(d20 = 20)
                advanceUntilIdle()
                conversation.onQuickActionSelected(ActionType.TALK)
                conversation.onPendingActionChange("Talk to the whispering custodian.")
                conversation.onSubmitAction()
                advanceUntilIdle()
                assertContains(conversation.storyState.value.latestPrompt, "Learned dialogue fact: $warning")

                conversation.onQuickActionSelected(ActionType.TALK)
                conversation.onPendingActionChange("Ask the whispering custodian about the brass key.")
                conversation.onSubmitAction()
                advanceUntilIdle()
                assertContains(conversation.storyState.value.latestPrompt, "Learned dialogue fact: $gateHint")
                val persisted = directory.resolve("memory.json").readText()
                assertContains(persisted, warningId)
                assertContains(persisted, gateHintId)

                val reopened = openGame(d20 = 20)
                advanceUntilIdle()
                reopened.onQuickActionSelected(ActionType.INSPECT)
                reopened.onPendingActionChange("Catalog the lantern.")
                reopened.onSubmitAction()
                advanceUntilIdle()
                assertTrue(reopened.lastRetrievalDebug.value.none { it.entryId.startsWith(factPrefix) })

                reopened.onQuickActionSelected(ActionType.INSPECT)
                reopened.onPendingActionChange("Check those floor runes for danger.")
                reopened.onSubmitAction()
                advanceUntilIdle()
                assertContains(reopened.storyState.value.latestPrompt, "Retrieved Lore")
                assertContains(reopened.storyState.value.latestPrompt, warning)
                assertFalse(
                    reopened.storyState.value.latestPrompt
                        .contains("Learned dialogue fact: $warning"),
                )
                val floorMatches = reopened.lastRetrievalDebug.value
                val floorFact = floorMatches.first { it.entryId.startsWith(factPrefix) }
                assertEquals(warningId, floorFact.entryId.substringBeforeLast(":"))

                reopened.onQuickActionSelected(ActionType.INSPECT)
                reopened.onPendingActionChange("Could a brass key unlock this door?")
                reopened.onSubmitAction()
                advanceUntilIdle()
                assertContains(reopened.storyState.value.latestPrompt, gateHint)
                val gateMatches = reopened.lastRetrievalDebug.value
                val gateFact = gateMatches.first { it.entryId.startsWith(factPrefix) }
                assertEquals(gateHintId, gateFact.entryId.substringBeforeLast(":"))
            } finally {
                directory.deleteRecursively()
            }
        }

    @Test
    fun newCharacterIsolatesLegacyMemoriesAndRecapAcrossReopen() =
        runTest {
            val directory = createTempDirectory("kataribe-game-scope").toFile()
            val gameFile = directory.resolve("game.json")
            val memoryFile = directory.resolve("memory.json")
            val warning = "The Whispering custodian warned that the sigil floor's runes flare when touched."
            val memoryId = "dialogue:vault-antechamber:whispering-custodian:sigil-floor-warning"
            val oldRecap = "Mira stashed a silver lantern behind the bookshelf."

            fun snapshotStore() = FileBackedGameSnapshotStore(HostJsonFile(gameFile))

            fun vectorStore() =
                FileBackedVectorStore(HostJsonFile(memoryFile), DeterministicEmbeddingStrategy.DIMENSIONS)

            fun openGame(store: GameSnapshotStore = snapshotStore()) =
                KataribeNanoAppViewModel(
                    localNarrator = FakeLocalNarrator(),
                    modelManager = null,
                    snapshotStore = store,
                    vectorStore = vectorStore(),
                    diceEngine = maximumDiceEngine(),
                )

            suspend fun inspectFloor(vm: KataribeNanoAppViewModel) {
                vm.onQuickActionSelected(ActionType.INSPECT)
                vm.onPendingActionChange("Check those floor runes for danger.")
                vm.onSubmitAction()
                advanceUntilIdle()
            }

            try {
                snapshotStore().save(
                    GameSnapshot(
                        character = testCharacter("Mira"),
                        recapState = RecapState(entries = listOf(RecapEntry(id = "old-recap", summary = oldRecap))),
                    ),
                )
                vectorStore().upsert(
                    VectorStoreItem(
                        MemoryEntry(id = memoryId, content = warning, sourceSceneId = "vault-antechamber"),
                        DeterministicEmbeddingStrategy().computeFor(warning),
                    ),
                )
                for (file in listOf(gameFile, memoryFile)) {
                    val encoded = file.readText()
                    val field = ""","memoryScopeId":"""""
                    assertContains(encoded, field)
                    file.writeText(encoded.replace(field, ""))
                }

                val legacy = openGame()
                advanceUntilIdle()
                legacy.navigateTo(AppScreen.STORY_GAMEPLAY)
                inspectFloor(legacy)
                val legacyPrompt = legacy.storyState.value.latestPrompt
                assertContains(legacyPrompt, warning)
                assertContains(legacyPrompt, oldRecap)

                val refusingStore =
                    object : GameSnapshotStore by snapshotStore() {
                        override suspend fun save(snapshot: GameSnapshot) {
                            error("simulated save failure")
                        }
                    }
                val failedReplacement = openGame(refusingStore)
                advanceUntilIdle()
                sealReplacementCharacter(failedReplacement)
                advanceUntilIdle()
                assertEquals("Mira", snapshotStore().load()?.character?.name)
                assertEquals("", snapshotStore().load()?.memoryScopeId)
                assertNull(failedReplacement.characterCreationState.value.createdCharacter)

                sealReplacementCharacter(legacy)
                advanceUntilIdle()
                val replacement = assertNotNull(snapshotStore().load())
                val replacementScope = replacement.memoryScopeId
                assertEquals("Ren", replacement.character?.name)
                assertTrue(replacementScope.isNotBlank())
                assertTrue(replacement.recapState.entries.isEmpty())
                inspectFloor(legacy)
                val replacementPrompt = legacy.storyState.value.latestPrompt
                assertFalse(replacementPrompt.contains(warning))
                assertFalse(replacementPrompt.contains(oldRecap))

                val reopened = openGame()
                advanceUntilIdle()
                inspectFloor(reopened)
                val reopenedPrompt = reopened.storyState.value.latestPrompt
                assertFalse(reopenedPrompt.contains(warning))
                assertFalse(reopenedPrompt.contains(oldRecap))
                reopened.onQuickActionSelected(ActionType.TALK)
                reopened.onPendingActionChange("Ask the whispering custodian about the vault.")
                reopened.onSubmitAction()
                advanceUntilIdle()

                val reopenedAgain = openGame()
                advanceUntilIdle()
                inspectFloor(reopenedAgain)
                assertContains(reopenedAgain.storyState.value.latestPrompt, warning)
                assertTrue(reopenedAgain.lastRetrievalDebug.value.any { it.entryId == "$memoryId:$replacementScope" })
                val all = vectorStore().search(MemoryQuery(text = "floor runes", maxResults = 20))
                assertTrue(all.any { it.entry.id == memoryId && it.entry.memoryScopeId.isEmpty() })
                assertTrue(all.any { it.entry.id == "$memoryId:$replacementScope" })
            } finally {
                directory.deleteRecursively()
            }
        }

    @Test
    fun confirmedClueIsVisibleDespiteNarratorContradictionAndSafeAfterReopen() =
        runTest {
            val directory = createTempDirectory("kataribe-visible-clue").toFile()
            val expected = "The Whispering custodian explained that a brass key opens the sealed obsidian gate."
            val contradicted = "The brass key cannot open the gate."

            fun openGame() = clueFeedbackGame(directory, contradicted)

            try {
                val learned = openGame()
                buildCharacter(learned)
                advanceUntilIdle()
                learned.onQuickActionSelected(ActionType.INSPECT)
                learned.onPendingActionChange("Could a brass key unlock this door?")
                learned.onSubmitAction()
                advanceUntilIdle()
                assertNull(visibleClue(learned))

                learnKey(learned)
                advanceUntilIdle()
                assertEquals("Confirmed clue: $expected", visibleClue(learned))
                assertFalse(lastNarration(learned).contains(contradicted))
                assertContains(lastNarration(learned), expected)
                learnKey(learned)
                advanceUntilIdle()
                assertNull(visibleClue(learned))

                val resumed = openGame()
                advanceUntilIdle()
                resumed.onQuickActionSelected(ActionType.INSPECT)
                resumed.onPendingActionChange("Check the lantern while carrying the brass key.")
                resumed.onSubmitAction()
                advanceUntilIdle()
                assertNull(visibleClue(resumed))

                recallKey(resumed)
                advanceUntilIdle()
                assertEquals("Confirmed clue: $expected", visibleClue(resumed))
                assertFalse(lastNarration(resumed).contains(contradicted))
                recallKey(resumed)
                advanceUntilIdle()
                assertNull(visibleClue(resumed))

                sealReplacementCharacter(resumed)
                advanceUntilIdle()
                recallKey(resumed)
                advanceUntilIdle()
                assertNull(visibleClue(resumed))
                val newGameLog = resumed.storyState.value.storyLog
                assertFalse(newGameLog.any { it.isConfirmedClue })
            } finally {
                directory.deleteRecursively()
            }
        }

    @Test
    fun vaultClueIsRecalledAfterRestoringAnotherSceneInSameCampaign() =
        runTest {
            val directory = createTempDirectory("kataribe-cross-scene-lore").toFile()
            val snapshotStore = FileBackedGameSnapshotStore(HostJsonFile(directory.resolve("game.json")))
            val prose = "The narrator describes the road without recalling the gate."

            try {
                val original = clueFeedbackGame(directory, prose)
                buildCharacter(original)
                learnKey(original)
                advanceUntilIdle()
                val learned = assertNotNull(snapshotStore.load())
                assertEquals("vault-antechamber", learned.currentSceneId)
                assertTrue(learned.memoryScopeId.isNotBlank())

                // Ashwood Crossing is used by MemoryStorageIntegrationTest, not a playable travel route.
                val ashwood =
                    Scene.create(
                        id = "ashwood-crossing",
                        title = "Ashwood Crossing",
                        description = "A quiet location.",
                        availableActions = listOf(ActionType.INSPECT),
                    )
                snapshotStore.save(
                    learned.copy(
                        currentScene = ashwood,
                        progress = learned.progress.copy(currentSceneId = ashwood.id),
                    ),
                )
                seedCrossSceneDistractors(directory, learned.memoryScopeId)

                val resumed = clueFeedbackGame(directory, prose)
                advanceUntilIdle()
                assertEquals(ashwood.id, resumed.storyState.value.scene.id)
                resumed.onQuickActionSelected(ActionType.INSPECT)
                resumed.onPendingActionChange("Recall the floor runes warning.")
                resumed.onSubmitAction()
                advanceUntilIdle()
                assertNull(visibleClue(resumed))

                recallKey(resumed)
                advanceUntilIdle()
                val canon = "The Whispering custodian explained that a brass key opens the sealed obsidian gate."
                assertEquals("Confirmed clue: $canon", visibleClue(resumed))
                assertFalse(lastNarration(resumed).contains(prose))
                val prompt = resumed.storyState.value.latestPrompt
                assertContains(prompt, "Title: Ashwood Crossing")
                assertContains(prompt, canon)
                assertFalse(prompt.contains("FOREIGN_RECORD"))
                val rankedIds = resumed.lastRetrievalDebug.value.map { it.entryId }
                assertTrue(rankedIds.any { it.contains(":brass-key:") })
                assertContains(rankedIds, "ashwood-brass-key-notice:${learned.memoryScopeId}")
                assertFalse(rankedIds.any { it.endsWith(":foreign") })
                assertEquals(learned.memoryScopeId, snapshotStore.load()?.memoryScopeId)
            } finally {
                directory.deleteRecursively()
            }
        }

    private suspend fun seedCrossSceneDistractors(
        directory: File,
        currentScope: String,
    ) {
        val store = FileBackedVectorStore(HostJsonFile(directory.resolve("memory.json")))
        val entries =
            listOf(
                MemoryEntry(
                    id = "ashwood-brass-key-notice:$currentScope",
                    content = "A brass key identification tag hangs at the Ashwood Crossing notice board.",
                    sourceSceneId = "ashwood-crossing",
                    memoryScopeId = currentScope,
                ),
                MemoryEntry(
                    id = "ashwood-brass-key-notice:foreign",
                    content = "FOREIGN_RECORD Could a brass key unlock this door? Ashwood Crossing.",
                    sourceSceneId = "ashwood-crossing",
                    memoryScopeId = "foreign",
                ),
            )
        val embedding = DeterministicEmbeddingStrategy()
        store.upsertAll(entries.map { VectorStoreItem(it, embedding.computeFor(it.content)) })
    }

    @Test
    fun playerCanGetKeyEnterInnerArchiveAndRecallVaultClueAfterReopen() =
        runTest {
            val directory = createTempDirectory("kataribe-playable-vault").toFile()
            val snapshotStore = FileBackedGameSnapshotStore(HostJsonFile(directory.resolve("game.json")))
            val missingKey = "The obsidian gate remains sealed. Ask the Whispering custodian about the brass key."
            val recalled = "The Whispering custodian explained that a brass key opens the sealed obsidian gate."
            val reopen = { clueFeedbackGame(directory, "The narrator only describes the shadows.") }

            try {
                val player = reopen()
                buildCharacter(player)
                useOnVaultGate(player, "brass")
                advanceUntilIdle()
                assertEquals("vault-antechamber", player.storyState.value.scene.id)
                assertEquals(missingKey, anchoredFeedback(player))
                assertFalse(assertNotNull(player.storyState.value.latestResolution).success)
                assertTrue(assertNotNull(snapshotStore.load()).inventoryItemIds.isEmpty())

                learnKey(player)
                advanceUntilIdle()
                val keySave = assertNotNull(snapshotStore.load())
                assertEquals(listOf("brass-key"), keySave.inventoryItemIds)
                assertEquals("Confirmed clue: $recalled", visibleClue(player))
                val afterKey = player.storyState.value.storyLog
                assertTrue(afterKey.any { it.text.startsWith("Item received: Brass key.") })

                val withKey = reopen()
                advanceUntilIdle()
                learnKey(withKey)
                advanceUntilIdle()
                assertEquals(listOf("brass-key"), assertNotNull(snapshotStore.load()).inventoryItemIds)
                useOnVaultGate(withKey, "iron")
                advanceUntilIdle()
                assertEquals("vault-antechamber", withKey.storyState.value.scene.id)
                assertFalse(assertNotNull(withKey.storyState.value.latestResolution).success)

                useOnVaultGate(withKey, "brass")
                advanceUntilIdle()
                assertEquals("inner-archive", withKey.storyState.value.scene.id)
                assertContains(anchoredFeedback(withKey), "You enter the Inner Archive")
                val arrival = assertNotNull(snapshotStore.load())
                assertEquals("inner-archive", arrival.currentSceneId)
                assertEquals("inner-archive", arrival.recapState.currentSceneId)
                assertEquals(keySave.memoryScopeId, arrival.memoryScopeId)
                assertEquals(listOf("brass-key"), arrival.inventoryItemIds)

                val resumed = reopen()
                advanceUntilIdle()
                assertEquals("inner-archive", resumed.storyState.value.scene.id)
                resumed.onQuickActionSelected(ActionType.INSPECT)
                resumed.onPendingActionChange("Inspect the archive ledger.")
                resumed.onSubmitAction()
                advanceUntilIdle()
                val ledger = assertNotNull(resumed.storyState.value.latestResolution)
                assertEquals("archive-ledger", ledger.action.target?.id)
                assertTrue(ledger.success)

                recallKey(resumed)
                advanceUntilIdle()
                assertEquals("Confirmed clue: $recalled", visibleClue(resumed))
                val prompt = resumed.storyState.value.latestPrompt
                assertContains(prompt, "Title: Inner Archive")
                assertContains(prompt, recalled)
                assertEquals("inner-archive", assertNotNull(snapshotStore.load()).currentSceneId)
            } finally {
                directory.deleteRecursively()
            }
        }

    @Test
    fun archiveChoiceKeepsEvidenceAcrossReopen() =
        runTest {
            verifyArchiveChoice(keepCaravanPage, "caravan-evidence", handOverCaravanPage)
        }

    @Test
    fun archiveChoiceTradesOriginalForWritAcrossReopen() =
        runTest {
            verifyArchiveChoice(handOverCaravanPage, "custodian-writ", keepCaravanPage)
        }

    private suspend fun TestScope.verifyArchiveChoice(
        choice: String,
        item: String,
        otherChoice: String,
    ) {
        val directory = createTempDirectory("kataribe-archive-choice").toFile()
        val store = FileBackedGameSnapshotStore(HostJsonFile(directory.resolve("game.json")))
        val reopen = { clueFeedbackGame(directory, "The custodian takes every scrap of paper.") }
        try {
            val player = reopen()
            buildCharacter(player)
            learnKey(player)
            advanceUntilIdle()
            useOnVaultGate(player, "brass")
            advanceUntilIdle()
            archiveAction(player, ActionType.USE_ITEM, choice)
            advanceUntilIdle()
            assertContains(anchoredFeedback(player), "Inspect the Archive ledger")
            assertEquals(listOf("brass-key"), assertNotNull(store.load()).inventoryItemIds)

            archiveAction(player, ActionType.INSPECT, "Inspect the archive ledger.")
            advanceUntilIdle()
            val lead = anchoredFeedback(player)
            assertContains(lead, "North Weighstation")
            assertContains(lead, keepCaravanPage)
            assertContains(lead, handOverCaravanPage)
            val pending = assertNotNull(store.load())
            assertEquals(listOf("brass-key", "caravan-page"), pending.inventoryItemIds)

            val resumed = reopen()
            advanceUntilIdle()
            archiveAction(resumed, ActionType.USE_ITEM, "Maybe give the page away at the Archive ledger.")
            advanceUntilIdle()
            assertEquals(pending.inventoryItemIds, assertNotNull(store.load()).inventoryItemIds)
            archiveAction(resumed, ActionType.USE_ITEM, choice)
            advanceUntilIdle()
            val decided = assertNotNull(store.load())
            assertEquals(listOf("brass-key", item), decided.inventoryItemIds)
            assertEquals(pending.memoryScopeId, decided.memoryScopeId)

            val afterDecision = reopen()
            advanceUntilIdle()
            archiveAction(afterDecision, ActionType.USE_ITEM, otherChoice)
            advanceUntilIdle()
            assertContains(anchoredFeedback(afterDecision), "cannot be changed")
            archiveAction(afterDecision, ActionType.USE_ITEM, choice)
            advanceUntilIdle()
            archiveAction(afterDecision, ActionType.INSPECT, "Inspect the archive ledger.")
            advanceUntilIdle()
            assertEquals(decided.inventoryItemIds, assertNotNull(store.load()).inventoryItemIds)

            sealReplacementCharacter(afterDecision)
            advanceUntilIdle()
            val newCampaign = assertNotNull(store.load())
            assertNotEquals(decided.memoryScopeId, newCampaign.memoryScopeId)
            assertTrue(newCampaign.inventoryItemIds.isEmpty())
        } finally {
            directory.deleteRecursively()
        }
    }

    @Test
    fun evidenceOpensYardPathAndRevealsHiddenFord() =
        runTest {
            verifyWeighstationRoute(
                choice = keepCaravanPage,
                command = showEvidence,
                wrongCommand = presentWrit,
                reward = "ford-directions",
                hint = "hidden ford",
                absentHint = "west-bank ferryman",
            )
        }

    @Test
    fun writOpensTowpathAndSecuresFerryCrossing() =
        runTest {
            verifyWeighstationRoute(
                choice = handOverCaravanPage,
                command = presentWrit,
                wrongCommand = showEvidence,
                reward = "ferry-counterseal",
                hint = "west-bank ferryman",
                absentHint = "hidden ford",
            )
        }

    private suspend fun TestScope.verifyWeighstationRoute(
        choice: String,
        command: String,
        wrongCommand: String,
        reward: String,
        hint: String,
        absentHint: String,
    ) {
        val directory = createTempDirectory("kataribe-weighstation").toFile()
        val store = FileBackedGameSnapshotStore(HostJsonFile(directory.resolve("game.json")))
        val reopen = { clueFeedbackGame(directory, "The narrator offers no route.") }
        try {
            val player = reopen()
            buildCharacter(player)
            learnKey(player)
            advanceUntilIdle()
            useOnVaultGate(player, "brass")
            advanceUntilIdle()
            archiveAction(player, ActionType.INSPECT, "Inspect the archive ledger.")
            advanceUntilIdle()
            archiveAction(player, ActionType.CUSTOM, travelToWeighstation)
            advanceUntilIdle()
            assertContains(anchoredFeedback(player), "Choose what to do with the caravan page")
            assertEquals("inner-archive", player.storyState.value.scene.id)
            archiveAction(player, ActionType.USE_ITEM, command)
            advanceUntilIdle()
            assertEquals("inner-archive", player.storyState.value.scene.id)
            archiveAction(player, ActionType.USE_ITEM, choice)
            advanceUntilIdle()
            assertContains(anchoredFeedback(player), travelToWeighstation)
            val withChoice = reopen()
            advanceUntilIdle()
            archiveAction(withChoice, ActionType.CUSTOM, travelToWeighstation)
            advanceUntilIdle()
            assertContains(anchoredFeedback(withChoice), command)
            val checkpoint = assertNotNull(store.load())
            assertEquals("north-weighstation", checkpoint.currentSceneId)

            val resumed = reopen()
            advanceUntilIdle()
            archiveAction(resumed, ActionType.USE_ITEM, wrongCommand)
            advanceUntilIdle()
            assertContains(anchoredFeedback(resumed), "does not clear the checkpoint")
            assertEquals(checkpoint.inventoryItemIds, assertNotNull(store.load()).inventoryItemIds)
            assertEquals("north-weighstation", resumed.storyState.value.scene.id)

            archiveAction(resumed, ActionType.USE_ITEM, command)
            advanceUntilIdle()
            val ending = assertNotNull(store.load())
            assertEquals("river-fork", ending.currentSceneId)
            assertEquals(checkpoint.memoryScopeId, ending.memoryScopeId)
            assertEquals(checkpoint.inventoryItemIds + reward, ending.inventoryItemIds)
            assertContains(anchoredFeedback(resumed), hint)
            assertFalse(anchoredFeedback(resumed).contains(absentHint))

            val finished = reopen()
            advanceUntilIdle()
            assertEquals("river-fork", finished.storyState.value.scene.id)
            val endingLog = finished.storyState.value.storyLog
            assertTrue(endingLog.any { it.text.contains(hint) })
            archiveAction(finished, ActionType.USE_ITEM, command)
            advanceUntilIdle()
            assertEquals(ending.inventoryItemIds, assertNotNull(store.load()).inventoryItemIds)

            sealReplacementCharacter(finished)
            advanceUntilIdle()
            assertTrue(assertNotNull(store.load()).inventoryItemIds.isEmpty())
            val replacementLog = finished.storyState.value.storyLog
            assertFalse(replacementLog.any { it.text.contains(hint) })
        } finally {
            directory.deleteRecursively()
        }
    }

    private val travelToWeighstation = "Travel to North Weighstation"
    private val showEvidence = "Show the caravan evidence to the weighmaster"
    private val presentWrit = "Present the custodian's writ at the records hatch"

    private fun archiveAction(
        vm: KataribeNanoAppViewModel,
        type: ActionType,
        input: String,
    ) {
        vm.onQuickActionSelected(type)
        vm.onPendingActionChange(input)
        vm.onSubmitAction()
    }

    private val keepCaravanPage = "Keep the caravan page at the Archive ledger"
    private val handOverCaravanPage = "Hand the caravan page to the custodian at the Archive ledger"

    private fun useOnVaultGate(
        vm: KataribeNanoAppViewModel,
        key: String,
    ) {
        vm.onQuickActionSelected(ActionType.USE_ITEM)
        vm.onPendingActionChange("Use the $key key on the obsidian gate.")
        vm.onSubmitAction()
    }

    private fun anchoredFeedback(vm: KataribeNanoAppViewModel): String {
        val state = vm.storyState.value
        return state.storyLog[state.storyAnchorIndex].text
    }

    private fun clueFeedbackGame(
        directory: File,
        narration: String,
    ): KataribeNanoAppViewModel =
        KataribeNanoAppViewModel(
            localNarrator =
                object : LocalNarrator {
                    override suspend fun narrate(input: NarrationInput): NarrationOutput =
                        NarrationOutput(text = narration)
                },
            modelManager = null,
            snapshotStore = FileBackedGameSnapshotStore(HostJsonFile(directory.resolve("game.json"))),
            vectorStore = FileBackedVectorStore(HostJsonFile(directory.resolve("memory.json"))),
            diceEngine = maximumDiceEngine(),
        )

    private fun lastNarration(vm: KataribeNanoAppViewModel): String {
        val entries = vm.storyState.value.storyLog
        return entries.last().text
    }

    private fun visibleClue(vm: KataribeNanoAppViewModel): String? {
        val state = vm.storyState.value
        val entry = state.storyLog[state.storyAnchorIndex]
        return entry.text.takeIf { entry.type == StoryEntryType.SYSTEM_PROMPT && entry.isConfirmedClue }
    }

    private fun learnKey(vm: KataribeNanoAppViewModel) {
        vm.onQuickActionSelected(ActionType.TALK)
        vm.onPendingActionChange("Ask the whispering custodian about the brass key.")
        vm.onSubmitAction()
    }

    private fun recallKey(vm: KataribeNanoAppViewModel) {
        vm.onQuickActionSelected(ActionType.INSPECT)
        vm.onPendingActionChange("Could a brass key unlock this door?")
        vm.onSubmitAction()
    }

    private fun sealReplacementCharacter(vm: KataribeNanoAppViewModel) {
        vm.onCharacterNameChange("Ren")
        vm.onRollCharacterStats()
        vm.onCreateCharacter()
    }

    private fun maximumDiceEngine(): DefaultDiceEngine =
        DefaultDiceEngine(
            object : RandomProvider {
                override fun nextInt(
                    fromInclusive: Int,
                    untilExclusive: Int,
                ): Int = untilExclusive - 1
            },
        )

    private class HostJsonFile(
        private val file: File,
    ) : GameSnapshotPersistence,
        VectorStorePersistence {
        override suspend fun read(): String? = file.takeIf(File::exists)?.readText()

        override suspend fun write(content: String) = file.writeText(content)

        override suspend fun writeAtomic(content: String) = write(content)

        override suspend fun delete() {
            file.delete()
        }
    }

    // --- EmbeddingStrategy injection ---

    @Test
    fun embeddingStrategyIsCalledWhenEntriesAreProduced() = runTest {
        var callCount = 0
        val recordingStrategy = object : EmbeddingStrategy {
            override fun computeFor(text: String): EmbeddingVector {
                callCount++
                return FakeEmbeddingStrategy.computeFor(text)
            }
        }
        // Use an always-extracting engine to bypass the documented ViewModel target gap
        // (pendingAction creates PlayerAction without a named target — normal extraction
        // always returns empty). This test proves the injected strategy is called when
        // the extraction engine produces entries.
        val alwaysExtractingEngine = object : MemoryExtractionEngine {
            override fun extract(request: MemoryExtractionRequest): List<MemoryEntry> = listOf(
                MemoryEntry(
                    id = "test-entry",
                    content = "Spoke with the custodian.",
                    category = MemoryCategory.GENERAL,
                    importance = 0.5f,
                ),
            )
        }
        val vm = KataribeNanoAppViewModel(
            vectorStore = InMemoryVectorStore(),
            localNarrator = FakeLocalNarrator(),
            modelManager = null,
            snapshotStore = InMemoryGameSnapshotStore(),
            embeddingStrategy = recordingStrategy,
            memoryExtractionEngine = alwaysExtractingEngine,
        )

        buildCharacter(vm)
        advanceUntilIdle()

        vm.onQuickActionSelected(ActionType.ATTACK)
        vm.onPendingActionChange("Strike the custodian.")
        vm.onSubmitAction()
        advanceUntilIdle()

        assertEquals(1, callCount, "EmbeddingStrategy.computeFor must be called once per extracted entry.")
        assertNull(vm.storyState.value.validationMessage, "Turn must complete without a validation error.")
    }

    // --- Failure safety ---

    @Test
    fun memoryExtractionFailureDoesNotCrashTurn() = runTest {
        val throwingEngine = object : MemoryExtractionEngine {
            override fun extract(request: MemoryExtractionRequest): List<MemoryEntry> {
                throw RuntimeException("Simulated extraction failure")
            }
        }
        val vm = KataribeNanoAppViewModel(
            vectorStore = InMemoryVectorStore(),
            localNarrator = FakeLocalNarrator(),
            modelManager = null,
            snapshotStore = InMemoryGameSnapshotStore(),
            memoryExtractionEngine = throwingEngine,
        )

        buildCharacter(vm)
        advanceUntilIdle()

        vm.onQuickActionSelected(ActionType.ATTACK)
        vm.onPendingActionChange("Strike the custodian.")
        vm.onSubmitAction()
        advanceUntilIdle()

        assertNull(vm.storyState.value.validationMessage, "Extraction failure must not surface as a validation error.")
        assertTrue(vm.storyState.value.storyLog.isNotEmpty(), "Story log must be updated after a completed turn.")
    }

    @Test
    fun vectorStoreFailureDoesNotCrashTurn() = runTest {
        val throwingStore = object : VectorStore {
            override suspend fun upsert(item: VectorStoreItem) = Unit
            override suspend fun upsertAll(items: List<VectorStoreItem>) {
                throw RuntimeException("Simulated upsert failure")
            }
            override suspend fun search(query: MemoryQuery): List<RetrievedMemory> = emptyList()
            override suspend fun delete(id: String) = Unit
            override suspend fun clear() = Unit
        }
        val alwaysExtractingEngine = object : MemoryExtractionEngine {
            override fun extract(request: MemoryExtractionRequest): List<MemoryEntry> = listOf(
                MemoryEntry(
                    id = "test-entry",
                    content = "Spoke with the custodian.",
                    category = MemoryCategory.GENERAL,
                    importance = 0.5f,
                ),
            )
        }
        val vm = KataribeNanoAppViewModel(
            localNarrator = FakeLocalNarrator(),
            modelManager = null,
            snapshotStore = InMemoryGameSnapshotStore(),
            vectorStore = throwingStore,
            memoryExtractionEngine = alwaysExtractingEngine,
        )

        buildCharacter(vm)
        advanceUntilIdle()

        vm.onQuickActionSelected(ActionType.ATTACK)
        vm.onPendingActionChange("Strike the custodian.")
        vm.onSubmitAction()
        advanceUntilIdle()

        assertNull(vm.storyState.value.validationMessage, "Vector store failure must not surface as a validation error.")
        assertTrue(vm.storyState.value.storyLog.isNotEmpty(), "Story log must be updated after a completed turn.")
    }

    @Test
    fun memoryWriteFailureDoesNotPreventSnapshotSave() = runTest {
        val snapshotStore = InMemoryGameSnapshotStore()
        val throwingEngine = object : MemoryExtractionEngine {
            override fun extract(request: MemoryExtractionRequest): List<MemoryEntry> {
                throw RuntimeException("Simulated extraction failure")
            }
        }
        val vm = KataribeNanoAppViewModel(
            vectorStore = InMemoryVectorStore(),
            localNarrator = FakeLocalNarrator(),
            modelManager = null,
            snapshotStore = snapshotStore,
            memoryExtractionEngine = throwingEngine,
        )

        buildCharacter(vm)
        advanceUntilIdle()

        vm.onQuickActionSelected(ActionType.ATTACK)
        vm.onPendingActionChange("Strike the custodian.")
        vm.onSubmitAction()
        advanceUntilIdle()

        assertTrue(snapshotStore.hasSnapshot(), "Snapshot must be saved even when memory extraction fails.")
    }

    // --- Embedding strategy defaults and injectability ---

    @Test
    fun defaultEmbeddingStrategyProduces64DimensionalVectors() = runTest {
        val receivedItems = mutableListOf<VectorStoreItem>()
        val recordingStore = object : VectorStore {
            override suspend fun upsert(item: VectorStoreItem) { receivedItems.add(item) }
            override suspend fun upsertAll(items: List<VectorStoreItem>) { receivedItems.addAll(items) }
            override suspend fun search(query: MemoryQuery): List<RetrievedMemory> = emptyList()
            override suspend fun delete(id: String) = Unit
            override suspend fun clear() = Unit
        }
        val alwaysExtractingEngine = object : MemoryExtractionEngine {
            override fun extract(request: MemoryExtractionRequest): List<MemoryEntry> = listOf(
                MemoryEntry(
                    id = "test-entry",
                    content = "Spoke with the custodian.",
                    category = MemoryCategory.GENERAL,
                    importance = 0.5f,
                ),
            )
        }
        val vm = KataribeNanoAppViewModel(
            localNarrator = FakeLocalNarrator(),
            modelManager = null,
            snapshotStore = InMemoryGameSnapshotStore(),
            vectorStore = recordingStore,
            memoryExtractionEngine = alwaysExtractingEngine,
            // embeddingStrategy is default (DeterministicEmbeddingStrategy)
        )

        buildCharacter(vm)
        advanceUntilIdle()

        vm.onQuickActionSelected(ActionType.ATTACK)
        vm.onPendingActionChange("Strike the custodian.")
        vm.onSubmitAction()
        advanceUntilIdle()

        assertEquals(1, receivedItems.size, "Exactly one entry must be stored")
        assertEquals(
            DeterministicEmbeddingStrategy.DIMENSIONS,
            receivedItems.first().embedding.dimensions,
            "Default embedding strategy must produce ${DeterministicEmbeddingStrategy.DIMENSIONS}-dimensional vectors",
        )
    }

    @Test
    fun fakeEmbeddingStrategyIsStillInjectable() = runTest {
        val receivedItems = mutableListOf<VectorStoreItem>()
        val recordingStore = object : VectorStore {
            override suspend fun upsert(item: VectorStoreItem) { receivedItems.add(item) }
            override suspend fun upsertAll(items: List<VectorStoreItem>) { receivedItems.addAll(items) }
            override suspend fun search(query: MemoryQuery): List<RetrievedMemory> = emptyList()
            override suspend fun delete(id: String) = Unit
            override suspend fun clear() = Unit
        }
        val alwaysExtractingEngine = object : MemoryExtractionEngine {
            override fun extract(request: MemoryExtractionRequest): List<MemoryEntry> = listOf(
                MemoryEntry(
                    id = "test-entry",
                    content = "Spoke with the custodian.",
                    category = MemoryCategory.GENERAL,
                    importance = 0.5f,
                ),
            )
        }
        val vm = KataribeNanoAppViewModel(
            localNarrator = FakeLocalNarrator(),
            modelManager = null,
            snapshotStore = InMemoryGameSnapshotStore(),
            vectorStore = recordingStore,
            embeddingStrategy = FakeEmbeddingStrategy,
            memoryExtractionEngine = alwaysExtractingEngine,
        )

        buildCharacter(vm)
        advanceUntilIdle()

        vm.onQuickActionSelected(ActionType.ATTACK)
        vm.onPendingActionChange("Strike the custodian.")
        vm.onSubmitAction()
        advanceUntilIdle()

        assertEquals(1, receivedItems.size)
        assertEquals(
            16,
            receivedItems.first().embedding.dimensions,
            "FakeEmbeddingStrategy must still be injectable and produce 16-dimensional vectors",
        )
    }

    private fun viewModel(store: GameSnapshotStore): KataribeNanoAppViewModel =
        KataribeNanoAppViewModel(
            localNarrator = FakeLocalNarrator(),
            modelManager = null,
            snapshotStore = store,
        )

    private fun buildCharacter(vm: KataribeNanoAppViewModel) {
        vm.onCharacterNameChange("Mira")
        vm.onCharacterClassSelected(CharacterClass.WIZARD)
        vm.onRollCharacterStats()
        vm.onCreateCharacter()
    }

    private fun testCharacter(name: String): PlayerCharacter = PlayerCharacter.create(
        name = name,
        characterClass = CharacterClass.WIZARD,
        stats = CharacterStats(
            strength = 10,
            dexterity = 14,
            constitution = 12,
            intelligence = 15,
            wisdom = 13,
            charisma = 11,
        ),
    )
}
