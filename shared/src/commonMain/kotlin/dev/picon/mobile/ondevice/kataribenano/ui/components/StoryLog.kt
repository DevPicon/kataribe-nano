package dev.picon.mobile.ondevice.kataribenano.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import dev.picon.mobile.ondevice.kataribenano.dice.model.DiceRoll
import dev.picon.mobile.ondevice.kataribenano.dice.model.DiceRollResult
import dev.picon.mobile.ondevice.kataribenano.dice.model.DieRoll
import dev.picon.mobile.ondevice.kataribenano.story.model.PlayerAction
import dev.picon.mobile.ondevice.kataribenano.story.model.StoryEntry
import dev.picon.mobile.ondevice.kataribenano.story.model.StoryEntryType
import dev.picon.mobile.ondevice.kataribenano.ui.theme.ArcaneConsoleTheme
import dev.picon.mobile.ondevice.kataribenano.ui.theme.ArcaneTheme

@Composable
fun StoryLog(
    entries: List<StoryEntry>,
    modifier: Modifier = Modifier,
    emptyMessage: String = "Awaiting first story output.",
) {
    TerminalCard(
        modifier = modifier,
        headlineContent = {
            Text(
                text = "[STORY LOG]",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
            )
        },
        supportingContent = {
            Text(
                text = "Narration, player actions, system prompts, and visible dice output.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        },
    ) {
        if (entries.isEmpty()) {
            Text(
                text = emptyMessage,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            Column(
                verticalArrangement = Arrangement.spacedBy(ArcaneTheme.spacing.medium),
            ) {
                entries.forEach { entry ->
                    StoryLogEntry(entry = entry)
                }
            }
        }
    }
}

@Composable
internal fun StoryLogEntry(
    entry: StoryEntry,
    modifier: Modifier = Modifier,
) {
    val accentColor =
        when (entry.type) {
            StoryEntryType.NARRATION -> MaterialTheme.colorScheme.onSurface
            StoryEntryType.PLAYER_ACTION -> MaterialTheme.colorScheme.secondary
            StoryEntryType.SYSTEM_PROMPT -> MaterialTheme.colorScheme.onSurfaceVariant
            StoryEntryType.DICE_RESULT -> MaterialTheme.colorScheme.primaryContainer
        }
    val prefix =
        when (entry.type) {
            StoryEntryType.NARRATION -> "[NARRATION]"
            StoryEntryType.PLAYER_ACTION -> "[ACTION]"
            StoryEntryType.SYSTEM_PROMPT -> "[SYSTEM]"
            StoryEntryType.DICE_RESULT -> "[ROLL]"
        }

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(ArcaneTheme.spacing.xSmall),
    ) {
        Text(
            text = prefix,
            style = MaterialTheme.typography.labelMedium,
            color = accentColor,
        )
        Text(
            text = entry.text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        entry.diceResolution?.let { resolution ->
            Text(
                text = "Result: ${resolution.total}",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primaryContainer,
            )
        }
    }
}

private val previewEntries =
    listOf(
        StoryEntry(
            id = "1",
            type = StoryEntryType.NARRATION,
            text = "The iron door looms before you, its ancient lock caked with rust.",
        ),
        StoryEntry(
            id = "2",
            type = StoryEntryType.PLAYER_ACTION,
            text = "I attempt to pick the lock using my thieves' tools.",
            action = PlayerAction(rawInput = "Pick the lock"),
        ),
        StoryEntry(
            id = "3",
            type = StoryEntryType.DICE_RESULT,
            text = "Dexterity check rolled.",
            diceResolution =
                DiceRollResult(
                    roll = DiceRoll(diceCount = 1, sides = 20, modifier = 3),
                    dice = listOf(DieRoll(20, 11)),
                    total = 14,
                ),
        ),
    )

@Preview
@Composable
private fun StoryLogPreview() {
    ArcaneConsoleTheme {
        StoryLog(entries = previewEntries)
    }
}

@Preview
@Composable
private fun StoryLogEmptyPreview() {
    ArcaneConsoleTheme {
        StoryLog(entries = emptyList())
    }
}
