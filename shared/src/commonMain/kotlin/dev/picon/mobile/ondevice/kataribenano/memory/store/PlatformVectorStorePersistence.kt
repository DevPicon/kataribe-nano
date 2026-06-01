package dev.picon.mobile.ondevice.kataribenano.memory.store

/**
 * Platform-native file persistence for [FileBackedVectorStore].
 *
 * Each platform actual writes to a private, user-invisible location:
 * - Android: internal files dir (context.filesDir/kataribe_vector_store.json)
 * - iOS: Application Support directory (NSApplicationSupportDirectory)
 *
 * Android requires explicit initialization before first use. Call
 * PlatformVectorStorePersistence.init(context) from MainActivity.onCreate before
 * setContent {}. If init is not called, all operations are safe no-ops.
 *
 * iOS is self-contained — NSFileManager.defaultManager is always available.
 */
expect class PlatformVectorStorePersistence() : VectorStorePersistence {
    override suspend fun read(): String?
    override suspend fun write(content: String)
    override suspend fun delete()
}
