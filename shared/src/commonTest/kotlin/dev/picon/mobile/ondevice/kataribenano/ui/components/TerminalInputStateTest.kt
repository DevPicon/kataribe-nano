package dev.picon.mobile.ondevice.kataribenano.ui.components

import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import kotlin.test.Test
import kotlin.test.assertEquals

class TerminalInputStateTest {
    @Test
    fun staleParentRoundTripDoesNotReorderRapidTyping() {
        var state = TerminalInputState.initial("")

        listOf("K", "Ka", "Kar", "Karm", "Karmo", "Karmon").forEach { text ->
            state =
                state.onUserEdit(
                    candidate = TextFieldValue(text = text, selection = TextRange(text.length)),
                    acceptedText = text,
                )
            // This is the lagging StateFlow value that previously reset the
            // IME buffer and made the final text appear as "monKar".
            state = state.reconcileExternal(text.dropLast(1))
        }

        assertEquals("Karmon", state.fieldValue.text)
        assertEquals(TextRange(6), state.fieldValue.selection)
    }

    @Test
    fun acceptedExternalNormalizationUpdatesSelectionAtEnd() {
        val candidateText = "x".repeat(41)
        val state =
            TerminalInputState.initial("").onUserEdit(
                candidate =
                    TextFieldValue(
                        text = candidateText,
                        selection = TextRange(candidateText.length),
                    ),
                acceptedText = candidateText.take(40),
            )

        assertEquals("x".repeat(40), state.fieldValue.text)
        assertEquals(TextRange(40), state.fieldValue.selection)
        assertEquals(null, state.reconcileExternal("x".repeat(40)).pendingAcceptedText)
    }

    @Test
    fun externalReplacementIsAppliedAfterAcceptedValueIsAcknowledged() {
        val state =
            TerminalInputState
                .initial("Karmon")
                .onUserEdit(
                    candidate = TextFieldValue(text = "Karmon", selection = TextRange(6)),
                    acceptedText = "Karmon",
                ).reconcileExternal("Karmon")
                .reconcileExternal("Mira")

        assertEquals("Mira", state.fieldValue.text)
        assertEquals(TextRange(4), state.fieldValue.selection)
    }
}
