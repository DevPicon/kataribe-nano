@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)

package dev.picon.mobile.ondevice.kataribenano.modelsetup.engine

import dev.picon.mobile.ondevice.kataribenano.inference.statOrNull
import dev.picon.mobile.ondevice.kataribenano.modelsetup.model.LocalModelDescriptor
import platform.Foundation.NSError
import platform.Foundation.NSFileManager
import platform.Foundation.NSHTTPURLResponse
import platform.Foundation.NSURLRequest
import platform.Foundation.NSURLSession
import platform.Foundation.NSURLSessionConfiguration
import platform.Foundation.NSURLSessionDownloadDelegateProtocol
import platform.Foundation.NSURLSessionDownloadTask
import platform.Foundation.NSURLSessionTask
import platform.Foundation.NSURL
import platform.darwin.DISPATCH_TIME_FOREVER
import platform.darwin.dispatch_semaphore_create
import platform.darwin.dispatch_semaphore_signal
import platform.darwin.dispatch_semaphore_t
import platform.darwin.dispatch_semaphore_wait
import platform.darwin.NSObject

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

        // Guard: skip the network when the final file is already on disk, unless its size shows
        // that runtime.prepare() would reject it. SHA-256 is still checked only by prepare(), so
        // a file with the right size and wrong contents needs deleteModel() first.
        if (fileManager.fileExistsAtPath(finalPath)) {
            val expectedSize = descriptor.expectedSizeBytes
            if (expectedSize == null || statOrNull(finalPath)?.size == expectedSize) return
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

// Downloads the file at the given URL using NSURLSession with a delegate so that
// byte-level progress is reported via onProgress(0.0f..1.0f) as the download proceeds.
// Progress is deterministic when the server returns a Content-Length header, and
// suppressed (no intermediate callbacks) otherwise.
private class NSURLSessionDownloadSource : IosModelDownloadSource {
    override fun fetchToFile(
        url: String,
        destinationPath: String,
        onProgress: (Float) -> Unit,
    ): IosDownloadResult {
        val nsUrl = NSURL.URLWithString(url)
            ?: return IosDownloadResult(statusCode = 0, contentLength = -1L, success = false)
        val semaphore = dispatch_semaphore_create(0L)
            ?: return IosDownloadResult(statusCode = 0, contentLength = -1L, success = false)

        val delegate = DownloadProgressDelegate(
            destinationPath = destinationPath,
            onProgress = onProgress,
            semaphore = semaphore,
        )
        val session = NSURLSession.sessionWithConfiguration(
            configuration = NSURLSessionConfiguration.defaultSessionConfiguration,
            delegate = delegate,
            delegateQueue = null,
        )
        session.downloadTaskWithRequest(NSURLRequest(uRL = nsUrl)).resume()
        dispatch_semaphore_wait(semaphore, DISPATCH_TIME_FOREVER)
        session.finishTasksAndInvalidate()
        return delegate.result
    }
}

// NSURLSession delegate that moves the completed download to its final path, reports
// byte-level progress while downloading, and signals the semaphore on task completion
// (both success and failure paths). The caller blocks on the semaphore until signaled.
private class DownloadProgressDelegate(
    private val destinationPath: String,
    private val onProgress: (Float) -> Unit,
    private val semaphore: dispatch_semaphore_t,
) : NSObject(), NSURLSessionDownloadDelegateProtocol {

    var result = IosDownloadResult(statusCode = 0, contentLength = -1L, success = false)

    override fun URLSession(
        session: NSURLSession,
        downloadTask: NSURLSessionDownloadTask,
        didFinishDownloadingToURL: NSURL,
    ) {
        val response = downloadTask.response as? NSHTTPURLResponse
        val statusCode = response?.statusCode?.toInt() ?: 0
        val contentLength = response?.expectedContentLength ?: -1L
        val success = if (statusCode == 200) {
            val fileManager = NSFileManager.defaultManager
            fileManager.removeItemAtPath(destinationPath, error = null)
            fileManager.moveItemAtPath(
                srcPath = didFinishDownloadingToURL.path.orEmpty(),
                toPath = destinationPath,
                error = null,
            )
        } else {
            false
        }
        result = IosDownloadResult(statusCode, contentLength, success)
    }

    override fun URLSession(
        session: NSURLSession,
        downloadTask: NSURLSessionDownloadTask,
        didWriteData: Long,
        totalBytesWritten: Long,
        totalBytesExpectedToWrite: Long,
    ) {
        if (totalBytesExpectedToWrite > 0) {
            onProgress(totalBytesWritten.toFloat() / totalBytesExpectedToWrite.toFloat())
        }
    }

    // Called on both success (error == null, after didFinishDownloadingToURL) and failure
    // (error != null, didFinishDownloadingToURL not called). Signal the semaphore in both
    // cases so the caller unblocks regardless of outcome.
    override fun URLSession(
        session: NSURLSession,
        task: NSURLSessionTask,
        didCompleteWithError: NSError?,
    ) {
        dispatch_semaphore_signal(semaphore)
    }
}
