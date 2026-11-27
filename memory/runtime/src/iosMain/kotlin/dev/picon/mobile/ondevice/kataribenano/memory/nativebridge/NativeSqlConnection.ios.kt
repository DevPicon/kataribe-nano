@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)

package dev.picon.mobile.ondevice.kataribenano.memory.nativebridge

import dev.picon.mobile.ondevice.kataribenano.memory.cinterop.km_close
import dev.picon.mobile.ondevice.kataribenano.memory.cinterop.km_error
import dev.picon.mobile.ondevice.kataribenano.memory.cinterop.km_open
import dev.picon.mobile.ondevice.kataribenano.memory.cinterop.km_query
import dev.picon.mobile.ondevice.kataribenano.memory.cinterop.km_release
import dev.picon.mobile.ondevice.kataribenano.memory.semantic.SqlConnection
import kotlinx.cinterop.toKString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

actual class NativeSqlConnection actual constructor(
    path: String,
) : SqlConnection {
    private var handle = km_open(path).also { checkNotNull(it) { "Cannot open memory database" } }

    actual override fun query(
        sql: String,
        arguments: List<String?>,
    ): List<String> {
        val db = checkNotNull(handle) { "Memory database is closed" }
        val result =
            km_query(db, sql, Json.encodeToString(arguments))
                ?: error(km_error(db)?.toKString() ?: "Memory database error")
        return try {
            result
                .toKString()
                .lineSequence()
                .filter { it.isNotEmpty() }
                .toList()
        } finally {
            km_release(result)
        }
    }

    actual override fun close() {
        handle?.let { km_close(it) }
        handle = null
    }
}
