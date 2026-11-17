package dev.picon.mobile.ondevice.kataribenano.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.movableContentOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.picon.mobile.ondevice.kataribenano.DebugBuild
import dev.picon.mobile.ondevice.kataribenano.character.model.PlayerCharacter
import dev.picon.mobile.ondevice.kataribenano.memory.model.RetrievalExplanation
import dev.picon.mobile.ondevice.kataribenano.settings.AppLanguage
import dev.picon.mobile.ondevice.kataribenano.settings.AppStrings
import dev.picon.mobile.ondevice.kataribenano.story.model.ActionType
import dev.picon.mobile.ondevice.kataribenano.story.model.StoryEntryType
import dev.picon.mobile.ondevice.kataribenano.ui.components.CharacterStatsPanel
import dev.picon.mobile.ondevice.kataribenano.ui.components.DiceResultCard
import dev.picon.mobile.ondevice.kataribenano.ui.components.StoryLogEntry
import dev.picon.mobile.ondevice.kataribenano.ui.components.TerminalButton
import dev.picon.mobile.ondevice.kataribenano.ui.components.TerminalInput
import dev.picon.mobile.ondevice.kataribenano.ui.model.StoryUiState

internal data class StoryGameplayActions(
    val onActionChange: (String) -> Unit,
    val onQuickActionSelected: (ActionType) -> Unit,
    val onSubmitAction: () -> Unit,
    val onBackClick: () -> Unit,
)

internal data class GameplayToolActions(
    val onOpenSupport: () -> Unit,
    val onOpenDossier: () -> Unit,
    val onOpenPrompt: () -> Unit,
    val onOpenLore: () -> Unit,
    val onCopyLog: () -> Unit,
)

@OptIn(ExperimentalMaterial3Api::class)
@Suppress("LongMethod")
@Composable
internal fun StoryGameplayScreen(
    state: StoryUiState,
    currentCharacter: PlayerCharacter?,
    strings: AppStrings,
    language: AppLanguage,
    actions: StoryGameplayActions,
    lastRetrievalDebug: List<RetrievalExplanation>,
    modifier: Modifier = Modifier,
) {
    var supportOpen by rememberSaveable { mutableStateOf(false) }
    var dossierOpen by rememberSaveable { mutableStateOf(false) }
    var promptOpen by rememberSaveable { mutableStateOf(false) }
    var loreOpen by rememberSaveable { mutableStateOf(false) }
    val clipboard = LocalClipboardManager.current
    val labels = GameplayLabels.forLanguage(language)
    val newestNarration = state.storyLog.indexOfLast { it.type == StoryEntryType.NARRATION }.coerceAtLeast(0)
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = newestNarration)
    var observedNarration by rememberSaveable { mutableStateOf(state.storyLog.getOrNull(newestNarration)?.id) }
    val narrationId = state.storyLog.getOrNull(newestNarration)?.id
    LaunchedEffect(narrationId) {
        if (observedNarration != narrationId) listState.animateScrollToItem(newestNarration)
        observedNarration = narrationId
    }

    // Movable content preserves the TextField's selection/composition/focus across pane changes.
    // Updated state prevents the remembered content lambda from retaining stale screen data.
    val latestState by rememberUpdatedState(state)
    val latestCharacter by rememberUpdatedState(currentCharacter)
    val latestStrings by rememberUpdatedState(strings)
    val latestLabels by rememberUpdatedState(labels)
    val latestActions by rememberUpdatedState(actions)
    val composerContent =
        remember {
            movableContentOf {
                GameplayComposer(
                    state = latestState,
                    strings = latestStrings,
                    labels = latestLabels,
                    actions = latestActions,
                    hasCharacter = latestCharacter != null,
                    tools =
                        GameplayToolActions(
                            onOpenSupport = { supportOpen = true },
                            onOpenDossier = { dossierOpen = true },
                            onOpenPrompt = { promptOpen = true },
                            onOpenLore = { loreOpen = true },
                            onCopyLog = {
                                clipboard.setText(
                                    AnnotatedString(latestState.storyLog.joinToString("\n---\n") { it.text }),
                                )
                            },
                        ),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    val narrativeContent =
        remember {
            movableContentOf {
                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                    // Keep an entry anchored near the top even when a larger window could fit the whole log.
                    // Without trailing room, LazyColumn clamps to item zero and loses the phone reading position.
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize().testTag("gameplay-narrative"),
                        contentPadding = PaddingValues(top = 12.dp, bottom = (maxHeight - 48.dp).coerceAtLeast(12.dp)),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        itemsIndexed(latestState.storyLog, key = { index, entry -> "$index:${entry.id}" }) { _, entry ->
                            StoryLogEntry(entry = entry, modifier = Modifier.fillMaxWidth())
                        }
                    }
                }
            }
        }

    Column(modifier = modifier.imePadding().padding(horizontal = 16.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(onClick = actions.onBackClick, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(strings.back)
            }
            Text(
                text = state.scene.title,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
            )
        }
        BoxWithConstraints(modifier = Modifier.fillMaxWidth().weight(1f)) {
            val mode = gameplayLayoutMode(maxWidth.value, maxHeight.value, LocalDensity.current.fontScale)
            LaunchedEffect(mode) {
                if (mode == GameplayLayoutMode.SUPPORTING_PANE) supportOpen = false
            }
            GameplayLayout(
                mode = mode,
                modifier = Modifier.fillMaxSize(),
                narrativeContent = { narrativeContent() },
                composerContent = { composerContent() },
                supportingContent = {
                    GameplaySupport(state, currentCharacter, labels, modifier = Modifier.fillMaxSize())
                },
            )
        }
    }

    if (supportOpen) {
        ModalBottomSheet(
            onDismissRequest = { supportOpen = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        ) {
            Column(modifier = Modifier.fillMaxWidth().weight(1f, fill = false)) {
                TextButton(onClick = { supportOpen = false }) { Text(strings.close) }
                GameplaySupport(state, currentCharacter, labels, modifier = Modifier.fillMaxWidth().weight(1f))
            }
        }
    }
    if (dossierOpen) {
        ModalBottomSheet(onDismissRequest = { dossierOpen = false }) {
            DossierSheetContent(character = currentCharacter, onDismiss = { dossierOpen = false })
        }
    }
    if (promptOpen) {
        ModalBottomSheet(onDismissRequest = { promptOpen = false }) {
            PromptPreviewSheetContent(
                prompt = state.latestPrompt,
                onDismiss = { promptOpen = false },
                onCopyPrompt =
                    if (DebugBuild.enabled) {
                        { clipboard.setText(AnnotatedString(state.latestPrompt)) }
                    } else {
                        null
                    },
            )
        }
    }
    if (loreOpen && DebugBuild.enabled) {
        ModalBottomSheet(onDismissRequest = { loreOpen = false }) {
            LoreDebugSheetContent(
                entries = lastRetrievalDebug,
                onDismiss = { loreOpen = false },
                onCopyLore = {
                    clipboard.setText(AnnotatedString(lastRetrievalDebug.joinToString("\n") { it.toString() }))
                },
            )
        }
    }
}

@Suppress("LongMethod")
@Composable
private fun GameplayComposer(
    state: StoryUiState,
    strings: AppStrings,
    labels: GameplayLabels,
    actions: StoryGameplayActions,
    hasCharacter: Boolean,
    tools: GameplayToolActions,
    modifier: Modifier = Modifier,
) {
    var actionMenuOpen by rememberSaveable { mutableStateOf(false) }
    var toolsOpen by rememberSaveable { mutableStateOf(false) }
    Column(modifier = modifier.padding(vertical = 8.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Box(modifier = Modifier.weight(1f)) {
                TextButton(
                    onClick = { actionMenuOpen = true },
                    enabled = !state.isGeneratingNarration,
                    modifier = Modifier.heightIn(min = 48.dp).testTag("gameplay-action-type"),
                ) {
                    Text(
                        labels.actionName(state.selectedActionType) + " ▾",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                DropdownMenu(expanded = actionMenuOpen, onDismissRequest = { actionMenuOpen = false }) {
                    ActionType.entries.forEach { type ->
                        DropdownMenuItem(
                            text = { Text(labels.actionName(type)) },
                            onClick = {
                                actions.onQuickActionSelected(type)
                                actionMenuOpen = false
                            },
                            enabled = !state.isGeneratingNarration,
                            modifier = Modifier.semantics { selected = type == state.selectedActionType },
                        )
                    }
                }
            }
            TextButton(
                onClick = tools.onOpenSupport,
                modifier = Modifier.heightIn(min = 48.dp),
            ) { Text(labels.details) }
            Box {
                TextButton(
                    onClick = { toolsOpen = true },
                    modifier = Modifier.heightIn(min = 48.dp).semantics { contentDescription = labels.tools },
                ) { Text("⋯") }
                DropdownMenu(expanded = toolsOpen, onDismissRequest = { toolsOpen = false }) {
                    DropdownMenuItem(
                        text = { Text(strings.dossier) },
                        onClick = {
                            toolsOpen = false
                            tools.onOpenDossier()
                        },
                        enabled = hasCharacter,
                    )
                    DropdownMenuItem(text = { Text(strings.prompt) }, onClick = {
                        toolsOpen = false
                        tools.onOpenPrompt()
                    })
                    if (DebugBuild.enabled) {
                        DropdownMenuItem(text = { Text(strings.lore) }, onClick = {
                            toolsOpen = false
                            tools.onOpenLore()
                        })
                        DropdownMenuItem(text = { Text(strings.copyLog) }, onClick = {
                            toolsOpen = false
                            tools.onCopyLog()
                        })
                    }
                }
            }
        }
        if (state.isGeneratingNarration) {
            Text(
                text = strings.narratorGenerating,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
        state.validationMessage?.let { message ->
            Text(message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            TerminalInput(
                value = state.actionInput,
                onValueChange = { input -> input.also(actions.onActionChange) },
                label = strings.actionInput,
                placeholder = strings.actionPlaceholder,
                enabled = !state.isGeneratingNarration,
                maxLines = 2,
                modifier = Modifier.weight(1f).testTag("gameplay-action-input"),
            )
            TerminalButton(
                onClick = actions.onSubmitAction,
                enabled = state.canSubmitAction && hasCharacter,
                modifier = Modifier.testTag("gameplay-send"),
            ) { Text(labels.send, maxLines = 1) }
        }
    }
}

@Composable
private fun GameplaySupport(
    state: StoryUiState,
    character: PlayerCharacter?,
    labels: GameplayLabels,
    modifier: Modifier = Modifier,
) {
    val resolution = state.latestResolution?.takeIf { it.diceResolution != null }
    val dice = resolution?.diceResolution ?: state.storyLog.lastOrNull { it.diceResolution != null }?.diceResolution
    Column(
        modifier =
            modifier
                .verticalScroll(rememberScrollState())
                .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        character?.let { player ->
            Text(player.name, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
            Text(player.characterClass?.displayName.orEmpty(), style = MaterialTheme.typography.bodyMedium)
        }
        if (dice != null) {
            val modifierText = dice.roll.modifier.let { if (it >= 0) "+$it" else it.toString() }
            DiceResultCard(
                formula = "${dice.roll.diceCount}d${dice.roll.sides} $modifierText",
                result = dice,
                outcomeLabel = resolution?.let { if (it.success) labels.success else labels.failure },
                difficultyClass = resolution?.difficultyClass,
                success = resolution?.success,
                modifier = Modifier.fillMaxWidth(),
            )
        } else {
            Text(labels.noDice, style = MaterialTheme.typography.bodyMedium)
        }
        character?.let { CharacterStatsPanel(stats = it.stats, modifier = Modifier.fillMaxWidth()) }
        Text(labels.scene, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
        Text(state.scene.description, style = MaterialTheme.typography.bodyMedium)
        character?.let { player ->
            Text(player.loadout.startingWeapon, style = MaterialTheme.typography.bodyMedium)
            Text(player.loadout.startingAbilities.joinToString(), style = MaterialTheme.typography.bodyMedium)
        }
    }
}
