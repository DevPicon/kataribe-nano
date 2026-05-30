package dev.picon.mobile.ondevice.kataribenano.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import dev.picon.mobile.ondevice.kataribenano.ui.theme.ArcaneConsoleTheme
import dev.picon.mobile.ondevice.kataribenano.ui.theme.ArcaneTheme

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

@Preview
@Composable
private fun TerminalCardPreview() {
    ArcaneConsoleTheme {
        TerminalCard(
            headlineContent = { Text("[SECTION TITLE]", style = MaterialTheme.typography.titleMedium) },
            supportingContent = { Text("Supporting detail line.", style = MaterialTheme.typography.bodyMedium) },
            trailingContent = { StatusBadge("READY", tone = BadgeTone.READY) },
        ) {
            Text("Body content goes here.", style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Preview
@Composable
private fun TerminalCardMinimalPreview() {
    ArcaneConsoleTheme {
        TerminalCard {
            Text("Card with no header.", style = MaterialTheme.typography.bodyMedium)
        }
    }
}
