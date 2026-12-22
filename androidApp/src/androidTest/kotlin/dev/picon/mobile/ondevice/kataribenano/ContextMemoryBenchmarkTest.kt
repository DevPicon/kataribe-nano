package dev.picon.mobile.ondevice.kataribenano

import android.content.Context
import android.os.Build
import android.os.SystemClock
import androidx.test.platform.app.InstrumentationRegistry
import com.google.ai.edge.litertlm.Backend
import com.google.ai.edge.litertlm.ConversationConfig
import com.google.ai.edge.litertlm.Engine
import com.google.ai.edge.litertlm.EngineConfig
import com.google.ai.edge.litertlm.LiteRtLmJniException
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File
import java.util.concurrent.atomic.AtomicLong
import kotlin.concurrent.thread

/**
 * Measures one context limit in one fresh process. Run it through
 * scripts/benchmark-context-memory.py, which repeats it and compares limits.
 *
 * It mirrors the production engine configuration (CPU, app cache directory) and only adds
 * maxNumTokens. The embedding model and the UI are deliberately not loaded.
 */
class ContextMemoryBenchmarkTest {
    @Test(timeout = 900_000)
    fun measureContextLimit() {
        val arguments = InstrumentationRegistry.getArguments()
        assumeTrue(arguments.getString("contextMemoryBenchmark") == "true")
        val maxTokens = requireNotNull(arguments.getString("maxNumTokens")).toInt()
        val typicalTokens = arguments.getString("typicalTokens")?.toInt() ?: TYPICAL_TOKENS
        val model = File(requireNotNull(arguments.getString("modelPath")))
        assertTrue("Model is not readable: $model", model.canRead())

        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val report = measure(context, model, maxTokens, typicalTokens)
        File(context.filesDir, REPORT).writeText(report.toString())
    }

    private fun measure(
        context: Context,
        model: File,
        maxTokens: Int,
        typicalTokens: Int,
    ): JsonObject {
        // One cache per limit, so a run never reuses files prepared for another limit.
        val cache = File(context.cacheDir, "context-$maxTokens").apply { mkdirs() }
        val sampler = PeakSampler()
        val baseline = MemorySnapshot.read()
        val loadStart = SystemClock.elapsedRealtime()
        return Engine(
            EngineConfig(
                modelPath = model.absolutePath,
                backend = Backend.CPU(),
                maxNumTokens = maxTokens,
                cacheDir = cache.absolutePath,
            ),
        ).use { engine ->
            engine.initialize()
            val loadMillis = SystemClock.elapsedRealtime() - loadStart
            val loaded = MemorySnapshot.read()
            val limitError = rejectionMessage(engine, maxTokens)
            val typical = turn(engine, typicalTokens)
            val full = turn(engine, maxTokens - FULL_HEADROOM)
            val peak = sampler.stop()
            buildJsonObject {
                put("max_num_tokens", maxTokens)
                put("device", Build.MODEL)
                put("android_api", Build.VERSION.SDK_INT)
                put("load_ms", loadMillis)
                put("limit_error", limitError)
                put("baseline", baseline.toJson())
                put("loaded", loaded.toJson())
                put("typical_turn", typical)
                put("full_context", full)
                put("peak_private_kib", peak)
                put("peak_rss_kib", statusKib("VmHWM"))
            }
        }
    }

    /** Proves which limit the runtime really applied, before trusting any memory figure. */
    private fun rejectionMessage(
        engine: Engine,
        maxTokens: Int,
    ): String {
        val oversized = textOf(maxTokens + TOKENS_PER_UNIT * 8)
        val error =
            try {
                engine.createConversation(ConversationConfig()).use { it.sendMessage(oversized) }
                null
            } catch (exception: LiteRtLmJniException) {
                exception.message
            }
        assertTrue("Runtime did not apply $maxTokens: $error", error.orEmpty().contains(">= $maxTokens"))
        return error.orEmpty()
    }

    private fun turn(
        engine: Engine,
        targetTokens: Int,
    ): JsonObject =
        engine.createConversation(ConversationConfig(maxOutputToken = OUTPUT_TOKENS)).use { conversation ->
            val start = SystemClock.elapsedRealtime()
            conversation.sendMessage(textOf(targetTokens))
            val elapsed = SystemClock.elapsedRealtime() - start
            val used = conversation.getTokenCount()
            assertTrue("Expected about $targetTokens tokens, used $used", used >= targetTokens * 9 / 10)
            JsonObject(
                MemorySnapshot.read().toJson() +
                    buildJsonObject {
                        put("tokens_used", used)
                        put("turn_ms", elapsed)
                    },
            )
        }

    private fun textOf(tokens: Int): String = UNIT.repeat(tokens / TOKENS_PER_UNIT)

    /**
     * private = anonymous + shared memory + swap: what the app really costs the device.
     * file = mapped model pages, which the kernel can drop and read again.
     */
    private class MemorySnapshot(
        val privateKib: Long,
        val fileKib: Long,
        val swapKib: Long,
    ) {
        fun toJson() =
            buildJsonObject {
                put("private_kib", privateKib)
                put("file_kib", fileKib)
                put("swap_kib", swapKib)
            }

        companion object {
            fun read(): MemorySnapshot {
                val swap = statusKib("VmSwap")
                return MemorySnapshot(
                    privateKib = statusKib("RssAnon") + statusKib("RssShmem") + swap,
                    fileKib = statusKib("RssFile"),
                    swapKib = swap,
                )
            }
        }
    }

    private class PeakSampler {
        private val peak = AtomicLong()

        @Volatile private var running = true
        private val worker =
            thread(name = "memory-peak-sampler", isDaemon = true) {
                while (running) {
                    peak.accumulateAndGet(MemorySnapshot.read().privateKib, ::maxOf)
                    SystemClock.sleep(SAMPLE_MILLIS)
                }
            }

        fun stop(): Long {
            running = false
            worker.join()
            return peak.accumulateAndGet(MemorySnapshot.read().privateKib, ::maxOf)
        }
    }

    private companion object {
        const val REPORT = "context-memory.json"
        const val TYPICAL_TOKENS = 1_000
        const val FULL_HEADROOM = 128
        const val OUTPUT_TOKENS = 16
        const val SAMPLE_MILLIS = 50L

        // Measured with the Gemma 4 E2B tokenizer: 34 tokens per repetition.
        const val TOKENS_PER_UNIT = 34
        const val UNIT =
            "The vault antechamber stays silent. Lena raises the lantern to the obsidian wall and finds a mark " +
                "carved beside the door; the guardian has not yet noticed her presence. "

        fun statusKib(field: String): Long =
            File("/proc/self/status").useLines { lines ->
                lines
                    .first { it.startsWith("$field:") }
                    .filter(Char::isDigit)
                    .toLong()
            }
    }
}
