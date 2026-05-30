package dev.picon.mobile.ondevice.kataribenano.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import dev.picon.mobile.ondevice.kataribenano.character.model.CharacterStat
import dev.picon.mobile.ondevice.kataribenano.character.model.CharacterStats
import dev.picon.mobile.ondevice.kataribenano.ui.theme.ArcaneConsoleTheme

@Composable
fun CharacterStatsPanel(
    stats: CharacterStats,
    modifier: Modifier = Modifier,
    supportingText: String = "Six classic attributes generated with 4d6, dropping the lowest die.",
) {
    TerminalCard(
        modifier = modifier,
        headlineContent = {
            Text(
                text = "[ATTRIBUTE MATRIX]",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
            )
        },
        supportingContent = {
            Text(
                text = supportingText,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        },
    ) {
        CharacterStat.entries.forEach { stat ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = stat.displayLabel,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = stats[stat]?.toString() ?: "--",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primaryContainer,
                )
            }
        }
    }
}

internal val CharacterStat.displayLabel: String
    get() = name.lowercase().replaceFirstChar { it.titlecase() }

@Preview
@Composable
private fun CharacterStatsPanelFilledPreview() {
    ArcaneConsoleTheme {
        CharacterStatsPanel(
            stats = CharacterStats(
                strength = 16,
                dexterity = 14,
                constitution = 13,
                intelligence = 10,
                wisdom = 12,
                charisma = 8,
            ),
        )
    }
}

@Preview
@Composable
private fun CharacterStatsPanelEmptyPreview() {
    ArcaneConsoleTheme {
        CharacterStatsPanel(stats = CharacterStats())
    }
}
