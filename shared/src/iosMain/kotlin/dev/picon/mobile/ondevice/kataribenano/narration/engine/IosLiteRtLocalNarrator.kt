package dev.picon.mobile.ondevice.kataribenano.narration.engine

import dev.picon.mobile.ondevice.kataribenano.inference.IosLiteRtRuntime
import dev.picon.mobile.ondevice.kataribenano.narration.model.NarrationInput
import dev.picon.mobile.ondevice.kataribenano.narration.model.NarrationOutput
import kotlin.time.TimeSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val TAG = "LiteRtNarrator"
private fun log(msg: String) = println("D/$TAG: $msg")

class IosLiteRtLocalNarrator(
    private val runtime: IosLiteRtRuntime,
) : LocalNarrator {
    override suspend fun narrate(input: NarrationInput): NarrationOutput = withContext(Dispatchers.Default) {
        log("narrate: start — prompt ${input.prompt.length} chars")
        val narrateMark = TimeSource.Monotonic.markNow()
        try {
            val text = runtime.generate(input.prompt).ifBlank {
                "The local narrator returned an empty response."
            }
            val narrateMs = narrateMark.elapsedNow().inWholeMilliseconds
            log("narrate: complete — ${text.length} chars output in ${narrateMs}ms total")
            NarrationOutput(text = text)
        } catch (exception: IosLiteRtRuntime.IosLiteRtRuntimeException) {
            throw LocalNarrationException(exception.failure.userMessage, exception)
        }
    }
}
