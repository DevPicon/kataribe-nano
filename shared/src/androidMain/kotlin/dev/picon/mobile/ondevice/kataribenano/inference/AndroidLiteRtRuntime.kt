package dev.picon.mobile.ondevice.kataribenano.inference

import android.content.Context
import dev.picon.mobile.ondevice.kataribenano.modelsetup.model.LocalModelDescriptor
import dev.picon.mobile.ondevice.kataribenano.modelsetup.model.ModelReadinessState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.security.MessageDigest

private const val TAG = "LiteRtRuntime"
private const val VERIFICATION_SIDECAR_SUFFIX = ".verify"

private fun log(msg: String) = println("D/$TAG: $msg")

class AndroidLiteRtRuntime internal constructor(
    private val modelDescriptor: LocalModelDescriptor,
    internal val modelsDirectory: File,
    private val sessionFactory: LiteRtLmSessionFactory,
) {
    private var session: LiteRtLmSession? = null
    private var readinessState: ModelReadinessState = ModelReadinessState.UNKNOWN

    fun selectedModel(): LocalModelDescriptor = modelDescriptor

    suspend fun getReadinessState(): ModelReadinessState = readinessState

    suspend fun detectLocalState(): ModelReadinessState =
        withContext(Dispatchers.IO) {
            if (session != null) return@withContext ModelReadinessState.READY
            val modelFile = File(modelsDirectory, modelDescriptor.localFilename)
            if (modelFile.exists() && modelFile.isFile) {
                readinessState = ModelReadinessState.DOWNLOADED
                ModelReadinessState.DOWNLOADED
            } else {
                readinessState = ModelReadinessState.MISSING
                ModelReadinessState.MISSING
            }
        }

    suspend fun prepare(): ModelReadinessState =
        withContext(Dispatchers.IO) {
            session?.let {
                readinessState = ModelReadinessState.READY
                return@withContext readinessState
            }

            val modelFile = File(modelsDirectory, modelDescriptor.localFilename)
            if (!modelFile.exists()) {
                readinessState = ModelReadinessState.MISSING
                return@withContext readinessState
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
                        userMessage =
                            "The local model file does not use the expected " +
                                "${modelDescriptor.format} format.",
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
                val fileSize = modelFile.length()
                val fileLastModifiedSec = modelFile.lastModified() / 1000
                val sidecarFile = verificationSidecarFile(modelFile)
                val sidecar = sidecarFile.readVerificationSidecar()
                if (sidecar?.matches(expectedSha256, fileSize, fileLastModifiedSec) == true) {
                    log("prepare: SHA-256 skipped — sidecar valid (saved verification)")
                } else {
                    log("prepare: sidecar invalid or missing — re-verifying")
                    log("prepare: verifying SHA-256 for ${modelFile.name} ($fileSize bytes)")
                    val verifyStart = System.currentTimeMillis()
                    val actualSha256 = modelFile.sha256()
                    val verifyMs = System.currentTimeMillis() - verifyStart
                    if (!actualSha256.equals(expectedSha256, ignoreCase = true)) {
                        readinessState = ModelReadinessState.ERROR
                        throw AndroidLiteRtRuntimeException(
                            AndroidLiteRtFailure(
                                category = AndroidLiteRtFailureCategory.CHECKSUM_MISMATCH,
                                userMessage = "The local model checksum does not match the expected Gemma package.",
                            ),
                        )
                    }
                    log("prepare: SHA-256 verified in ${verifyMs}ms")
                    VerificationSidecar(
                        expectedSha256 = expectedSha256,
                        fileSize = modelFile.length(),
                        fileLastModifiedSec = modelFile.lastModified() / 1000,
                        verifiedAtMs = System.currentTimeMillis(),
                    ).writeVerificationSidecar(sidecarFile)
                }
            }

            readinessState = ModelReadinessState.VERIFIED
            readinessState = ModelReadinessState.LOADING
            log("prepare: loading model from ${modelFile.absolutePath}")
            val loadStart = System.currentTimeMillis()

            try {
                val newSession =
                    sessionFactory.create(
                        modelPath = modelFile.absolutePath,
                        modelDescriptor = modelDescriptor,
                    )
                newSession.initialize()
                session = newSession
                val loadMs = System.currentTimeMillis() - loadStart
                log("prepare: model READY — load took ${loadMs}ms")
                readinessState = ModelReadinessState.READY
                readinessState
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

    suspend fun deleteModelFile() {
        val modelFile = File(modelsDirectory, modelDescriptor.localFilename)
        modelFile.delete()
        verificationSidecarFile(modelFile).delete()
        session = null
        readinessState = ModelReadinessState.MISSING
    }

    suspend fun generate(
        prompt: String,
        responseSchema: String? = null,
    ): String =
        withContext(Dispatchers.IO) {
            if (prompt.length > MAX_PROMPT_CHARS) {
                log("generate: prompt rejected — ${prompt.length} chars exceeds $MAX_PROMPT_CHARS char limit")
                return@withContext ""
            }

            val loadedSession =
                session
                    ?: throw AndroidLiteRtRuntimeException(
                        AndroidLiteRtFailure(
                            category = AndroidLiteRtFailureCategory.LOAD_FAILURE,
                            userMessage = "LiteRT-LM is not ready to generate narration yet.",
                        ),
                    )

            log("generate: sending prompt (${prompt.length} chars)")
            val generateStart = System.currentTimeMillis()
            try {
                val output = loadedSession.generate(prompt, responseSchema)
                val generateMs = System.currentTimeMillis() - generateStart
                log("generate: response received in ${generateMs}ms (${output.length} chars output)")
                output
            } catch (throwable: Throwable) {
                readinessState = ModelReadinessState.ERROR
                throw AndroidLiteRtRuntimeException(throwable.toAndroidLiteRtFailure())
            }
        }

    internal class AndroidLiteRtRuntimeException(
        val failure: AndroidLiteRtFailure,
    ) : RuntimeException(failure.userMessage, failure.cause)

    companion object {
        // Heuristic upper bound: ~3.5 chars/token × 1,700 token input budget.
        // Keeps a single-turn prompt well within the model's context window while
        // leaving ~2,400 tokens for the response. Adjust if the prompt builder grows.
        internal const val MAX_PROMPT_CHARS = 6_000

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

private fun verificationSidecarFile(modelFile: File): File =
    File(modelFile.parentFile, modelFile.name + VERIFICATION_SIDECAR_SUFFIX)

private fun File.readVerificationSidecar(): VerificationSidecar? =
    runCatching {
        if (!exists() || !isFile) null else parseVerificationSidecar(readText())
    }.getOrNull()

private fun VerificationSidecar.writeVerificationSidecar(file: File) {
    runCatching {
        val temporary = File(file.parentFile, file.name + ".tmp")
        temporary.writeText(asProperties())
        check(temporary.renameTo(file)) { "Could not replace verification sidecar." }
    }.onFailure { exception ->
        log("prepare: unable to persist verification sidecar — ${exception.message}")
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

    fun generate(
        prompt: String,
        responseSchema: String? = null,
    ): String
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
