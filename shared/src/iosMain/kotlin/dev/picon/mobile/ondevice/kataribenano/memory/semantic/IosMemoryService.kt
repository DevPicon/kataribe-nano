@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)

package dev.picon.mobile.ondevice.kataribenano.memory.semantic

import dev.picon.mobile.ondevice.kataribenano.inference.Sha256
import dev.picon.mobile.ondevice.kataribenano.memory.embedding.EmbeddingGemma2
import dev.picon.mobile.ondevice.kataribenano.memory.embedding.IosEmbeddingBridgeFactory
import dev.picon.mobile.ondevice.kataribenano.memory.embedding.IosEmbeddingSessionFactory
import dev.picon.mobile.ondevice.kataribenano.memory.embedding.LiteRtTextEmbedder
import dev.picon.mobile.ondevice.kataribenano.memory.engine.CombatCheckMemoryMigration
import dev.picon.mobile.ondevice.kataribenano.memory.nativebridge.NativeSqlConnection
import dev.picon.mobile.ondevice.kataribenano.memory.store.PlatformVectorStorePersistence
import dev.picon.mobile.ondevice.kataribenano.modelsetup.engine.IosModelDownloader
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.usePinned
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import platform.Foundation.NSDate
import platform.Foundation.NSFileManager
import platform.Foundation.NSFileModificationDate
import platform.Foundation.NSFileSize
import platform.Foundation.NSNumber
import platform.Foundation.timeIntervalSince1970
import platform.posix.fclose
import platform.posix.fopen
import platform.posix.fread

fun createIosMemoryService(
    directory: String,
    bridge: IosEmbeddingBridgeFactory?,
): MemoryService {
    val assets = IosEmbeddingAssets(directory)
    return SQLiteMemoryService(
        SqlConnectionFactory { NativeSqlConnection(directory.substringBeforeLast('/') + "/kataribe_memory.sqlite") },
        LiteRtTextEmbedder(assets, IosEmbeddingSessionFactory(bridge)),
        { PlatformVectorStorePersistence().read() },
        assets,
        factMigrations = listOf(CombatCheckMemoryMigration),
    )
}

internal class IosEmbeddingAssets(
    private val directory: String,
) : EmbeddingModelAssets {
    private var verifiedStamp: Pair<Long, Double>? = null

    override suspend fun verifiedPath(): String? =
        withContext(Dispatchers.Default) {
            val path = "$directory/" + EmbeddingGemma2.FILENAME
            val attrs = NSFileManager.defaultManager.attributesOfItemAtPath(path, null) ?: return@withContext null
            val size = (attrs[NSFileSize] as? NSNumber)?.longLongValue ?: return@withContext null
            if (size != EmbeddingGemma2.SIZE_BYTES) return@withContext null
            val modified = (attrs[NSFileModificationDate] as? NSDate)?.timeIntervalSince1970 ?: return@withContext null
            val stamp = size to modified
            if (verifiedStamp != stamp) {
                val file = fopen(path, "rb") ?: return@withContext null
                val hasher = Sha256()
                try {
                    val buffer = ByteArray(65536)
                    while (true) {
                        currentCoroutineContext().ensureActive()
                        val count = buffer.usePinned { fread(it.addressOf(0), 1u, buffer.size.toULong(), file).toInt() }
                        if (count <= 0) break
                        hasher.update(buffer.copyOf(count))
                    }
                } finally {
                    fclose(file)
                }
                val hash = hasher.digest().joinToString("") { (it.toInt() and 255).toString(16).padStart(2, '0') }
                if (hash != EmbeddingGemma2.SHA256) return@withContext null
                verifiedStamp = stamp
            }
            path
        }

    override suspend fun download(onProgress: (Float) -> Unit) =
        withContext(Dispatchers.Default) {
            if (verifiedPath() == null) {
                verifiedStamp = null
                IosModelDownloader(directory).download(embeddingModelDescriptor, onProgress)
                check(verifiedPath() != null) { "Embedding model checksum or size mismatch" }
            }
        }
}
