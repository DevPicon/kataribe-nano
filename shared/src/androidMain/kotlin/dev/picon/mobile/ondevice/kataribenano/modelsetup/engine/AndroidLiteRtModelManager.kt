package dev.picon.mobile.ondevice.kataribenano.modelsetup.engine

import dev.picon.mobile.ondevice.kataribenano.inference.AndroidLiteRtRuntime
import dev.picon.mobile.ondevice.kataribenano.modelsetup.model.LocalModelDescriptor
import dev.picon.mobile.ondevice.kataribenano.modelsetup.model.ModelReadinessState

class AndroidLiteRtModelManager internal constructor(
    private val runtime: AndroidLiteRtRuntime,
    private val downloader: AndroidModelDownloader,
) : LocalModelManager {

    constructor(runtime: AndroidLiteRtRuntime) : this(
        runtime = runtime,
        downloader = AndroidModelDownloader(modelsDirectory = runtime.modelsDirectory),
    )

    override suspend fun getReadinessState(): ModelReadinessState = runtime.getReadinessState()

    override suspend fun getSelectedModel(): LocalModelDescriptor = runtime.selectedModel()

    override suspend fun prepareSelectedModel(): ModelReadinessState {
        return try {
            runtime.prepare()
        } catch (_: AndroidLiteRtRuntime.AndroidLiteRtRuntimeException) {
            runtime.getReadinessState()
        }
    }

    override suspend fun downloadModel(): ModelReadinessState {
        return try {
            downloader.download(runtime.selectedModel())
            prepareSelectedModel()
        } catch (_: AndroidModelDownloader.AndroidModelDownloadException) {
            ModelReadinessState.ERROR
        } catch (_: AndroidLiteRtRuntime.AndroidLiteRtRuntimeException) {
            runtime.getReadinessState()
        }
    }

    override suspend fun deleteModel(): ModelReadinessState {
        runtime.deleteModelFile()
        return ModelReadinessState.MISSING
    }
}
