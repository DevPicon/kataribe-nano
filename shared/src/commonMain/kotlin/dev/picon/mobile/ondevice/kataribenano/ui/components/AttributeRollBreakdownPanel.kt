package dev.picon.mobile.ondevice.kataribenano.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import dev.picon.mobile.ondevice.kataribenano.character.model.CharacterStat
import dev.picon.mobile.ondevice.kataribenano.dice.model.AttributeRollResult
import dev.picon.mobile.ondevice.kataribenano.ui.theme.ArcaneConsoleTheme
import dev.picon.mobile.ondevice.kataribenano.ui.theme.ArcaneTheme

@Composable
fun AttributeRollBreakdownPanel(
    rolls: Map<CharacterStat, AttributeRollResult>,
    modifier: Modifier = Modifier,
) {
    TerminalCard(
        modifier = modifier,
        headlineContent = {
            Text(
                text = "[ROLL BREAKDOWN]",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
            )
        },
        supportingContent = {
            Text(
                text = "Each score uses 4d6 and drops the lowest single die.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        },
    ) {
        if (rolls.isEmpty()) {
            Text(
                text = "No attribute rolls recorded yet.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            CharacterStat.entries.forEach { stat ->
                val result = rolls[stat] ?: return@forEach
                Column(
                    verticalArrangement = Arrangement.spacedBy(ArcaneTheme.spacing.xSmall),
                ) {
                    Text(
                        text = stat.displayLabel.uppercase(),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = "Raw: ${result.rawRolls.joinToString(separator = ", ")}",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Text(
                        text = "Dropped: ${result.droppedValue}   Kept: ${result.keptValues.joinToString(separator = ", ")}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = "Final Score: ${result.score}",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primaryContainer,
                    )
                }
            }
        }
    }
}

private val previewRolls = mapOf(
    CharacterStat.STRENGTH to AttributeRollResult(rawRolls = listOf(6, 5, 4, 3), droppedValue = 3, keptValues = listOf(6, 5, 4), score = 15),
    CharacterStat.DEXTERITY to AttributeRollResult(rawRolls = listOf(6, 6, 4, 2), droppedValue = 2, keptValues = listOf(6, 6, 4), score = 16),
    CharacterStat.CONSTITUTION to AttributeRollResult(rawRolls = listOf(5, 4, 3, 1), droppedValue = 1, keptValues = listOf(5, 4, 3), score = 12),
)

@Preview
@Composable
private fun AttributeRollBreakdownPanelPreview() {
    ArcaneConsoleTheme {
        AttributeRollBreakdownPanel(rolls = previewRolls)
    }
}

@Preview
@Composable
private fun AttributeRollBreakdownPanelEmptyPreview() {
    ArcaneConsoleTheme {
        AttributeRollBreakdownPanel(rolls = emptyMap())
    }
}
