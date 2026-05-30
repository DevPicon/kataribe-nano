package dev.picon.mobile.ondevice.kataribenano.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import dev.picon.mobile.ondevice.kataribenano.ui.theme.ArcaneConsoleTheme
import dev.picon.mobile.ondevice.kataribenano.ui.theme.ArcaneTheme

enum class TerminalButtonTone {
    PRIMARY,
    SECONDARY,
    DANGER,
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
private fun terminalButtonOutline(tone: TerminalButtonTone, enabled: Boolean): Color {
    if (!enabled) return MaterialTheme.colorScheme.outlineVariant
    return when (tone) {
        TerminalButtonTone.PRIMARY -> MaterialTheme.colorScheme.primaryContainer
        TerminalButtonTone.SECONDARY -> MaterialTheme.colorScheme.outline
        TerminalButtonTone.DANGER -> MaterialTheme.colorScheme.error
    }
}

@Preview
@Composable
private fun TerminalButtonPrimaryPreview() {
    ArcaneConsoleTheme {
        TerminalButton(onClick = {}, tone = TerminalButtonTone.PRIMARY) {
            Text("PRIMARY")
        }
    }
}

@Preview
@Composable
private fun TerminalButtonSecondaryPreview() {
    ArcaneConsoleTheme {
        TerminalButton(onClick = {}, tone = TerminalButtonTone.SECONDARY) {
            Text("SECONDARY")
        }
    }
}

@Preview
@Composable
private fun TerminalButtonDangerPreview() {
    ArcaneConsoleTheme {
        TerminalButton(onClick = {}, tone = TerminalButtonTone.DANGER) {
            Text("DANGER")
        }
    }
}

@Preview
@Composable
private fun TerminalButtonDisabledPreview() {
    ArcaneConsoleTheme {
        TerminalButton(onClick = {}, enabled = false) {
            Text("DISABLED")
        }
    }
}
