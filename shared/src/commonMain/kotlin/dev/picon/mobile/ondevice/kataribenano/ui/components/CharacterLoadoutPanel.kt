package dev.picon.mobile.ondevice.kataribenano.ui.components

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import dev.picon.mobile.ondevice.kataribenano.character.model.CharacterClass
import dev.picon.mobile.ondevice.kataribenano.character.model.CharacterLoadout
import dev.picon.mobile.ondevice.kataribenano.character.model.StartingItems
import dev.picon.mobile.ondevice.kataribenano.ui.theme.ArcaneConsoleTheme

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
                text = "Kit: ${loadout.inventoryItemIds.joinToString { StartingItems.kitItem(it).name }}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Preview
@Composable
private fun CharacterLoadoutPanelFilledPreview() {
    ArcaneConsoleTheme {
        CharacterLoadoutPanel(
            loadout = CharacterLoadout.presetFor(CharacterClass.FIGHTER),
        )
    }
}

@Preview
@Composable
private fun CharacterLoadoutPanelNullPreview() {
    ArcaneConsoleTheme {
        CharacterLoadoutPanel(loadout = null)
    }
}
