@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)

package dev.picon.mobile.ondevice.kataribenano.inference

import dev.picon.mobile.ondevice.kataribenano.modelsetup.model.LocalModelDescriptor
import dev.picon.mobile.ondevice.kataribenano.modelsetup.model.ModelReadinessState
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.alloc
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.usePinned
import kotlinx.coroutines.runBlocking
import platform.Foundation.NSFileManager
import platform.Foundation.NSTemporaryDirectory
import platform.posix.fclose
import platform.posix.fopen
import platform.posix.fwrite
import platform.posix.stat
import kotlin.test.Test
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class IosLiteRtVerificationSidecarTest {
    private companion object {
        const val MODEL_SHA256 = "357e5d6fafa34d27360fec24b4326d3534905e33c6acdee60198fb078b7b79e5"
    }

    @Test
    fun skipsSha256WhenSidecarIsValid() {
        val modelFile = modelFile("model-bytes")
        val descriptor = descriptor(modelFile, sha256 = "sidecar-approved")
        writeFile(
            sidecarFile(modelFile),
            VerificationSidecar(
                expectedSha256 = descriptor.sha256!!,
                fileSize = 11,
                fileLastModifiedSec = lastModifiedSec(modelFile),
                verifiedAtMs = 1,
            ).asProperties().encodeToByteArray(),
        )

        assertTrue(
            runBlocking { runtime(descriptor, modelFile.substringBeforeLast('/')).prepare() } ==
                ModelReadinessState.READY,
        )
    }

    @Test
    fun runsSha256WhenSidecarIsMissing() {
        val modelFile = modelFile("model-bytes")
        val descriptor = descriptor(modelFile, sha256 = "wrong")

        assertFailsWith<IosLiteRtRuntime.IosLiteRtRuntimeException> {
            runBlocking { runtime(descriptor, modelFile.substringBeforeLast('/')).prepare() }
        }
    }

    @Test
    fun runsSha256WhenSidecarDescriptorSha256Changed() {
        val modelFile = modelFile("model-bytes")
        val descriptor = descriptor(modelFile)
        writeFile(sidecarFile(modelFile), sidecar(modelFile, expectedSha256 = "stale").encodeToByteArray())

        assertTrue(
            runBlocking { runtime(descriptor, modelFile.substringBeforeLast('/')).prepare() } ==
                ModelReadinessState.READY,
        )
        assertTrue(readFile(sidecarFile(modelFile)).contains(descriptor.sha256!!))
    }

    @Test
    fun runsSha256WhenFileSizeChanged() {
        val modelFile = modelFile("model-bytes")
        val descriptor = descriptor(modelFile)
        writeFile(sidecarFile(modelFile), sidecar(modelFile, fileSize = 12).encodeToByteArray())

        assertTrue(
            runBlocking { runtime(descriptor, modelFile.substringBeforeLast('/')).prepare() } ==
                ModelReadinessState.READY,
        )
    }

    @Test
    fun runsSha256WhenLastModifiedChanged() {
        val modelFile = modelFile("model-bytes")
        val descriptor = descriptor(modelFile)
        writeFile(
            sidecarFile(modelFile),
            sidecar(modelFile, fileLastModifiedSec = lastModifiedSec(modelFile) + 1).encodeToByteArray(),
        )

        assertTrue(
            runBlocking { runtime(descriptor, modelFile.substringBeforeLast('/')).prepare() } ==
                ModelReadinessState.READY,
        )
    }

    @Test
    fun deleteModelRemovesSidecar() {
        val modelFile = modelFile("model-bytes")
        val descriptor = descriptor(modelFile)
        val directory = modelFile.substringBeforeLast('/')
        val runtime = runtime(descriptor, directory)
        runBlocking { runtime.prepare() }
        assertTrue(NSFileManager.defaultManager.fileExistsAtPath(sidecarFile(modelFile)))

        runtime.deleteModelFile()

        assertFalse(NSFileManager.defaultManager.fileExistsAtPath(sidecarFile(modelFile)))
    }

    @Test
    fun corruptSidecarFallsBackToFullVerification() {
        val modelFile = modelFile("model-bytes")
        val descriptor = descriptor(modelFile)
        writeFile(sidecarFile(modelFile), "not-properties".encodeToByteArray())

        assertTrue(
            runBlocking { runtime(descriptor, modelFile.substringBeforeLast('/')).prepare() } ==
                ModelReadinessState.READY,
        )
    }

    private fun runtime(
        descriptor: LocalModelDescriptor,
        directory: String,
    ) = IosLiteRtRuntime(
        modelDescriptor = descriptor,
        modelsDirectoryPath = directory,
        sessionFactory =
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
                        ): String = "ok"

                        override fun close() = Unit
                    }
            },
    )

    private fun descriptor(
        modelPath: String,
        sha256: String = MODEL_SHA256,
    ) = LocalModelDescriptor(
        id = "sidecar-test",
        displayName = "Sidecar test",
        format = ".litertlm",
        localFilename = modelPath.substringAfterLast('/'),
        expectedSizeBytes = 11,
        sha256 = sha256,
    )

    private fun modelFile(content: String): String {
        val directory = "${NSTemporaryDirectory().trimEnd('/')}/kataribe-sidecar-tests"
        NSFileManager.defaultManager.createDirectoryAtPath(
            path = directory,
            withIntermediateDirectories = true,
            attributes = null,
            error = null,
        )
        val path = "$directory/test-model-${content.hashCode()}.litertlm"
        writeFile(path, content.encodeToByteArray())
        return path
    }

    private fun sidecar(
        modelPath: String,
        expectedSha256: String = MODEL_SHA256,
        fileSize: Long = 11,
        fileLastModifiedSec: Long = lastModifiedSec(modelPath),
    ): String =
        VerificationSidecar(
            expectedSha256 = expectedSha256,
            fileSize = fileSize,
            fileLastModifiedSec = fileLastModifiedSec,
            verifiedAtMs = 1,
        ).asProperties()

    private fun sidecarFile(modelPath: String): String = "$modelPath.verify"

    private fun readFile(path: String): String =
        buildString {
            val handle = fopen(path, "rb") ?: return@buildString
            try {
                val bytes = ByteArray(512)
                bytes.usePinned { pinned ->
                    val size = platform.posix.fread(pinned.addressOf(0), 1u, bytes.size.toULong(), handle).toInt()
                    append(bytes.decodeToString(0, size))
                }
            } finally {
                fclose(handle)
            }
        }

    private fun writeFile(
        path: String,
        bytes: ByteArray,
    ) {
        val handle = fopen(path, "wb") ?: error("Could not open $path")
        try {
            bytes.usePinned { pinned ->
                fwrite(pinned.addressOf(0), 1u, bytes.size.toULong(), handle)
            }
        } finally {
            fclose(handle)
        }
    }

    private fun lastModifiedSec(path: String): Long =
        memScoped {
            val status = alloc<stat>()
            check(stat(path, status.ptr) == 0)
            status.st_mtimespec.tv_sec
        }
}
