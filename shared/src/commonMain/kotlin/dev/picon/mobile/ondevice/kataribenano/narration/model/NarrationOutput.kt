package dev.picon.mobile.ondevice.kataribenano.narration.model

import dev.picon.mobile.ondevice.kataribenano.memory.model.RetrievedMemory
import dev.picon.mobile.ondevice.kataribenano.narration.grounding.NarrativeDiagnostics

data class NarrationOutput(
    val text: String = "",
    val prompt: String = "",
    val retrievedLore: List<RetrievedMemory> = emptyList(),
    val diagnostics: NarrativeDiagnostics? = null,
)
