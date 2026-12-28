package dev.picon.mobile.ondevice.kataribenano.modelsetup.engine

import dev.picon.mobile.ondevice.kataribenano.inference.AndroidLiteRtRuntime
import dev.picon.mobile.ondevice.kataribenano.inference.LiteRtLmSession
import dev.picon.mobile.ondevice.kataribenano.inference.LiteRtLmSessionFactory
import dev.picon.mobile.ondevice.kataribenano.modelsetup.model.DefaultLocalModels
import dev.picon.mobile.ondevice.kataribenano.modelsetup.model.LocalModelDescriptor
import dev.picon.mobile.ondevice.kataribenano.modelsetup.model.ModelReadinessState
import kotlinx.coroutines.runBlocking
import java.io.ByteArrayInputStream
import java.io.File
import java.security.MessageDigest
import kotlin.io.path.createTempDirectory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AndroidModelDownloadTest {
    @Test
    fun downloadDestinationPathUsesModelsDirectoryAndDescriptorFilename() {
        val modelsDirectory = createTempDirectory().toFile()
        val descriptor = testDescriptor()
        val source = FakeDownloadSource(content = "model-bytes")
        val downloader = AndroidModelDownloader(modelsDirectory, source)

        val file = runSuspend { downloader.download(descriptor) }

        assertEquals(File(modelsDirectory, descriptor.localFilename), file)
    }

    @Test
    fun downloadWritesContentToFinalFile() {
        val modelsDirectory = createTempDirectory().toFile()
        val content = "fake-model-content"
        val source = FakeDownloadSource(content = content)
        val downloader = AndroidModelDownloader(modelsDirectory, source)

        val file = runSuspend { downloader.download(testDescriptor()) }

        assertEquals(content, file.readText())
    }

    @Test
    fun downloadCreatesMissingModelsDirectory() {
        val parentDir = createTempDirectory().toFile()
        val modelsDirectory = File(parentDir, "models")
        assertFalse(modelsDirectory.exists())
        val downloader = AndroidModelDownloader(modelsDirectory, FakeDownloadSource("data"))

        runSuspend { downloader.download(testDescriptor()) }

        assertTrue(modelsDirectory.exists())
    }

    @Test
    fun downloadDoesNotLeaveTempFileOnSuccess() {
        val modelsDirectory = createTempDirectory().toFile()
        val descriptor = testDescriptor()
        val downloader = AndroidModelDownloader(modelsDirectory, FakeDownloadSource("data"))

        runSuspend { downloader.download(descriptor) }

        val tempFile = File(modelsDirectory, "${descriptor.localFilename}.tmp")
        assertFalse(tempFile.exists(), "Temp file must be removed after successful download.")
    }

    @Test
    fun failedDownloadDoesNotProduceFinalFile() {
        val modelsDirectory = createTempDirectory().toFile()
        val descriptor = testDescriptor()
        val source = FakeDownloadSource(content = "data", responseCode = 404)
        val downloader = AndroidModelDownloader(modelsDirectory, source)

        var threw = false
        try {
            runSuspend { downloader.download(descriptor) }
        } catch (_: AndroidModelDownloader.AndroidModelDownloadException) {
            threw = true
        }

        assertTrue(threw, "Expected AndroidModelDownloadException for HTTP 404.")
        assertFalse(
            File(modelsDirectory, descriptor.localFilename).exists(),
            "Final model file must not exist after a failed download.",
        )
    }

    @Test
    fun failedDownloadDoesNotLeaveTempFile() {
        val modelsDirectory = createTempDirectory().toFile()
        val descriptor = testDescriptor()
        val source = FakeDownloadSource(content = "data", responseCode = 500)
        val downloader = AndroidModelDownloader(modelsDirectory, source)

        try {
            runSuspend { downloader.download(descriptor) }
        } catch (_: AndroidModelDownloader.AndroidModelDownloadException) {
        }

        assertFalse(
            File(modelsDirectory, "${descriptor.localFilename}.tmp").exists(),
            "Temp file must be removed after a failed download.",
        )
    }

    @Test
    fun downloadReplacesExistingFile() {
        val modelsDirectory = createTempDirectory().toFile()
        val descriptor = testDescriptor()
        File(modelsDirectory, descriptor.localFilename).writeText("wrong")
        val downloader = AndroidModelDownloader(modelsDirectory, FakeDownloadSource("expected-content"))

        val file = runSuspend { downloader.download(descriptor) }

        assertEquals("expected-content", file.readText())
    }

    @Test
    fun missingUrlThrowsDownloadException() {
        val modelsDirectory = createTempDirectory().toFile()
        val descriptor = testDescriptor(downloadUrl = null)
        val downloader = AndroidModelDownloader(modelsDirectory, FakeDownloadSource("data"))

        var threw = false
        try {
            runSuspend { downloader.download(descriptor) }
        } catch (_: AndroidModelDownloader.AndroidModelDownloadException) {
            threw = true
        } catch (_: IllegalArgumentException) {
            threw = true
        }

        assertTrue(threw, "Expected exception when downloadUrl is null.")
    }

    @Test
    fun managerDeleteRemovesFileAndReturnsNotDownloaded() {
        val modelsDirectory = createTempDirectory().toFile()
        val descriptor = testDescriptor(fileContent = "fake")
        File(modelsDirectory, descriptor.localFilename).writeText("fake")
        val runtime =
            AndroidLiteRtRuntime(
                modelDescriptor = descriptor,
                modelsDirectory = modelsDirectory,
                sessionFactory = NoOpSessionFactory,
            )
        val manager = AndroidLiteRtModelManager(runtime)

        val state = runSuspend { manager.deleteModel() }

        assertEquals(ModelReadinessState.MISSING, state)
        assertFalse(
            File(modelsDirectory, descriptor.localFilename).exists(),
            "Model file must be removed after deleteModel().",
        )
    }

    @Test
    fun managerDeleteAllowsDownloadingAgain() {
        val modelsDirectory = createTempDirectory().toFile()
        val descriptor = testDescriptor(fileContent = "fake")
        File(modelsDirectory, descriptor.localFilename).writeText("fake")
        val runtime =
            AndroidLiteRtRuntime(
                modelDescriptor = descriptor,
                modelsDirectory = modelsDirectory,
                sessionFactory = NoOpSessionFactory,
            )
        val manager =
            AndroidLiteRtModelManager(
                runtime = runtime,
                downloader = AndroidModelDownloader(modelsDirectory, FakeDownloadSource("new-content")),
            )

        runSuspend { manager.deleteModel() }
        assertEquals(ModelReadinessState.MISSING, runSuspend { manager.getReadinessState() })
    }

    @Test
    fun missingFileMapsToMissing() {
        val modelsDirectory = createTempDirectory().toFile()
        val runtime =
            AndroidLiteRtRuntime(
                modelDescriptor = testDescriptor(),
                modelsDirectory = modelsDirectory,
                sessionFactory = NoOpSessionFactory,
            )
        val manager = AndroidLiteRtModelManager(runtime)

        val state = runSuspend { manager.prepareSelectedModel() }

        assertEquals(ModelReadinessState.MISSING, state)
    }

    @Test
    fun checksumMismatchMapsToError() {
        val modelsDirectory = createTempDirectory().toFile()
        val descriptor = testDescriptor(fileContent = "good", sha256 = "deadbeef")
        File(modelsDirectory, descriptor.localFilename).writeText("different")
        val runtime =
            AndroidLiteRtRuntime(
                modelDescriptor = descriptor,
                modelsDirectory = modelsDirectory,
                sessionFactory = NoOpSessionFactory,
            )
        val manager = AndroidLiteRtModelManager(runtime)

        val state = runSuspend { manager.prepareSelectedModel() }

        assertEquals(ModelReadinessState.ERROR, state)
    }

    @Test
    fun startGameDisabledUnlessReady() {
        listOf(
            ModelReadinessState.UNKNOWN,
            ModelReadinessState.MISSING,
            ModelReadinessState.DOWNLOADING,
            ModelReadinessState.DOWNLOADED,
            ModelReadinessState.VERIFYING,
            ModelReadinessState.VERIFIED,
            ModelReadinessState.LOADING,
            ModelReadinessState.ERROR,
        ).forEach { state ->
            val uiState =
                dev.picon.mobile.ondevice.kataribenano.ui.model.ModelSetupUiState.createMock(
                    selectedModel = DefaultLocalModels.gemma4E2B,
                    readinessState = state,
                )
            assertFalse(
                uiState.isStartGameEnabled,
                "Start Game must be disabled when state is $state.",
            )
        }

        val readyState =
            dev.picon.mobile.ondevice.kataribenano.ui.model.ModelSetupUiState.createMock(
                selectedModel = DefaultLocalModels.gemma4E2B,
                readinessState = ModelReadinessState.READY,
            )
        assertTrue(readyState.isStartGameEnabled, "Start Game must be enabled when state is READY.")
    }

    @Test
    fun canDownloadModelOnlyWhenMissingOrError() {
        val canDownload = listOf(ModelReadinessState.MISSING, ModelReadinessState.ERROR)
        val cannotDownload =
            listOf(
                ModelReadinessState.UNKNOWN,
                ModelReadinessState.DOWNLOADING,
                ModelReadinessState.DOWNLOADED,
                ModelReadinessState.VERIFYING,
                ModelReadinessState.VERIFIED,
                ModelReadinessState.LOADING,
                ModelReadinessState.READY,
            )

        canDownload.forEach { state ->
            val ui =
                dev.picon.mobile.ondevice.kataribenano.ui.model.ModelSetupUiState.createMock(
                    selectedModel = DefaultLocalModels.gemma4E2B,
                    readinessState = state,
                )
            assertTrue(ui.canDownloadModel, "canDownloadModel must be true for state $state.")
        }
        cannotDownload.forEach { state ->
            val ui =
                dev.picon.mobile.ondevice.kataribenano.ui.model.ModelSetupUiState.createMock(
                    selectedModel = DefaultLocalModels.gemma4E2B,
                    readinessState = state,
                )
            assertFalse(ui.canDownloadModel, "canDownloadModel must be false for state $state.")
        }
    }

    @Test
    fun canDeleteModelNotAllowedWhileMissingOrDownloading() {
        val cannotDelete =
            listOf(
                ModelReadinessState.UNKNOWN,
                ModelReadinessState.MISSING,
                ModelReadinessState.DOWNLOADING,
            )
        cannotDelete.forEach { state ->
            val ui =
                dev.picon.mobile.ondevice.kataribenano.ui.model.ModelSetupUiState.createMock(
                    selectedModel = DefaultLocalModels.gemma4E2B,
                    readinessState = state,
                )
            assertFalse(ui.canDeleteModel, "canDeleteModel must be false for state $state.")
        }

        val canDelete =
            listOf(
                ModelReadinessState.DOWNLOADED,
                ModelReadinessState.VERIFYING,
                ModelReadinessState.VERIFIED,
                ModelReadinessState.LOADING,
                ModelReadinessState.READY,
                ModelReadinessState.ERROR,
            )
        canDelete.forEach { state ->
            val ui =
                dev.picon.mobile.ondevice.kataribenano.ui.model.ModelSetupUiState.createMock(
                    selectedModel = DefaultLocalModels.gemma4E2B,
                    readinessState = state,
                )
            assertTrue(ui.canDeleteModel, "canDeleteModel must be true for state $state.")
        }
    }

    @Test
    fun generateOverLimitReturnsEmptyWithoutCallingSession() {
        val modelsDir = createTempDirectory("generate-over-limit").toFile()
        val descriptor = testDescriptor()
        File(modelsDir, descriptor.localFilename).writeText("")
        var generateCallCount = 0
        val runtime =
            AndroidLiteRtRuntime(
                modelDescriptor = descriptor,
                modelsDirectory = modelsDir,
                sessionFactory = countingSessionFactory { generateCallCount++ },
            )

        val result =
            runSuspend {
                runtime.generate("x".repeat(AndroidLiteRtRuntime.MAX_PROMPT_CHARS + 1))
            }

        assertEquals("", result, "Over-limit prompt must return empty string.")
        assertEquals(0, generateCallCount, "Session must not be called for over-limit prompt.")
    }

    @Test
    fun generateAtLimitCallsSession() {
        val modelsDir = createTempDirectory("generate-at-limit").toFile()
        val descriptor = testDescriptor()
        File(modelsDir, descriptor.localFilename).writeText("")
        var generateCallCount = 0
        val runtime =
            AndroidLiteRtRuntime(
                modelDescriptor = descriptor,
                modelsDirectory = modelsDir,
                sessionFactory = countingSessionFactory { generateCallCount++ },
            )
        runSuspend { runtime.prepare() }

        val result =
            runSuspend {
                runtime.generate("x".repeat(AndroidLiteRtRuntime.MAX_PROMPT_CHARS))
            }

        assertEquals(1, generateCallCount, "Session must be called for prompt at the limit.")
        assertEquals("response", result, "Return value from session must be forwarded to caller.")
    }

    private fun countingSessionFactory(onGenerate: () -> Unit): LiteRtLmSessionFactory =
        object : LiteRtLmSessionFactory {
            override fun create(
                modelPath: String,
                modelDescriptor: LocalModelDescriptor,
            ): LiteRtLmSession =
                object : LiteRtLmSession {
                    override fun initialize() = Unit

                    override fun generate(
                        prompt: String,
                        responseSchema: String?,
                    ): String {
                        onGenerate()
                        return "response"
                    }

                    override fun close() = Unit
                }
        }

    private fun testDescriptor(
        fileContent: String = "",
        sha256: String = sha256(fileContent),
        downloadUrl: String? = "https://fake.test/model.litertlm",
    ): LocalModelDescriptor =
        LocalModelDescriptor(
            id = "test-model",
            displayName = "Test Model",
            localFilename = "test-model.litertlm",
            format = ".litertlm",
            expectedSizeBytes = fileContent.length.toLong(),
            sha256 = sha256,
            downloadUrl = downloadUrl,
        )

    private fun sha256(value: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
        return digest
            .digest(value.toByteArray())
            .joinToString(separator = "") { byte -> "%02x".format(byte) }
    }

    private object NoOpSessionFactory : LiteRtLmSessionFactory {
        override fun create(
            modelPath: String,
            modelDescriptor: LocalModelDescriptor,
        ): LiteRtLmSession =
            object : LiteRtLmSession {
                override fun initialize() = Unit

                override fun generate(
                    prompt: String,
                    responseSchema: String?,
                ) = ""

                override fun close() = Unit
            }
    }

    private class FakeDownloadSource(
        private val content: String,
        private val responseCode: Int = 200,
    ) : ModelDownloadSource {
        override fun connect(url: String): ModelDownloadConnection =
            object : ModelDownloadConnection {
                override val responseCode: Int get() = this@FakeDownloadSource.responseCode
                override val contentLength: Long get() = content.toByteArray().size.toLong()

                override fun openInputStream() = ByteArrayInputStream(content.toByteArray())

                override fun disconnect() = Unit
            }
    }

    private fun <T> runSuspend(block: suspend () -> T): T = runBlocking { block() }
}
