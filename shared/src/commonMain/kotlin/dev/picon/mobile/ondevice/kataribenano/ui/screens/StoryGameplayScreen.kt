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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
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
import dev.picon.mobile.ondevice.kataribenano.story.model.StoryEntry
import dev.picon.mobile.ondevice.kataribenano.story.model.StoryEntryType
import dev.picon.mobile.ondevice.kataribenano.ui.components.CharacterStatsPanel
import dev.picon.mobile.ondevice.kataribenano.ui.components.DiceResultCard
import dev.picon.mobile.ondevice.kataribenano.ui.components.StoryLogEntry
import dev.picon.mobile.ondevice.kataribenano.ui.components.TerminalButton
import dev.picon.mobile.ondevice.kataribenano.ui.components.TerminalInput
import dev.picon.mobile.ondevice.kataribenano.ui.model.StoryUiState
import dev.picon.mobile.ondevice.kataribenano.ui.window.GameplayBackHandler
import dev.picon.mobile.ondevice.kataribenano.ui.window.WindowFold

internal data class StoryGameplayActions(
    val onActionChange: (String) -> Unit,
    val onQuickActionSelected: (ActionType) -> Unit,
    val onSubmitAction: () -> Unit,
    val onBackClick: () -> Unit,
)

internal enum class GameplayMenu { ACTIONS, TOOLS }

internal data class GameplayToolActions(
    val onOpenSupport: () -> Unit,
    val onOpenDossier: () -> Unit,
    val onOpenPrompt: () -> Unit,
    val onOpenLore: () -> Unit,
    val onCopyLog: () -> Unit,
    val onMenuChange: (GameplayMenu?) -> Unit,
)

private data class GameplayComposerContent(
    val state: StoryUiState,
    val strings: AppStrings,
    val labels: GameplayLabels,
    val actions: StoryGameplayActions,
    val hasCharacter: Boolean,
    val tools: GameplayToolActions,
    val inlineMenus: Boolean,
    val menu: GameplayMenu?,
)

private enum class GameplayTool { SUPPORT, DOSSIER, PROMPT, LORE }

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
    windowFold: WindowFold? = null,
) {
    var activeMenu by rememberSaveable { mutableStateOf<GameplayMenu?>(null) }
    var activeTool by rememberSaveable { mutableStateOf<GameplayTool?>(null) }
    var viewportOrigin by remember { mutableStateOf<Offset?>(null) }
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

    // Move the same input composition, but pass render values explicitly: remembered closures must not freeze them.
    val composerData =
        GameplayComposerContent(
            state,
            strings,
            labels,
            actions,
            currentCharacter != null,
            tools =
                GameplayToolActions(
                    onMenuChange = { activeMenu = it },
                    onOpenSupport = { activeTool = GameplayTool.SUPPORT },
                    onOpenDossier = { activeTool = GameplayTool.DOSSIER },
                    onOpenPrompt = { activeTool = GameplayTool.PROMPT },
                    onOpenLore = { activeTool = GameplayTool.LORE },
                    onCopyLog = {
                        clipboard.setText(
                            AnnotatedString(state.storyLog.joinToString("\n---\n") { it.text }),
                        )
                    },
                ),
            inlineMenus = windowFold != null,
            menu = activeMenu,
        )
    val composerContent =
        remember {
            movableContentOf<GameplayComposerContent> { content ->
                GameplayComposer(
                    state = content.state,
                    strings = content.strings,
                    labels = content.labels,
                    actions = content.actions,
                    hasCharacter = content.hasCharacter,
                    tools = content.tools,
                    inlineMenus = content.inlineMenus,
                    menu = content.menu,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    val narrativeContent =
        remember {
            movableContentOf<List<StoryEntry>> { entries ->
                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                    // Keep an entry anchored near the top even when a larger window could fit the whole log.
                    // Without trailing room, LazyColumn clamps to item zero and loses the phone reading position.
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize().testTag("gameplay-narrative"),
                        contentPadding = PaddingValues(top = 12.dp, bottom = (maxHeight - 48.dp).coerceAtLeast(12.dp)),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        itemsIndexed(entries, key = { index, entry -> "$index:${entry.id}" }) { _, entry ->
                            StoryLogEntry(entry = entry, modifier = Modifier.fillMaxWidth())
                        }
                    }
                }
            }
        }

    val tool = activeTool
    GameplayBackHandler(enabled = windowFold != null && (tool != null || activeMenu != null)) {
        if (activeMenu != null) activeMenu = null else activeTool = null
    }
    val readingContent: @Composable () -> Unit = {
        if (windowFold != null && tool != null) {
            GameplayToolPanel(
                tool,
                state,
                currentCharacter,
                strings,
                labels,
                lastRetrievalDebug,
                onDismiss = { activeTool = null },
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            narrativeContent(state.storyLog)
        }
    }
    val headerContent: @Composable () -> Unit = {
        GameplayHeader(state.scene.title, strings.back, actions.onBackClick, modifier = Modifier.fillMaxWidth())
    }
    val supportingContent: @Composable () -> Unit = {
        GameplaySupport(state, currentCharacter, labels, modifier = Modifier.fillMaxSize())
    }
    BoxWithConstraints(
        modifier = modifier.imePadding().onGloballyPositioned { viewportOrigin = it.positionInWindow() },
    ) {
        val density = LocalDensity.current
        val viewport =
            viewportOrigin?.let { origin ->
                Rect(
                    origin.x,
                    origin.y,
                    origin.x + maxWidth.value * density.density,
                    origin.y + maxHeight.value * density.density,
                )
            }
        val plan = viewport?.let { gameplayFoldPlan(windowFold, it, density.density, density.fontScale) }
        if (windowFold != null && viewport == null) {
            // Wait for the actual viewport origin before placing content around a known fold.
        } else if (plan != null) {
            GameplayFoldLayout(
                plan = plan,
                modifier = Modifier.fillMaxSize(),
                headerContent = headerContent,
                narrativeContent = readingContent,
                composerContent = { composerContent(composerData) },
                supportingContent = supportingContent,
            )
        } else {
            Column(modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
                headerContent()
                BoxWithConstraints(modifier = Modifier.fillMaxWidth().weight(1f)) {
                    val mode = gameplayLayoutMode(maxWidth.value, maxHeight.value, density.fontScale)
                    LaunchedEffect(mode) {
                        if (windowFold == null && mode == GameplayLayoutMode.SUPPORTING_PANE &&
                            activeTool == GameplayTool.SUPPORT
                        ) {
                            activeTool = null
                        }
                    }
                    GameplayLayout(
                        mode = mode,
                        modifier = Modifier.fillMaxSize(),
                        narrativeContent = readingContent,
                        composerContent = { composerContent(composerData) },
                        supportingContent = supportingContent,
                    )
                }
            }
        }
    }

    if (tool != null && windowFold == null) {
        ModalBottomSheet(
            onDismissRequest = { activeTool = null },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        ) {
            GameplayToolPanel(
                tool,
                state,
                currentCharacter,
                strings,
                labels,
                lastRetrievalDebug,
                onDismiss = { activeTool = null },
                modifier = Modifier.fillMaxWidth().weight(1f, fill = false),
            )
        }
    }
}

@Composable
private fun GameplayHeader(
    title: String,
    backLabel: String,
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(modifier = modifier.testTag("gameplay-header"), verticalAlignment = Alignment.CenterVertically) {
        TextButton(onClick = onBackClick, modifier = Modifier.heightIn(min = 48.dp)) { Text(backLabel) }
        Text(
            title,
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary,
        )
    }
}

@Composable
private fun GameplayToolPanel(
    tool: GameplayTool,
    state: StoryUiState,
    character: PlayerCharacter?,
    strings: AppStrings,
    labels: GameplayLabels,
    lastRetrievalDebug: List<RetrievalExplanation>,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val clipboard = LocalClipboardManager.current
    // This viewport is inside the safe reading pane when folded; it never creates a separate window.
    Box(modifier = modifier.testTag("gameplay-tool-panel")) {
        when (tool) {
            GameplayTool.SUPPORT -> {
                Column(modifier = Modifier.fillMaxSize()) {
                    TextButton(onClick = onDismiss) { Text(strings.close) }
                    GameplaySupport(state, character, labels, modifier = Modifier.fillMaxWidth().weight(1f))
                }
            }

            GameplayTool.DOSSIER -> {
                DossierSheetContent(character = character, onDismiss = onDismiss)
            }

            GameplayTool.PROMPT -> {
                PromptPreviewSheetContent(
                    prompt = state.latestPrompt,
                    onDismiss = onDismiss,
                    onCopyPrompt =
                        if (DebugBuild.enabled) {
                            { clipboard.setText(AnnotatedString(state.latestPrompt)) }
                        } else {
                            null
                        },
                )
            }

            GameplayTool.LORE -> {
                if (DebugBuild.enabled) {
                    LoreDebugSheetContent(
                        entries = lastRetrievalDebug,
                        onDismiss = onDismiss,
                        onCopyLore = {
                            clipboard.setText(AnnotatedString(lastRetrievalDebug.joinToString("\n") { it.toString() }))
                        },
                    )
                }
            }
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
    inlineMenus: Boolean,
    menu: GameplayMenu?,
    modifier: Modifier = Modifier,
) {
    val actionMenuOpen = menu == GameplayMenu.ACTIONS
    val toolsOpen = menu == GameplayMenu.TOOLS
    val focusManager = LocalFocusManager.current
    val actionItems: @Composable () -> Unit = {
        ActionType.entries.forEach { type ->
            DropdownMenuItem(
                text = { Text(labels.actionName(type)) },
                onClick = {
                    actions.onQuickActionSelected(type)
                    tools.onMenuChange(null)
                },
                enabled = !state.isGeneratingNarration,
                modifier = Modifier.semantics { selected = type == state.selectedActionType },
            )
        }
    }
    val toolItems: @Composable () -> Unit = {
        DropdownMenuItem(
            text = { Text(strings.dossier) },
            enabled = hasCharacter,
            onClick = {
                tools.onMenuChange(null)
                tools.onOpenDossier()
            },
        )
        DropdownMenuItem(text = { Text(strings.prompt) }, onClick = {
            tools.onMenuChange(null)
            tools.onOpenPrompt()
        })
        if (DebugBuild.enabled) {
            DropdownMenuItem(text = { Text(strings.lore) }, onClick = {
                tools.onMenuChange(null)
                tools.onOpenLore()
            })
            DropdownMenuItem(text = { Text(strings.copyLog) }, onClick = {
                tools.onMenuChange(null)
                tools.onCopyLog()
            })
        }
    }
    Column(modifier = modifier.padding(vertical = 8.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Box(modifier = Modifier.weight(1f)) {
                TextButton(
                    onClick = {
                        if (inlineMenus) focusManager.clearFocus()
                        tools.onMenuChange(if (actionMenuOpen) null else GameplayMenu.ACTIONS)
                    },
                    enabled = !state.isGeneratingNarration,
                    modifier = Modifier.heightIn(min = 48.dp).testTag("gameplay-action-type"),
                ) {
                    Text(
                        labels.actionName(state.selectedActionType) + " ▾",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (!inlineMenus) {
                    DropdownMenu(expanded = actionMenuOpen, onDismissRequest = { tools.onMenuChange(null) }) {
                        actionItems()
                    }
                }
            }
            TextButton(
                onClick = tools.onOpenSupport,
                modifier = Modifier.heightIn(min = 48.dp),
            ) { Text(labels.details) }
            Box {
                TextButton(
                    onClick = {
                        if (inlineMenus) focusManager.clearFocus()
                        tools.onMenuChange(if (toolsOpen) null else GameplayMenu.TOOLS)
                    },
                    modifier = Modifier.heightIn(min = 48.dp).semantics { contentDescription = labels.tools },
                ) { Text("⋯") }
                if (!inlineMenus) {
                    DropdownMenu(expanded = toolsOpen, onDismissRequest = { tools.onMenuChange(null) }) { toolItems() }
                }
            }
        }
        if (inlineMenus && actionMenuOpen) {
            Column(modifier = Modifier.fillMaxWidth().testTag("gameplay-inline-action-menu")) { actionItems() }
        }
        if (inlineMenus && toolsOpen) {
            Column(modifier = Modifier.fillMaxWidth().testTag("gameplay-inline-tools-menu")) { toolItems() }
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
