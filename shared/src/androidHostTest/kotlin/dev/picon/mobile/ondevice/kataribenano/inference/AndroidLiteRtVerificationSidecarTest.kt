package dev.picon.mobile.ondevice.kataribenano.inference

import dev.picon.mobile.ondevice.kataribenano.modelsetup.model.LocalModelDescriptor
import dev.picon.mobile.ondevice.kataribenano.modelsetup.model.ModelReadinessState
import kotlinx.coroutines.runBlocking
import java.io.File
import java.security.MessageDigest
import kotlin.io.path.createTempDirectory
import kotlin.test.Test
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AndroidLiteRtVerificationSidecarTest {
    @Test
    fun skipsSha256WhenSidecarIsValid() {
        val modelFile = modelFile("model-bytes")
        val descriptor = descriptor(modelFile, sha256 = "sidecar-approved")
        sidecarFile(modelFile).writeText(
            VerificationSidecar(
                expectedSha256 = descriptor.sha256!!,
                fileSize = modelFile.length(),
                fileLastModifiedSec = modelFile.lastModified() / 1000,
                verifiedAtMs = 1,
            ).asProperties(),
        )

        val runtime = runtime(descriptor, modelFile.parentFile!!)
        assertTrue(runBlocking { runtime.prepare() } == ModelReadinessState.READY)
    }

    @Test
    fun runsSha256WhenSidecarIsMissing() {
        val modelFile = modelFile("model-bytes")
        val runtime = runtime(descriptor(modelFile, sha256 = "wrong"), modelFile.parentFile!!)

        assertFailsWith<AndroidLiteRtRuntime.AndroidLiteRtRuntimeException> {
            runBlocking { runtime.prepare() }
        }
    }

    @Test
    fun runsSha256WhenSidecarDescriptorSha256Changed() {
        val modelFile = modelFile("model-bytes")
        val descriptor = descriptor(modelFile)
        sidecarFile(modelFile).writeText(sidecar(modelFile, expectedSha256 = "stale"))

        assertTrue(runBlocking { runtime(descriptor, modelFile.parentFile!!).prepare() } == ModelReadinessState.READY)
        assertTrue(sidecarFile(modelFile).readText().contains(descriptor.sha256!!))
    }

    @Test
    fun runsSha256WhenFileSizeChanged() {
        val modelFile = modelFile("model-bytes")
        val descriptor = descriptor(modelFile)
        sidecarFile(modelFile).writeText(sidecar(modelFile, fileSize = modelFile.length() + 1))

        assertTrue(runBlocking { runtime(descriptor, modelFile.parentFile!!).prepare() } == ModelReadinessState.READY)
    }

    @Test
    fun runsSha256WhenLastModifiedChanged() {
        val modelFile = modelFile("model-bytes")
        val descriptor = descriptor(modelFile)
        sidecarFile(modelFile).writeText(
            sidecar(modelFile, fileLastModifiedSec = modelFile.lastModified() / 1000 + 1),
        )

        assertTrue(runBlocking { runtime(descriptor, modelFile.parentFile!!).prepare() } == ModelReadinessState.READY)
    }

    @Test
    fun deleteModelRemovesSidecar() {
        val modelFile = modelFile("model-bytes")
        val descriptor = descriptor(modelFile)
        val runtime = runtime(descriptor, modelFile.parentFile!!)
        runBlocking { runtime.prepare() }
        assertTrue(sidecarFile(modelFile).exists())

        runBlocking { runtime.deleteModelFile() }

        assertFalse(sidecarFile(modelFile).exists())
    }

    @Test
    fun corruptSidecarFallsBackToFullVerification() {
        val modelFile = modelFile("model-bytes")
        val descriptor = descriptor(modelFile)
        sidecarFile(modelFile).writeText("not-properties")

        assertTrue(runBlocking { runtime(descriptor, modelFile.parentFile!!).prepare() } == ModelReadinessState.READY)
    }

    private fun runtime(
        descriptor: LocalModelDescriptor,
        directory: File,
    ) = AndroidLiteRtRuntime(
        modelDescriptor = descriptor,
        modelsDirectory = directory,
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
        modelFile: File,
        sha256: String = sha256(modelFile.readText()),
    ) = LocalModelDescriptor(
        id = "sidecar-test",
        displayName = "Sidecar test",
        format = ".litertlm",
        localFilename = modelFile.name,
        expectedSizeBytes = modelFile.length(),
        sha256 = sha256,
    )

    private fun modelFile(content: String): File {
        val directory = createTempDirectory("kataribe-sidecar").toFile()
        val file = File(directory, "test-model.litertlm")
        file.writeText(content)
        return file
    }

    private fun sidecar(
        modelFile: File,
        expectedSha256: String = sha256(modelFile.readText()),
        fileSize: Long = modelFile.length(),
        fileLastModifiedSec: Long = modelFile.lastModified() / 1000,
    ): String =
        VerificationSidecar(
            expectedSha256 = expectedSha256,
            fileSize = fileSize,
            fileLastModifiedSec = fileLastModifiedSec,
            verifiedAtMs = 1,
        ).asProperties()

    private fun sidecarFile(modelFile: File): File = File(modelFile.parentFile, "${modelFile.name}.verify")

    private fun sha256(value: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
        return digest.digest(value.toByteArray()).joinToString(separator = "") { "%02x".format(it) }
    }
}
