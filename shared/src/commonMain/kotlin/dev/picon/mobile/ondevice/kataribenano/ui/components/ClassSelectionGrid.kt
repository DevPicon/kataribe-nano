package dev.picon.mobile.ondevice.kataribenano.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import dev.picon.mobile.ondevice.kataribenano.character.model.CharacterClass
import dev.picon.mobile.ondevice.kataribenano.ui.theme.ArcaneConsoleTheme
import dev.picon.mobile.ondevice.kataribenano.ui.theme.ArcaneTheme

@OptIn(ExperimentalLayoutApi::class)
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

@Preview
@Composable
private fun ClassSelectionGridPreview() {
    ArcaneConsoleTheme {
        ClassSelectionGrid(
            classes = CharacterClass.entries,
            selectedClass = CharacterClass.FIGHTER,
            onClassSelected = {},
        )
    }
}

@Preview
@Composable
private fun ClassSelectionGridNoneSelectedPreview() {
    ArcaneConsoleTheme {
        ClassSelectionGrid(
            classes = CharacterClass.entries,
            selectedClass = null,
            onClassSelected = {},
        )
    }
}
