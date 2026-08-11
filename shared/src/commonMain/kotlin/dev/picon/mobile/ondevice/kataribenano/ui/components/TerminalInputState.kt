package dev.picon.mobile.ondevice.kataribenano.ui.components

import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue

/**
 * State kept by [TerminalInput] while the accepted value travels through a
 * ViewModel. The pending value prevents a stale parent recomposition from
 * replacing the IME buffer between two keystrokes.
 */
internal data class TerminalInputState(
    val fieldValue: TextFieldValue,
    val pendingAcceptedText: String? = null,
) {
    fun onUserEdit(
        candidate: TextFieldValue,
        acceptedText: String,
    ): TerminalInputState {
        val acceptedValue =
            if (candidate.text == acceptedText) {
                candidate
            } else {
                TextFieldValue(
                    text = acceptedText,
                    selection = TextRange(acceptedText.length),
                )
            }
        return copy(
            fieldValue = acceptedValue,
            pendingAcceptedText = acceptedText,
        )
    }

    fun reconcileExternal(externalText: String): TerminalInputState =
        when {
            externalText == fieldValue.text -> {
                copy(pendingAcceptedText = null)
            }

            pendingAcceptedText != null -> {
                this
            }

            else -> {
                copy(
                    fieldValue =
                        TextFieldValue(
                            text = externalText,
                            selection = TextRange(externalText.length),
                        ),
                )
            }
        }

    companion object {
        fun initial(text: String): TerminalInputState =
            TerminalInputState(
                fieldValue =
                    TextFieldValue(
                        text = text,
                        selection = TextRange(text.length),
                    ),
            )
    }
}
