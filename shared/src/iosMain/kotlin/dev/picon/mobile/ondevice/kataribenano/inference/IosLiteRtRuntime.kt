package dev.picon.mobile.ondevice.kataribenano.inference

import dev.picon.mobile.ondevice.kataribenano.modelsetup.model.LocalModelDescriptor
import dev.picon.mobile.ondevice.kataribenano.modelsetup.model.ModelReadinessState
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.alloc
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.usePinned
import platform.CoreFoundation.CFAbsoluteTimeGetCurrent
import platform.Foundation.NSApplicationSupportDirectory
import platform.Foundation.NSData
import platform.Foundation.NSDate
import platform.Foundation.NSFileManager
import platform.Foundation.NSSearchPathForDirectoriesInDomains
import platform.Foundation.NSString
import platform.Foundation.NSTemporaryDirectory
import platform.Foundation.NSUTF8StringEncoding
import platform.Foundation.NSUserDomainMask
import platform.Foundation.dataWithBytes
import platform.Foundation.stringWithContentsOfFile
import platform.Foundation.writeToFile
import platform.posix.S_IFMT
import platform.posix.S_IFREG
import platform.posix.fclose
import platform.posix.fopen
import platform.posix.fread
import platform.posix.remove
import platform.posix.stat
import kotlin.time.TimeSource

private const val TAG = "LiteRtRuntime"
private const val VERIFICATION_SIDECAR_SUFFIX = ".verify"

private fun log(msg: String) = println("D/$TAG: $msg")

class IosLiteRtRuntime internal constructor(
    private val modelDescriptor: LocalModelDescriptor,
    internal val modelsDirectoryPath: String,
    private val sessionFactory: LiteRtLmSessionFactory,
) {
    private var session: LiteRtLmSession? = null
    private var readinessState: ModelReadinessState = ModelReadinessState.UNKNOWN

    fun selectedModel(): LocalModelDescriptor = modelDescriptor

    suspend fun getReadinessState(): ModelReadinessState = readinessState

    suspend fun detectLocalState(): ModelReadinessState {
        if (session != null) return ModelReadinessState.READY
        val modelPath = "$modelsDirectoryPath/${modelDescriptor.localFilename}"
        val fileStatus = statOrNull(modelPath)
        return if (fileStatus != null && (fileStatus.mode and S_IFMT) == S_IFREG) {
            readinessState = ModelReadinessState.DOWNLOADED
            ModelReadinessState.DOWNLOADED
        } else {
            readinessState = ModelReadinessState.MISSING
            ModelReadinessState.MISSING
        }
    }

    @OptIn(ExperimentalForeignApi::class)
    fun deleteModelFile() {
        session?.close()
        session = null
        val modelPath = "$modelsDirectoryPath/${modelDescriptor.localFilename}"
        remove(modelPath)
        remove(verificationSidecarPath(modelPath))
        readinessState = ModelReadinessState.MISSING
    }

    suspend fun prepare(): ModelReadinessState {
        session?.let {
            readinessState = ModelReadinessState.READY
            return readinessState
        }

        val prepareMark = TimeSource.Monotonic.markNow()
        val modelPath = "$modelsDirectoryPath/${modelDescriptor.localFilename}"

        // A: File existence check
        val statMark = TimeSource.Monotonic.markNow()
        val fileStatus = statOrNull(modelPath)
        val statMs = statMark.elapsedNow().inWholeMilliseconds
        if (fileStatus == null) {
            readinessState = ModelReadinessState.MISSING
            log("prepare: file not found — stat ${statMs}ms")
            return readinessState
        }
        log("prepare: file found — ${fileStatus.size}B, stat ${statMs}ms")

        if ((fileStatus.mode and S_IFMT) != S_IFREG) {
            readinessState = ModelReadinessState.ERROR
            throw IosLiteRtRuntimeException(
                IosLiteRtFailure(
                    category = IosLiteRtFailureCategory.INVALID_FILE,
                    userMessage = "The local model path is not a regular file.",
                ),
            )
        }
        if (!modelPath.endsWith(modelDescriptor.format, ignoreCase = true)) {
            readinessState = ModelReadinessState.ERROR
            throw IosLiteRtRuntimeException(
                IosLiteRtFailure(
                    category = IosLiteRtFailureCategory.UNSUPPORTED_MODEL_FORMAT,
                    userMessage = "The local model file does not use the expected ${modelDescriptor.format} format.",
                ),
            )
        }

        readinessState = ModelReadinessState.DOWNLOADED

        // B: File size validation
        modelDescriptor.expectedSizeBytes?.let { expectedSize ->
            log("prepare: size check — expected ${expectedSize}B, actual ${fileStatus.size}B")
            if (fileStatus.size != expectedSize) {
                readinessState = ModelReadinessState.ERROR
                throw IosLiteRtRuntimeException(
                    IosLiteRtFailure(
                        category = IosLiteRtFailureCategory.INVALID_FILE,
                        userMessage = "The local model size does not match the expected Gemma package.",
                    ),
                )
            }
        }

        // C: SHA-256 verification
        readinessState = ModelReadinessState.VERIFYING
        modelDescriptor.sha256?.let { expectedSha256 ->
            val sidecarPath = verificationSidecarPath(modelPath)
            val sidecar = readVerificationSidecar(sidecarPath)
            if (sidecar?.matches(expectedSha256, fileStatus.size, fileStatus.lastModifiedSec) == true) {
                log("prepare: SHA-256 skipped — sidecar valid (saved verification)")
            } else {
                log("prepare: sidecar invalid or missing — re-verifying")
                log("prepare: verifying SHA-256 for ${modelDescriptor.localFilename} (${fileStatus.size} bytes)")
                val verifyMark = TimeSource.Monotonic.markNow()
                val actualSha256 = sha256(modelPath)
                val verifyMs = verifyMark.elapsedNow().inWholeMilliseconds
                if (!actualSha256.equals(expectedSha256, ignoreCase = true)) {
                    readinessState = ModelReadinessState.ERROR
                    throw IosLiteRtRuntimeException(
                        IosLiteRtFailure(
                            category = IosLiteRtFailureCategory.CHECKSUM_MISMATCH,
                            userMessage = "The local model checksum does not match the expected Gemma package.",
                        ),
                    )
                }
                log("prepare: SHA-256 verified in ${verifyMs}ms")
                val latestStatus = statOrNull(modelPath)
                if (latestStatus != null) {
                    writeVerificationSidecar(
                        sidecarPath,
                        VerificationSidecar(
                            expectedSha256 = expectedSha256,
                            fileSize = latestStatus.size,
                            fileLastModifiedSec = latestStatus.lastModifiedSec,
                            verifiedAtMs = currentTimeMillis(),
                        ),
                    )
                }
            }
        }

        readinessState = ModelReadinessState.VERIFIED
        readinessState = ModelReadinessState.LOADING
        log("prepare: loading model from $modelPath")
        val loadMark = TimeSource.Monotonic.markNow()

        try {
            // D: Session factory creation
            val createMark = TimeSource.Monotonic.markNow()
            val newSession =
                sessionFactory.create(
                    modelPath = modelPath,
                    modelDescriptor = modelDescriptor,
                )
            val createMs = createMark.elapsedNow().inWholeMilliseconds
            log("prepare: session created — ${createMs}ms")

            // E: session.load() — bridges to Swift Engine.initialize()
            val initMark = TimeSource.Monotonic.markNow()
            newSession.initialize()
            val initMs = initMark.elapsedNow().inWholeMilliseconds
            log("prepare: session.load() complete — ${initMs}ms")

            session = newSession
            // F: Total prepare time
            val loadMs = loadMark.elapsedNow().inWholeMilliseconds
            val prepareMs = prepareMark.elapsedNow().inWholeMilliseconds
            log("prepare: model READY — load took ${loadMs}ms, total prepare ${prepareMs}ms")
            readinessState = ModelReadinessState.READY
            return readinessState
        } catch (exception: IosLiteRtRuntimeException) {
            readinessState = ModelReadinessState.ERROR
            throw exception
        } catch (throwable: Throwable) {
            readinessState = ModelReadinessState.ERROR
            throw IosLiteRtRuntimeException(
                IosLiteRtFailure(
                    category = IosLiteRtFailureCategory.LOAD_FAILURE,
                    userMessage = "LiteRT-LM could not load the local model on iOS.",
                    cause = throwable,
                ),
            )
        }
    }

    suspend fun generate(prompt: String): String {
        if (prompt.length > MAX_PROMPT_CHARS) {
            log("generate: prompt rejected — ${prompt.length} chars exceeds $MAX_PROMPT_CHARS char limit")
            return ""
        }

        prepare()
        val loadedSession =
            session
                ?: throw IosLiteRtRuntimeException(
                    IosLiteRtFailure(
                        category = IosLiteRtFailureCategory.LOAD_FAILURE,
                        userMessage = "LiteRT-LM is not ready to generate narration yet.",
                    ),
                )

        log("generate: sending prompt (${prompt.length} chars)")
        val generateMark = TimeSource.Monotonic.markNow()
        return try {
            val output = loadedSession.generate(prompt)
            val generateMs = generateMark.elapsedNow().inWholeMilliseconds
            log("generate: response received in ${generateMs}ms (${output.length} chars output)")
            output
        } catch (throwable: Throwable) {
            readinessState = ModelReadinessState.ERROR
            throw IosLiteRtRuntimeException(throwable.toIosLiteRtFailure())
        }
    }

    internal class IosLiteRtRuntimeException(
        val failure: IosLiteRtFailure,
    ) : RuntimeException(failure.userMessage, failure.cause)

    companion object {
        // Heuristic upper bound: ~3.5 chars/token × 1,700 token input budget.
        // Keeps a single-turn prompt well within the model's context window while
        // leaving ~2,400 tokens for the response. Adjust if the prompt builder grows.
        internal const val MAX_PROMPT_CHARS = 6_000

        @OptIn(ExperimentalForeignApi::class)
        fun create(
            modelDescriptor: LocalModelDescriptor,
            bridgeFactory: IosLiteRtBridgeFactory? = null,
        ): IosLiteRtRuntime {
            val appSupportDirectory =
                (
                    NSSearchPathForDirectoriesInDomains(
                        directory = NSApplicationSupportDirectory,
                        domainMask = NSUserDomainMask,
                        expandTilde = true,
                    ).firstOrNull() as? String
                ).orEmpty().ifBlank { NSTemporaryDirectory() }
            val modelsDirectoryPath = "$appSupportDirectory/models"
            NSFileManager.defaultManager.createDirectoryAtPath(
                path = modelsDirectoryPath,
                withIntermediateDirectories = true,
                attributes = null,
                error = null,
            )
            val sessionFactory =
                if (bridgeFactory != null) {
                    BridgedLiteRtLmSessionFactory(bridgeFactory)
                } else {
                    UnlinkedLiteRtLmSessionFactory
                }
            return IosLiteRtRuntime(
                modelDescriptor = modelDescriptor,
                modelsDirectoryPath = modelsDirectoryPath,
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

private object UnlinkedLiteRtLmSessionFactory : LiteRtLmSessionFactory {
    override fun create(
        modelPath: String,
        modelDescriptor: LocalModelDescriptor,
    ): LiteRtLmSession =
        throw IosLiteRtRuntime.IosLiteRtRuntimeException(
            IosLiteRtFailure(
                category = IosLiteRtFailureCategory.BRIDGE_UNAVAILABLE,
                userMessage =
                    "The iOS LiteRT-LM bridge is not linked yet. Add the native bridge before " +
                        "running local inference on iOS.",
            ),
        )
}

// Adapts the public IosLiteRtBridgeFactory (implemented in Swift) to the internal
// LiteRtLmSessionFactory interface used by IosLiteRtRuntime.
private class BridgedLiteRtLmSessionFactory(
    private val bridge: IosLiteRtBridgeFactory,
) : LiteRtLmSessionFactory {
    override fun create(
        modelPath: String,
        modelDescriptor: LocalModelDescriptor,
    ): LiteRtLmSession {
        val bridgeSession = bridge.session(modelPath)
        return object : LiteRtLmSession {
            override fun initialize() {
                val error = bridgeSession.load()
                if (error != null) {
                    throw IosLiteRtRuntime.IosLiteRtRuntimeException(
                        IosLiteRtFailure(
                            category = IosLiteRtFailureCategory.LOAD_FAILURE,
                            userMessage = error,
                        ),
                    )
                }
            }

            override fun generate(prompt: String): String = bridgeSession.generate(prompt)

            override fun close() = bridgeSession.shutdown()
        }
    }
}

@OptIn(ExperimentalForeignApi::class)
private fun sha256(filePath: String): String {
    val handle =
        fopen(filePath, "rb")
            ?: throw IosLiteRtRuntime.IosLiteRtRuntimeException(
                IosLiteRtFailure(
                    category = IosLiteRtFailureCategory.INVALID_FILE,
                    userMessage = "The local model file could not be opened on iOS.",
                ),
            )

    return try {
        val hasher = Sha256()
        val buffer = ByteArray(64 * 1024)
        while (true) {
            val bytesRead =
                buffer.usePinned { pinned ->
                    fread(pinned.addressOf(0), 1u, buffer.size.toULong(), handle).toInt()
                }
            if (bytesRead <= 0) break
            hasher.update(buffer.copyOf(bytesRead))
        }
        hasher.digest().toHexString()
    } finally {
        fclose(handle)
    }
}

@OptIn(ExperimentalForeignApi::class)
private fun statOrNull(path: String): FileStatus? =
    memScoped {
        val fileStatus = alloc<stat>()
        if (stat(path, fileStatus.ptr) == 0) {
            FileStatus(
                mode = fileStatus.st_mode.toInt(),
                size = fileStatus.st_size,
                lastModifiedSec = fileStatus.st_mtimespec.tv_sec,
            )
        } else {
            null
        }
    }

private data class FileStatus(
    val mode: Int,
    val size: Long,
    val lastModifiedSec: Long,
)

private fun verificationSidecarPath(modelPath: String): String = modelPath + VERIFICATION_SIDECAR_SUFFIX

@OptIn(ExperimentalForeignApi::class)
private fun readVerificationSidecar(path: String): VerificationSidecar? =
    runCatching {
        if (!NSFileManager.defaultManager.fileExistsAtPath(path)) return@runCatching null
        NSString
            .stringWithContentsOfFile(path, encoding = NSUTF8StringEncoding, error = null)
            ?.let(::parseVerificationSidecar)
    }.getOrNull()

@OptIn(ExperimentalForeignApi::class)
private fun writeVerificationSidecar(
    path: String,
    sidecar: VerificationSidecar,
) {
    runCatching {
        val bytes = sidecar.asProperties().encodeToByteArray()
        bytes.usePinned { pinned ->
            check(
                NSData
                    .dataWithBytes(
                        bytes = pinned.addressOf(0),
                        length = bytes.size.toULong(),
                    ).writeToFile(path = path, atomically = true),
            ) { "Could not atomically write verification sidecar." }
        }
    }.onFailure { exception ->
        log("prepare: unable to persist verification sidecar — ${exception.message}")
    }
}

private fun currentTimeMillis(): Long = (CFAbsoluteTimeGetCurrent() * 1000).toLong()

private fun ByteArray.toHexString(): String =
    joinToString(separator = "") { byte ->
        (byte.toInt() and 0xff).toString(16).padStart(2, '0')
    }

private class Sha256 {
    private val state =
        intArrayOf(
            0x6a09e667,
            0xbb67ae85.toInt(),
            0x3c6ef372,
            0xa54ff53a.toInt(),
            0x510e527f,
            0x9b05688c.toInt(),
            0x1f83d9ab,
            0x5be0cd19,
        )
    private val buffer = ByteArray(64)
    private var bufferSize = 0
    private var totalBytes = 0L

    fun update(input: ByteArray) {
        var offset = 0
        totalBytes += input.size.toLong()
        while (offset < input.size) {
            val copySize = minOf(buffer.size - bufferSize, input.size - offset)
            input.copyInto(buffer, destinationOffset = bufferSize, startIndex = offset, endIndex = offset + copySize)
            bufferSize += copySize
            offset += copySize
            if (bufferSize == buffer.size) {
                processBlock(buffer)
                bufferSize = 0
            }
        }
    }

    fun digest(): ByteArray {
        val bitLength = totalBytes * 8
        update(byteArrayOf(0x80.toByte()))
        while (bufferSize != 56) {
            update(byteArrayOf(0))
        }

        val lengthBytes = ByteArray(8)
        for (index in 0 until 8) {
            lengthBytes[7 - index] = ((bitLength ushr (index * 8)) and 0xff).toByte()
        }
        update(lengthBytes)

        val result = ByteArray(32)
        state.forEachIndexed { index, value ->
            val baseOffset = index * 4
            result[baseOffset] = (value ushr 24).toByte()
            result[baseOffset + 1] = (value ushr 16).toByte()
            result[baseOffset + 2] = (value ushr 8).toByte()
            result[baseOffset + 3] = value.toByte()
        }
        return result
    }

    private fun processBlock(block: ByteArray) {
        val schedule = IntArray(64)
        for (index in 0 until 16) {
            val offset = index * 4
            schedule[index] = ((block[offset].toInt() and 0xff) shl 24) or
                ((block[offset + 1].toInt() and 0xff) shl 16) or
                ((block[offset + 2].toInt() and 0xff) shl 8) or
                (block[offset + 3].toInt() and 0xff)
        }
        for (index in 16 until 64) {
            val s0 =
                schedule[index - 15].rotateRight(7) xor
                    schedule[index - 15].rotateRight(18) xor
                    (schedule[index - 15] ushr 3)
            val s1 =
                schedule[index - 2].rotateRight(17) xor
                    schedule[index - 2].rotateRight(19) xor
                    (schedule[index - 2] ushr 10)
            schedule[index] = schedule[index - 16] + s0 + schedule[index - 7] + s1
        }

        var a = state[0]
        var b = state[1]
        var c = state[2]
        var d = state[3]
        var e = state[4]
        var f = state[5]
        var g = state[6]
        var h = state[7]

        for (index in 0 until 64) {
            val sum1 = e.rotateRight(6) xor e.rotateRight(11) xor e.rotateRight(25)
            val choice = (e and f) xor (e.inv() and g)
            val temp1 = h + sum1 + choice + ROUND_CONSTANTS[index] + schedule[index]
            val sum0 = a.rotateRight(2) xor a.rotateRight(13) xor a.rotateRight(22)
            val majority = (a and b) xor (a and c) xor (b and c)
            val temp2 = sum0 + majority

            h = g
            g = f
            f = e
            e = d + temp1
            d = c
            c = b
            b = a
            a = temp1 + temp2
        }

        state[0] += a
        state[1] += b
        state[2] += c
        state[3] += d
        state[4] += e
        state[5] += f
        state[6] += g
        state[7] += h
    }

    private fun Int.rotateRight(bitCount: Int): Int = (this ushr bitCount) or (this shl (32 - bitCount))

    private companion object {
        private val ROUND_CONSTANTS =
            intArrayOf(
                0x428a2f98,
                0x71374491,
                0xb5c0fbcf.toInt(),
                0xe9b5dba5.toInt(),
                0x3956c25b,
                0x59f111f1,
                0x923f82a4.toInt(),
                0xab1c5ed5.toInt(),
                0xd807aa98.toInt(),
                0x12835b01,
                0x243185be,
                0x550c7dc3,
                0x72be5d74,
                0x80deb1fe.toInt(),
                0x9bdc06a7.toInt(),
                0xc19bf174.toInt(),
                0xe49b69c1.toInt(),
                0xefbe4786.toInt(),
                0x0fc19dc6,
                0x240ca1cc,
                0x2de92c6f,
                0x4a7484aa,
                0x5cb0a9dc,
                0x76f988da,
                0x983e5152.toInt(),
                0xa831c66d.toInt(),
                0xb00327c8.toInt(),
                0xbf597fc7.toInt(),
                0xc6e00bf3.toInt(),
                0xd5a79147.toInt(),
                0x06ca6351,
                0x14292967,
                0x27b70a85,
                0x2e1b2138,
                0x4d2c6dfc,
                0x53380d13,
                0x650a7354,
                0x766a0abb,
                0x81c2c92e.toInt(),
                0x92722c85.toInt(),
                0xa2bfe8a1.toInt(),
                0xa81a664b.toInt(),
                0xc24b8b70.toInt(),
                0xc76c51a3.toInt(),
                0xd192e819.toInt(),
                0xd6990624.toInt(),
                0xf40e3585.toInt(),
                0x106aa070,
                0x19a4c116,
                0x1e376c08,
                0x2748774c,
                0x34b0bcb5,
                0x391c0cb3,
                0x4ed8aa4a,
                0x5b9cca4f,
                0x682e6ff3,
                0x748f82ee,
                0x78a5636f,
                0x84c87814.toInt(),
                0x8cc70208.toInt(),
                0x90befffa.toInt(),
                0xa4506ceb.toInt(),
                0xbef9a3f7.toInt(),
                0xc67178f2.toInt(),
            )
    }
}
