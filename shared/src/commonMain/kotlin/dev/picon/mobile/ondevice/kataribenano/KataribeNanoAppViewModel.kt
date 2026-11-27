package dev.picon.mobile.ondevice.kataribenano

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.picon.mobile.ondevice.kataribenano.app.navigation.AppScreen
import dev.picon.mobile.ondevice.kataribenano.app.navigation.KataribeNanoNavigationState
import dev.picon.mobile.ondevice.kataribenano.character.model.CharacterClass
import dev.picon.mobile.ondevice.kataribenano.character.model.PlayerCharacter
import dev.picon.mobile.ondevice.kataribenano.dice.engine.DefaultDiceEngine
import dev.picon.mobile.ondevice.kataribenano.dice.engine.DiceEngine
import dev.picon.mobile.ondevice.kataribenano.game.engine.DefaultActionResolver
import dev.picon.mobile.ondevice.kataribenano.game.model.GameProgress
import dev.picon.mobile.ondevice.kataribenano.game.model.GameSnapshot
import dev.picon.mobile.ondevice.kataribenano.memory.engine.DeterministicEmbeddingStrategy
import dev.picon.mobile.ondevice.kataribenano.memory.engine.DeterministicMemoryExtractionEngine
import dev.picon.mobile.ondevice.kataribenano.memory.engine.DeterministicRetrievalEngine
import dev.picon.mobile.ondevice.kataribenano.memory.engine.EmbeddingStrategy
import dev.picon.mobile.ondevice.kataribenano.memory.engine.MemoryExtractionEngine
import dev.picon.mobile.ondevice.kataribenano.memory.engine.RetrievalEngine
import dev.picon.mobile.ondevice.kataribenano.memory.engine.VectorStore
import dev.picon.mobile.ondevice.kataribenano.memory.model.MemoryExtractionRequest
import dev.picon.mobile.ondevice.kataribenano.memory.model.MemoryQuery
import dev.picon.mobile.ondevice.kataribenano.memory.model.RetrievalExplanation
import dev.picon.mobile.ondevice.kataribenano.memory.model.RetrievedMemory
import dev.picon.mobile.ondevice.kataribenano.memory.model.VectorStoreItem
import dev.picon.mobile.ondevice.kataribenano.memory.semantic.MemoryService
import dev.picon.mobile.ondevice.kataribenano.memory.store.FileBackedVectorStore
import dev.picon.mobile.ondevice.kataribenano.memory.store.PlatformVectorStorePersistence
import dev.picon.mobile.ondevice.kataribenano.modelsetup.engine.LocalModelManager
import dev.picon.mobile.ondevice.kataribenano.modelsetup.model.DefaultLocalModels
import dev.picon.mobile.ondevice.kataribenano.modelsetup.model.ModelReadinessState
import dev.picon.mobile.ondevice.kataribenano.narration.engine.LocalNarrator
import dev.picon.mobile.ondevice.kataribenano.narration.engine.NarrationOrchestrator
import dev.picon.mobile.ondevice.kataribenano.persistence.FileBackedGameSnapshotStore
import dev.picon.mobile.ondevice.kataribenano.persistence.GameSnapshotStore
import dev.picon.mobile.ondevice.kataribenano.settings.AppLanguageState
import dev.picon.mobile.ondevice.kataribenano.settings.AppLanguageStore
import dev.picon.mobile.ondevice.kataribenano.settings.PlatformAppLanguageStore
import dev.picon.mobile.ondevice.kataribenano.settings.platformSystemLanguageTag
import dev.picon.mobile.ondevice.kataribenano.settings.resolve
import dev.picon.mobile.ondevice.kataribenano.story.engine.VaultDialogueFacts
import dev.picon.mobile.ondevice.kataribenano.story.model.ActionType
import dev.picon.mobile.ondevice.kataribenano.story.model.SceneResolutionResult
import dev.picon.mobile.ondevice.kataribenano.ui.model.CharacterCreationUiState
import dev.picon.mobile.ondevice.kataribenano.ui.model.ModelSetupUiState
import dev.picon.mobile.ondevice.kataribenano.ui.model.StoryUiState
import dev.picon.mobile.ondevice.kataribenano.ui.model.TurnPhase
import dev.picon.mobile.ondevice.kataribenano.ui.model.TurnWork
import dev.picon.mobile.ondevice.kataribenano.ui.model.defaultStatusMessage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.time.TimeSource
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

class KataribeNanoAppViewModel(
    private val localNarrator: LocalNarrator,
    private val modelManager: LocalModelManager?,
    private val snapshotStore: GameSnapshotStore = FileBackedGameSnapshotStore(),
    memory: GameMemoryDependencies = GameMemoryDependencies(),
    private val appLanguageStore: AppLanguageStore = PlatformAppLanguageStore,
    private val diceEngine: DiceEngine = DefaultDiceEngine(),
    private val timeSource: TimeSource = TimeSource.Monotonic,
) : ViewModel() {
    // Compatibility constructor for existing low-level test injections.
    constructor(
        localNarrator: LocalNarrator,
        modelManager: LocalModelManager?,
        snapshotStore: GameSnapshotStore = FileBackedGameSnapshotStore(),
        vectorStore: VectorStore,
        embeddingStrategy: EmbeddingStrategy = DeterministicEmbeddingStrategy(),
        memoryExtractionEngine: MemoryExtractionEngine = DeterministicMemoryExtractionEngine(),
        appLanguageStore: AppLanguageStore = PlatformAppLanguageStore,
        diceEngine: DiceEngine = DefaultDiceEngine(),
        timeSource: TimeSource = TimeSource.Monotonic,
    ) : this(
        localNarrator,
        modelManager,
        snapshotStore,
        GameMemoryDependencies(vectorStore, embeddingStrategy, memoryExtractionEngine),
        appLanguageStore,
        diceEngine,
        timeSource,
    )

    private val vectorStore = memory.vectorStore
    private val embeddingStrategy = memory.embeddingStrategy
    private val memoryExtractionEngine = memory.extractionEngine
    private val memoryService = memory.service
    private val defaultModel = DefaultLocalModels.gemma4E2B
    private val turnMutex = Mutex()
    private var memoryScopeId: String = ""
    private val actionResolver = DefaultActionResolver(diceEngine)
    private val systemLanguageTag = platformSystemLanguageTag()
    private val _languageState =
        MutableStateFlow(
            appLanguageStore.readSelection().let { selection ->
                AppLanguageState(
                    selection = selection,
                    effectiveLanguage = selection.resolve(systemLanguageTag),
                )
            },
        )
    val languageState: StateFlow<AppLanguageState> = _languageState.asStateFlow()

    private val narrationOrchestrator =
        NarrationOrchestrator(
            narrator = localNarrator,
            retrievalEngine =
                memoryService?.let { service ->
                    object : RetrievalEngine {
                        override suspend fun retrieve(query: MemoryQuery): List<RetrievedMemory> =
                            service.retrieve(query.copy(memoryScopeId = memoryScopeId))
                    }
                } ?: DeterministicRetrievalEngine(
                    store = vectorStore,
                    memoryScopeProvider = { memoryScopeId },
                ),
            languageProvider = { _languageState.value.effectiveLanguage },
        )

    private val _navigationState = MutableStateFlow(KataribeNanoNavigationState())
    val navigationState: StateFlow<KataribeNanoNavigationState> = _navigationState.asStateFlow()

    private val _modelSetupState =
        MutableStateFlow(
            ModelSetupUiState.createMock(selectedModel = defaultModel),
        )
    val modelSetupState: StateFlow<ModelSetupUiState> = _modelSetupState.asStateFlow()

    private val _characterCreationState = MutableStateFlow(CharacterCreationUiState())
    val characterCreationState: StateFlow<CharacterCreationUiState> = _characterCreationState.asStateFlow()

    private val _storyState = MutableStateFlow(StoryUiState.createMock())
    val storyState: StateFlow<StoryUiState> = _storyState.asStateFlow()

    private val _lastRetrievalDebug = MutableStateFlow<List<RetrievalExplanation>>(emptyList())
    val lastRetrievalDebug: StateFlow<List<RetrievalExplanation>> = _lastRetrievalDebug.asStateFlow()

    init {
        viewModelScope.launch {
            turnMutex.withLock { restoreFromSnapshot() }
            try {
                memoryService?.initialize()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                // Memory exposes its ERROR state; continue restoring the model setup UI.
            }
            if (modelManager != null) {
                val selectedModel = modelManager.getSelectedModel() ?: defaultModel
                val readinessState = modelManager.checkReadinessState()
                _modelSetupState.update {
                    ModelSetupUiState.createMock(
                        selectedModel = selectedModel,
                        readinessState = readinessState,
                    )
                }
                _navigationState.update { it.withModelReadiness(readinessState) }
            }
        }
    }

    fun navigateTo(destination: AppScreen) {
        _navigationState.update { it.navigateTo(destination) }
    }

    fun setLanguageSelection(selection: dev.picon.mobile.ondevice.kataribenano.settings.AppLanguageSelection) {
        appLanguageStore.writeSelection(selection)
        _languageState.value =
            AppLanguageState(
                selection = selection,
                effectiveLanguage = selection.resolve(systemLanguageTag),
            )
    }

    fun onOpenModelSheet() {
        if (!_storyState.value.canChangeModel) return
        _navigationState.update { it.openModelSheet() }
    }

    fun onCloseModelSheet() {
        _navigationState.update { it.closeModelSheet() }
    }

    fun onOpenCharacterSheet() {
        if (_storyState.value.turnWork != null) return
        _navigationState.update { it.openCharacterSheet() }
    }

    fun onCloseCharacterSheet() {
        _navigationState.update { it.closeCharacterSheet() }
    }

    fun onCancelCharacterCreation() {
        if (_storyState.value.turnWork != null) return
        _characterCreationState.value = CharacterCreationUiState()
        _navigationState.update { it.closeCharacterSheet() }
    }

    fun onScanModel() {
        if (!_storyState.value.canChangeModel) return
        viewModelScope.launch {
            val selectedModel = modelManager?.getSelectedModel() ?: defaultModel
            val readinessState = modelManager?.checkReadinessState() ?: ModelReadinessState.UNKNOWN
            _modelSetupState.value =
                ModelSetupUiState.createMock(
                    selectedModel = selectedModel,
                    readinessState = readinessState,
                )
            _navigationState.update { it.withModelReadiness(readinessState) }
        }
    }

    fun loadModel() {
        if (!_storyState.value.canChangeModel) return
        viewModelScope.launch {
            val selectedModel = modelManager?.getSelectedModel() ?: defaultModel
            _modelSetupState.value =
                ModelSetupUiState.createMock(
                    selectedModel = selectedModel,
                    readinessState = ModelReadinessState.LOADING,
                )
            val finalState = modelManager?.prepareSelectedModel() ?: ModelReadinessState.ERROR
            _modelSetupState.value =
                ModelSetupUiState.createMock(
                    selectedModel = selectedModel,
                    readinessState = finalState,
                    statusMessage = defaultStatusMessage(finalState, selectedModel),
                )
            _navigationState.update { it.withModelReadiness(finalState) }
        }
    }

    fun downloadModel() {
        if (!_storyState.value.canChangeModel) return
        viewModelScope.launch {
            val selectedModel = modelManager?.getSelectedModel() ?: defaultModel
            _modelSetupState.value =
                ModelSetupUiState.createMock(
                    selectedModel = selectedModel,
                    readinessState = ModelReadinessState.DOWNLOADING,
                )
            val finalState =
                modelManager?.downloadModel(
                    onProgress = { progress ->
                        _modelSetupState.update { it.copy(downloadProgress = progress) }
                    },
                ) ?: ModelReadinessState.ERROR
            val errorMessage =
                if (finalState == ModelReadinessState.ERROR) {
                    modelManager?.lastDownloadError()
                } else {
                    null
                }
            _modelSetupState.value =
                ModelSetupUiState.createMock(
                    selectedModel = selectedModel,
                    readinessState = finalState,
                    statusMessage = errorMessage ?: defaultStatusMessage(finalState, selectedModel),
                )
            _navigationState.update { it.withModelReadiness(finalState) }
        }
    }

    fun deleteModel() {
        if (!_storyState.value.canChangeModel) return
        viewModelScope.launch {
            val selectedModel = modelManager?.getSelectedModel() ?: defaultModel
            val finalState = modelManager?.deleteModel() ?: ModelReadinessState.MISSING
            _modelSetupState.value =
                ModelSetupUiState.createMock(
                    selectedModel = selectedModel,
                    readinessState = finalState,
                )
            _navigationState.update { it.withModelReadiness(finalState) }
        }
    }

    fun onCharacterNameChange(name: String) {
        if (_storyState.value.turnWork != null) return
        val nextState = _characterCreationState.value.withName(name)
        _characterCreationState.value = nextState
        _navigationState.update { it.withCharacterAvailability(nextState.createdCharacter != null) }
        if (nextState.createdCharacter == null) {
            _storyState.value = StoryUiState.createMock()
        }
    }

    fun onCharacterClassSelected(characterClass: CharacterClass) {
        if (_storyState.value.turnWork != null) return
        val nextState = _characterCreationState.value.withSelectedClass(characterClass)
        _characterCreationState.value = nextState
        _navigationState.update { it.withCharacterAvailability(nextState.createdCharacter != null) }
        if (nextState.createdCharacter == null) {
            _storyState.value = StoryUiState.createMock()
        }
    }

    fun onRollCharacterStats() {
        if (_storyState.value.turnWork != null) return
        val nextState = _characterCreationState.value.rollStats(diceEngine)
        _characterCreationState.value = nextState
        _navigationState.update { it.withCharacterAvailability(nextState.createdCharacter != null) }
        if (nextState.createdCharacter == null) {
            _storyState.value = StoryUiState.createMock()
        }
    }

    @OptIn(ExperimentalUuidApi::class)
    fun onCreateCharacter() {
        if (_storyState.value.turnWork != null) return
        runTurn {
            val nextState = _characterCreationState.value.createCharacter()
            val character = nextState.createdCharacter
            if (character == null) {
                _characterCreationState.value = nextState
                _navigationState.update { it.withCharacterAvailability(false) }
                return@runTurn
            }

            val newStory = StoryUiState.createMock()
            val newMemoryScopeId = Uuid.random().toString()
            try {
                snapshotStore.save(createSnapshot(newStory, character, newMemoryScopeId))
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                _characterCreationState.update {
                    it.copy(validationMessage = "Could not save the new game. Try again.")
                }
                return@runTurn
            }

            memoryScopeId = newMemoryScopeId
            _storyState.value = newStory
            _lastRetrievalDebug.value = emptyList()
            _characterCreationState.value = nextState
            _navigationState.update { it.withCharacterAvailability(true).closeCharacterSheet() }
        }
    }

    fun onPrepareSemanticMemory() {
        if (!_storyState.value.canChangeModel) return
        viewModelScope.launch {
            try {
                memoryService?.prepare()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                // Preparation errors are reported by the backend state shown in the setup card.
            }
        }
    }

    fun onPendingActionChange(rawInput: String) {
        _storyState.update { it.withActionInput(rawInput) }
    }

    fun onQuickActionSelected(actionType: ActionType) {
        _storyState.update { it.withSelectedActionType(actionType) }
    }

    fun onSubmitAction() {
        runTurn {
            val current = _storyState.value
            if (!current.canSubmitAction) return@runTurn
            val character = _characterCreationState.value.createdCharacter ?: return@runTurn
            val prepared = current.prepareTurn(character, actionResolver) ?: return@runTurn
            val work = TurnWork(prepared, TurnPhase.NARRATING, timeSource.markNow())
            _storyState.update { it.copy(actionInput = "", latestResolution = prepared.resolution, turnWork = work) }
            narrateTurn(work)
        }
    }

    fun onRetryPendingTurn() {
        runTurn {
            val work = _storyState.value.turnWork ?: return@runTurn
            when (work.phase) {
                TurnPhase.NARRATION_FAILED -> {
                    val retry = work.copy(phase = TurnPhase.NARRATING, startedAt = timeSource.markNow())
                    _storyState.update { it.copy(turnWork = retry) }
                    narrateTurn(retry)
                }

                TurnPhase.SAVE_FAILED -> {
                    persistTurn(work.copy(phase = TurnPhase.SAVING))
                }

                else -> {
                    Unit
                }
            }
        }
    }

    /** Reserve synchronously before dice resolution. Duplicate taps are dropped, never queued. */
    private fun runTurn(block: suspend () -> Unit) {
        if (!turnMutex.tryLock()) return
        viewModelScope.launch(start = CoroutineStart.UNDISPATCHED) {
            try {
                block()
            } finally {
                turnMutex.unlock()
            }
        }
    }

    private suspend fun narrateTurn(work: TurnWork) {
        val prepared = work.prepared
        val output =
            try {
                narrationOrchestrator.narrate(
                    prepared.resolution,
                    prepared.character,
                    prepared.base.recapState.toRecapString(),
                )
            } catch (cancelled: CancellationException) {
                failNarration(work)
                throw cancelled
            } catch (_: Exception) {
                failNarration(work)
                return
            }
        val confirmedClue =
            prepared.resolution.learnedDialogueFact
                ?: VaultDialogueFacts.recalledFact(prepared.resolution, output.retrievedLore, memoryScopeId)
        _storyState.update { it.appendNarration(prepared, output, confirmedClue) }
        _lastRetrievalDebug.value = output.retrievedLore.mapNotNull { it.explanation }
        val inventory =
            prepared.character.inventory.filterNot { it.id == prepared.resolution.consumedItemId } +
                listOfNotNull(prepared.resolution.grantedItem)
        val saving =
            work.copy(
                phase = TurnPhase.SAVING,
                elapsed = work.startedAt.elapsedNow(),
                snapshot = createSnapshot(character = prepared.character.copy(inventory = inventory)),
            )
        persistTurn(saving)
    }

    private fun failNarration(work: TurnWork) {
        val failed = work.copy(phase = TurnPhase.NARRATION_FAILED, elapsed = work.startedAt.elapsedNow())
        _storyState.update { it.copy(turnWork = failed) }
    }

    private suspend fun persistTurn(work: TurnWork) {
        _storyState.update { it.copy(turnWork = work) }
        val snapshot = checkNotNull(work.snapshot)
        try {
            snapshotStore.save(snapshot)
        } catch (cancelled: CancellationException) {
            _storyState.update { it.copy(turnWork = work.copy(phase = TurnPhase.SAVE_FAILED)) }
            throw cancelled
        } catch (_: Exception) {
            _storyState.update { it.copy(turnWork = work.copy(phase = TurnPhase.SAVE_FAILED)) }
            return
        }
        if (snapshot.character?.inventory != work.prepared.character.inventory) {
            _characterCreationState.update { it.copy(createdCharacter = snapshot.character) }
        }
        try {
            storeMemories(work.prepared.resolution, snapshot)
        } finally {
            // A derived-memory failure or cancellation cannot make a durable turn unsaved.
            _storyState.update { it.copy(turnWork = null) }
        }
    }

    // — Private helpers —

    private suspend fun storeMemories(
        resolution: SceneResolutionResult,
        snapshot: GameSnapshot,
    ) {
        try {
            val entries =
                memoryExtractionEngine.extract(
                    MemoryExtractionRequest(
                        resolution = resolution,
                        character = snapshot.character,
                        recapState = snapshot.recapState,
                    ),
                )
            if (entries.isNotEmpty()) {
                val scopedEntries =
                    entries.map { entry ->
                        if (snapshot.memoryScopeId.isEmpty()) {
                            entry
                        } else {
                            entry.copy(
                                id = "${entry.id}:${snapshot.memoryScopeId}",
                                memoryScopeId = snapshot.memoryScopeId,
                            )
                        }
                    }
                if (memoryService == null) {
                    vectorStore.upsertAll(
                        scopedEntries.map { entry ->
                            VectorStoreItem(entry, embeddingStrategy.computeFor(entry.content))
                        },
                    )
                } else {
                    memoryService.remember(scopedEntries)
                }
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (e: Exception) {
            // Memory write failure is non-fatal. The turn has already completed and
            // narration is visible and its authoritative snapshot is already saved.
            // TODO: log memory write failure when a logging framework is introduced.
        }
    }

    private suspend fun restoreFromSnapshot() {
        val snapshot = snapshotStore.load() ?: return
        memoryScopeId = snapshot.memoryScopeId
        snapshot.character?.let { character ->
            _characterCreationState.value = CharacterCreationUiState.fromSnapshot(character)
            _navigationState.update { it.withCharacterAvailability(true) }
        }
        if (snapshot.storyLog.isNotEmpty() || snapshot.recapState.entries.isNotEmpty()) {
            _storyState.value = StoryUiState.fromSnapshot(snapshot)
        }
    }

    private fun createSnapshot(
        currentStory: StoryUiState = _storyState.value,
        character: PlayerCharacter? = _characterCreationState.value.createdCharacter,
        scopeId: String = memoryScopeId,
    ): GameSnapshot {
        val currentRecapState = currentStory.recapState
        val snapshot =
            GameSnapshot(
                character = character,
                currentScene = currentStory.scene,
                storyLog = currentStory.storyLog,
                progress =
                    GameProgress(
                        currentSceneId = currentStory.scene.id,
                        recap = currentRecapState.toRecapString(),
                    ),
                recapState = currentRecapState,
                modelReadinessState = _modelSetupState.value.readinessState,
                memoryScopeId = scopeId,
            )
        return snapshot
    }
}
