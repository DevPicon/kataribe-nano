@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)

package dev.picon.mobile.ondevice.kataribenano.memory.store

import kotlinx.cinterop.ExperimentalForeignApi
import platform.Foundation.NSApplicationSupportDirectory
import platform.Foundation.NSFileManager
import platform.Foundation.NSString
import platform.Foundation.NSUTF8StringEncoding
import platform.Foundation.NSUserDomainMask
import platform.Foundation.stringWithContentsOfFile
import platform.Foundation.writeToFile

// NSFileManager.defaultManager is always available on iOS without explicit initialization.
// All operations are fail-safe: any file I/O error is caught and silently swallowed.
actual class PlatformVectorStorePersistence actual constructor() : VectorStorePersistence {

    actual override suspend fun read(): String? {
        val path = storeFilePath() ?: return null
        if (!NSFileManager.defaultManager.fileExistsAtPath(path)) return null
        return try {
            NSString.stringWithContentsOfFile(path, encoding = NSUTF8StringEncoding, error = null)
                ?.toString()
        } catch (_: Exception) {
            null
        }
    }

    actual override suspend fun write(content: String) {
        val path = storeFilePath() ?: return
        try {
            @Suppress("CAST_NEVER_SUCCEEDS")
            (content as NSString).writeToFile(
                path = path,
                atomically = true,
                encoding = NSUTF8StringEncoding,
                error = null,
            )
        } catch (_: Exception) { }
    }

    actual override suspend fun delete() {
        val path = storeFilePath() ?: return
        try {
            NSFileManager.defaultManager.removeItemAtPath(path, error = null)
        } catch (_: Exception) { }
    }

    private fun storeFilePath(): String? {
        return try {
            val url = NSFileManager.defaultManager.URLForDirectory(
                directory = NSApplicationSupportDirectory,
                inDomain = NSUserDomainMask,
                appropriateForURL = null,
                create = true,
                error = null,
            ) ?: return null
            val dirPath = url.path ?: return null
            "$dirPath/$FILE_NAME"
        } catch (_: Exception) {
            null
        }
    }

    companion object {
        private const val FILE_NAME = "kataribe_vector_store.json"
    }
}
