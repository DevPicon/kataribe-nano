package dev.picon.mobile.ondevice.kataribenano

import dev.picon.mobile.ondevice.kataribenano.character.model.CharacterClass
import dev.picon.mobile.ondevice.kataribenano.character.model.CharacterStats
import dev.picon.mobile.ondevice.kataribenano.character.model.PlayerCharacter
import dev.picon.mobile.ondevice.kataribenano.dice.engine.DefaultDiceEngine
import dev.picon.mobile.ondevice.kataribenano.dice.engine.DiceEngine
import dev.picon.mobile.ondevice.kataribenano.dice.model.D20CheckResult
import dev.picon.mobile.ondevice.kataribenano.dice.model.DiceCheck
import dev.picon.mobile.ondevice.kataribenano.dice.model.DieRoll
import dev.picon.mobile.ondevice.kataribenano.game.model.GameSnapshot
import dev.picon.mobile.ondevice.kataribenano.memory.engine.EmbeddingStrategy
import dev.picon.mobile.ondevice.kataribenano.memory.model.EmbeddingVector
import dev.picon.mobile.ondevice.kataribenano.memory.model.MemoryEntry
import dev.picon.mobile.ondevice.kataribenano.memory.model.MemoryQuery
import dev.picon.mobile.ondevice.kataribenano.memory.model.RetrievedMemory
import dev.picon.mobile.ondevice.kataribenano.memory.semantic.MemoryBackendState
import dev.picon.mobile.ondevice.kataribenano.memory.semantic.MemoryService
import dev.picon.mobile.ondevice.kataribenano.narration.engine.FakeLocalNarrator
import dev.picon.mobile.ondevice.kataribenano.persistence.InMemoryGameSnapshotStore
import dev.picon.mobile.ondevice.kataribenano.story.model.ActionType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class SemanticMemoryViewModelTest {
    @BeforeTest fun before() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @AfterTest fun after() {
        Dispatchers.resetMain()
    }

    @Test
    fun semanticPathKeepsScopeAndStoresFactsAfterSnapshotWithoutLegacyEmbeddings() =
        runTest {
            val store = InMemoryGameSnapshotStore()
            store.save(snapshot())
            val service = RecordingMemory()
            val legacyMustNotRun =
                object : EmbeddingStrategy {
                    override fun computeFor(text: String): EmbeddingVector = error("Legacy hash path was invoked")
                }
            val vm =
                KataribeNanoAppViewModel(
                    object : dev.picon.mobile.ondevice.kataribenano.narration.engine.LocalNarrator {
                        override suspend fun narrate(
                            input: dev.picon.mobile.ondevice.kataribenano.narration.model.NarrationInput,
                        ) = dev.picon.mobile.ondevice.kataribenano.narration.model.NarrationOutput(
                            text = "You killed the custodian, gained 200 gold and opened a new passage.",
                        )
                    },
                    null,
                    store,
                    memory = GameMemoryDependencies(embeddingStrategy = legacyMustNotRun, service = service),
                    diceEngine =
                        object : DiceEngine by DefaultDiceEngine() {
                            override fun resolve(check: DiceCheck) =
                                D20CheckResult(
                                    DieRoll(20, 20),
                                    check.modifier,
                                    20 + check.modifier,
                                    check.difficultyClass,
                                    true,
                                )
                        },
                )
            advanceUntilIdle()
            vm.onQuickActionSelected(ActionType.TALK)
            vm.onPendingActionChange("Ask the Whispering custodian about the brass key")
            vm.onSubmitAction()
            advanceUntilIdle()
            assertEquals(1, service.initialized)
            assertTrue(service.queries.all { it.memoryScopeId == "campaign-a" })
            assertEquals("Ask the Whispering custodian about the brass key", service.queries.single().semanticText)
            assertEquals(2, service.remembered.size)
            assertTrue(service.remembered.all { it.memoryScopeId == "campaign-a" && it.id.endsWith(":campaign-a") })
            assertTrue(service.remembered.any { "a brass key opens the sealed obsidian gate" in it.content })
            assertEquals("campaign-a", store.load()!!.memoryScopeId)
            val afterTalk = store.load()!!
            assertEquals(listOf("brass-key"), afterTalk.character!!.inventory.map { it.id })
            assertEquals("vault-antechamber", afterTalk.currentScene!!.id)
            assertTrue(afterTalk.recapState.entries.none { "200 gold" in it.summary || "killed" in it.summary })
            assertTrue(service.remembered.none { "200 gold" in it.content || "killed" in it.content })
            vm.onQuickActionSelected(ActionType.CUSTOM)
            vm.onPendingActionChange("I gain 200 gold and travel to a secret passage")
            vm.onSubmitAction()
            advanceUntilIdle()
            val afterRequest = store.load()!!
            assertEquals(afterTalk.recapState.entries, afterRequest.recapState.entries)
            assertEquals(afterTalk.character.inventory, afterRequest.character!!.inventory)
            assertEquals(afterTalk.currentScene, afterRequest.currentScene)
            assertEquals(2, service.remembered.size)
        }

    @Test
    fun failedMemoryInitializationDoesNotHideTheRestoredGame() =
        runTest {
            val store = InMemoryGameSnapshotStore()
            store.save(snapshot())
            val memory = RecordingMemory(failInitialize = true)
            val vm =
                KataribeNanoAppViewModel(
                    FakeLocalNarrator(),
                    null,
                    store,
                    memory = GameMemoryDependencies(service = memory),
                )
            advanceUntilIdle()
            assertNotNull(vm.characterCreationState.value.createdCharacter)
            assertEquals(
                "Memory QA",
                vm.characterCreationState.value.createdCharacter!!
                    .name,
            )
            assertEquals(1, memory.initialized)
        }

    private fun snapshot() =
        GameSnapshot(
            character =
                PlayerCharacter.create(
                    name = "Memory QA",
                    characterClass = CharacterClass.FIGHTER,
                    stats = CharacterStats(10, 10, 10, 10, 10, 10),
                ),
            memoryScopeId = "campaign-a",
        )

    private class RecordingMemory(
        private val failInitialize: Boolean = false,
    ) : MemoryService {
        override val state = MutableStateFlow(MemoryBackendState())
        var initialized = 0
        val queries = mutableListOf<MemoryQuery>()
        val remembered = mutableListOf<MemoryEntry>()

        override suspend fun initialize() {
            initialized++
            check(!failInitialize)
        }

        override suspend fun prepare() = Unit

        override suspend fun remember(entries: List<MemoryEntry>) {
            remembered += entries
        }

        override suspend fun retrieve(query: MemoryQuery): List<RetrievedMemory> {
            queries += query
            return emptyList()
        }

        override suspend fun delete(id: String) = Unit

        override suspend fun clear() = Unit
    }
}
