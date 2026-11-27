package dev.picon.mobile.ondevice.kataribenano.memory.nativebridge

import dev.picon.mobile.ondevice.kataribenano.memory.semantic.SqlConnection

expect class NativeSqlConnection(
    path: String,
) : SqlConnection {
    override fun query(
        sql: String,
        arguments: List<String?>,
    ): List<String>

    override fun close()
}
