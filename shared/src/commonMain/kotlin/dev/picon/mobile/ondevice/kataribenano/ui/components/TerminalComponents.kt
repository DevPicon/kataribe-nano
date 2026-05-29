package dev.picon.mobile.ondevice.kataribenano.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import dev.picon.mobile.ondevice.kataribenano.character.model.CharacterClass
import dev.picon.mobile.ondevice.kataribenano.character.model.CharacterLoadout
import dev.picon.mobile.ondevice.kataribenano.character.model.CharacterStat
import dev.picon.mobile.ondevice.kataribenano.character.model.CharacterStats
import dev.picon.mobile.ondevice.kataribenano.dice.model.AttributeRollResult
import dev.picon.mobile.ondevice.kataribenano.dice.model.DiceRollResult
import dev.picon.mobile.ondevice.kataribenano.modelsetup.model.LocalModelDescriptor
import dev.picon.mobile.ondevice.kataribenano.modelsetup.model.ModelReadinessState
import dev.picon.mobile.ondevice.kataribenano.story.model.StoryEntry
import dev.picon.mobile.ondevice.kataribenano.story.model.StoryEntryType
import dev.picon.mobile.ondevice.kataribenano.ui.theme.ArcaneTheme

enum class TerminalButtonTone {
    PRIMARY,
    SECONDARY,
    DANGER,
}

enum class BadgeTone {
    READY,
    PENDING,
    WARNING,
    ERROR,
    NEUTRAL,
}

@Composable
fun TerminalButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    tone: TerminalButtonTone = TerminalButtonTone.PRIMARY,
    contentPadding: PaddingValues = PaddingValues(
        horizontal = ArcaneTheme.spacing.large,
        vertical = ArcaneTheme.spacing.medium,
    ),
    content: @Composable RowScope.() -> Unit,
) {
    Button(
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        shape = RoundedCornerShape(0.dp),
        colors = terminalButtonColors(tone = tone),
        border = BorderStroke(1.dp, terminalButtonOutline(tone = tone, enabled = enabled)),
        contentPadding = contentPadding,
        content = content,
    )
}

@Composable
fun TerminalCard(
    modifier: Modifier = Modifier,
    headlineContent: (@Composable () -> Unit)? = null,
    supportingContent: (@Composable () -> Unit)? = null,
    trailingContent: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(0.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(ArcaneTheme.spacing.large),
            verticalArrangement = Arrangement.spacedBy(ArcaneTheme.spacing.medium),
        ) {
            if (headlineContent != null || supportingContent != null || trailingContent != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(ArcaneTheme.spacing.medium),
                    verticalAlignment = Alignment.Top,
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(ArcaneTheme.spacing.xSmall),
                    ) {
                        headlineContent?.invoke()
                        supportingContent?.invoke()
                    }
                    trailingContent?.invoke()
                }
            }
            Column(
                verticalArrangement = Arrangement.spacedBy(ArcaneTheme.spacing.medium),
                content = content,
            )
        }
    }
}

@Composable
fun TerminalInput(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    label: String? = null,
    placeholder: String? = null,
    promptMarker: String = ">",
    enabled: Boolean = true,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier,
        enabled = enabled,
        singleLine = false,
        shape = RoundedCornerShape(0.dp),
        textStyle = MaterialTheme.typography.bodyMedium,
        label = label?.let {
            { Text(text = it.uppercase(), style = MaterialTheme.typography.labelMedium) }
        },
        placeholder = placeholder?.let {
            {
                Text(
                    text = it,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        prefix = {
            Text(
                text = promptMarker,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.secondary,
            )
        },
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = MaterialTheme.colorScheme.primaryContainer,
            unfocusedBorderColor = MaterialTheme.colorScheme.outline,
            focusedTextColor = MaterialTheme.colorScheme.onSurface,
            unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
            cursorColor = MaterialTheme.colorScheme.primaryContainer,
            focusedLabelColor = MaterialTheme.colorScheme.primaryContainer,
            unfocusedLabelColor = MaterialTheme.colorScheme.onSurfaceVariant,
            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
            disabledContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
            disabledBorderColor = MaterialTheme.colorScheme.outlineVariant,
            disabledTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
        ),
    )
}

@Composable
fun StatusBadge(
    label: String,
    modifier: Modifier = Modifier,
    tone: BadgeTone = BadgeTone.NEUTRAL,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(0.dp),
        color = badgeContainerColor(tone),
        contentColor = badgeContentColor(tone),
        border = BorderStroke(1.dp, badgeBorderColor(tone)),
    ) {
        Text(
            text = "[${label.uppercase()}]",
            modifier = Modifier.padding(
                horizontal = ArcaneTheme.spacing.small,
                vertical = ArcaneTheme.spacing.xSmall,
            ),
            style = MaterialTheme.typography.labelMedium,
        )
    }
}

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
                color = if (passed) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.error
                },
            )
        }
    }
}

@Composable
fun ClassSelectionGrid(
    classes: List<CharacterClass>,
    selectedClass: CharacterClass?,
    onClassSelected: (CharacterClass) -> Unit,
    modifier: Modifier = Modifier,
) {
    FlowRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(ArcaneTheme.spacing.small),
        verticalArrangement = Arrangement.spacedBy(ArcaneTheme.spacing.small),
    ) {
        classes.forEach { characterClass ->
            val isSelected = characterClass == selectedClass
            Surface(
                modifier = Modifier.clickable { onClassSelected(characterClass) },
                shape = RoundedCornerShape(0.dp),
                color = if (isSelected) {
                    MaterialTheme.colorScheme.surfaceContainerHigh
                } else {
                    MaterialTheme.colorScheme.surfaceContainerLowest
                },
                border = BorderStroke(
                    1.dp,
                    if (isSelected) MaterialTheme.colorScheme.primaryContainer
                    else MaterialTheme.colorScheme.outlineVariant,
                ),
            ) {
                Text(
                    text = characterClass.displayName.uppercase(),
                    modifier = Modifier.padding(
                        horizontal = ArcaneTheme.spacing.medium,
                        vertical = ArcaneTheme.spacing.small,
                    ),
                    style = MaterialTheme.typography.labelLarge,
                    color = if (isSelected) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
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
fun ActionChip(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    enabled: Boolean = true,
) {
    Surface(
        modifier = modifier.clickable(
            enabled = enabled,
            onClick = onClick,
        ),
        shape = RoundedCornerShape(0.dp),
        color = if (selected) MaterialTheme.colorScheme.surfaceContainerHigh
        else MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(
            1.dp,
            if (!enabled) MaterialTheme.colorScheme.outlineVariant
            else if (selected) MaterialTheme.colorScheme.primaryContainer
            else MaterialTheme.colorScheme.outlineVariant,
        ),
    ) {
        Text(
            text = label.uppercase(),
            modifier = Modifier.padding(
                horizontal = ArcaneTheme.spacing.medium,
                vertical = ArcaneTheme.spacing.small,
            ),
            style = MaterialTheme.typography.labelLarge,
            color = if (!enabled) MaterialTheme.colorScheme.onSurfaceVariant
            else if (selected) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
fun ModelStatusCard(
    readinessState: ModelReadinessState,
    modifier: Modifier = Modifier,
    modelDescriptor: LocalModelDescriptor? = null,
    description: String = modelStatusDescription(readinessState),
) {
    TerminalCard(
        modifier = modifier,
        headlineContent = {
            Text(
                text = "[MODEL STATUS]",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
            )
        },
        supportingContent = {
            Text(
                text = modelDescriptor?.let { "${it.displayName} ${it.version}" } ?: "No local model selected.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        },
        trailingContent = {
            StatusBadge(
                label = readinessState.name,
                tone = readinessState.badgeTone,
            )
        },
    ) {
        Text(
            text = description,
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}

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

@Composable
fun CharacterLoadoutPanel(
    loadout: CharacterLoadout?,
    modifier: Modifier = Modifier,
) {
    TerminalCard(
        modifier = modifier,
        headlineContent = {
            Text(
                text = "[PRESET LOADOUT]",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
            )
        },
        supportingContent = {
            Text(
                text = loadout?.fantasyDescription ?: "Select a class to inspect its preset loadout.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        },
    ) {
        if (loadout == null) {
            Text(
                text = "No class selected.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            Text(
                text = "Weapon: ${loadout.startingWeapon}",
                style = MaterialTheme.typography.bodyMedium,
            )
            Text(
                text = "Abilities: ${loadout.startingAbilities.joinToString()}",
                style = MaterialTheme.typography.bodyMedium,
            )
            Text(
                text = "Kit: ${loadout.inventoryItemIds.joinToString()}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun StoryLogEntry(entry: StoryEntry) {
    val accentColor = when (entry.type) {
        StoryEntryType.NARRATION -> MaterialTheme.colorScheme.onSurface
        StoryEntryType.PLAYER_ACTION -> MaterialTheme.colorScheme.secondary
        StoryEntryType.SYSTEM_PROMPT -> MaterialTheme.colorScheme.onSurfaceVariant
        StoryEntryType.DICE_RESULT -> MaterialTheme.colorScheme.primaryContainer
    }
    val prefix = when (entry.type) {
        StoryEntryType.NARRATION -> "[NARRATION]"
        StoryEntryType.PLAYER_ACTION -> "[ACTION]"
        StoryEntryType.SYSTEM_PROMPT -> "[SYSTEM]"
        StoryEntryType.DICE_RESULT -> "[ROLL]"
    }

    Column(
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

@Composable
private fun terminalButtonColors(tone: TerminalButtonTone): ButtonColors {
    return when (tone) {
        TerminalButtonTone.PRIMARY -> ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            disabledContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        TerminalButtonTone.SECONDARY -> ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            contentColor = MaterialTheme.colorScheme.onSurface,
            disabledContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        TerminalButtonTone.DANGER -> ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.errorContainer,
            contentColor = MaterialTheme.colorScheme.onErrorContainer,
            disabledContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun terminalButtonOutline(
    tone: TerminalButtonTone,
    enabled: Boolean,
): Color {
    if (!enabled) return MaterialTheme.colorScheme.outlineVariant
    return when (tone) {
        TerminalButtonTone.PRIMARY -> MaterialTheme.colorScheme.primaryContainer
        TerminalButtonTone.SECONDARY -> MaterialTheme.colorScheme.outline
        TerminalButtonTone.DANGER -> MaterialTheme.colorScheme.error
    }
}

@Composable
private fun badgeContainerColor(tone: BadgeTone): Color {
    return when (tone) {
        BadgeTone.READY -> MaterialTheme.colorScheme.surfaceContainerHighest
        BadgeTone.PENDING -> MaterialTheme.colorScheme.surfaceContainerHigh
        BadgeTone.WARNING -> MaterialTheme.colorScheme.surfaceContainerHigh
        BadgeTone.ERROR -> MaterialTheme.colorScheme.errorContainer
        BadgeTone.NEUTRAL -> MaterialTheme.colorScheme.surfaceContainer
    }
}

@Composable
private fun badgeBorderColor(tone: BadgeTone): Color {
    return when (tone) {
        BadgeTone.READY -> MaterialTheme.colorScheme.primaryContainer
        BadgeTone.PENDING -> MaterialTheme.colorScheme.secondary
        BadgeTone.WARNING -> MaterialTheme.colorScheme.secondaryContainer
        BadgeTone.ERROR -> MaterialTheme.colorScheme.error
        BadgeTone.NEUTRAL -> MaterialTheme.colorScheme.outline
    }
}

@Composable
private fun badgeContentColor(tone: BadgeTone): Color {
    return when (tone) {
        BadgeTone.READY -> MaterialTheme.colorScheme.primary
        BadgeTone.PENDING -> MaterialTheme.colorScheme.secondary
        BadgeTone.WARNING -> MaterialTheme.colorScheme.secondary
        BadgeTone.ERROR -> MaterialTheme.colorScheme.onErrorContainer
        BadgeTone.NEUTRAL -> MaterialTheme.colorScheme.onSurfaceVariant
    }
}

private val ModelReadinessState.badgeTone: BadgeTone
    get() = when (this) {
        ModelReadinessState.UNKNOWN -> BadgeTone.NEUTRAL
        ModelReadinessState.MISSING -> BadgeTone.WARNING
        ModelReadinessState.DOWNLOADING -> BadgeTone.PENDING
        ModelReadinessState.DOWNLOADED -> BadgeTone.PENDING
        ModelReadinessState.VERIFYING -> BadgeTone.PENDING
        ModelReadinessState.VERIFIED -> BadgeTone.PENDING
        ModelReadinessState.LOADING -> BadgeTone.PENDING
        ModelReadinessState.READY -> BadgeTone.READY
        ModelReadinessState.ERROR -> BadgeTone.ERROR
    }

private fun modelStatusDescription(readinessState: ModelReadinessState): String {
    return when (readinessState) {
        ModelReadinessState.UNKNOWN ->
            "The shell has not inspected the local inference runtime yet."
        ModelReadinessState.MISSING ->
            "No compatible local model is mounted. Gameplay stays sealed."
        ModelReadinessState.DOWNLOADING ->
            "The model payload is being staged onto the device."
        ModelReadinessState.DOWNLOADED ->
            "The model file is present and waiting for integrity checks."
        ModelReadinessState.VERIFYING ->
            "Model integrity checks are running before the runtime can load."
        ModelReadinessState.VERIFIED ->
            "The model file passed verification and is ready for runtime load."
        ModelReadinessState.LOADING ->
            "Runtime checks are in progress. Terminal commands remain gated."
        ModelReadinessState.READY ->
            "Inference path is available. The Start Game route is unlocked."
        ModelReadinessState.ERROR ->
            "A local runtime fault was detected. Re-seal the model before continuing."
    }
}

private val CharacterStat.displayLabel: String
    get() = name.lowercase().replaceFirstChar { it.titlecase() }
