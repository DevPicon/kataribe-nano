package dev.picon.mobile.ondevice.kataribenano.ui.components

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import dev.picon.mobile.ondevice.kataribenano.dice.model.DiceRoll
import dev.picon.mobile.ondevice.kataribenano.dice.model.DiceRollResult
import dev.picon.mobile.ondevice.kataribenano.dice.model.DieRoll
import dev.picon.mobile.ondevice.kataribenano.ui.theme.ArcaneConsoleTheme

@Composable
fun DiceResultCard(
    formula: String,
    result: DiceRollResult,
    modifier: Modifier = Modifier,
    outcomeLabel: String? = null,
    difficultyClass: Int? = null,
    success: Boolean? = null,
) {
    TerminalCard(
        modifier = modifier,
        headlineContent = {
            Text(
                text = "[ROLL RESOLUTION]",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
            )
        },
        supportingContent = {
            Text(
                text = formula,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.secondary,
            )
        },
        trailingContent = {
            StatusBadge(
                label = outcomeLabel ?: "total ${result.total}",
                tone = when (success) {
                    true -> BadgeTone.READY
                    false -> BadgeTone.ERROR
                    null -> BadgeTone.NEUTRAL
                },
            )
        },
    ) {
        val dieSummary = result.dice.joinToString(separator = " + ") { die -> die.value.toString() }
        Text(
            text = "Dice: $dieSummary",
            style = MaterialTheme.typography.bodyMedium,
        )
        Text(
            text = "Modifier: ${result.roll.modifier}",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = "Total: ${result.total}",
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.primaryContainer,
        )
        difficultyClass?.let { dc ->
            Text(
                text = "DC: $dc",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        success?.let { passed ->
            Text(
                text = if (passed) "Outcome: Success" else "Outcome: Failure",
                style = MaterialTheme.typography.bodyMedium,
                color = if (passed) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
            )
        }
    }
}

private val previewResult = DiceRollResult(
    roll = DiceRoll(diceCount = 2, sides = 6, modifier = 3),
    dice = listOf(DieRoll(6, 4), DieRoll(6, 5)),
    total = 12,
)

@Preview
@Composable
private fun DiceResultCardSuccessPreview() {
    ArcaneConsoleTheme {
        DiceResultCard(
            formula = "2d6+3",
            result = previewResult,
            difficultyClass = 10,
            success = true,
        )
    }
}

@Preview
@Composable
private fun DiceResultCardFailurePreview() {
    ArcaneConsoleTheme {
        DiceResultCard(
            formula = "2d6+3",
            result = previewResult,
            difficultyClass = 15,
            success = false,
        )
    }
}

@Preview
@Composable
private fun DiceResultCardNoOutcomePreview() {
    ArcaneConsoleTheme {
        DiceResultCard(formula = "1d20", result = previewResult)
    }
}
