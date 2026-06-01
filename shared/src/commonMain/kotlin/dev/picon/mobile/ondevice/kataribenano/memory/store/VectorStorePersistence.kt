package dev.picon.mobile.ondevice.kataribenano.memory.store

interface VectorStorePersistence {
    suspend fun read(): String?
    suspend fun write(content: String)
    suspend fun delete()
}
