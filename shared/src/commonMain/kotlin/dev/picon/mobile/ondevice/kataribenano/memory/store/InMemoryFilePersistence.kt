package dev.picon.mobile.ondevice.kataribenano.memory.store

class InMemoryFilePersistence : VectorStorePersistence {
    private var stored: String? = null

    override suspend fun read(): String? = stored
    override suspend fun write(content: String) { stored = content }
    override suspend fun delete() { stored = null }
}
