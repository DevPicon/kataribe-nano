package dev.picon.mobile.ondevice.kataribenano.memory.store

/**
 * Abstraction over the raw persistence medium for [FileBackedVectorStore].
 *
 * Platform adapters (Android file, iOS file) implement this interface to wire
 * platform-specific storage without coupling [FileBackedVectorStore] to any
 * platform API.
 *
 * **Contract for [read]:**
 * - Return `null` when no persisted content exists (missing file, first run, after delete).
 * - Do NOT return an empty string `""` for the missing-content case. [FileBackedVectorStore]
 *   treats an empty string as malformed JSON, which triggers a silent empty-store
 *   initialization. Platform adapters must return `null` for absence, not `""`.
 *
 * **Contract for [write]:**
 * - Writes the complete serialized JSON string. Overwrites any previous content.
 *
 * **Contract for [delete]:**
 * - Removes the persisted content so that the next [read] returns `null`.
 */
interface VectorStorePersistence {
    suspend fun read(): String?
    suspend fun write(content: String)
    suspend fun delete()
}
