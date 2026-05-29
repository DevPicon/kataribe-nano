package dev.picon.mobile.ondevice.kataribenano.modelsetup.engine

import dev.picon.mobile.ondevice.kataribenano.inference.IosLiteRtRuntime
import dev.picon.mobile.ondevice.kataribenano.modelsetup.model.LocalModelDescriptor
import dev.picon.mobile.ondevice.kataribenano.modelsetup.model.ModelReadinessState

class IosLiteRtModelManager internal constructor(
    private val runtime: IosLiteRtRuntime,
    private val downloader: IosModelDownloader,
) : LocalModelManager {

    private var _lastDownloadError: String? = null
    override fun lastDownloadError(): String? = _lastDownloadError

    constructor(runtime: IosLiteRtRuntime) : this(
        runtime = runtime,
        downloader = IosModelDownloader(modelsDirectoryPath = runtime.modelsDirectoryPath),
    )

    override suspend fun getReadinessState(): ModelReadinessState = runtime.getReadinessState()

    override suspend fun checkReadinessState(): ModelReadinessState = runtime.detectLocalState()

    override suspend fun getSelectedModel(): LocalModelDescriptor = runtime.selectedModel()

    override suspend fun prepareSelectedModel(): ModelReadinessState {
        return try {
            runtime.prepare()
        } catch (_: IosLiteRtRuntime.IosLiteRtRuntimeException) {
            runtime.getReadinessState()
        }
    }

    override suspend fun downloadModel(onProgress: (Float) -> Unit): ModelReadinessState {
        _lastDownloadError = null
        return try {
            downloader.download(runtime.selectedModel(), onProgress)
            runtime.detectLocalState()
        } catch (e: IosModelDownloader.IosModelDownloadException) {
            _lastDownloadError = e.message ?: "Download failed."
            ModelReadinessState.ERROR
        }
    }

    override suspend fun deleteModel(): ModelReadinessState {
        runtime.deleteModelFile()
        return ModelReadinessState.MISSING
    }
}
