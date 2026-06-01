package dev.picon.mobile.ondevice.kataribenano.memory.store

import android.content.Context
import java.io.File

// Call PlatformVectorStorePersistence.init(context) from MainActivity.onCreate
// before setContent {} to enable file persistence. If not initialized, all
// operations are safe no-ops: read() returns null, write/delete do nothing.
actual class PlatformVectorStorePersistence actual constructor() : VectorStorePersistence {

    actual override suspend fun read(): String? {
        val file = storeFile() ?: return null
        return if (file.exists()) file.readText() else null
    }

    actual override suspend fun write(content: String) {
        val file = storeFile() ?: return
        file.writeText(content)
    }

    actual override suspend fun delete() {
        val file = storeFile() ?: return
        file.delete()
    }

    private fun storeFile(): File? {
        val dir = _filesDir ?: return null
        return File(dir, FILE_NAME)
    }

    companion object {
        private const val FILE_NAME = "kataribe_vector_store.json"
        private var _filesDir: File? = null

        fun init(context: Context) {
            _filesDir = context.filesDir
        }
    }
}
