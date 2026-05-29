package dev.picon.mobile.ondevice.kataribenano.inference

import dev.picon.mobile.ondevice.kataribenano.modelsetup.engine.IosLiteRtModelManager
import dev.picon.mobile.ondevice.kataribenano.modelsetup.model.LocalModelDescriptor
import dev.picon.mobile.ondevice.kataribenano.modelsetup.model.ModelReadinessState
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.usePinned
import platform.Foundation.NSFileManager
import platform.Foundation.NSTemporaryDirectory
import platform.posix.fclose
import platform.posix.fopen
import platform.posix.fwrite
import kotlin.coroutines.Continuation
import kotlin.coroutines.CoroutineContext
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.coroutines.startCoroutine
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class IosLiteRtRuntimeTest {

    @Test
    fun prepareMarksModelReadyWhenFileAndSessionAreValid() {
        val model = LocalModelDescriptor(
            id = "ios-test-model",
            displayName = "iOS Test Model",
            format = ".litertlm",
            localFilename = "ios-ready-model.litertlm",
            expectedSizeBytes = 3,
            sha256 = "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad",
        )
        val modelsDirectory = createTempModelsDirectory("ready")
        writeFile("$modelsDirectory/${model.localFilename}", "abc".encodeToByteArray())
        val runtime = IosLiteRtRuntime(
            modelDescriptor = model,
            modelsDirectoryPath = modelsDirectory,
            sessionFactory = RecordingSessionFactory(responseText = "Narration"),
        )

        val readiness = runSuspend { runtime.prepare() }

        assertEquals(ModelReadinessState.READY, readiness)
        assertEquals(ModelReadinessState.READY, runSuspend { runtime.getReadinessState() })
    }

    @Test
    fun prepareReturnsErrorStateWhenChecksumDoesNotMatch() {
        val model = LocalModelDescriptor(
            id = "ios-test-model",
            displayName = "iOS Test Model",
            format = ".litertlm",
            localFilename = "ios-bad-model.litertlm",
            expectedSizeBytes = 3,
            sha256 = "not-a-real-checksum",
        )
        val modelsDirectory = createTempModelsDirectory("checksum")
        writeFile("$modelsDirectory/${model.localFilename}", "abc".encodeToByteArray())
        val runtime = IosLiteRtRuntime(
            modelDescriptor = model,
            modelsDirectoryPath = modelsDirectory,
            sessionFactory = RecordingSessionFactory(responseText = "unused"),
        )
        val manager = IosLiteRtModelManager(runtime)

        val readiness = runSuspend { manager.prepareSelectedModel() }

        assertEquals(ModelReadinessState.ERROR, readiness)
    }

    @Test
    fun generatePassesPromptToSession() {
        val model = LocalModelDescriptor(
            id = "ios-test-model",
            displayName = "iOS Test Model",
            format = ".litertlm",
            localFilename = "ios-prompt-model.litertlm",
            expectedSizeBytes = 3,
        )
        val modelsDirectory = createTempModelsDirectory("prompt")
        writeFile("$modelsDirectory/${model.localFilename}", "abc".encodeToByteArray())
        val sessionFactory = RecordingSessionFactory(responseText = "Echoed narration")
        val runtime = IosLiteRtRuntime(
            modelDescriptor = model,
            modelsDirectoryPath = modelsDirectory,
            sessionFactory = sessionFactory,
        )

        val output = runSuspend { runtime.generate("prompt from orchestrator") }

        assertEquals("Echoed narration", output)
        assertEquals("prompt from orchestrator", sessionFactory.lastPrompt)
    }

    @OptIn(ExperimentalForeignApi::class)
    private fun writeFile(path: String, bytes: ByteArray) {
        val handle = fopen(path, "wb") ?: error("Could not open $path for writing")
        try {
            bytes.usePinned { pinned ->
                fwrite(pinned.addressOf(0), 1u, bytes.size.toULong(), handle)
            }
        } finally {
            fclose(handle)
        }
    }

    @OptIn(ExperimentalForeignApi::class)
    private fun createTempModelsDirectory(label: String): String {
        val baseDirectory = "${NSTemporaryDirectory().trimEnd('/')}/kataribe-nano-ios-tests/$label"
        NSFileManager.defaultManager.createDirectoryAtPath(
            path = baseDirectory,
            withIntermediateDirectories = true,
            attributes = null,
            error = null,
        )
        return baseDirectory
    }

    private fun <T> runSuspend(block: suspend () -> T): T {
        var outcome: Result<T>? = null

        block.startCoroutine(
            object : Continuation<T> {
                override val context: CoroutineContext = EmptyCoroutineContext

                override fun resumeWith(result: Result<T>) {
                    outcome = result
                }
            }
        )

        return checkNotNull(outcome).getOrThrow()
    }
    private class RecordingSessionFactory(
        private val responseText: String,
    ) : LiteRtLmSessionFactory {
        var lastPrompt: String? = null

        override fun create(
            modelPath: String,
            modelDescriptor: LocalModelDescriptor,
        ): LiteRtLmSession {
            assertTrue(modelPath.endsWith(modelDescriptor.localFilename))
            return object : LiteRtLmSession {
                override fun initialize() = Unit

                override fun generate(prompt: String): String {
                    lastPrompt = prompt
                    return responseText
                }

                override fun close() = Unit
            }
        }
    }
}
