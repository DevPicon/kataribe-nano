package dev.picon.mobile.ondevice.kataribenano.persistence

/** Platform-private persistence used by [FileBackedGameSnapshotStore]. */
interface GameSnapshotPersistence {
    suspend fun read(): String?

    suspend fun writeAtomic(content: String)

    suspend fun delete()
}

/**
 * App-private storage. Android is initialized from the application entry point;
 * iOS resolves Application Support without explicit setup.
 */
expect class PlatformGameSnapshotPersistence() : GameSnapshotPersistence {
    override suspend fun read(): String?

    override suspend fun writeAtomic(content: String)

    override suspend fun delete()
}
