@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)

package dev.picon.mobile.ondevice.kataribenano.modelsetup.engine

import dev.picon.mobile.ondevice.kataribenano.inference.IosLiteRtRuntime
import dev.picon.mobile.ondevice.kataribenano.inference.LiteRtLmSession
import dev.picon.mobile.ondevice.kataribenano.inference.LiteRtLmSessionFactory
import dev.picon.mobile.ondevice.kataribenano.modelsetup.model.DefaultLocalModels
import dev.picon.mobile.ondevice.kataribenano.modelsetup.model.LocalModelDescriptor
import dev.picon.mobile.ondevice.kataribenano.modelsetup.model.ModelReadinessState
import dev.picon.mobile.ondevice.kataribenano.ui.model.ModelSetupUiState
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.usePinned
import kotlinx.coroutines.runBlocking
import platform.Foundation.NSFileManager
import platform.Foundation.NSTemporaryDirectory
import platform.posix.fclose
import platform.posix.fopen
import platform.posix.fread
import platform.posix.fwrite
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class IosModelDownloadTest {
    @Test
    fun downloadDestinationPathUsesModelsDirectoryAndDescriptorFilename() {
        val modelsDir = createTempModelsDirectory("dest-path")
        val descriptor = testDescriptor()
        val source = FakeIosModelDownloadSource(content = "model-bytes")
        val downloader = IosModelDownloader(modelsDir, source)

        downloader.download(descriptor)

        assertTrue(
            NSFileManager.defaultManager.fileExistsAtPath("$modelsDir/${descriptor.localFilename}"),
            "Final file must exist at the expected path after a successful download.",
        )
    }

    @Test
    fun downloadWritesContentToFinalFile() {
        val modelsDir = createTempModelsDirectory("writes-content")
        val content = "fake-model-content"
        val source = FakeIosModelDownloadSource(content = content)
        val downloader = IosModelDownloader(modelsDir, source)

        downloader.download(testDescriptor())

        val written = readFile("$modelsDir/${testDescriptor().localFilename}")
        assertEquals(content, written)
    }

    @Test
    fun downloadCreatesMissingModelsDirectory() {
        val baseDir = "${NSTemporaryDirectory().trimEnd('/')}/kataribe-ios-test/create-dir"
        val modelsDir = "$baseDir/models"
        assertFalse(
            NSFileManager.defaultManager.fileExistsAtPath(modelsDir),
            "Models directory must not exist before download.",
        )
        val downloader = IosModelDownloader(modelsDir, FakeIosModelDownloadSource("data"))

        downloader.download(testDescriptor())

        assertTrue(
            NSFileManager.defaultManager.fileExistsAtPath(modelsDir),
            "Models directory must be created during download.",
        )
    }

    @Test
    fun downloadDoesNotLeaveTempFileOnSuccess() {
        val modelsDir = createTempModelsDirectory("no-temp")
        val descriptor = testDescriptor()
        val downloader = IosModelDownloader(modelsDir, FakeIosModelDownloadSource("data"))

        downloader.download(descriptor)

        assertFalse(
            NSFileManager.defaultManager.fileExistsAtPath("$modelsDir/${descriptor.localFilename}.tmp"),
            "Temp file must not remain after a successful download.",
        )
    }

    @Test
    fun failedDownloadDoesNotProduceFinalFile() {
        val modelsDir = createTempModelsDirectory("fail-no-final")
        val descriptor = testDescriptor()
        val source = FakeIosModelDownloadSource(content = "data", statusCode = 404)
        val downloader = IosModelDownloader(modelsDir, source)

        var threw = false
        try {
            downloader.download(descriptor)
        } catch (_: IosModelDownloader.IosModelDownloadException) {
            threw = true
        }

        assertTrue(threw, "Expected IosModelDownloadException for HTTP 404.")
        assertFalse(
            NSFileManager.defaultManager.fileExistsAtPath("$modelsDir/${descriptor.localFilename}"),
            "Final model file must not exist after a failed download.",
        )
    }

    @Test
    fun failedDownloadDoesNotLeaveTempFile() {
        val modelsDir = createTempModelsDirectory("fail-no-temp")
        val descriptor = testDescriptor()
        val source = FakeIosModelDownloadSource(content = "data", statusCode = 500)
        val downloader = IosModelDownloader(modelsDir, source)

        try {
            downloader.download(descriptor)
        } catch (_: IosModelDownloader.IosModelDownloadException) {
        }

        assertFalse(
            NSFileManager.defaultManager.fileExistsAtPath("$modelsDir/${descriptor.localFilename}.tmp"),
            "Temp file must not remain after a failed download.",
        )
    }

    @Test
    fun downloadForwardsProgressCallbackToCaller() {
        val modelsDir = createTempModelsDirectory("progress-callback")
        val received = mutableListOf<Float>()
        val downloader = IosModelDownloader(modelsDir, FakeIosModelDownloadSource("data"))

        downloader.download(testDescriptor()) { progress -> received.add(progress) }

        assertTrue(received.isNotEmpty(), "onProgress must be called at least once.")
        assertTrue(received.all { it in 0.0f..1.0f }, "All progress values must be in [0, 1].")
    }

    @Test
    fun existingModelFileSkipsDownloadSource() {
        val modelsDir = createTempModelsDirectory("guard-existing")
        val descriptor = testDescriptor()
        val finalPath = "$modelsDir/${descriptor.localFilename}"
        writeFile(finalPath, "original-content".encodeToByteArray())
        val source = FakeIosModelDownloadSource(content = "new-content")
        val downloader = IosModelDownloader(modelsDir, source)

        downloader.download(descriptor)

        assertEquals(0, source.fetchCallCount, "Source must not be contacted when final file already exists.")
        assertEquals("original-content", readFile(finalPath), "Existing file must not be overwritten.")
    }

    @Test
    fun downloadProceedsAfterExistingFileIsDeleted() {
        val modelsDir = createTempModelsDirectory("guard-delete-redownload")
        val descriptor = testDescriptor()
        val finalPath = "$modelsDir/${descriptor.localFilename}"
        writeFile(finalPath, "original-content".encodeToByteArray())
        val source = FakeIosModelDownloadSource(content = "new-content")
        val downloader = IosModelDownloader(modelsDir, source)

        downloader.download(descriptor)
        assertEquals(0, source.fetchCallCount, "Source must not be contacted while file exists.")

        NSFileManager.defaultManager.removeItemAtPath(finalPath, error = null)

        downloader.download(descriptor)
        assertEquals(1, source.fetchCallCount, "Source must be contacted after file is deleted.")
        assertEquals("new-content", readFile(finalPath), "New content must be written after re-download.")
    }

    @Test
    fun existingFileWithUnexpectedSizeIsReplaced() {
        val modelsDir = createTempModelsDirectory("guard-wrong-size")
        val content = "expected-content"
        val descriptor = testDescriptor(expectedSizeBytes = content.encodeToByteArray().size.toLong())
        val finalPath = "$modelsDir/${descriptor.localFilename}"
        writeFile(finalPath, "wrong".encodeToByteArray())
        val source = FakeIosModelDownloadSource(content = content)
        val downloader = IosModelDownloader(modelsDir, source)

        downloader.download(descriptor)
        assertEquals(1, source.fetchCallCount, "A file with the wrong size must be downloaded again.")
        assertEquals(content, readFile(finalPath))

        downloader.download(descriptor)
        assertEquals(1, source.fetchCallCount, "A file with the expected size must not be downloaded again.")
    }

    @Test
    fun failedReplacementKeepsExistingFile() {
        val modelsDir = createTempModelsDirectory("guard-wrong-size-failure")
        val descriptor = testDescriptor(expectedSizeBytes = 100)
        val finalPath = "$modelsDir/${descriptor.localFilename}"
        writeFile(finalPath, "wrong".encodeToByteArray())
        val source = FakeIosModelDownloadSource(content = "data", statusCode = 500)

        assertFailsWith<IosModelDownloader.IosModelDownloadException> {
            IosModelDownloader(modelsDir, source).download(descriptor)
        }

        assertEquals("wrong", readFile(finalPath))
    }

    @Test
    fun missingUrlThrowsDownloadException() {
        val modelsDir = createTempModelsDirectory("missing-url")
        val descriptor = testDescriptor(downloadUrl = null)
        val downloader = IosModelDownloader(modelsDir, FakeIosModelDownloadSource("data"))

        var threw = false
        try {
            downloader.download(descriptor)
        } catch (_: IosModelDownloader.IosModelDownloadException) {
            threw = true
        } catch (_: IllegalArgumentException) {
            threw = true
        }

        assertTrue(threw, "Expected exception when downloadUrl is null.")
    }

    @Test
    fun managerDeleteRemovesFileAndReturnsMissing() {
        val modelsDir = createTempModelsDirectory("delete-file")
        val descriptor = testDescriptor()
        val finalPath = "$modelsDir/${descriptor.localFilename}"
        writeFile(finalPath, "fake".encodeToByteArray())
        val runtime =
            IosLiteRtRuntime(
                modelDescriptor = descriptor,
                modelsDirectoryPath = modelsDir,
                sessionFactory = NoOpSessionFactory,
            )
        val manager = IosLiteRtModelManager(runtime)

        val state = runBlocking { manager.deleteModel() }

        assertEquals(ModelReadinessState.MISSING, state)
        assertFalse(
            NSFileManager.defaultManager.fileExistsAtPath(finalPath),
            "Model file must be removed after deleteModel().",
        )
    }

    @Test
    fun managerDeleteAllowsDownloadingAgain() {
        val modelsDir = createTempModelsDirectory("delete-redownload")
        val descriptor = testDescriptor()
        writeFile("$modelsDir/${descriptor.localFilename}", "fake".encodeToByteArray())
        val runtime =
            IosLiteRtRuntime(
                modelDescriptor = descriptor,
                modelsDirectoryPath = modelsDir,
                sessionFactory = NoOpSessionFactory,
            )
        val manager =
            IosLiteRtModelManager(
                runtime = runtime,
                downloader = IosModelDownloader(modelsDir, FakeIosModelDownloadSource("new-content")),
            )

        runBlocking { manager.deleteModel() }
        assertEquals(ModelReadinessState.MISSING, runBlocking { manager.getReadinessState() })
    }

    @Test
    fun missingFileMapsToMissing() {
        val modelsDir = createTempModelsDirectory("missing-file")
        val runtime =
            IosLiteRtRuntime(
                modelDescriptor = testDescriptor(),
                modelsDirectoryPath = modelsDir,
                sessionFactory = NoOpSessionFactory,
            )
        val manager = IosLiteRtModelManager(runtime)

        val state = runBlocking { manager.prepareSelectedModel() }

        assertEquals(ModelReadinessState.MISSING, state)
    }

    @Test
    fun checksumMismatchMapsToError() {
        val modelsDir = createTempModelsDirectory("checksum-mismatch")
        val content = "model-content"
        val descriptor =
            testDescriptor(
                expectedSizeBytes = content.encodeToByteArray().size.toLong(),
                sha256 = "0000000000000000000000000000000000000000000000000000000000000000",
            )
        writeFile("$modelsDir/${descriptor.localFilename}", content.encodeToByteArray())
        val runtime =
            IosLiteRtRuntime(
                modelDescriptor = descriptor,
                modelsDirectoryPath = modelsDir,
                sessionFactory = NoOpSessionFactory,
            )
        val manager = IosLiteRtModelManager(runtime)

        val state = runBlocking { manager.prepareSelectedModel() }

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
                ModelSetupUiState.createMock(
                    selectedModel = DefaultLocalModels.gemma4E2B,
                    readinessState = state,
                )
            assertFalse(
                uiState.isStartGameEnabled,
                "Start Game must be disabled when state is $state.",
            )
        }
        val readyState =
            ModelSetupUiState.createMock(
                selectedModel = DefaultLocalModels.gemma4E2B,
                readinessState = ModelReadinessState.READY,
            )
        assertTrue(readyState.isStartGameEnabled, "Start Game must be enabled when state is READY.")
    }

    @Test
    fun canDownloadModelOnlyWhenMissingOrError() {
        listOf(ModelReadinessState.MISSING, ModelReadinessState.ERROR).forEach { state ->
            val ui =
                ModelSetupUiState.createMock(
                    selectedModel = DefaultLocalModels.gemma4E2B,
                    readinessState = state,
                )
            assertTrue(ui.canDownloadModel, "canDownloadModel must be true for state $state.")
        }
        listOf(
            ModelReadinessState.UNKNOWN,
            ModelReadinessState.DOWNLOADING,
            ModelReadinessState.DOWNLOADED,
            ModelReadinessState.VERIFYING,
            ModelReadinessState.VERIFIED,
            ModelReadinessState.LOADING,
            ModelReadinessState.READY,
        ).forEach { state ->
            val ui =
                ModelSetupUiState.createMock(
                    selectedModel = DefaultLocalModels.gemma4E2B,
                    readinessState = state,
                )
            assertFalse(ui.canDownloadModel, "canDownloadModel must be false for state $state.")
        }
    }

    @Test
    fun canDeleteModelNotAllowedWhileMissingOrDownloading() {
        listOf(
            ModelReadinessState.UNKNOWN,
            ModelReadinessState.MISSING,
            ModelReadinessState.DOWNLOADING,
        ).forEach { state ->
            val ui =
                ModelSetupUiState.createMock(
                    selectedModel = DefaultLocalModels.gemma4E2B,
                    readinessState = state,
                )
            assertFalse(ui.canDeleteModel, "canDeleteModel must be false for state $state.")
        }
        listOf(
            ModelReadinessState.DOWNLOADED,
            ModelReadinessState.VERIFYING,
            ModelReadinessState.VERIFIED,
            ModelReadinessState.LOADING,
            ModelReadinessState.READY,
            ModelReadinessState.ERROR,
        ).forEach { state ->
            val ui =
                ModelSetupUiState.createMock(
                    selectedModel = DefaultLocalModels.gemma4E2B,
                    readinessState = state,
                )
            assertTrue(ui.canDeleteModel, "canDeleteModel must be true for state $state.")
        }
    }

    @Test
    fun generateOverLimitReturnsEmptyWithoutCallingSession() {
        val modelsDir = createTempModelsDirectory("generate-over-limit")
        val descriptor = testDescriptor()
        writeFile("$modelsDir/${descriptor.localFilename}", "fake".encodeToByteArray())
        var generateCallCount = 0
        val runtime =
            IosLiteRtRuntime(
                modelDescriptor = descriptor,
                modelsDirectoryPath = modelsDir,
                sessionFactory = countingSessionFactory { generateCallCount++ },
            )

        val result =
            runBlocking {
                runtime.generate("x".repeat(IosLiteRtRuntime.MAX_PROMPT_CHARS + 1))
            }

        assertEquals("", result, "Over-limit prompt must return empty string.")
        assertEquals(0, generateCallCount, "Session must not be called for over-limit prompt.")
    }

    @Test
    fun generateAtLimitCallsSession() {
        val modelsDir = createTempModelsDirectory("generate-at-limit")
        val descriptor = testDescriptor()
        writeFile("$modelsDir/${descriptor.localFilename}", "fake".encodeToByteArray())
        var generateCallCount = 0
        val runtime =
            IosLiteRtRuntime(
                modelDescriptor = descriptor,
                modelsDirectoryPath = modelsDir,
                sessionFactory = countingSessionFactory { generateCallCount++ },
            )

        val result = runBlocking { runtime.generate("x".repeat(IosLiteRtRuntime.MAX_PROMPT_CHARS)) }

        assertEquals(1, generateCallCount, "Session must be called for prompt at the limit.")
        assertEquals("response", result, "Return value from session must be forwarded to caller.")
    }

    // --- helpers ---

    private fun testDescriptor(
        expectedSizeBytes: Long? = null,
        sha256: String? = null,
        downloadUrl: String? = "https://fake.test/model.litertlm",
    ): LocalModelDescriptor =
        LocalModelDescriptor(
            id = "ios-test-model",
            displayName = "iOS Test Model",
            localFilename = "ios-test-model.litertlm",
            format = ".litertlm",
            expectedSizeBytes = expectedSizeBytes,
            sha256 = sha256,
            downloadUrl = downloadUrl,
        )

    private fun createTempModelsDirectory(label: String): String {
        val path = "${NSTemporaryDirectory().trimEnd('/')}/kataribe-ios-download-test/$label"
        NSFileManager.defaultManager.createDirectoryAtPath(
            path = path,
            withIntermediateDirectories = true,
            attributes = null,
            error = null,
        )
        return path
    }

    private fun writeFile(
        path: String,
        bytes: ByteArray,
    ) {
        val handle = fopen(path, "wb") ?: error("Could not open $path for writing")
        try {
            bytes.usePinned { pinned ->
                fwrite(pinned.addressOf(0), 1u, bytes.size.toULong(), handle)
            }
        } finally {
            fclose(handle)
        }
    }

    private fun readFile(path: String): String {
        val handle = fopen(path, "rb") ?: return ""
        try {
            val buffer = ByteArray(4096)
            val sb = StringBuilder()
            while (true) {
                val read =
                    buffer.usePinned { pinned ->
                        fread(pinned.addressOf(0), 1u, buffer.size.toULong(), handle).toInt()
                    }
                if (read <= 0) break
                sb.append(buffer.decodeToString(0, read))
            }
            return sb.toString()
        } finally {
            fclose(handle)
        }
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

    private class FakeIosModelDownloadSource(
        private val content: String,
        private val statusCode: Int = 200,
    ) : IosModelDownloadSource {
        var fetchCallCount: Int = 0

        override fun fetchToFile(
            url: String,
            destinationPath: String,
            onProgress: (Float) -> Unit,
        ): IosDownloadResult {
            fetchCallCount++
            if (statusCode != 200) {
                return IosDownloadResult(
                    statusCode = statusCode,
                    contentLength = content.encodeToByteArray().size.toLong(),
                    success = false,
                )
            }
            onProgress(0.0f)
            val bytes = content.encodeToByteArray()
            val handle =
                fopen(destinationPath, "wb")
                    ?: return IosDownloadResult(statusCode = 0, contentLength = -1L, success = false)
            bytes.usePinned { pinned ->
                fwrite(pinned.addressOf(0), 1u, bytes.size.toULong(), handle)
            }
            fclose(handle)
            onProgress(1.0f)
            return IosDownloadResult(
                statusCode = 200,
                contentLength = bytes.size.toLong(),
                success = true,
            )
        }
    }
}
