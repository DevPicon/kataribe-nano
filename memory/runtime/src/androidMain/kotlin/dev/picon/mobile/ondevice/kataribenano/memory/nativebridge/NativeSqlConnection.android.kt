package dev.picon.mobile.ondevice.kataribenano.memory.nativebridge

import dev.picon.mobile.ondevice.kataribenano.memory.semantic.SqlConnection
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

internal object NativeMemorySql {
    init {
        val hostLibrary = System.getProperty("kataribe.memory.library")
        if (hostLibrary == null) System.loadLibrary("kataribe_memory") else System.load(hostLibrary)
    }

    external fun open(path: ByteArray): Long

    external fun query(
        handle: Long,
        sql: ByteArray,
        arguments: ByteArray,
    ): ByteArray

    external fun close(handle: Long)
}

actual class NativeSqlConnection actual constructor(
    path: String,
) : SqlConnection {
    private var handle =
        NativeMemorySql.open(path.encodeToByteArray()).also {
            check(it != 0L) { "Cannot open memory database" }
        }

    actual override fun query(
        sql: String,
        arguments: List<String?>,
    ): List<String> {
        check(handle != 0L) { "Memory database is closed" }
        return NativeMemorySql
            .query(
                handle,
                sql.encodeToByteArray(),
                Json.encodeToString(arguments).encodeToByteArray(),
            ).decodeToString()
            .lineSequence()
            .filter { it.isNotEmpty() }
            .toList()
    }

    actual override fun close() {
        if (handle != 0L) {
            NativeMemorySql.close(handle)
            handle = 0L
        }
    }
}
