package dev.picon.mobile.ondevice.kataribenano.narration.engine

import dev.picon.mobile.ondevice.kataribenano.inference.AndroidLiteRtRuntime
import dev.picon.mobile.ondevice.kataribenano.narration.model.NarrationInput
import dev.picon.mobile.ondevice.kataribenano.narration.model.NarrationOutput

class AndroidLiteRtLocalNarrator(
    private val runtime: AndroidLiteRtRuntime,
) : LocalNarrator {
    override suspend fun narrate(input: NarrationInput): NarrationOutput {
        return try {
            val text = runtime.generate(input.prompt).ifBlank {
                "The local narrator returned an empty response."
            }
            NarrationOutput(text = text)
        } catch (exception: AndroidLiteRtRuntime.AndroidLiteRtRuntimeException) {
            throw LocalNarrationException(exception.failure.userMessage, exception)
        }
    }
}
