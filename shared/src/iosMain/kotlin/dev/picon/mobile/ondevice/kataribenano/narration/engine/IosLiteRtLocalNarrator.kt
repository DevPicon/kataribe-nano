package dev.picon.mobile.ondevice.kataribenano.narration.engine

import dev.picon.mobile.ondevice.kataribenano.inference.IosLiteRtRuntime
import dev.picon.mobile.ondevice.kataribenano.narration.model.NarrationInput
import dev.picon.mobile.ondevice.kataribenano.narration.model.NarrationOutput

class IosLiteRtLocalNarrator(
    private val runtime: IosLiteRtRuntime,
) : LocalNarrator {
    override suspend fun narrate(input: NarrationInput): NarrationOutput {
        return try {
            val text = runtime.generate(input.prompt).ifBlank {
                "The local narrator returned an empty response."
            }
            NarrationOutput(text = text)
        } catch (exception: IosLiteRtRuntime.IosLiteRtRuntimeException) {
            throw LocalNarrationException(exception.failure.userMessage, exception)
        }
    }
}
