package dev.picon.mobile.ondevice.kataribenano.memory.semantic

/** Blocking SQL seam. The owner must serialize calls and dispatch them off the UI thread. */
interface SqlConnection {
    /** Each query selects one JSON column; arguments are bound, never interpolated. */
    fun query(
        sql: String,
        arguments: List<String?> = emptyList(),
    ): List<String>

    fun close()
}

fun interface SqlConnectionFactory {
    fun open(): SqlConnection
}
