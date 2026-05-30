@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)

package dev.picon.mobile.ondevice.kataribenano.modelsetup.engine

import dev.picon.mobile.ondevice.kataribenano.modelsetup.model.LocalModelDescriptor
import platform.Foundation.NSFileManager
import platform.Foundation.NSHTTPURLResponse
import platform.Foundation.NSURLRequest
import platform.Foundation.NSURLSession
import platform.Foundation.NSURL
import platform.Foundation.downloadTaskWithRequest
import platform.darwin.DISPATCH_TIME_FOREVER
import platform.darwin.dispatch_semaphore_create
import platform.darwin.dispatch_semaphore_signal
import platform.darwin.dispatch_semaphore_wait

internal interface IosModelDownloadSource {
    fun fetchToFile(
        url: String,
        destinationPath: String,
        onProgress: (Float) -> Unit,
    ): IosDownloadResult
}

internal data class IosDownloadResult(
    val statusCode: Int,
    val contentLength: Long,
    val success: Boolean,
)

internal class IosModelDownloader(
    private val modelsDirectoryPath: String,
    private val source: IosModelDownloadSource = NSURLSessionDownloadSource(),
) {
    fun download(descriptor: LocalModelDescriptor, onProgress: (Float) -> Unit = {}) {
        val downloadUrl = requireNotNull(descriptor.downloadUrl) {
            "No download URL available for ${descriptor.displayName}."
        }
        val fileManager = NSFileManager.defaultManager
        fileManager.createDirectoryAtPath(
            path = modelsDirectoryPath,
            withIntermediateDirectories = true,
            attributes = null,
            error = null,
        )

        val finalPath = "$modelsDirectoryPath/${descriptor.localFilename}"
        val tempPath = "$finalPath.tmp"

        // Guard: if the final file is already on disk, skip the network download.
        // Correctness validation (size, SHA-256) is delegated to runtime.prepare(), which is
        // called separately on LOAD MODEL. Re-download is only possible after deleteModel()
        // removes the file, restoring MISSING state.
        if (fileManager.fileExistsAtPath(finalPath)) {
            return
        }

        if (fileManager.fileExistsAtPath(tempPath)) {
            fileManager.removeItemAtPath(tempPath, error = null)
        }

        try {
            val result = source.fetchToFile(downloadUrl, tempPath, onProgress)
            if (!result.success || result.statusCode != 200) {
                fileManager.removeItemAtPath(tempPath, error = null)
                throw IosModelDownloadException(
                    "Download failed: HTTP ${result.statusCode} for ${descriptor.displayName}."
                )
            }
            if (fileManager.fileExistsAtPath(finalPath)) {
                fileManager.removeItemAtPath(finalPath, error = null)
            }
            val moved = fileManager.moveItemAtPath(
                srcPath = tempPath,
                toPath = finalPath,
                error = null,
            )
            if (!moved) {
                throw IosModelDownloadException(
                    "Could not move downloaded file to final location for ${descriptor.displayName}."
                )
            }
        } catch (e: IosModelDownloadException) {
            fileManager.removeItemAtPath(tempPath, error = null)
            throw e
        } catch (e: Throwable) {
            fileManager.removeItemAtPath(tempPath, error = null)
            throw IosModelDownloadException(
                "Download failed for ${descriptor.displayName}: ${e.message}",
                e,
            )
        }
    }

    class IosModelDownloadException(
        message: String,
        cause: Throwable? = null,
    ) : RuntimeException(message, cause)
}

// Downloads the file at the given URL synchronously using NSURLSessionDownloadTask.
// The completion handler moves the temporary file to destinationPath, then signals the
// dispatch semaphore so the calling thread can unblock. Task 022B should replace this
// with a streaming NSURLSessionDownloadTask delegate approach that reports byte-level progress.
private class NSURLSessionDownloadSource : IosModelDownloadSource {
    override fun fetchToFile(
        url: String,
        destinationPath: String,
        onProgress: (Float) -> Unit,
    ): IosDownloadResult {
        val nsUrl = NSURL.URLWithString(url)
            ?: return IosDownloadResult(statusCode = 0, contentLength = -1L, success = false)
        val request = NSURLRequest(uRL = nsUrl)
        val semaphore = dispatch_semaphore_create(0L)
            ?: return IosDownloadResult(statusCode = 0, contentLength = -1L, success = false)
        var statusCode = 0
        var contentLength = -1L
        var success = false
        onProgress(0.0f)
        NSURLSession.sharedSession.downloadTaskWithRequest(request) { tempUrl, response, _ ->
            val http = response as? NSHTTPURLResponse
            statusCode = http?.statusCode?.toInt() ?: 0
            contentLength = http?.expectedContentLength ?: -1L
            if (tempUrl != null && statusCode == 200) {
                NSFileManager.defaultManager.removeItemAtPath(destinationPath, error = null)
                success = NSFileManager.defaultManager.moveItemAtPath(
                    srcPath = tempUrl.path.orEmpty(),
                    toPath = destinationPath,
                    error = null,
                )
            }
            dispatch_semaphore_signal(semaphore)
        }.resume()
        dispatch_semaphore_wait(semaphore, DISPATCH_TIME_FOREVER)
        if (success) onProgress(1.0f)
        return IosDownloadResult(
            statusCode = statusCode,
            contentLength = contentLength,
            success = success,
        )
    }
}
