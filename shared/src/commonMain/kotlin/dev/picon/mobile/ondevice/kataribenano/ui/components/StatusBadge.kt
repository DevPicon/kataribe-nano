package dev.picon.mobile.ondevice.kataribenano.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import dev.picon.mobile.ondevice.kataribenano.ui.theme.ArcaneConsoleTheme
import dev.picon.mobile.ondevice.kataribenano.ui.theme.ArcaneTheme

enum class BadgeTone {
    READY,
    PENDING,
    WARNING,
    ERROR,
    NEUTRAL,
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
private fun badgeContainerColor(tone: BadgeTone): Color = when (tone) {
    BadgeTone.READY -> MaterialTheme.colorScheme.surfaceContainerHighest
    BadgeTone.PENDING -> MaterialTheme.colorScheme.surfaceContainerHigh
    BadgeTone.WARNING -> MaterialTheme.colorScheme.surfaceContainerHigh
    BadgeTone.ERROR -> MaterialTheme.colorScheme.errorContainer
    BadgeTone.NEUTRAL -> MaterialTheme.colorScheme.surfaceContainer
}

@Composable
private fun badgeBorderColor(tone: BadgeTone): Color = when (tone) {
    BadgeTone.READY -> MaterialTheme.colorScheme.primaryContainer
    BadgeTone.PENDING -> MaterialTheme.colorScheme.secondary
    BadgeTone.WARNING -> MaterialTheme.colorScheme.secondaryContainer
    BadgeTone.ERROR -> MaterialTheme.colorScheme.error
    BadgeTone.NEUTRAL -> MaterialTheme.colorScheme.outline
}

@Composable
private fun badgeContentColor(tone: BadgeTone): Color = when (tone) {
    BadgeTone.READY -> MaterialTheme.colorScheme.primary
    BadgeTone.PENDING -> MaterialTheme.colorScheme.secondary
    BadgeTone.WARNING -> MaterialTheme.colorScheme.secondary
    BadgeTone.ERROR -> MaterialTheme.colorScheme.onErrorContainer
    BadgeTone.NEUTRAL -> MaterialTheme.colorScheme.onSurfaceVariant
}

@Preview
@Composable
private fun StatusBadgeAllTonesPreview() {
    ArcaneConsoleTheme {
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            BadgeTone.entries.forEach { tone ->
                StatusBadge(label = tone.name, tone = tone)
            }
        }
    }
}
