package dev.picon.mobile.ondevice.kataribenano

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.tooling.preview.Preview
import dev.picon.mobile.ondevice.kataribenano.app.navigation.KataribeNanoNavigationState
import dev.picon.mobile.ondevice.kataribenano.character.model.CharacterStats
import dev.picon.mobile.ondevice.kataribenano.dice.model.DiceRoll
import dev.picon.mobile.ondevice.kataribenano.dice.model.DiceRollResult
import dev.picon.mobile.ondevice.kataribenano.dice.model.DieRoll
import dev.picon.mobile.ondevice.kataribenano.story.model.ActionType
import dev.picon.mobile.ondevice.kataribenano.story.model.PlayerAction
import dev.picon.mobile.ondevice.kataribenano.story.model.StoryEntry
import dev.picon.mobile.ondevice.kataribenano.story.model.StoryEntryType
import dev.picon.mobile.ondevice.kataribenano.modelsetup.model.DefaultLocalModels
import dev.picon.mobile.ondevice.kataribenano.ui.model.CharacterCreationUiState
import dev.picon.mobile.ondevice.kataribenano.ui.model.MockModelSetupAction
import dev.picon.mobile.ondevice.kataribenano.ui.model.ModelSetupUiState
import dev.picon.mobile.ondevice.kataribenano.ui.model.StoryUiState
import dev.picon.mobile.ondevice.kataribenano.ui.screens.KataribeNanoAppRoot
import dev.picon.mobile.ondevice.kataribenano.ui.theme.ArcaneConsoleTheme

@Composable
@Preview
fun App() {
    ArcaneConsoleTheme {
        val defaultModel = remember { DefaultLocalModels.gemma4E2B }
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
            mutableStateOf(
                CharacterCreationUiState(
                    rolledStats = CharacterStats(
                        strength = 14,
                        dexterity = 12,
                        constitution = 13,
                        intelligence = 11,
                        wisdom = 10,
                        charisma = 15,
                    ),
                ),
            )
        }
        var storyState by remember {
            mutableStateOf(
                StoryUiState(
                    storyLog = demoStoryLog(),
                    pendingAction = PlayerAction.create(
                        type = ActionType.CUSTOM,
                        rawInput = "",
                    ),
                ),
            )
        }

        KataribeNanoAppRoot(
            navigationState = navigationState,
            modelSetupState = modelSetupState,
            characterCreationState = characterCreationState,
            storyState = storyState,
            onNavigate = { destination ->
                navigationState = navigationState.navigateTo(destination)
            },
            onModelSetupAction = { action: MockModelSetupAction ->
                val nextModelSetupState = modelSetupState.transition(action)
                modelSetupState = nextModelSetupState
                navigationState = navigationState.withModelReadiness(nextModelSetupState.readinessState)
            },
            onCharacterNameChange = { name ->
                characterCreationState = characterCreationState.copy(characterName = name)
            },
            onCharacterClassSelected = { characterClass ->
                characterCreationState = characterCreationState.copy(selectedClass = characterClass)
            },
            onPendingActionChange = { rawInput ->
                storyState = storyState.copy(
                    pendingAction = PlayerAction.create(
                        type = ActionType.CUSTOM,
                        rawInput = rawInput.ifBlank { " " },
                    ),
                )
            },
            onQuickActionSelected = { actionType ->
                storyState = storyState.copy(
                    pendingAction = PlayerAction.create(
                        type = actionType,
                        rawInput = actionType.displayLabel,
                    ),
                )
            },
        )
    }
}

private fun demoStoryLog(): List<StoryEntry> {
    val playerAction = PlayerAction.create(
        type = ActionType.INSPECT,
        rawInput = "Inspect the obsidian gateway for hidden sigils.",
    )
    val diceResolution = DiceRollResult(
        roll = DiceRoll(diceCount = 1, sides = 20),
        dice = listOf(DieRoll(sides = 20, value = 16)),
        total = 19,
    )

    return listOf(
        StoryEntry(
            id = "narration-1",
            type = StoryEntryType.NARRATION,
            text = "You enter the ruin beneath a rain of green motes and dormant machinery.",
        ),
        StoryEntry(
            id = "prompt-1",
            type = StoryEntryType.SYSTEM_PROMPT,
            text = "The gate hums with a buried ward. Declare your next command.",
        ),
        StoryEntry(
            id = "action-1",
            type = StoryEntryType.PLAYER_ACTION,
            text = playerAction.rawInput,
            action = playerAction,
        ),
        StoryEntry(
            id = "dice-1",
            type = StoryEntryType.DICE_RESULT,
            text = "Awareness check resolved.",
            diceResolution = diceResolution,
        ),
    )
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
