package dev.picon.mobile.ondevice.kataribenano.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import androidx.compose.ui.Modifier
import dev.picon.mobile.ondevice.kataribenano.DebugBuild
import dev.picon.mobile.ondevice.kataribenano.app.navigation.AppScreen
import dev.picon.mobile.ondevice.kataribenano.app.navigation.KataribeNanoNavigationState
import dev.picon.mobile.ondevice.kataribenano.character.model.CharacterClass
import dev.picon.mobile.ondevice.kataribenano.character.model.PlayerCharacter
import dev.picon.mobile.ondevice.kataribenano.modelsetup.model.ModelReadinessState
import dev.picon.mobile.ondevice.kataribenano.story.model.ActionType
import dev.picon.mobile.ondevice.kataribenano.story.model.Scene
import dev.picon.mobile.ondevice.kataribenano.ui.components.ActionChip
import dev.picon.mobile.ondevice.kataribenano.ui.components.AttributeRollBreakdownPanel
import dev.picon.mobile.ondevice.kataribenano.ui.components.BadgeTone
import dev.picon.mobile.ondevice.kataribenano.ui.components.CharacterLoadoutPanel
import dev.picon.mobile.ondevice.kataribenano.ui.components.CharacterStatsPanel
import dev.picon.mobile.ondevice.kataribenano.ui.components.ClassSelectionGrid
import dev.picon.mobile.ondevice.kataribenano.ui.components.DiceResultCard
import dev.picon.mobile.ondevice.kataribenano.ui.components.ModelStatusCard
import dev.picon.mobile.ondevice.kataribenano.ui.components.StatusBadge
import dev.picon.mobile.ondevice.kataribenano.ui.components.StoryLog
import dev.picon.mobile.ondevice.kataribenano.ui.components.TerminalButton
import dev.picon.mobile.ondevice.kataribenano.ui.components.TerminalButtonTone
import dev.picon.mobile.ondevice.kataribenano.ui.components.TerminalCard
import dev.picon.mobile.ondevice.kataribenano.ui.components.TerminalInput
import dev.picon.mobile.ondevice.kataribenano.memory.model.RetrievalExplanation
import dev.picon.mobile.ondevice.kataribenano.ui.model.CharacterCreationUiState
import dev.picon.mobile.ondevice.kataribenano.ui.model.MainMenuUiState
import dev.picon.mobile.ondevice.kataribenano.ui.model.ModelSetupUiState
import dev.picon.mobile.ondevice.kataribenano.ui.model.StoryUiState
import dev.picon.mobile.ondevice.kataribenano.ui.theme.ArcaneTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun KataribeNanoAppRoot(
    navigationState: KataribeNanoNavigationState,
    modelSetupState: ModelSetupUiState,
    characterCreationState: CharacterCreationUiState,
    storyState: StoryUiState,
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
    lastRetrievalDebug: List<RetrievalExplanation> = emptyList(),
    modifier: Modifier = Modifier,
) {
    val mainMenuState = MainMenuUiState(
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
            AppScreen.MAIN_MENU -> Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
                    .padding(ArcaneTheme.spacing.large),
                verticalArrangement = Arrangement.spacedBy(ArcaneTheme.spacing.large),
            ) {
                AppShellHeader(
                    navigationState = navigationState,
                    onNavigate = onNavigate,
                )
                MainMenuScreen(
                    state = mainMenuState,
                    currentCharacter = currentCharacter,
                    onStartGameClick = { onNavigate(AppScreen.STORY_GAMEPLAY) },
                    onModelCardClick = onOpenModelSheet,
                    onCharacterCardClick = onOpenCharacterSheet,
                )
            }
            AppScreen.STORY_GAMEPLAY -> StoryGameplayScreen(
                state = storyState,
                currentCharacter = currentCharacter,
                lastRetrievalDebug = lastRetrievalDebug,
                onActionChange = onPendingActionChange,
                onQuickActionSelected = onQuickActionSelected,
                onSubmitAction = onSubmitAction,
                onBackClick = { onNavigate(AppScreen.MAIN_MENU) },
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues),
            )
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
private fun AppShellHeader(
    navigationState: KataribeNanoNavigationState,
    onNavigate: (AppScreen) -> Unit,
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
                text = "Arcane command shell for the offline RPG MVP.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        },
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(ArcaneTheme.spacing.small),
        ) {
            AppScreen.entries.forEach { screen ->
                TerminalButton(
                    onClick = { onNavigate(screen) },
                    tone = if (screen == navigationState.currentScreen) {
                        TerminalButtonTone.PRIMARY
                    } else {
                        TerminalButtonTone.SECONDARY
                    },
                    enabled = screen != AppScreen.STORY_GAMEPLAY || navigationState.isStartGameEnabled,
                ) {
                    Text(
                        text = screen.displayLabel.uppercase(),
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
    onStartGameClick: () -> Unit,
    onModelCardClick: () -> Unit,
    onCharacterCardClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(ArcaneTheme.spacing.large),
    ) {
        ModelStatusCard(
            readinessState = state.modelReadinessState,
            modelDescriptor = state.selectedModel,
            modifier = Modifier.fillMaxWidth(),
            onClick = onModelCardClick,
        )
        CharacterStatusCard(
            currentCharacter = currentCharacter,
            modifier = Modifier.fillMaxWidth(),
            onClick = onCharacterCardClick,
        )
        Column(
            verticalArrangement = Arrangement.spacedBy(ArcaneTheme.spacing.small),
        ) {
            TerminalButton(
                onClick = onStartGameClick,
                enabled = state.isStartGameEnabled,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("START GAME")
            }
            Text(
                text = when {
                    state.isStartGameEnabled -> "The shell is ready to route into story gameplay."
                    !state.hasCreatedCharacter && state.modelReadinessState != ModelReadinessState.READY ->
                        "Seal a model and character dossier before opening story gameplay."
                    !state.hasCreatedCharacter -> "Seal a character dossier before opening story gameplay."
                    else -> "Seal a ready model before opening story gameplay."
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
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    TerminalCard(
        modifier = modifier.clickable(onClick = onClick),
        headlineContent = {
            Text(
                text = "[CHARACTER DOSSIER]",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
            )
        },
        supportingContent = currentCharacter?.let { character ->
            {
                Text(
                    text = "${character.name} — ${character.characterClass?.displayName ?: "Wanderer"}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        trailingContent = if (currentCharacter != null) {
            { StatusBadge(label = "READY", tone = BadgeTone.READY) }
        } else null,
    ) {
        if (currentCharacter != null) {
            val stats = currentCharacter.stats
            Text(
                text = "STR: ${stats.strength ?: "—"} · DEX: ${stats.dexterity ?: "—"} · CON: ${stats.constitution ?: "—"}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = "INT: ${stats.intelligence ?: "—"} · WIS: ${stats.wisdom ?: "—"} · CHA: ${stats.charisma ?: "—"}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
        } else {
            Text(
                text = "No operator is on record. Tap to create.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ModelSetupSheetContent(
    state: ModelSetupUiState,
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
                    Text("CLOSE")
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
                        text = "[MODEL LIFECYCLE]",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                },
                supportingContent = {
                    Text(
                        text = "Scan device, download, load, or remove the local model file.",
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
                    val spinnerLabel = if (state.readinessState == ModelReadinessState.LOADING) {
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
                        label = "SCAN DEVICE",
                        onClick = onScanModel,
                        selected = false,
                        enabled = state.canScanDevice,
                    )
                    ActionChip(
                        label = "DOWNLOAD MODEL",
                        onClick = onDownloadModel,
                        selected = state.readinessState == ModelReadinessState.DOWNLOADING,
                        enabled = state.canDownloadModel,
                    )
                    ActionChip(
                        label = "LOAD MODEL",
                        onClick = onLoadModel,
                        selected = state.isModelBusy,
                        enabled = state.canLoadModel,
                    )
                    ActionChip(
                        label = "DELETE MODEL",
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
@Composable
private fun CharacterCreationSheetContent(
    state: CharacterCreationUiState,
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
                    Text("CANCEL")
                }
                TerminalButton(
                    onClick = onCreateCharacter,
                    enabled = state.canCreateCharacter,
                ) {
                    Text("CREATE")
                }
            }
        }
        item {
            TerminalCard(
                headlineContent = {
                    Text(
                        text = "[CHARACTER CREATION]",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                },
                supportingContent = {
                    Text(
                        text = state.validationMessage
                            ?: "Select one class, roll six classic stats, inspect the preset loadout, and seal a valid dossier.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                },
            ) {
                TerminalInput(
                    value = state.characterName,
                    onValueChange = onNameChange,
                    label = "Character Name",
                    placeholder = "Name the next operator of the archive.",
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
                    Text("ROLL STATS")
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
                supportingText = if (state.rolledStats.isComplete()) {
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

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun StoryGameplayScreen(
    state: StoryUiState,
    currentCharacter: PlayerCharacter?,
    lastRetrievalDebug: List<RetrievalExplanation>,
    onActionChange: (String) -> Unit,
    onQuickActionSelected: (ActionType) -> Unit,
    onSubmitAction: () -> Unit,
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var isDossierOpen by remember { mutableStateOf(false) }
    var isPromptSheetOpen by remember { mutableStateOf(false) }
    var isLoreDebugOpen by remember { mutableStateOf(false) }
    val clipboardManager = LocalClipboardManager.current

    Column(modifier = modifier.imePadding()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    horizontal = ArcaneTheme.spacing.large,
                    vertical = ArcaneTheme.spacing.small,
                ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(ArcaneTheme.spacing.medium),
        ) {
            TerminalButton(
                onClick = onBackClick,
                tone = TerminalButtonTone.SECONDARY,
            ) {
                Text("< BACK")
            }
            Text(
                text = "STORY GAMEPLAY",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
            )
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(horizontal = ArcaneTheme.spacing.large),
            verticalArrangement = Arrangement.spacedBy(ArcaneTheme.spacing.medium),
        ) {
            SceneHeaderCard(scene = state.scene, modifier = Modifier.fillMaxWidth())
            val logListState = rememberLazyListState()
            LaunchedEffect(state.storyLog.size) {
                logListState.animateScrollToItem(Int.MAX_VALUE)
            }
            var isDiceExpanded by remember(state.storyLog.size) { mutableStateOf(false) }
            val resolution = state.latestResolution
            val diceResolution = resolution?.diceResolution
            LazyColumn(
                state = logListState,
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(bottom = ArcaneTheme.spacing.small),
                verticalArrangement = Arrangement.spacedBy(ArcaneTheme.spacing.medium),
            ) {
                item(key = "storyLog") {
                    StoryLog(
                        entries = state.storyLog,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                if (resolution != null && diceResolution != null) {
                    item(key = "dice") {
                        if (isDiceExpanded) {
                            DiceResultCard(
                                formula = "1d20 ${modifierLabel(diceResolution.roll.modifier)}",
                                result = diceResolution,
                                outcomeLabel = if (resolution.success) "Success" else "Failure",
                                difficultyClass = resolution.difficultyClass,
                                success = resolution.success,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { isDiceExpanded = false },
                            )
                        } else {
                            TerminalCard(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { isDiceExpanded = true },
                                headlineContent = {
                                    Text(
                                        text = "[ROLL RESOLUTION]",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                },
                                trailingContent = {
                                    StatusBadge(
                                        label = if (resolution.success) "SUCCESS" else "FAILURE",
                                        tone = if (resolution.success) BadgeTone.READY else BadgeTone.ERROR,
                                    )
                                },
                            ) {
                                val dcText = resolution.difficultyClass?.let { dc -> " vs DC $dc" } ?: ""
                                Text(
                                    text = "${diceResolution.total}$dcText",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                )
                                Text(
                                    text = "Tap to expand",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        }
        DeclareActionSection(
            state = state,
            currentCharacter = currentCharacter,
            onActionChange = onActionChange,
            onQuickActionSelected = onQuickActionSelected,
            onSubmitAction = onSubmitAction,
            onOpenDossier = { isDossierOpen = true },
            onOpenPromptPreview = { isPromptSheetOpen = true },
            onOpenLoreDebug = if (DebugBuild.enabled) { { isLoreDebugOpen = true } } else null,
            onCopyStoryLog = if (DebugBuild.enabled) {
                {
                    val logText = state.storyLog.joinToString("\n---\n") { it.text }
                    clipboardManager.setText(AnnotatedString(logText))
                }
            } else null,
        )
    }

    if (isDossierOpen) {
        ModalBottomSheet(
            onDismissRequest = { isDossierOpen = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            shape = RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp),
        ) {
            DossierSheetContent(
                character = currentCharacter,
                onDismiss = { isDossierOpen = false },
            )
        }
    }

    if (isPromptSheetOpen) {
        ModalBottomSheet(
            onDismissRequest = { isPromptSheetOpen = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            shape = RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp),
        ) {
            PromptPreviewSheetContent(
                prompt = state.latestPrompt,
                onDismiss = { isPromptSheetOpen = false },
                onCopyPrompt = if (DebugBuild.enabled) {
                    { clipboardManager.setText(AnnotatedString(state.latestPrompt)) }
                } else null,
            )
        }
    }

    if (DebugBuild.enabled && isLoreDebugOpen) {
        ModalBottomSheet(
            onDismissRequest = { isLoreDebugOpen = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            shape = RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp),
        ) {
            LoreDebugSheetContent(
                entries = lastRetrievalDebug,
                onDismiss = { isLoreDebugOpen = false },
                onCopyLore = {
                    val text = lastRetrievalDebug.joinToString("\n---\n") { ex ->
                        "[${ex.entryId}] (${ex.mode})\n" +
                            "keyword=${ex.keywordScore} | semantic=${ex.semanticScore} | final=${ex.finalScore}"
                    }
                    clipboardManager.setText(AnnotatedString(text))
                },
            )
        }
    }
}

@Composable
private fun SceneHeaderCard(scene: Scene, modifier: Modifier = Modifier) {
    var isExpanded by remember { mutableStateOf(false) }
    TerminalCard(
        modifier = modifier.clickable { isExpanded = !isExpanded },
        headlineContent = {
            Text(
                text = "[CURRENT SCENE]",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
            )
        },
        supportingContent = {
            Text(
                text = scene.title,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.secondary,
            )
        },
    ) {
        if (isExpanded) {
            Text(
                text = scene.description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            if (scene.suggestedTargets.isNotEmpty()) {
                Text(
                    text = "Targets: ${scene.suggestedTargets.joinToString { it.displayName }}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            Text(
                text = "Tap to expand scene details",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DeclareActionSection(
    state: StoryUiState,
    currentCharacter: PlayerCharacter?,
    onActionChange: (String) -> Unit,
    onQuickActionSelected: (ActionType) -> Unit,
    onSubmitAction: () -> Unit,
    onOpenDossier: () -> Unit,
    onOpenPromptPreview: () -> Unit,
    onOpenLoreDebug: (() -> Unit)? = null,
    onCopyStoryLog: (() -> Unit)? = null,
) {
    TerminalCard(
        modifier = Modifier
            .fillMaxWidth()
            .padding(ArcaneTheme.spacing.large),
        headlineContent = {
            Text(
                text = "[DECLARE ACTION]",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
            )
        },
        supportingContent = state.validationMessage?.let { msg ->
            {
                Text(
                    text = msg,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
    ) {
        TerminalInput(
            value = state.actionInput,
            onValueChange = onActionChange,
            label = "Action Input",
            placeholder = "Describe what your character attempts next.",
            modifier = Modifier.fillMaxWidth(),
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(ArcaneTheme.spacing.small),
            verticalArrangement = Arrangement.spacedBy(ArcaneTheme.spacing.small),
        ) {
            ActionType.entries.forEach { actionType ->
                ActionChip(
                    label = actionType.displayLabel,
                    onClick = { onQuickActionSelected(actionType) },
                    selected = state.selectedActionType == actionType,
                )
            }
        }
        if (state.isGeneratingNarration) {
            Text(
                text = "NARRATOR GENERATING...",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.secondary,
            )
        }
        Column(
            verticalArrangement = Arrangement.spacedBy(ArcaneTheme.spacing.small),
        ) {
            if (onOpenLoreDebug != null || onCopyStoryLog != null) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(ArcaneTheme.spacing.small),
                ) {
                    if (onOpenLoreDebug != null) {
                        TerminalButton(
                            onClick = onOpenLoreDebug,
                            tone = TerminalButtonTone.SECONDARY,
                        ) {
                            Text("LORE")
                        }
                    }
                    if (onCopyStoryLog != null) {
                        TerminalButton(
                            onClick = onCopyStoryLog,
                            tone = TerminalButtonTone.SECONDARY,
                        ) {
                            Text("COPY LOG")
                        }
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(ArcaneTheme.spacing.small),
                ) {
                    TerminalButton(
                        onClick = onOpenDossier,
                        tone = TerminalButtonTone.SECONDARY,
                        enabled = currentCharacter != null,
                    ) {
                        Text("DOSSIER")
                    }
                    TerminalButton(
                        onClick = onOpenPromptPreview,
                        tone = TerminalButtonTone.SECONDARY,
                    ) {
                        Text("PROMPT")
                    }
                }
                TerminalButton(
                    onClick = onSubmitAction,
                    enabled = state.canSubmitAction && currentCharacter != null && !state.isGeneratingNarration,
                ) {
                    Text("RESOLVE ACTION")
                }
            }
        }
    }
}

@Composable
private fun DossierSheetContent(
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
                    Text(
                        text = "STR: ${stats.strength ?: "—"} · DEX: ${stats.dexterity ?: "—"} · CON: ${stats.constitution ?: "—"}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "INT: ${stats.intelligence ?: "—"} · WIS: ${stats.wisdom ?: "—"} · CHA: ${stats.charisma ?: "—"}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "Weapon: ${character.loadout.startingWeapon}",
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
private fun PromptPreviewSheetContent(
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
private fun LoreDebugSheetContent(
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

private fun modifierLabel(modifier: Int): String {
    return if (modifier >= 0) "+$modifier" else modifier.toString()
}

private val AppScreen.displayLabel: String
    get() = when (this) {
        AppScreen.MAIN_MENU -> "Main Menu"
        AppScreen.STORY_GAMEPLAY -> "Story Gameplay"
    }

private val ActionType.displayLabel: String
    get() = when (this) {
        ActionType.ATTACK -> "Attack"
        ActionType.INSPECT -> "Inspect"
        ActionType.TALK -> "Talk"
        ActionType.USE_ITEM -> "Use Item"
        ActionType.CAST_SPELL -> "Cast Spell"
        ActionType.SNEAK -> "Sneak"
        ActionType.CUSTOM -> "Custom"
    }
