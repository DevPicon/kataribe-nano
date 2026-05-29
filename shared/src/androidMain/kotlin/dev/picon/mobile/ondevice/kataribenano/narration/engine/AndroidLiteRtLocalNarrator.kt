package dev.picon.mobile.ondevice.kataribenano.narration.engine

import dev.picon.mobile.ondevice.kataribenano.inference.AndroidLiteRtRuntime
import dev.picon.mobile.ondevice.kataribenano.narration.model.NarrationInput
import dev.picon.mobile.ondevice.kataribenano.narration.model.NarrationOutput

private const val TAG = "LiteRtNarrator"
private fun log(msg: String) = println("D/$TAG: $msg")

class AndroidLiteRtLocalNarrator(
    private val runtime: AndroidLiteRtRuntime,
) : LocalNarrator {
    override suspend fun narrate(input: NarrationInput): NarrationOutput {
        log("narrate: start — prompt ${input.prompt.length} chars")
        val narrateStart = System.currentTimeMillis()
        return try {
            val text = runtime.generate(input.prompt).ifBlank {
                "The local narrator returned an empty response."
            }
            val narrateMs = System.currentTimeMillis() - narrateStart
            log("narrate: complete — ${text.length} chars output in ${narrateMs}ms total")
            NarrationOutput(text = text)
        } catch (exception: AndroidLiteRtRuntime.AndroidLiteRtRuntimeException) {
            throw LocalNarrationException(exception.failure.userMessage, exception)
        }
    }
}
