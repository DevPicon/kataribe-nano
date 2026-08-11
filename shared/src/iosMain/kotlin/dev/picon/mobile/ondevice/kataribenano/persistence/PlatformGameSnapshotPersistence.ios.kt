@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)

package dev.picon.mobile.ondevice.kataribenano.persistence

import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.usePinned
import platform.Foundation.NSApplicationSupportDirectory
import platform.Foundation.NSData
import platform.Foundation.NSFileManager
import platform.Foundation.NSString
import platform.Foundation.NSUTF8StringEncoding
import platform.Foundation.NSUserDomainMask
import platform.Foundation.dataWithBytes
import platform.Foundation.stringWithContentsOfFile
import platform.Foundation.writeToFile

actual class PlatformGameSnapshotPersistence actual constructor() : GameSnapshotPersistence {
    actual override suspend fun read(): String? {
        val path = snapshotFilePath() ?: return null
        if (!NSFileManager.defaultManager.fileExistsAtPath(path)) return null
        return try {
            NSString.stringWithContentsOfFile(path, encoding = NSUTF8StringEncoding, error = null)
        } catch (_: Exception) {
            null
        }
    }

    actual override suspend fun writeAtomic(content: String) {
        val path = snapshotFilePath() ?: error("Could not resolve Application Support")
        val bytes = content.encodeToByteArray()
        bytes.usePinned { pinned ->
            check(
                NSData
                    .dataWithBytes(
                        bytes = pinned.addressOf(0),
                        length = bytes.size.toULong(),
                    ).writeToFile(path = path, atomically = true),
            ) {
                "Could not atomically write GameSnapshot"
            }
        }
    }

    actual override suspend fun delete() {
        snapshotFilePath()?.let { path ->
            try {
                NSFileManager.defaultManager.removeItemAtPath(path, error = null)
            } catch (_: Exception) {
            }
        }
    }

    private fun snapshotFilePath(): String? {
        val url =
            NSFileManager.defaultManager.URLForDirectory(
                directory = NSApplicationSupportDirectory,
                inDomain = NSUserDomainMask,
                appropriateForURL = null,
                create = true,
                error = null,
            ) ?: return null
        return url.path?.let { "$it/$FILE_NAME" }
    }

    companion object {
        private const val FILE_NAME = "kataribe_game_snapshot.json"
    }
}
