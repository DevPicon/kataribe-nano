package dev.picon.mobile.ondevice.kataribenano.inference

import android.content.Context
import dev.picon.mobile.ondevice.kataribenano.modelsetup.model.LocalModelDescriptor
import dev.picon.mobile.ondevice.kataribenano.modelsetup.model.ModelReadinessState
import java.io.File
import java.security.MessageDigest

class AndroidLiteRtRuntime internal constructor(
    private val modelDescriptor: LocalModelDescriptor,
    private val modelsDirectory: File,
    private val sessionFactory: LiteRtLmSessionFactory,
) {
    private var session: LiteRtLmSession? = null
    private var readinessState: ModelReadinessState = ModelReadinessState.UNKNOWN

    fun selectedModel(): LocalModelDescriptor = modelDescriptor

    suspend fun getReadinessState(): ModelReadinessState = readinessState

    suspend fun prepare(): ModelReadinessState {
        session?.let {
            readinessState = ModelReadinessState.READY
            return readinessState
        }

        val modelFile = File(modelsDirectory, modelDescriptor.localFilename)
        if (!modelFile.exists()) {
            readinessState = ModelReadinessState.MISSING
            return readinessState
        }
        if (!modelFile.isFile) {
            readinessState = ModelReadinessState.ERROR
            throw AndroidLiteRtRuntimeException(
                AndroidLiteRtFailure(
                    category = AndroidLiteRtFailureCategory.INVALID_FILE,
                    userMessage = "The local model path is not a regular file.",
                ),
            )
        }
        if (!modelFile.name.endsWith(modelDescriptor.format, ignoreCase = true)) {
            readinessState = ModelReadinessState.ERROR
            throw AndroidLiteRtRuntimeException(
                AndroidLiteRtFailure(
                    category = AndroidLiteRtFailureCategory.UNSUPPORTED_MODEL_FORMAT,
                    userMessage = "The local model file does not use the expected ${modelDescriptor.format} format.",
                ),
            )
        }

        readinessState = ModelReadinessState.DOWNLOADED

        modelDescriptor.expectedSizeBytes?.let { expectedSize ->
            if (modelFile.length() != expectedSize) {
                readinessState = ModelReadinessState.ERROR
                throw AndroidLiteRtRuntimeException(
                    AndroidLiteRtFailure(
                        category = AndroidLiteRtFailureCategory.INVALID_FILE,
                        userMessage = "The local model size does not match the expected Gemma package.",
                    ),
                )
            }
        }

        readinessState = ModelReadinessState.VERIFYING
        modelDescriptor.sha256?.let { expectedSha256 ->
            val actualSha256 = modelFile.sha256()
            if (!actualSha256.equals(expectedSha256, ignoreCase = true)) {
                readinessState = ModelReadinessState.ERROR
                throw AndroidLiteRtRuntimeException(
                    AndroidLiteRtFailure(
                        category = AndroidLiteRtFailureCategory.CHECKSUM_MISMATCH,
                        userMessage = "The local model checksum does not match the expected Gemma package.",
                    ),
                )
            }
        }

        readinessState = ModelReadinessState.VERIFIED
        readinessState = ModelReadinessState.LOADING

        try {
            val newSession = sessionFactory.create(
                modelPath = modelFile.absolutePath,
                modelDescriptor = modelDescriptor,
            )
            newSession.initialize()
            session = newSession
            readinessState = ModelReadinessState.READY
            return readinessState
        } catch (exception: AndroidLiteRtRuntimeException) {
            readinessState = ModelReadinessState.ERROR
            throw exception
        } catch (throwable: Throwable) {
            readinessState = ModelReadinessState.ERROR
            throw AndroidLiteRtRuntimeException(
                AndroidLiteRtFailure(
                    category = AndroidLiteRtFailureCategory.LOAD_FAILURE,
                    userMessage = "LiteRT-LM could not load the local model on Android.",
                    cause = throwable,
                ),
            )
        }
    }

    suspend fun generate(prompt: String): String {
        prepare()
        val loadedSession = session
            ?: throw AndroidLiteRtRuntimeException(
                AndroidLiteRtFailure(
                    category = AndroidLiteRtFailureCategory.LOAD_FAILURE,
                    userMessage = "LiteRT-LM is not ready to generate narration yet.",
                ),
            )

        return try {
            loadedSession.generate(prompt)
        } catch (throwable: Throwable) {
            readinessState = ModelReadinessState.ERROR
            throw AndroidLiteRtRuntimeException(throwable.toAndroidLiteRtFailure())
        }
    }

    internal class AndroidLiteRtRuntimeException(
        val failure: AndroidLiteRtFailure,
    ) : RuntimeException(failure.userMessage, failure.cause)

    companion object {
        fun create(
            context: Context,
            modelDescriptor: LocalModelDescriptor,
        ): AndroidLiteRtRuntime {
            val modelsDirectory = File(context.filesDir, "models")
            val sessionFactory = EngineLiteRtLmSessionFactory(cacheDir = context.cacheDir)
            return AndroidLiteRtRuntime(
                modelDescriptor = modelDescriptor,
                modelsDirectory = modelsDirectory,
                sessionFactory = sessionFactory,
            )
        }
    }
}

internal interface LiteRtLmSessionFactory {
    fun create(
        modelPath: String,
        modelDescriptor: LocalModelDescriptor,
    ): LiteRtLmSession
}

internal interface LiteRtLmSession : AutoCloseable {
    fun initialize()

    fun generate(prompt: String): String
}

private fun File.sha256(): String {
    val digest = MessageDigest.getInstance("SHA-256")
    inputStream().buffered().use { input ->
        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
        while (true) {
            val bytesRead = input.read(buffer)
            if (bytesRead <= 0) break
            digest.update(buffer, 0, bytesRead)
        }
    }
    return digest.digest().joinToString(separator = "") { byte -> "%02x".format(byte) }
}
