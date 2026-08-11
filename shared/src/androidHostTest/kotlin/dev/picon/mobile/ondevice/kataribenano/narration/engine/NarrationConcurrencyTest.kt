package dev.picon.mobile.ondevice.kataribenano.narration.engine

import dev.picon.mobile.ondevice.kataribenano.narration.model.NarrationInput
import dev.picon.mobile.ondevice.kataribenano.narration.model.NarrationOutput
import dev.picon.mobile.ondevice.kataribenano.story.model.SceneResolutionResult
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalCoroutinesApi::class)
class NarrationConcurrencyTest {
    @Test
    fun concurrentNarrationsNeverEnterTheNarratorAtTheSameTime() =
        runTest {
            val narrator = ConcurrencyRecordingNarrator()
            val orchestrator = NarrationOrchestrator(narrator)
            val resolution = SceneResolutionResult()

            val first = async { orchestrator.narrate(resolution) }
            val second = async { orchestrator.narrate(resolution) }
            advanceUntilIdle()

            first.await()
            second.await()
            assertEquals(2, narrator.callCount)
            assertEquals(1, narrator.maxConcurrentCalls)
        }

    private class ConcurrencyRecordingNarrator : LocalNarrator {
        var callCount = 0
        var maxConcurrentCalls = 0
        private var activeCalls = 0

        override suspend fun narrate(input: NarrationInput): NarrationOutput {
            callCount++
            activeCalls++
            maxConcurrentCalls = maxOf(maxConcurrentCalls, activeCalls)
            delay(100)
            activeCalls--
            return NarrationOutput(text = "recorded")
        }
    }
}
