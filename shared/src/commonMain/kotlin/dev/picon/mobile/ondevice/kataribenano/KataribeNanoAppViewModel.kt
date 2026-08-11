package dev.picon.mobile.ondevice.kataribenano

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.picon.mobile.ondevice.kataribenano.app.navigation.AppScreen
import dev.picon.mobile.ondevice.kataribenano.app.navigation.KataribeNanoNavigationState
import dev.picon.mobile.ondevice.kataribenano.character.model.CharacterClass
import dev.picon.mobile.ondevice.kataribenano.dice.engine.DefaultDiceEngine
import dev.picon.mobile.ondevice.kataribenano.game.engine.DefaultActionResolver
import dev.picon.mobile.ondevice.kataribenano.game.model.GameProgress
import dev.picon.mobile.ondevice.kataribenano.game.model.GameSnapshot
import dev.picon.mobile.ondevice.kataribenano.modelsetup.engine.LocalModelManager
import dev.picon.mobile.ondevice.kataribenano.modelsetup.model.DefaultLocalModels
import dev.picon.mobile.ondevice.kataribenano.modelsetup.model.ModelReadinessState
import dev.picon.mobile.ondevice.kataribenano.memory.engine.DeterministicMemoryExtractionEngine
import dev.picon.mobile.ondevice.kataribenano.memory.engine.DeterministicRetrievalEngine
import dev.picon.mobile.ondevice.kataribenano.memory.engine.DeterministicEmbeddingStrategy
import dev.picon.mobile.ondevice.kataribenano.memory.engine.EmbeddingStrategy
import dev.picon.mobile.ondevice.kataribenano.memory.engine.MemoryExtractionEngine
import dev.picon.mobile.ondevice.kataribenano.memory.engine.VectorStore
import dev.picon.mobile.ondevice.kataribenano.memory.model.MemoryExtractionRequest
import dev.picon.mobile.ondevice.kataribenano.memory.model.RetrievalExplanation
import dev.picon.mobile.ondevice.kataribenano.memory.model.VectorStoreItem
import dev.picon.mobile.ondevice.kataribenano.memory.store.FileBackedVectorStore
import dev.picon.mobile.ondevice.kataribenano.memory.store.PlatformVectorStorePersistence
import dev.picon.mobile.ondevice.kataribenano.narration.engine.LocalNarrator
import dev.picon.mobile.ondevice.kataribenano.narration.engine.NarrationOrchestrator
import dev.picon.mobile.ondevice.kataribenano.persistence.GameSnapshotStore
import dev.picon.mobile.ondevice.kataribenano.persistence.FileBackedGameSnapshotStore
import dev.picon.mobile.ondevice.kataribenano.settings.AppLanguageState
import dev.picon.mobile.ondevice.kataribenano.settings.AppLanguageStore
import dev.picon.mobile.ondevice.kataribenano.settings.PlatformAppLanguageStore
import dev.picon.mobile.ondevice.kataribenano.settings.platformSystemLanguageTag
import dev.picon.mobile.ondevice.kataribenano.settings.resolve
import dev.picon.mobile.ondevice.kataribenano.story.model.ActionType
import dev.picon.mobile.ondevice.kataribenano.story.model.SceneResolutionResult
import dev.picon.mobile.ondevice.kataribenano.ui.model.CharacterCreationUiState
import dev.picon.mobile.ondevice.kataribenano.ui.model.ModelSetupUiState
import dev.picon.mobile.ondevice.kataribenano.ui.model.StoryUiState
import dev.picon.mobile.ondevice.kataribenano.ui.model.defaultStatusMessage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class KataribeNanoAppViewModel(
    private val localNarrator: LocalNarrator,
    private val modelManager: LocalModelManager?,
    private val snapshotStore: GameSnapshotStore = FileBackedGameSnapshotStore(),
    private val vectorStore: VectorStore =
        FileBackedVectorStore(
            persistence = PlatformVectorStorePersistence(),
            expectedEmbeddingDimensions = DeterministicEmbeddingStrategy.DIMENSIONS,
        ),
    private val embeddingStrategy: EmbeddingStrategy = DeterministicEmbeddingStrategy(),
    private val memoryExtractionEngine: MemoryExtractionEngine = DeterministicMemoryExtractionEngine(),
    private val appLanguageStore: AppLanguageStore = PlatformAppLanguageStore,
) : ViewModel() {
    private val defaultModel = DefaultLocalModels.gemma4E2B
    private val diceEngine = DefaultDiceEngine()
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
            retrievalEngine = DeterministicRetrievalEngine(store = vectorStore),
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
            restoreFromSnapshot()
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
        _navigationState.update { it.openModelSheet() }
    }

    fun onCloseModelSheet() {
        _navigationState.update { it.closeModelSheet() }
    }

    fun onOpenCharacterSheet() {
        _navigationState.update { it.openCharacterSheet() }
    }

    fun onCloseCharacterSheet() {
        _navigationState.update { it.closeCharacterSheet() }
    }

    fun onCancelCharacterCreation() {
        _characterCreationState.value = CharacterCreationUiState()
        _navigationState.update { it.closeCharacterSheet() }
    }

    fun onScanModel() {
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
        val nextState = _characterCreationState.value.withName(name)
        _characterCreationState.value = nextState
        _navigationState.update { it.withCharacterAvailability(nextState.createdCharacter != null) }
        if (nextState.createdCharacter == null) {
            _storyState.value = StoryUiState.createMock()
        }
    }

    fun onCharacterClassSelected(characterClass: CharacterClass) {
        val nextState = _characterCreationState.value.withSelectedClass(characterClass)
        _characterCreationState.value = nextState
        _navigationState.update { it.withCharacterAvailability(nextState.createdCharacter != null) }
        if (nextState.createdCharacter == null) {
            _storyState.value = StoryUiState.createMock()
        }
    }

    fun onRollCharacterStats() {
        val nextState = _characterCreationState.value.rollStats(diceEngine)
        _characterCreationState.value = nextState
        _navigationState.update { it.withCharacterAvailability(nextState.createdCharacter != null) }
        if (nextState.createdCharacter == null) {
            _storyState.value = StoryUiState.createMock()
        }
    }

    fun onCreateCharacter() {
        val nextState = _characterCreationState.value.createCharacter()
        _characterCreationState.value = nextState
        _navigationState.update { nav ->
            val updated = nav.withCharacterAvailability(nextState.createdCharacter != null)
            if (nextState.createdCharacter != null) updated.closeCharacterSheet() else updated
        }
        if (nextState.createdCharacter != null) {
            _storyState.value = StoryUiState.createMock()
            viewModelScope.launch { saveSnapshot() }
        }
    }

    fun onPendingActionChange(rawInput: String) {
        _storyState.update { it.withActionInput(rawInput) }
    }

    fun onQuickActionSelected(actionType: ActionType) {
        _storyState.update { it.withSelectedActionType(actionType) }
    }

    fun onSubmitAction() {
        viewModelScope.launch {
            _storyState.update { it.copy(isGeneratingNarration = true) }
            val nextState =
                _storyState.value
                    .submitAction(
                        character = _characterCreationState.value.createdCharacter,
                        actionResolver = actionResolver,
                        narrationOrchestrator = narrationOrchestrator,
                    ).copy(isGeneratingNarration = false)
            _storyState.value = nextState
            _lastRetrievalDebug.value = nextState.lastRetrievedLore.mapNotNull { it.explanation }
            // Autosave and memory extraction only after a fully completed turn.
            if (nextState.validationMessage == null) {
                nextState.latestResolution?.let { storeMemories(it, nextState) }
                saveSnapshot()
            }
        }
    }

    // — Private helpers —

    private suspend fun storeMemories(
        resolution: SceneResolutionResult,
        state: StoryUiState,
    ) {
        try {
            val entries =
                memoryExtractionEngine.extract(
                    MemoryExtractionRequest(
                        resolution = resolution,
                        character = _characterCreationState.value.createdCharacter,
                        recapState = state.recapState,
                    ),
                )
            if (entries.isNotEmpty()) {
                val items =
                    entries.map { entry ->
                        VectorStoreItem(
                            entry = entry,
                            embedding = embeddingStrategy.computeFor(entry.content),
                        )
                    }
                vectorStore.upsertAll(items)
            }
        } catch (e: Exception) {
            // Memory write failure is non-fatal. The turn has already completed and
            // narration is visible. Snapshot save proceeds on the caller side.
            // TODO: log memory write failure when a logging framework is introduced.
        }
    }

    private suspend fun restoreFromSnapshot() {
        val snapshot = snapshotStore.load() ?: return
        snapshot.character?.let { character ->
            _characterCreationState.value = CharacterCreationUiState.fromSnapshot(character)
            _navigationState.update { it.withCharacterAvailability(true) }
        }
        if (snapshot.storyLog.isNotEmpty() || snapshot.recapState.entries.isNotEmpty()) {
            _storyState.value = StoryUiState.fromSnapshot(snapshot)
        }
    }

    private suspend fun saveSnapshot() {
        val currentStory = _storyState.value
        val currentRecapState = currentStory.recapState
        val snapshot =
            GameSnapshot(
                character = _characterCreationState.value.createdCharacter,
                currentScene = currentStory.scene,
                storyLog = currentStory.storyLog,
                progress =
                    GameProgress(
                        currentSceneId = currentStory.scene.id,
                        recap = currentRecapState.toRecapString(),
                    ),
                recapState = currentRecapState,
                modelReadinessState = _modelSetupState.value.readinessState,
            )
        snapshotStore.save(snapshot)
    }
}
