package dev.picon.mobile.ondevice.kataribenano.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import dev.picon.mobile.ondevice.kataribenano.ui.theme.ArcaneConsoleTheme
import dev.picon.mobile.ondevice.kataribenano.ui.theme.ArcaneTheme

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

@Preview
@Composable
private fun ActionChipDefaultPreview() {
    ArcaneConsoleTheme {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ActionChip(label = "Attack", onClick = {}, selected = false)
            ActionChip(label = "Flee", onClick = {}, selected = true)
            ActionChip(label = "Inspect", onClick = {}, enabled = false)
        }
    }
}
