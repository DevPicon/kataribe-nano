package dev.picon.mobile.ondevice.kataribenano.modelsetup.engine

import dev.picon.mobile.ondevice.kataribenano.modelsetup.model.LocalModelDescriptor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL

internal interface ModelDownloadSource {
    fun connect(url: String): ModelDownloadConnection
}

internal interface ModelDownloadConnection {
    val responseCode: Int
    val contentLength: Long
    fun openInputStream(): InputStream
    fun disconnect()
}

internal class AndroidModelDownloader(
    private val modelsDirectory: File,
    private val source: ModelDownloadSource = HttpModelDownloadSource(),
) {
    suspend fun download(
        descriptor: LocalModelDescriptor,
        onProgress: (Float) -> Unit = {},
    ): File = withContext(Dispatchers.IO) {
        val downloadUrl = requireNotNull(descriptor.downloadUrl) {
            "No download URL available for ${descriptor.displayName}."
        }
        modelsDirectory.mkdirs()

        val finalFile = File(modelsDirectory, descriptor.localFilename)
        val tempFile = File(modelsDirectory, "${descriptor.localFilename}.tmp")
        tempFile.delete()

        try {
            val connection = source.connect(downloadUrl)
            if (connection.responseCode != 200) {
                connection.disconnect()
                throw AndroidModelDownloadException(
                    "Download failed: HTTP ${connection.responseCode} for ${descriptor.displayName}."
                )
            }
            val totalBytes = connection.contentLength
            connection.openInputStream().use { input ->
                tempFile.outputStream().buffered().use { output ->
                    val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                    var bytesWritten = 0L
                    var lastReportedPercent = -1
                    while (true) {
                        val read = input.read(buffer)
                        if (read <= 0) break
                        output.write(buffer, 0, read)
                        bytesWritten += read
                        if (totalBytes > 0) {
                            val percent = ((bytesWritten * 100) / totalBytes).toInt()
                            if (percent > lastReportedPercent) {
                                lastReportedPercent = percent
                                onProgress(bytesWritten.toFloat() / totalBytes.toFloat())
                            }
                        }
                    }
                }
            }
            connection.disconnect()

            if (!tempFile.renameTo(finalFile)) {
                tempFile.copyTo(finalFile, overwrite = true)
                tempFile.delete()
            }

            finalFile
        } catch (exception: AndroidModelDownloadException) {
            tempFile.delete()
            throw exception
        } catch (throwable: Throwable) {
            tempFile.delete()
            throw AndroidModelDownloadException(
                "Download failed for ${descriptor.displayName}: ${throwable.message}",
                throwable,
            )
        }
    }

    class AndroidModelDownloadException(
        message: String,
        cause: Throwable? = null,
    ) : RuntimeException(message, cause)
}

private class HttpModelDownloadSource : ModelDownloadSource {
    override fun connect(url: String): ModelDownloadConnection {
        val connection = URL(url).openConnection() as HttpURLConnection
        connection.connectTimeout = 30_000
        connection.readTimeout = 120_000
        connection.connect()
        return HttpModelDownloadConnectionAdapter(connection)
    }
}

private class HttpModelDownloadConnectionAdapter(
    private val connection: HttpURLConnection,
) : ModelDownloadConnection {
    override val responseCode: Int get() = connection.responseCode
    override val contentLength: Long get() = connection.contentLengthLong
    override fun openInputStream(): InputStream = connection.inputStream
    override fun disconnect() = connection.disconnect()
}
