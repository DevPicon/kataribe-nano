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
            val raw = runtime.generate(input.prompt, input.responseSchema)
            val narrateMs = System.currentTimeMillis() - narrateStart
            if (raw.isBlank()) {
                log("narrate: blank response — prompt ${input.prompt.length} chars in ${narrateMs}ms")
            }
            val text = raw.ifBlank { "The local narrator returned an empty response." }
            log("narrate: complete — ${text.length} chars output in ${narrateMs}ms total")
            NarrationOutput(text = text)
        } catch (exception: AndroidLiteRtRuntime.AndroidLiteRtRuntimeException) {
            throw LocalNarrationException(exception.failure.userMessage, exception)
        }
    }
}
