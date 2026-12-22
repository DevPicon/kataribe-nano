package dev.picon.mobile.ondevice.kataribenano.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dev.picon.mobile.ondevice.kataribenano.app.navigation.AppScreen
import dev.picon.mobile.ondevice.kataribenano.app.navigation.KataribeNanoNavigationState
import dev.picon.mobile.ondevice.kataribenano.character.model.CharacterClass
import dev.picon.mobile.ondevice.kataribenano.character.model.PlayerCharacter
import dev.picon.mobile.ondevice.kataribenano.memory.model.RetrievalExplanation
import dev.picon.mobile.ondevice.kataribenano.modelsetup.model.ModelReadinessState
import dev.picon.mobile.ondevice.kataribenano.settings.AppLanguageSelection
import dev.picon.mobile.ondevice.kataribenano.settings.AppLanguageState
import dev.picon.mobile.ondevice.kataribenano.settings.AppStrings
import dev.picon.mobile.ondevice.kataribenano.settings.RELEASED_LANGUAGES
import dev.picon.mobile.ondevice.kataribenano.story.model.ActionType
import dev.picon.mobile.ondevice.kataribenano.ui.components.ActionChip
import dev.picon.mobile.ondevice.kataribenano.ui.components.AttributeRollBreakdownPanel
import dev.picon.mobile.ondevice.kataribenano.ui.components.BadgeTone
import dev.picon.mobile.ondevice.kataribenano.ui.components.CharacterLoadoutPanel
import dev.picon.mobile.ondevice.kataribenano.ui.components.CharacterStatsPanel
import dev.picon.mobile.ondevice.kataribenano.ui.components.ClassSelectionGrid
import dev.picon.mobile.ondevice.kataribenano.ui.components.ModelStatusCard
import dev.picon.mobile.ondevice.kataribenano.ui.components.StatusBadge
import dev.picon.mobile.ondevice.kataribenano.ui.components.TerminalButton
import dev.picon.mobile.ondevice.kataribenano.ui.components.TerminalButtonTone
import dev.picon.mobile.ondevice.kataribenano.ui.components.TerminalCard
import dev.picon.mobile.ondevice.kataribenano.ui.components.TerminalInput
import dev.picon.mobile.ondevice.kataribenano.ui.model.CharacterCreationUiState
import dev.picon.mobile.ondevice.kataribenano.ui.model.MainMenuUiState
import dev.picon.mobile.ondevice.kataribenano.ui.model.ModelSetupUiState
import dev.picon.mobile.ondevice.kataribenano.ui.model.StoryUiState
import dev.picon.mobile.ondevice.kataribenano.ui.theme.ArcaneTheme
import dev.picon.mobile.ondevice.kataribenano.ui.window.WindowFold
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@Suppress("LongParameterList", "LongMethod")
@Composable
fun KataribeNanoAppRoot(
    navigationState: KataribeNanoNavigationState,
    modelSetupState: ModelSetupUiState,
    characterCreationState: CharacterCreationUiState,
    storyState: StoryUiState,
    languageState: AppLanguageState,
    currentCharacter: PlayerCharacter?,
    onNavigate: (AppScreen) -> Unit,
    onScanModel: () -> Unit,
    onLoadModel: () -> Unit,
    onDownloadModel: () -> Unit,
    onDeleteModel: () -> Unit,
    onOpenModelSheet: () -> Unit,
    onCloseModelSheet: () -> Unit,
    onOpenCharacterSheet: () -> Unit,
    onCloseCharacterSheet: () -> Unit,
    onCancelCharacterCreation: () -> Unit,
    onCharacterNameChange: (String) -> Unit,
    onCharacterClassSelected: (CharacterClass) -> Unit,
    onRollCharacterStats: () -> Unit,
    onCreateCharacter: () -> Unit,
    onPendingActionChange: (String) -> Unit,
    onQuickActionSelected: (ActionType) -> Unit,
    onSubmitAction: () -> Unit,
    onLanguageSelectionChange: (AppLanguageSelection) -> Unit,
    lastRetrievalDebug: List<RetrievalExplanation> = emptyList(),
    modifier: Modifier = Modifier,
    windowFold: WindowFold? = null,
    onRetryPendingTurn: () -> Unit = {},
    memorySetup: MemorySetupUi? = null,
) {
    val strings = AppStrings.forLanguage(languageState.effectiveLanguage)
    val mainMenuState =
        MainMenuUiState(
            modelReadinessState = navigationState.modelReadinessState,
            hasCreatedCharacter = navigationState.hasCreatedCharacter,
            isStartGameEnabled = navigationState.isStartGameEnabled,
            selectedModel = modelSetupState.selectedModel,
        )

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
    ) { paddingValues ->
        when (navigationState.currentScreen) {
            AppScreen.MAIN_MENU -> {
                Column(
                    modifier =
                        Modifier
                            .fillMaxSize()
                            .padding(paddingValues)
                            .padding(ArcaneTheme.spacing.large),
                    verticalArrangement = Arrangement.spacedBy(ArcaneTheme.spacing.large),
                ) {
                    AppShellHeader(
                        navigationState = navigationState,
                        onNavigate = onNavigate,
                        strings = strings,
                    )
                    MainMenuScreen(
                        state = mainMenuState,
                        currentCharacter = currentCharacter,
                        strings = strings,
                        onStartGameClick = { onNavigate(AppScreen.STORY_GAMEPLAY) },
                        turnState = storyState,
                        memorySetup = memorySetup,
                        waitLabels = GameplayLabels.forLanguage(languageState.effectiveLanguage).wait,
                        onModelCardClick = onOpenModelSheet,
                        onCharacterCardClick = onOpenCharacterSheet,
                    )
                }
            }

            AppScreen.STORY_GAMEPLAY -> {
                StoryGameplayScreen(
                    state = storyState,
                    currentCharacter = currentCharacter,
                    strings = strings,
                    lastRetrievalDebug = lastRetrievalDebug,
                    windowFold = windowFold,
                    language = languageState.effectiveLanguage,
                    actions =
                        StoryGameplayActions(
                            onActionChange = onPendingActionChange,
                            onQuickActionSelected = onQuickActionSelected,
                            onSubmitAction = onSubmitAction,
                            onRetryPendingTurn = onRetryPendingTurn,
                            onBackClick = { onNavigate(AppScreen.MAIN_MENU) },
                        ),
                    modifier =
                        Modifier
                            .fillMaxSize()
                            .padding(paddingValues),
                )
            }

            AppScreen.SETTINGS -> {
                SettingsScreen(
                    languageState = languageState,
                    strings = strings,
                    onLanguageSelectionChange = onLanguageSelectionChange,
                    modifier =
                        Modifier
                            .fillMaxSize()
                            .padding(paddingValues),
                )
            }
        }
    }

    if (navigationState.isModelSheetOpen) {
        ModalBottomSheet(
            onDismissRequest = onCloseModelSheet,
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            shape = RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp),
        ) {
            ModelSetupSheetContent(
                state = modelSetupState,
                strings = strings,
                onScanModel = onScanModel,
                onDownloadModel = onDownloadModel,
                onLoadModel = onLoadModel,
                onDeleteModel = onDeleteModel,
                onDismiss = onCloseModelSheet,
            )
        }
    }

    if (navigationState.isCharacterSheetOpen) {
        ModalBottomSheet(
            onDismissRequest = onCancelCharacterCreation,
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            shape = RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp),
        ) {
            CharacterCreationSheetContent(
                state = characterCreationState,
                strings = strings,
                onNameChange = onCharacterNameChange,
                onClassSelected = onCharacterClassSelected,
                onRollStats = onRollCharacterStats,
                onCreateCharacter = onCreateCharacter,
                onCancel = onCancelCharacterCreation,
            )
        }
    }
}

@Composable
private fun SettingsScreen(
    languageState: AppLanguageState,
    strings: AppStrings,
    onLanguageSelectionChange: (AppLanguageSelection) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier =
            modifier
                .verticalScroll(rememberScrollState())
                .padding(ArcaneTheme.spacing.large),
        verticalArrangement = Arrangement.spacedBy(ArcaneTheme.spacing.large),
    ) {
        TerminalCard(
            headlineContent = {
                Text(
                    text = "[${strings.settings}]",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
            },
            supportingContent = {
                Text(
                    text = strings.languageDescription,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            },
        ) {
            Text(
                text = "${strings.language}: ${languageState.effectiveLanguage.languageTag.uppercase()}",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            // A single released language leaves nothing to choose.
            val choices = if (RELEASED_LANGUAGES.size > 1) AppLanguageSelection.entries else emptyList()
            choices.forEach { selection ->
                TerminalButton(
                    onClick = { onLanguageSelectionChange(selection) },
                    modifier = Modifier.fillMaxWidth(),
                    tone =
                        if (selection == languageState.selection) {
                            TerminalButtonTone.PRIMARY
                        } else {
                            TerminalButtonTone.SECONDARY
                        },
                ) {
                    Text(languageSelectionLabel(selection, strings))
                }
            }
        }
    }
}

private fun languageSelectionLabel(
    selection: AppLanguageSelection,
    strings: AppStrings,
): String =
    when (selection) {
        AppLanguageSelection.SYSTEM -> strings.systemDefault
        AppLanguageSelection.ENGLISH -> "English"
        AppLanguageSelection.SPANISH -> "Español"
        AppLanguageSelection.PORTUGUESE_BRAZIL -> "Português (Brasil)"
    }

@Composable
private fun AppShellHeader(
    navigationState: KataribeNanoNavigationState,
    onNavigate: (AppScreen) -> Unit,
    strings: AppStrings,
) {
    TerminalCard(
        headlineContent = {
            Text(
                text = "[KATARIBE NANO]",
                style = MaterialTheme.typography.displayMedium,
                color = MaterialTheme.colorScheme.primary,
            )
        },
        supportingContent = {
            Text(
                text = strings.appDescription,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        },
    ) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(ArcaneTheme.spacing.small),
        ) {
            AppScreen.entries.forEach { screen ->
                TerminalButton(
                    onClick = { onNavigate(screen) },
                    tone =
                        if (screen == navigationState.currentScreen) {
                            TerminalButtonTone.PRIMARY
                        } else {
                            TerminalButtonTone.SECONDARY
                        },
                    enabled = screen != AppScreen.STORY_GAMEPLAY || navigationState.isStartGameEnabled,
                ) {
                    Text(
                        text = screen.displayLabel(strings).uppercase(),
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
        }
    }
}

@Composable
private fun MainMenuScreen(
    state: MainMenuUiState,
    currentCharacter: PlayerCharacter?,
    strings: AppStrings,
    onStartGameClick: () -> Unit,
    onModelCardClick: () -> Unit,
    onCharacterCardClick: () -> Unit,
    turnState: StoryUiState,
    waitLabels: NarrationWaitLabels,
    memorySetup: MemorySetupUi?,
) {
    Column(
        modifier =
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(ArcaneTheme.spacing.large),
    ) {
        if (turnState.turnWork != null) {
            Text(waitLabels.pendingSession, style = MaterialTheme.typography.bodyMedium)
        }
        ModelStatusCard(
            readinessState = state.modelReadinessState,
            modelDescriptor = state.selectedModel,
            modifier = Modifier.fillMaxWidth(),
            onClick = if (turnState.canChangeModel) onModelCardClick else null,
        )
        CharacterStatusCard(
            currentCharacter = currentCharacter,
            strings = strings,
            modifier = Modifier.fillMaxWidth(),
            onClick = onCharacterCardClick,
            enabled = turnState.turnWork == null,
        )
        memorySetup?.let { setup ->
            MemorySetupCard(setup, turnState.canChangeModel)
        }
        Column(
            verticalArrangement = Arrangement.spacedBy(ArcaneTheme.spacing.small),
        ) {
            TerminalButton(
                onClick = onStartGameClick,
                enabled = state.isStartGameEnabled,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(strings.startGame)
            }
            Text(
                text =
                    when {
                        state.isStartGameEnabled -> {
                            "The shell is ready to route into story gameplay."
                        }

                        !state.hasCreatedCharacter && state.modelReadinessState != ModelReadinessState.READY -> {
                            "Seal a model and character dossier before opening story gameplay."
                        }

                        !state.hasCreatedCharacter -> {
                            "Seal a character dossier before opening story gameplay."
                        }

                        else -> {
                            "Seal a ready model before opening story gameplay."
                        }
                    },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun CharacterStatusCard(
    currentCharacter: PlayerCharacter?,
    strings: AppStrings,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    enabled: Boolean = true,
) {
    TerminalCard(
        modifier = modifier.clickable(enabled = enabled, onClick = onClick),
        headlineContent = {
            Text(
                text = strings.characterDossier,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
            )
        },
        supportingContent =
            currentCharacter?.let { character ->
                {
                    Text(
                        text = "${character.name} — ${character.characterClass?.displayName ?: "Wanderer"}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            },
        trailingContent =
            if (currentCharacter != null) {
                { StatusBadge(label = strings.ready, tone = BadgeTone.READY) }
            } else {
                null
            },
    ) {
        if (currentCharacter != null) {
            val stats = currentCharacter.stats
            val firstStatsLine =
                "STR: ${stats.strength ?: "—"} · DEX: ${stats.dexterity ?: "—"} · " +
                    "CON: ${stats.constitution ?: "—"}"
            val secondStatsLine =
                "INT: ${stats.intelligence ?: "—"} · WIS: ${stats.wisdom ?: "—"} · " +
                    "CHA: ${stats.charisma ?: "—"}"
            Text(
                text = firstStatsLine,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = secondStatsLine,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
        } else {
            Text(
                text = strings.noOperator,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Suppress("LongMethod")
@Composable
private fun ModelSetupSheetContent(
    state: ModelSetupUiState,
    strings: AppStrings,
    onScanModel: () -> Unit,
    onDownloadModel: () -> Unit,
    onLoadModel: () -> Unit,
    onDeleteModel: () -> Unit,
    onDismiss: () -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(ArcaneTheme.spacing.large),
        verticalArrangement = Arrangement.spacedBy(ArcaneTheme.spacing.large),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
            ) {
                TerminalButton(
                    onClick = onDismiss,
                    tone = TerminalButtonTone.SECONDARY,
                ) {
                    Text(strings.close)
                }
            }
        }
        item {
            ModelStatusCard(
                readinessState = state.readinessState,
                modelDescriptor = state.selectedModel,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        item {
            TerminalCard(
                headlineContent = {
                    Text(
                        text = strings.modelLifecycle,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                },
                supportingContent = {
                    Text(
                        text = strings.modelLifecycleDescription,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                },
            ) {
                Text(
                    text = state.statusMessage,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                if (state.isModelBusy) {
                    Spacer(modifier = Modifier.height(ArcaneTheme.spacing.small))
                    val spinnerFrames = listOf("—", "\\", "|", "/")
                    var frameIndex by remember { mutableStateOf(0) }
                    LaunchedEffect(state.readinessState) {
                        while (true) {
                            delay(150)
                            frameIndex = (frameIndex + 1) % spinnerFrames.size
                        }
                    }
                    val spinnerLabel =
                        if (state.readinessState == ModelReadinessState.LOADING) {
                            "LOADING MODEL..."
                        } else {
                            "VERIFYING INTEGRITY..."
                        }
                    Text(
                        text = "${spinnerFrames[frameIndex]} $spinnerLabel",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                Spacer(modifier = Modifier.height(ArcaneTheme.spacing.medium))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(ArcaneTheme.spacing.small),
                    verticalArrangement = Arrangement.spacedBy(ArcaneTheme.spacing.small),
                ) {
                    ActionChip(
                        label = strings.scanDevice,
                        onClick = onScanModel,
                        selected = false,
                        enabled = state.canScanDevice,
                    )
                    ActionChip(
                        label = strings.downloadModel,
                        onClick = onDownloadModel,
                        selected = state.readinessState == ModelReadinessState.DOWNLOADING,
                        enabled = state.canDownloadModel,
                    )
                    ActionChip(
                        label = strings.loadModel,
                        onClick = onLoadModel,
                        selected = state.isModelBusy,
                        enabled = state.canLoadModel,
                    )
                    ActionChip(
                        label = strings.deleteModel,
                        onClick = onDeleteModel,
                        selected = false,
                        enabled = state.canDeleteModel,
                    )
                }
                if (state.readinessState == ModelReadinessState.DOWNLOADING) {
                    Spacer(modifier = Modifier.height(ArcaneTheme.spacing.small))
                    val progress = state.downloadProgress
                    if (progress != null) {
                        LinearProgressIndicator(
                            progress = { progress },
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Text(
                            text = "${(progress * 100).toInt()}%",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }
                }
            }
        }
        item {
            Spacer(modifier = Modifier.height(ArcaneTheme.spacing.medium))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Suppress("LongMethod")
@Composable
private fun CharacterCreationSheetContent(
    state: CharacterCreationUiState,
    strings: AppStrings,
    onNameChange: (String) -> Unit,
    onClassSelected: (CharacterClass) -> Unit,
    onRollStats: () -> Unit,
    onCreateCharacter: () -> Unit,
    onCancel: () -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(ArcaneTheme.spacing.large),
        verticalArrangement = Arrangement.spacedBy(ArcaneTheme.spacing.large),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TerminalButton(
                    onClick = onCancel,
                    tone = TerminalButtonTone.SECONDARY,
                ) {
                    Text(strings.cancel)
                }
                TerminalButton(
                    onClick = onCreateCharacter,
                    enabled = state.canCreateCharacter,
                ) {
                    Text(strings.create)
                }
            }
        }
        item {
            TerminalCard(
                headlineContent = {
                    Text(
                        text = strings.characterCreation,
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                },
                supportingContent = {
                    Text(
                        text =
                            state.validationMessage ?: "Select one class, roll six classic stats, " +
                                "inspect the preset loadout, and seal a valid dossier.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                },
            ) {
                TerminalInput(
                    value = state.characterName,
                    onValueChange = { input -> input.take(40).also(onNameChange) },
                    label = strings.characterName,
                    placeholder = strings.characterNamePlaceholder,
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                ClassSelectionGrid(
                    classes = CharacterClass.entries,
                    selectedClass = state.selectedClass,
                    onClassSelected = onClassSelected,
                    modifier = Modifier.fillMaxWidth(),
                )
                TerminalButton(
                    onClick = onRollStats,
                    tone = TerminalButtonTone.SECONDARY,
                ) {
                    Text(strings.rollStats)
                }
            }
        }
        item {
            CharacterLoadoutPanel(
                loadout = state.selectedLoadout,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        item {
            CharacterStatsPanel(
                stats = state.rolledStats,
                supportingText =
                    if (state.rolledStats.isComplete()) {
                        "Final attribute scores are ready for character assembly."
                    } else {
                        "Roll stats to generate Strength, Dexterity, Constitution, Intelligence, Wisdom, and Charisma."
                    },
                modifier = Modifier.fillMaxWidth(),
            )
        }
        item {
            AttributeRollBreakdownPanel(
                rolls = state.statRolls,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        item {
            Spacer(modifier = Modifier.height(ArcaneTheme.spacing.medium))
        }
    }
}

@Composable
internal fun DossierSheetContent(
    character: PlayerCharacter?,
    onDismiss: () -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(ArcaneTheme.spacing.large),
        verticalArrangement = Arrangement.spacedBy(ArcaneTheme.spacing.large),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
            ) {
                TerminalButton(
                    onClick = onDismiss,
                    tone = TerminalButtonTone.SECONDARY,
                ) {
                    Text("CLOSE")
                }
            }
        }
        item {
            if (character == null) {
                Text(
                    text = "No operator on record.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                TerminalCard(
                    headlineContent = {
                        Text(
                            text = "[ACTIVE DOSSIER]",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    },
                    supportingContent = {
                        Text(
                            text = "${character.name} the ${character.characterClass?.displayName ?: "Wanderer"}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    },
                ) {
                    val stats = character.stats
                    val firstStatsLine =
                        "STR: ${stats.strength ?: "—"} · DEX: ${stats.dexterity ?: "—"} · " +
                            "CON: ${stats.constitution ?: "—"}"
                    val secondStatsLine =
                        "INT: ${stats.intelligence ?: "—"} · WIS: ${stats.wisdom ?: "—"} · " +
                            "CHA: ${stats.charisma ?: "—"}"
                    Text(
                        text = firstStatsLine,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = secondStatsLine,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "Carrying: ${character.carriedItems.joinToString { it.name }}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "Abilities: ${character.loadout.startingAbilities.joinToString()}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        item {
            Spacer(modifier = Modifier.height(ArcaneTheme.spacing.medium))
        }
    }
}

@Composable
internal fun PromptPreviewSheetContent(
    prompt: String,
    onDismiss: () -> Unit,
    onCopyPrompt: (() -> Unit)? = null,
) {
    LazyColumn(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(ArcaneTheme.spacing.large),
        verticalArrangement = Arrangement.spacedBy(ArcaneTheme.spacing.large),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = if (onCopyPrompt != null) Arrangement.SpaceBetween else Arrangement.End,
            ) {
                if (onCopyPrompt != null) {
                    TerminalButton(
                        onClick = onCopyPrompt,
                        tone = TerminalButtonTone.SECONDARY,
                    ) {
                        Text("COPY PROMPT")
                    }
                }
                TerminalButton(
                    onClick = onDismiss,
                    tone = TerminalButtonTone.SECONDARY,
                ) {
                    Text("CLOSE")
                }
            }
        }
        item {
            TerminalCard(
                headlineContent = {
                    Text(
                        text = "[PROMPT PREVIEW]",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                },
                supportingContent = {
                    Text(
                        text = "Default prompt builder format: MARKDOWN_SECTIONS",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                },
            ) {
                if (prompt.isBlank()) {
                    Text(
                        text = "No prompt generated yet. Resolve an action to see the narrator prompt.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    Text(
                        text = prompt,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }
        item {
            Spacer(modifier = Modifier.height(ArcaneTheme.spacing.medium))
        }
    }
}

@Composable
internal fun LoreDebugSheetContent(
    entries: List<RetrievalExplanation>,
    onDismiss: () -> Unit,
    onCopyLore: () -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(ArcaneTheme.spacing.large),
        verticalArrangement = Arrangement.spacedBy(ArcaneTheme.spacing.large),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                TerminalButton(
                    onClick = onCopyLore,
                    tone = TerminalButtonTone.SECONDARY,
                ) {
                    Text("COPY LORE")
                }
                TerminalButton(
                    onClick = onDismiss,
                    tone = TerminalButtonTone.SECONDARY,
                ) {
                    Text("CLOSE")
                }
            }
        }
        item {
            TerminalCard(
                headlineContent = {
                    Text(
                        text = "[LORE DEBUG]",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                },
                supportingContent = {
                    Text(
                        text = "Retrieval explanations from the last resolved action.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                },
            ) {
                if (entries.isEmpty()) {
                    Text(
                        text = "No lore retrieved. Resolve an action to see retrieval results.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    entries.forEach { ex ->
                        Spacer(modifier = Modifier.height(ArcaneTheme.spacing.small))
                        Text(
                            text = "[${ex.entryId}]  ${ex.mode}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            text = "keyword=${ex.keywordScore}  semantic=${ex.semanticScore}  final=${ex.finalScore}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
        }
        item {
            Spacer(modifier = Modifier.height(ArcaneTheme.spacing.medium))
        }
    }
}

private fun AppScreen.displayLabel(strings: AppStrings): String =
    when (this) {
        AppScreen.MAIN_MENU -> strings.mainMenu
        AppScreen.STORY_GAMEPLAY -> strings.storyGameplay
        AppScreen.SETTINGS -> strings.settings
    }
