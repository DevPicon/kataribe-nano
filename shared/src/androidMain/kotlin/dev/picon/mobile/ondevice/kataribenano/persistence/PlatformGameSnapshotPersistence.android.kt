package dev.picon.mobile.ondevice.kataribenano.persistence

import android.content.Context
import java.io.File
import java.io.FileOutputStream

actual class PlatformGameSnapshotPersistence actual constructor() : GameSnapshotPersistence {
    actual override suspend fun read(): String? {
        val file = snapshotFile() ?: return null
        return if (file.exists()) file.readText() else null
    }

    actual override suspend fun writeAtomic(content: String) {
        val target = snapshotFile() ?: error("GameSnapshot persistence is not initialized")
        val temporary = File(target.parentFile, "$FILE_NAME.tmp")
        try {
            FileOutputStream(temporary).use { output ->
                output.write(content.encodeToByteArray())
                output.flush()
                output.fd.sync()
            }
            check(temporary.renameTo(target)) {
                "Could not atomically replace ${target.name}"
            }
        } finally {
            temporary.delete()
        }
    }

    actual override suspend fun delete() {
        snapshotFile()?.delete()
        snapshotFile()?.let { File(it.parentFile, "$FILE_NAME.tmp").delete() }
    }

    private fun snapshotFile(): File? = filesDir?.let { File(it, FILE_NAME) }

    companion object {
        private const val FILE_NAME = "kataribe_game_snapshot.json"
        private var filesDir: File? = null

        fun init(context: Context) {
            filesDir = context.filesDir
        }
    }
}
