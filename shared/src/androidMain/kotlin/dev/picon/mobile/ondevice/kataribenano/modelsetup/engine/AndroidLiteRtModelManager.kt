package dev.picon.mobile.ondevice.kataribenano.modelsetup.engine

import dev.picon.mobile.ondevice.kataribenano.inference.AndroidLiteRtRuntime
import dev.picon.mobile.ondevice.kataribenano.modelsetup.model.LocalModelDescriptor
import dev.picon.mobile.ondevice.kataribenano.modelsetup.model.ModelReadinessState

private const val TAG = "ModelManager"
private fun log(msg: String) = println("D/$TAG: $msg")

class AndroidLiteRtModelManager internal constructor(
    private val runtime: AndroidLiteRtRuntime,
    private val downloader: AndroidModelDownloader,
) : LocalModelManager {

    private var _lastDownloadError: String? = null
    override fun lastDownloadError(): String? = _lastDownloadError

    constructor(runtime: AndroidLiteRtRuntime) : this(
        runtime = runtime,
        downloader = AndroidModelDownloader(modelsDirectory = runtime.modelsDirectory),
    )

    override suspend fun getReadinessState(): ModelReadinessState = runtime.getReadinessState()

    override suspend fun checkReadinessState(): ModelReadinessState = runtime.detectLocalState()

    override suspend fun getSelectedModel(): LocalModelDescriptor = runtime.selectedModel()

    override suspend fun prepareSelectedModel(): ModelReadinessState {
        return try {
            runtime.prepare()
        } catch (_: AndroidLiteRtRuntime.AndroidLiteRtRuntimeException) {
            runtime.getReadinessState()
        }
    }

    override suspend fun downloadModel(onProgress: (Float) -> Unit): ModelReadinessState {
        _lastDownloadError = null
        return try {
            log("downloadModel: starting download of ${runtime.selectedModel().displayName}")
            downloader.download(runtime.selectedModel(), onProgress)
            log("downloadModel: download complete, running prepare")
            prepareSelectedModel()
        } catch (exception: AndroidModelDownloader.AndroidModelDownloadException) {
            val cause = exception.cause
            val detail = if (cause != null) "${cause.javaClass.simpleName}: ${cause.message}" else exception.message
            log("downloadModel: failed — $detail")
            _lastDownloadError = exception.message ?: "Download failed."
            ModelReadinessState.ERROR
        } catch (exception: AndroidLiteRtRuntime.AndroidLiteRtRuntimeException) {
            log("downloadModel: runtime prepare failed — ${exception.message}")
            _lastDownloadError = exception.message
            runtime.getReadinessState()
        }
    }

    override suspend fun deleteModel(): ModelReadinessState {
        runtime.deleteModelFile()
        return ModelReadinessState.MISSING
    }
}
