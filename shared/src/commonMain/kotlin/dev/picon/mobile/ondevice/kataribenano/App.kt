package dev.picon.mobile.ondevice.kataribenano

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.picon.mobile.ondevice.kataribenano.memory.semantic.MemoryBackendState
import dev.picon.mobile.ondevice.kataribenano.memory.semantic.MemoryService
import dev.picon.mobile.ondevice.kataribenano.modelsetup.engine.LocalModelManager
import dev.picon.mobile.ondevice.kataribenano.narration.engine.FakeLocalNarrator
import dev.picon.mobile.ondevice.kataribenano.narration.engine.LocalNarrator
import dev.picon.mobile.ondevice.kataribenano.ui.screens.KataribeNanoAppRoot
import dev.picon.mobile.ondevice.kataribenano.ui.screens.MemorySetupUi
import dev.picon.mobile.ondevice.kataribenano.ui.theme.ArcaneConsoleTheme
import dev.picon.mobile.ondevice.kataribenano.ui.window.WindowFold
import kotlinx.coroutines.flow.MutableStateFlow

@Composable
@Preview
fun App(
    localNarrator: LocalNarrator = FakeLocalNarrator(),
    modelManager: LocalModelManager? = null,
    windowFold: WindowFold? = null,
    memoryService: MemoryService? = null,
) {
    ArcaneConsoleTheme {
        val viewModel =
            viewModel {
                KataribeNanoAppViewModel(
                    localNarrator,
                    modelManager,
                    memory = GameMemoryDependencies(service = memoryService),
                )
            }
        val memoryFlow = remember(memoryService) { memoryService?.state ?: MutableStateFlow(MemoryBackendState()) }
        val memoryState by memoryFlow.collectAsStateWithLifecycle()
        val navigationState by viewModel.navigationState.collectAsStateWithLifecycle()
        val modelSetupState by viewModel.modelSetupState.collectAsStateWithLifecycle()
        val characterCreationState by viewModel.characterCreationState.collectAsStateWithLifecycle()
        val storyState by viewModel.storyState.collectAsStateWithLifecycle()
        val lastRetrievalDebug by viewModel.lastRetrievalDebug.collectAsStateWithLifecycle()
        val languageState by viewModel.languageState.collectAsStateWithLifecycle()

        KataribeNanoAppRoot(
            navigationState = navigationState,
            memorySetup =
                memoryService?.let {
                    MemorySetupUi(memoryState, viewModel::onPrepareSemanticMemory, languageState.effectiveLanguage)
                },
            modelSetupState = modelSetupState,
            characterCreationState = characterCreationState,
            storyState = storyState,
            languageState = languageState,
            currentCharacter = characterCreationState.createdCharacter,
            onNavigate = viewModel::navigateTo,
            onScanModel = viewModel::onScanModel,
            onLoadModel = viewModel::loadModel,
            onDownloadModel = viewModel::downloadModel,
            onDeleteModel = viewModel::deleteModel,
            onOpenModelSheet = viewModel::onOpenModelSheet,
            onCloseModelSheet = viewModel::onCloseModelSheet,
            onOpenCharacterSheet = viewModel::onOpenCharacterSheet,
            onCloseCharacterSheet = viewModel::onCloseCharacterSheet,
            onCancelCharacterCreation = viewModel::onCancelCharacterCreation,
            onCharacterNameChange = viewModel::onCharacterNameChange,
            onCharacterClassSelected = viewModel::onCharacterClassSelected,
            onRollCharacterStats = viewModel::onRollCharacterStats,
            onCreateCharacter = viewModel::onCreateCharacter,
            onPendingActionChange = viewModel::onPendingActionChange,
            onQuickActionSelected = viewModel::onQuickActionSelected,
            onSubmitAction = viewModel::onSubmitAction,
            onRetryPendingTurn = viewModel::onRetryPendingTurn,
            onLanguageSelectionChange = viewModel::setLanguageSelection,
            lastRetrievalDebug = lastRetrievalDebug,
            windowFold = windowFold,
        )
    }
}
