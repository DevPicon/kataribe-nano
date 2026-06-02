package dev.picon.mobile.ondevice.kataribenano.ui.components

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import dev.picon.mobile.ondevice.kataribenano.ui.theme.ArcaneConsoleTheme

@Composable
fun TerminalInput(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    label: String? = null,
    placeholder: String? = null,
    promptMarker: String = ">",
    enabled: Boolean = true,
    singleLine: Boolean = false,
) {
    // Track cursor/selection locally as TextFieldValue so position is never
    // discarded during ViewModel state round-trips. Without this, OutlinedTextField
    // receives a plain String on each recomposition, Compose guesses where the cursor
    // should be, and the IME's composition buffer falls out of sync — causing letters
    // to appear out of order when typing fast or with predictive text.
    //
    // When the external value changes (e.g. the ViewModel trims to MAX_NAME_LENGTH),
    // we reset the cursor to the end of the new string.
    var fieldValue by remember { mutableStateOf(TextFieldValue(value)) }
    if (fieldValue.text != value) {
        fieldValue = TextFieldValue(text = value, selection = TextRange(value.length))
    }

    OutlinedTextField(
        value = fieldValue,
        onValueChange = { new ->
            fieldValue = new
            onValueChange(new.text)
        },
        modifier = modifier,
        enabled = enabled,
        singleLine = singleLine,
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

@Preview
@Composable
private fun TerminalInputEmptyPreview() {
    ArcaneConsoleTheme {
        TerminalInput(
            value = "",
            onValueChange = {},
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
            onValueChange = {},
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
            onValueChange = {},
            enabled = false,
            label = "Action",
        )
    }
}
