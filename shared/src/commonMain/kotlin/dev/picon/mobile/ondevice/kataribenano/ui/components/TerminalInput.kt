package dev.picon.mobile.ondevice.kataribenano.ui.components

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import dev.picon.mobile.ondevice.kataribenano.ui.theme.ArcaneConsoleTheme

// TextFieldValue ownership lives in TerminalInputState so the IME buffer stays stable.
@Composable
fun TerminalInput(
    value: String,
    onValueChange: (String) -> String,
    modifier: Modifier = Modifier,
    label: String? = null,
    placeholder: String? = null,
    promptMarker: String = ">",
    enabled: Boolean = true,
    singleLine: Boolean = false,
    maxLines: Int = Int.MAX_VALUE,
) {
    var inputState by rememberSaveable(stateSaver = TerminalInputState.Saver) {
        mutableStateOf(TerminalInputState.initial(value))
    }

    // Parent state may lag one frame behind an IME callback. Reconcile only in
    // an effect, and let TerminalInputState ignore that stale value until the
    // accepted callback result is observed by the parent.
    LaunchedEffect(value) {
        inputState = inputState.reconcileExternal(value)
    }

    OutlinedTextField(
        value = inputState.fieldValue,
        onValueChange = { new ->
            val acceptedText = onValueChange(new.text)
            inputState = inputState.onUserEdit(new, acceptedText)
        },
        modifier = modifier,
        enabled = enabled,
        singleLine = singleLine,
        maxLines = maxLines,
        shape = RoundedCornerShape(0.dp),
        textStyle = MaterialTheme.typography.bodyMedium,
        label =
            label?.let {
                { Text(text = it.uppercase(), style = MaterialTheme.typography.labelMedium) }
            },
        placeholder =
            placeholder?.let {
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
        colors =
            OutlinedTextFieldDefaults.colors(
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

@Preview
@Composable
private fun TerminalInputEmptyPreview() {
    ArcaneConsoleTheme {
        TerminalInput(
            value = "",
            onValueChange = { it },
            label = "Action",
            placeholder = "Describe your action…",
        )
    }
}

@Preview
@Composable
private fun TerminalInputFilledPreview() {
    ArcaneConsoleTheme {
        TerminalInput(
            value = "I attempt to pick the lock on the iron door.",
            onValueChange = { it },
            label = "Action",
        )
    }
}

@Preview
@Composable
private fun TerminalInputDisabledPreview() {
    ArcaneConsoleTheme {
        TerminalInput(
            value = "Waiting for model…",
            onValueChange = { it },
            enabled = false,
            label = "Action",
        )
    }
}
