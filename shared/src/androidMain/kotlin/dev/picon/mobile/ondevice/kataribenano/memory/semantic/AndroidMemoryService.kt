package dev.picon.mobile.ondevice.kataribenano.memory.semantic

import android.content.Context
import dev.picon.mobile.ondevice.kataribenano.memory.embedding.AndroidEmbeddingSessionFactory
import dev.picon.mobile.ondevice.kataribenano.memory.embedding.EmbeddingGemma2
import dev.picon.mobile.ondevice.kataribenano.memory.embedding.LiteRtTextEmbedder
import dev.picon.mobile.ondevice.kataribenano.memory.engine.CombatCheckMemoryMigration
import dev.picon.mobile.ondevice.kataribenano.memory.nativebridge.NativeSqlConnection
import dev.picon.mobile.ondevice.kataribenano.memory.store.PlatformVectorStorePersistence
import dev.picon.mobile.ondevice.kataribenano.modelsetup.engine.AndroidModelDownloader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.security.MessageDigest

fun createAndroidMemoryService(context: Context): MemoryService {
    val assets = AndroidEmbeddingAssets(File(context.filesDir, "models"))
    val embedding =
        LiteRtTextEmbedder(
            assets,
            AndroidEmbeddingSessionFactory(File(context.cacheDir, "embedding").apply { mkdirs() }.path),
            Dispatchers.IO,
        )
    return SQLiteMemoryService(
        SqlConnectionFactory { NativeSqlConnection(File(context.filesDir, "kataribe_memory.sqlite").path) },
        embedding,
        { PlatformVectorStorePersistence().read() },
        assets,
        Dispatchers.IO,
        factMigrations = listOf(CombatCheckMemoryMigration),
    )
}

internal class AndroidEmbeddingAssets(
    private val directory: File,
) : EmbeddingModelAssets {
    private var verifiedStamp: Pair<Long, Long>? = null

    override suspend fun verifiedPath(): String? =
        withContext(Dispatchers.IO) {
            val file = File(directory, EmbeddingGemma2.FILENAME)
            if (!file.isFile || file.length() != EmbeddingGemma2.SIZE_BYTES) return@withContext null
            val stamp = file.length() to file.lastModified()
            if (verifiedStamp != stamp) {
                val digest = MessageDigest.getInstance("SHA-256")
                file.inputStream().use { input ->
                    val buffer = ByteArray(65536)
                    while (true) {
                        currentCoroutineContext().ensureActive()
                        val count = input.read(buffer)
                        if (count < 0) break
                        digest.update(buffer, 0, count)
                    }
                }
                val actual = digest.digest().joinToString("") { "%02x".format(it.toInt() and 255) }
                if (actual != EmbeddingGemma2.SHA256) return@withContext null
                verifiedStamp = stamp
            }
            file.absolutePath
        }

    override suspend fun download(onProgress: (Float) -> Unit) {
        if (verifiedPath() != null) return
        verifiedStamp = null
        AndroidModelDownloader(directory).download(embeddingModelDescriptor, onProgress)
        check(verifiedPath() != null) { "Embedding model checksum or size mismatch" }
    }
}
