package dev.picon.mobile.ondevice.kataribenano.memory.scenario

import dev.picon.mobile.ondevice.kataribenano.KataribeNanoAppViewModel
import dev.picon.mobile.ondevice.kataribenano.character.model.CharacterClass
import dev.picon.mobile.ondevice.kataribenano.memory.engine.DeterministicEmbeddingStrategy
import dev.picon.mobile.ondevice.kataribenano.memory.model.MemoryQuery
import dev.picon.mobile.ondevice.kataribenano.memory.store.FileBackedVectorStore
import dev.picon.mobile.ondevice.kataribenano.memory.store.InMemoryFilePersistence
import dev.picon.mobile.ondevice.kataribenano.narration.engine.FakeLocalNarrator
import dev.picon.mobile.ondevice.kataribenano.persistence.InMemoryGameSnapshotStore

class MemoryValidationScenarioRunner(
    private val idle: suspend () -> Unit,
) {
    private lateinit var persistence: InMemoryFilePersistence
    private lateinit var snapshotStore: InMemoryGameSnapshotStore
    private lateinit var currentStore: FileBackedVectorStore
    private lateinit var vm: KataribeNanoAppViewModel

    suspend fun run(scenario: MemoryValidationScenario): MemoryValidationResult {
        persistence = InMemoryFilePersistence()
        snapshotStore = InMemoryGameSnapshotStore()

        boot()
        buildCharacter()
        idle()

        for (step in scenario.steps) {
            when (step) {
                is MemoryValidationStep.SubmitAction -> {
                    vm.onQuickActionSelected(step.actionType)
                    vm.onPendingActionChange(step.text)
                    vm.onSubmitAction()
                    idle()
                }
                is MemoryValidationStep.RestartApp -> {
                    boot()
                    idle()
                }
            }
        }

        return evaluate(scenario.expectations)
    }

    private fun boot() {
        currentStore = FileBackedVectorStore(persistence, DeterministicEmbeddingStrategy.DIMENSIONS)
        vm = KataribeNanoAppViewModel(
            localNarrator = FakeLocalNarrator(),
            modelManager = null,
            snapshotStore = snapshotStore,
            vectorStore = currentStore,
        )
    }

    private fun buildCharacter() {
        vm.onCharacterNameChange("Mira")
        vm.onCharacterClassSelected(CharacterClass.WIZARD)
        vm.onRollCharacterStats()
        vm.onCreateCharacter()
    }

    private suspend fun evaluate(
        expectations: List<MemoryValidationExpectation>,
    ): MemoryValidationResult {
        val storyState = vm.storyState.value
        val broadResults = currentStore.search(
            MemoryQuery(text = "vault antechamber custodian sigil gate", maxResults = 100),
        )
        val failures = mutableListOf<String>()

        for (expectation in expectations) {
            when (expectation) {
                is MemoryValidationExpectation.PromptContains -> {
                    if (!storyState.latestPrompt.contains(expectation.substring, ignoreCase = true)) {
                        failures.add(
                            "Expected prompt to contain '${expectation.substring}' but it did not.\n" +
                                "Prompt: ${storyState.latestPrompt}",
                        )
                    }
                }

                is MemoryValidationExpectation.LoreContains -> {
                    val found = storyState.lastRetrievedLore.any {
                        it.entry.content.contains(expectation.substring, ignoreCase = true)
                    }
                    if (!found) {
                        failures.add(
                            "Expected retrieved lore to contain '${expectation.substring}' but it did not.\n" +
                                "Lore: ${storyState.lastRetrievedLore.map { it.entry.content }}",
                        )
                    }
                }

                is MemoryValidationExpectation.LoreDoesNotContain -> {
                    val found = storyState.lastRetrievedLore.any {
                        it.entry.content.contains(expectation.substring, ignoreCase = true)
                    }
                    if (found) {
                        failures.add(
                            "Expected retrieved lore NOT to contain '${expectation.substring}' but it did.\n" +
                                "Lore: ${storyState.lastRetrievedLore.map { it.entry.content }}",
                        )
                    }
                }

                is MemoryValidationExpectation.MemoryCountAtMost -> {
                    if (broadResults.size > expectation.max) {
                        failures.add(
                            "Expected at most ${expectation.max} stored memories but found ${broadResults.size}.\n" +
                                "Entries: ${broadResults.map { it.entry.content }}",
                        )
                    }
                }

                MemoryValidationExpectation.NoDuplicateLoreContent -> {
                    val contents = storyState.lastRetrievedLore.map { it.entry.content }
                    val duplicates = contents.groupBy { it }.filter { it.value.size > 1 }.keys
                    if (duplicates.isNotEmpty()) {
                        failures.add("Duplicate lore content found: $duplicates")
                    }
                }

                MemoryValidationExpectation.NoValidationError -> {
                    if (storyState.validationMessage != null) {
                        failures.add("Expected no validation error but got: '${storyState.validationMessage}'")
                    }
                }

                MemoryValidationExpectation.DebugNotEmpty -> {
                    if (vm.lastRetrievalDebug.value.isEmpty()) {
                        failures.add(
                            "Expected non-empty lastRetrievalDebug but it was empty.\n" +
                                "Retrieved lore count: ${storyState.lastRetrievedLore.size}",
                        )
                    }
                }
            }
        }

        return if (failures.isEmpty()) MemoryValidationResult.pass()
        else MemoryValidationResult.fail(failures)
    }
}
