package dev.picon.mobile.ondevice.kataribenano.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import dev.picon.mobile.ondevice.kataribenano.app.navigation.AppScreen
import dev.picon.mobile.ondevice.kataribenano.app.navigation.KataribeNanoNavigationState
import dev.picon.mobile.ondevice.kataribenano.modelsetup.model.ModelReadinessState
import dev.picon.mobile.ondevice.kataribenano.character.model.CharacterClass
import dev.picon.mobile.ondevice.kataribenano.character.model.PlayerCharacter
import dev.picon.mobile.ondevice.kataribenano.story.model.ActionType
import dev.picon.mobile.ondevice.kataribenano.ui.components.ActionChip
import dev.picon.mobile.ondevice.kataribenano.ui.components.AttributeRollBreakdownPanel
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
import dev.picon.mobile.ondevice.kataribenano.ui.model.CharacterCreationUiState
import dev.picon.mobile.ondevice.kataribenano.ui.model.MainMenuUiState
import dev.picon.mobile.ondevice.kataribenano.ui.model.MockModelSetupAction
import dev.picon.mobile.ondevice.kataribenano.ui.model.ModelSetupUiState
import dev.picon.mobile.ondevice.kataribenano.ui.model.StoryUiState
import dev.picon.mobile.ondevice.kataribenano.ui.theme.ArcaneTheme

@Composable
fun KataribeNanoAppRoot(
    navigationState: KataribeNanoNavigationState,
    modelSetupState: ModelSetupUiState,
    characterCreationState: CharacterCreationUiState,
    storyState: StoryUiState,
    currentCharacter: PlayerCharacter?,
    onNavigate: (AppScreen) -> Unit,
    onModelSetupAction: (MockModelSetupAction) -> Unit,
    onLoadModel: () -> Unit,
    onDownloadModel: () -> Unit,
    onDeleteModel: () -> Unit,
    onCharacterNameChange: (String) -> Unit,
    onCharacterClassSelected: (CharacterClass) -> Unit,
    onRollCharacterStats: () -> Unit,
    onCreateCharacter: () -> Unit,
    onPendingActionChange: (String) -> Unit,
    onQuickActionSelected: (ActionType) -> Unit,
    onSubmitAction: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val mainMenuState = MainMenuUiState(
        modelReadinessState = navigationState.modelReadinessState,
        hasCreatedCharacter = navigationState.hasCreatedCharacter,
        isStartGameEnabled = navigationState.isStartGameEnabled,
        selectedModel = modelSetupState.selectedModel,
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(ArcaneTheme.spacing.large),
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(ArcaneTheme.spacing.large),
        ) {
            AppShellHeader(
                navigationState = navigationState,
                onNavigate = onNavigate,
            )
            Box(modifier = Modifier.fillMaxWidth()) {
                when (navigationState.currentScreen) {
                    AppScreen.MAIN_MENU -> MainMenuScreen(
                        state = mainMenuState,
                        onStartGameClick = { onNavigate(AppScreen.STORY_GAMEPLAY) },
                        onModelSetupClick = { onNavigate(AppScreen.MODEL_SETUP) },
                        onCharacterCreationClick = { onNavigate(AppScreen.CHARACTER_CREATION) },
                    )
                    AppScreen.MODEL_SETUP -> ModelSetupScreen(
                        state = modelSetupState,
                        onBackClick = { onNavigate(AppScreen.MAIN_MENU) },
                        onModelSetupAction = onModelSetupAction,
                        onLoadModel = onLoadModel,
                        onDownloadModel = onDownloadModel,
                        onDeleteModel = onDeleteModel,
                    )
                    AppScreen.CHARACTER_CREATION -> CharacterCreationScreen(
                        state = characterCreationState,
                        onNameChange = onCharacterNameChange,
                        onClassSelected = onCharacterClassSelected,
                        onRollStats = onRollCharacterStats,
                        onCreateCharacter = onCreateCharacter,
                        onBackClick = { onNavigate(AppScreen.MAIN_MENU) },
                    )
                    AppScreen.STORY_GAMEPLAY -> StoryGameplayScreen(
                        state = storyState,
                        currentCharacter = currentCharacter,
                        onActionChange = onPendingActionChange,
                        onQuickActionSelected = onQuickActionSelected,
                        onSubmitAction = onSubmitAction,
                        onBackClick = { onNavigate(AppScreen.MAIN_MENU) },
                    )
                }
            }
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
        trailingContent = {
            StatusBadge(
                label = navigationState.currentScreen.displayLabel,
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MainMenuScreen(
    state: MainMenuUiState,
    onStartGameClick: () -> Unit,
    onModelSetupClick: () -> Unit,
    onCharacterCreationClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(ArcaneTheme.spacing.large),
    ) {
        TerminalCard(
            headlineContent = {
                Text(
                    text = "[MAIN MENU]",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
            },
            supportingContent = {
                Text(
                    text = "Move through the MVP shell. Gameplay remains locked until the model is ready.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            },
        ) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(ArcaneTheme.spacing.small),
                verticalArrangement = Arrangement.spacedBy(ArcaneTheme.spacing.small),
            ) {
                TerminalButton(
                    onClick = onStartGameClick,
                    enabled = state.isStartGameEnabled,
                ) {
                    Text("START GAME")
                }
                TerminalButton(
                    onClick = onModelSetupClick,
                    tone = TerminalButtonTone.SECONDARY,
                ) {
                    Text("MODEL SETUP")
                }
                TerminalButton(
                    onClick = onCharacterCreationClick,
                    tone = TerminalButtonTone.SECONDARY,
                ) {
                    Text("CHARACTER CREATION")
                }
            }
            Text(
                text = if (state.isStartGameEnabled) {
                    "The shell is ready to route into story gameplay."
                } else if (!state.hasCreatedCharacter) {
                    "Seal a character dossier before opening story gameplay."
                } else {
                    "Seal a ready model before opening story gameplay."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
        ModelStatusCard(
            readinessState = state.modelReadinessState,
            modelDescriptor = state.selectedModel,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ModelSetupScreen(
    state: ModelSetupUiState,
    onBackClick: () -> Unit,
    onModelSetupAction: (MockModelSetupAction) -> Unit,
    onLoadModel: () -> Unit,
    onDownloadModel: () -> Unit,
    onDeleteModel: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(ArcaneTheme.spacing.large),
    ) {
        ModelStatusCard(
            readinessState = state.readinessState,
            modelDescriptor = state.selectedModel,
            modifier = Modifier.fillMaxWidth(),
        )
        TerminalCard(
            headlineContent = {
                Text(
                    text = "[MOCK SETUP FLOW]",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
            },
            supportingContent = {
                Text(
                    text = "This task simulates inspection, loading, ready, and fault states without real downloads or platform code.",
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
            Spacer(modifier = Modifier.height(ArcaneTheme.spacing.medium))
            state.selectedModel?.let { model ->
                Text(
                    text = "Target: ${model.displayName} ${model.version} | ${model.engine} ${model.backend} | ${model.localFilename}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(modifier = Modifier.height(ArcaneTheme.spacing.medium))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(ArcaneTheme.spacing.small),
                verticalArrangement = Arrangement.spacedBy(ArcaneTheme.spacing.small),
            ) {
                ActionChip(
                    label = "SCAN DEVICE",
                    onClick = { onModelSetupAction(MockModelSetupAction.SCAN_DEVICE) },
                    selected = false,
                    enabled = state.canScanDevice,
                )
                ActionChip(
                    label = "BEGIN MOCK INSTALL",
                    onClick = { onModelSetupAction(MockModelSetupAction.BEGIN_MOCK_INSTALL) },
                    selected = false,
                    enabled = state.canBeginMockInstall,
                )
                ActionChip(
                    label = "SEAL READY",
                    onClick = { onModelSetupAction(MockModelSetupAction.SEAL_READY) },
                    selected = false,
                    enabled = state.canSealReady,
                )
                ActionChip(
                    label = "TRIGGER FAULT",
                    onClick = { onModelSetupAction(MockModelSetupAction.TRIGGER_FAULT) },
                    selected = false,
                    enabled = state.canTriggerFault,
                )
                ActionChip(
                    label = "CLEAR MODEL",
                    onClick = { onModelSetupAction(MockModelSetupAction.CLEAR_MODEL) },
                    selected = false,
                    enabled = state.canClearModel,
                )
            }
        }
        TerminalCard(
            headlineContent = {
                Text(
                    text = "[MODEL DOWNLOAD]",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
            },
            supportingContent = {
                Text(
                    text = "Download or remove the local model file. Gemma 4 E2B is ~2.4 GB. Requires network access.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            },
        ) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(ArcaneTheme.spacing.small),
                verticalArrangement = Arrangement.spacedBy(ArcaneTheme.spacing.small),
            ) {
                ActionChip(
                    label = "DOWNLOAD MODEL",
                    onClick = onDownloadModel,
                    selected = state.readinessState == ModelReadinessState.DOWNLOADING,
                    enabled = state.canDownloadModel,
                )
                ActionChip(
                    label = "LOAD MODEL",
                    onClick = onLoadModel,
                    selected = state.readinessState == ModelReadinessState.LOADING ||
                        state.readinessState == ModelReadinessState.VERIFYING,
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
        TerminalCard(
            headlineContent = {
                Text(
                    text = "[START GAME GATE]",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
            },
        ) {
            Text(
                text = if (state.isStartGameEnabled) {
                    "Story gameplay is unlocked because the mock model is ready."
                } else {
                    "Story gameplay stays locked until the mock model reaches READY."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
        TerminalButton(
            onClick = onBackClick,
            tone = TerminalButtonTone.SECONDARY,
            modifier = Modifier.align(Alignment.Start),
        ) {
            Text("RETURN TO MENU")
        }
    }
}

@Composable
private fun CharacterCreationScreen(
    state: CharacterCreationUiState,
    onNameChange: (String) -> Unit,
    onClassSelected: (CharacterClass) -> Unit,
    onRollStats: () -> Unit,
    onCreateCharacter: () -> Unit,
    onBackClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(ArcaneTheme.spacing.large),
    ) {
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
                modifier = Modifier.fillMaxWidth(),
            )
            ClassSelectionGrid(
                classes = CharacterClass.entries,
                selectedClass = state.selectedClass,
                onClassSelected = onClassSelected,
                modifier = Modifier.fillMaxWidth(),
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(ArcaneTheme.spacing.small),
                verticalArrangement = Arrangement.spacedBy(ArcaneTheme.spacing.small),
            ) {
                TerminalButton(
                    onClick = onRollStats,
                    tone = TerminalButtonTone.SECONDARY,
                ) {
                    Text("ROLL STATS")
                }
                TerminalButton(
                    onClick = onCreateCharacter,
                    enabled = state.canCreateCharacter,
                ) {
                    Text("CREATE CHARACTER")
                }
            }
            if (state.createdCharacter != null) {
                Spacer(modifier = Modifier.height(ArcaneTheme.spacing.medium))
                Text(
                    text = "Dossier sealed. Return to the main menu — Start Game is now available.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
        CharacterLoadoutPanel(
            loadout = state.selectedLoadout,
            modifier = Modifier.fillMaxWidth(),
        )
        CharacterStatsPanel(
            stats = state.rolledStats,
            supportingText = if (state.rolledStats.isComplete()) {
                "Final attribute scores are ready for character assembly."
            } else {
                "Roll stats to generate Strength, Dexterity, Constitution, Intelligence, Wisdom, and Charisma."
            },
            modifier = Modifier.fillMaxWidth(),
        )
        AttributeRollBreakdownPanel(
            rolls = state.statRolls,
            modifier = Modifier.fillMaxWidth(),
        )
        state.createdCharacter?.let { character ->
            TerminalCard(
                headlineContent = {
                    Text(
                        text = "[DOSSIER SEALED]",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                },
                supportingContent = {
                    Text(
                        text = "${character.name} — ${character.characterClass?.displayName ?: "Wanderer"}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                },
            ) {
                Text(
                    text = "Weapon: ${character.loadout.startingWeapon}",
                    style = MaterialTheme.typography.bodyMedium,
                )
                Text(
                    text = "Abilities: ${character.loadout.startingAbilities.joinToString()}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        TerminalButton(
            onClick = onBackClick,
            tone = if (state.createdCharacter != null) TerminalButtonTone.PRIMARY else TerminalButtonTone.SECONDARY,
            modifier = Modifier.align(Alignment.Start),
        ) {
            Text(if (state.createdCharacter != null) "RETURN TO MENU — CHARACTER READY" else "RETURN TO MENU")
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StoryGameplayScreen(
    state: StoryUiState,
    currentCharacter: PlayerCharacter?,
    onActionChange: (String) -> Unit,
    onQuickActionSelected: (ActionType) -> Unit,
    onSubmitAction: () -> Unit,
    onBackClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(ArcaneTheme.spacing.large),
    ) {
        TerminalCard(
            headlineContent = {
                Text(
                    text = "[CURRENT SCENE]",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
            },
            supportingContent = {
                Text(
                    text = state.scene.title,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.secondary,
                )
            },
        ) {
            Text(
                text = state.scene.description,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            if (state.scene.suggestedTargets.isNotEmpty()) {
                Text(
                    text = "Suggested targets: ${state.scene.suggestedTargets.joinToString { it.displayName }}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        currentCharacter?.let { character ->
            TerminalCard(
                headlineContent = {
                    Text(
                        text = "[ACTIVE DOSSIER]",
                        style = MaterialTheme.typography.titleMedium,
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
                Text(
                    text = "Weapon: ${character.loadout.startingWeapon}",
                    style = MaterialTheme.typography.bodyMedium,
                )
                Text(
                    text = "Abilities: ${character.loadout.startingAbilities.joinToString()}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        StoryLog(
            entries = state.storyLog,
            modifier = Modifier.fillMaxWidth(),
        )
        state.latestResolution?.diceResolution?.let { diceResolution ->
            DiceResultCard(
                formula = "1d20 ${modifierLabel(diceResolution.roll.modifier)}",
                result = diceResolution,
                outcomeLabel = if (state.latestResolution.success) "Success" else "Failure",
                difficultyClass = state.latestResolution.difficultyClass,
                success = state.latestResolution.success,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        if (state.latestPrompt.isNotBlank()) {
            TerminalCard(
                headlineContent = {
                    Text(
                        text = "[PROMPT PREVIEW]",
                        style = MaterialTheme.typography.titleMedium,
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
                Text(
                    text = state.latestPrompt,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
        }
        TerminalCard(
            headlineContent = {
                Text(
                    text = "[DECLARE ACTION]",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
            },
            supportingContent = {
                Text(
                    text = state.validationMessage
                        ?: "Choose a quick action or type a raw command. The resolver will determine checks before narration is generated.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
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
            TerminalButton(
                onClick = onSubmitAction,
                enabled = state.canSubmitAction && currentCharacter != null && !state.isGeneratingNarration,
            ) {
                Text("RESOLVE ACTION")
            }
        }
        TerminalButton(
            onClick = onBackClick,
            tone = TerminalButtonTone.SECONDARY,
            modifier = Modifier.align(Alignment.Start),
        ) {
            Text("RETURN TO MENU")
        }
        Spacer(modifier = Modifier.height(ArcaneTheme.spacing.small))
    }
}

private fun modifierLabel(modifier: Int): String {
    return if (modifier >= 0) {
        "+$modifier"
    } else {
        modifier.toString()
    }
}

private val AppScreen.displayLabel: String
    get() = when (this) {
        AppScreen.MAIN_MENU -> "Main Menu"
        AppScreen.MODEL_SETUP -> "Model Setup"
        AppScreen.CHARACTER_CREATION -> "Character Creation"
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
