package dev.picon.mobile.ondevice.kataribenano

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.tooling.preview.Preview
import dev.picon.mobile.ondevice.kataribenano.app.navigation.KataribeNanoNavigationState
import dev.picon.mobile.ondevice.kataribenano.dice.engine.DefaultDiceEngine
import dev.picon.mobile.ondevice.kataribenano.game.engine.DefaultActionResolver
import dev.picon.mobile.ondevice.kataribenano.modelsetup.engine.LocalModelManager
import dev.picon.mobile.ondevice.kataribenano.modelsetup.model.DefaultLocalModels
import dev.picon.mobile.ondevice.kataribenano.modelsetup.model.ModelReadinessState
import dev.picon.mobile.ondevice.kataribenano.narration.engine.FakeLocalNarrator
import dev.picon.mobile.ondevice.kataribenano.narration.engine.LocalNarrator
import dev.picon.mobile.ondevice.kataribenano.narration.engine.NarrationOrchestrator
import dev.picon.mobile.ondevice.kataribenano.ui.model.CharacterCreationUiState
import dev.picon.mobile.ondevice.kataribenano.ui.model.MockModelSetupAction
import dev.picon.mobile.ondevice.kataribenano.ui.model.ModelSetupUiState
import dev.picon.mobile.ondevice.kataribenano.ui.model.defaultStatusMessage
import dev.picon.mobile.ondevice.kataribenano.ui.model.StoryUiState
import dev.picon.mobile.ondevice.kataribenano.ui.screens.KataribeNanoAppRoot
import dev.picon.mobile.ondevice.kataribenano.ui.theme.ArcaneConsoleTheme
import kotlinx.coroutines.launch

@Composable
@Preview
fun App(
    localNarrator: LocalNarrator = FakeLocalNarrator(),
    modelManager: LocalModelManager? = null,
) {
    ArcaneConsoleTheme {
        val defaultModel = remember { DefaultLocalModels.gemma4E2B }
        val diceEngine = remember { DefaultDiceEngine() }
        val actionResolver = remember(diceEngine) { DefaultActionResolver(diceEngine) }
        val narrationOrchestrator = remember(localNarrator) {
            NarrationOrchestrator(narrator = localNarrator)
        }
        val coroutineScope = rememberCoroutineScope()
        var navigationState by remember { mutableStateOf(KataribeNanoNavigationState()) }
        var modelSetupState by remember {
            mutableStateOf(
                ModelSetupUiState.createMock(
                    selectedModel = defaultModel,
                    readinessState = navigationState.modelReadinessState,
                ),
            )
        }
        var characterCreationState by remember {
            mutableStateOf(CharacterCreationUiState())
        }
        var storyState by remember {
            mutableStateOf(StoryUiState.createMock())
        }

        LaunchedEffect(modelManager) {
            if (modelManager == null) return@LaunchedEffect

            val selectedModel = modelManager.getSelectedModel() ?: defaultModel
            val readinessState = modelManager.prepareSelectedModel()

            modelSetupState = ModelSetupUiState.createMock(
                selectedModel = selectedModel,
                readinessState = readinessState,
            )
            navigationState = navigationState.withModelReadiness(readinessState)
        }

        KataribeNanoAppRoot(
            navigationState = navigationState,
            modelSetupState = modelSetupState,
            characterCreationState = characterCreationState,
            storyState = storyState,
            currentCharacter = characterCreationState.createdCharacter,
            onNavigate = { destination ->
                navigationState = navigationState.navigateTo(destination)
            },
            onModelSetupAction = { action: MockModelSetupAction ->
                coroutineScope.launch {
                    val nextModelSetupState = if (modelManager != null &&
                        action == MockModelSetupAction.SCAN_DEVICE
                    ) {
                        val selectedModel = modelManager.getSelectedModel() ?: defaultModel
                        val readinessState = modelManager.prepareSelectedModel()
                        ModelSetupUiState.createMock(
                            selectedModel = selectedModel,
                            readinessState = readinessState,
                        )
                    } else {
                        modelSetupState.transition(action)
                    }

                    modelSetupState = nextModelSetupState
                    navigationState = navigationState.withModelReadiness(nextModelSetupState.readinessState)
                }
            },
            onDownloadModel = {
                coroutineScope.launch {
                    val selectedModel = modelManager?.getSelectedModel() ?: defaultModel
                    modelSetupState = ModelSetupUiState.createMock(
                        selectedModel = selectedModel,
                        readinessState = ModelReadinessState.DOWNLOADING,
                    )
                    val finalState = modelManager?.downloadModel()
                        ?: ModelReadinessState.ERROR
                    val errorMessage = if (finalState == ModelReadinessState.ERROR) {
                        modelManager?.lastDownloadError()
                    } else null
                    modelSetupState = ModelSetupUiState.createMock(
                        selectedModel = selectedModel,
                        readinessState = finalState,
                        statusMessage = errorMessage
                            ?: defaultStatusMessage(finalState, selectedModel),
                    )
                    navigationState = navigationState.withModelReadiness(finalState)
                }
            },
            onDeleteModel = {
                coroutineScope.launch {
                    val selectedModel = modelManager?.getSelectedModel() ?: defaultModel
                    val finalState = modelManager?.deleteModel()
                        ?: ModelReadinessState.MISSING
                    modelSetupState = ModelSetupUiState.createMock(
                        selectedModel = selectedModel,
                        readinessState = finalState,
                    )
                    navigationState = navigationState.withModelReadiness(finalState)
                }
            },
            onCharacterNameChange = { name ->
                val nextCharacterState = characterCreationState.withName(name)
                characterCreationState = nextCharacterState
                navigationState = navigationState.withCharacterAvailability(
                    nextCharacterState.createdCharacter != null,
                )
                if (nextCharacterState.createdCharacter == null) {
                    storyState = StoryUiState.createMock()
                }
            },
            onCharacterClassSelected = { characterClass ->
                val nextCharacterState = characterCreationState.withSelectedClass(characterClass)
                characterCreationState = nextCharacterState
                navigationState = navigationState.withCharacterAvailability(
                    nextCharacterState.createdCharacter != null,
                )
                if (nextCharacterState.createdCharacter == null) {
                    storyState = StoryUiState.createMock()
                }
            },
            onRollCharacterStats = {
                val nextCharacterState = characterCreationState.rollStats(diceEngine)
                characterCreationState = nextCharacterState
                navigationState = navigationState.withCharacterAvailability(
                    nextCharacterState.createdCharacter != null,
                )
                if (nextCharacterState.createdCharacter == null) {
                    storyState = StoryUiState.createMock()
                }
            },
            onCreateCharacter = {
                val nextCharacterState = characterCreationState.createCharacter()
                characterCreationState = nextCharacterState
                navigationState = navigationState.withCharacterAvailability(
                    nextCharacterState.createdCharacter != null,
                )
                if (nextCharacterState.createdCharacter != null) {
                    storyState = StoryUiState.createMock()
                }
            },
            onPendingActionChange = { rawInput ->
                storyState = storyState.withActionInput(rawInput)
            },
            onQuickActionSelected = { actionType ->
                storyState = storyState.withSelectedActionType(actionType)
            },
            onSubmitAction = {
                coroutineScope.launch {
                    storyState = storyState.copy(isGeneratingNarration = true)
                    storyState = storyState.submitAction(
                        character = characterCreationState.createdCharacter,
                        actionResolver = actionResolver,
                        narrationOrchestrator = narrationOrchestrator,
                    ).copy(isGeneratingNarration = false)
                }
            },
        )
    }
}
