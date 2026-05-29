package dev.picon.mobile.ondevice.kataribenano.modelsetup.engine

import dev.picon.mobile.ondevice.kataribenano.inference.IosLiteRtRuntime
import dev.picon.mobile.ondevice.kataribenano.modelsetup.model.LocalModelDescriptor
import dev.picon.mobile.ondevice.kataribenano.modelsetup.model.ModelReadinessState

class IosLiteRtModelManager(
    private val runtime: IosLiteRtRuntime,
) : LocalModelManager {
    override suspend fun getReadinessState(): ModelReadinessState = runtime.getReadinessState()

    override suspend fun getSelectedModel(): LocalModelDescriptor = runtime.selectedModel()

    override suspend fun prepareSelectedModel(): ModelReadinessState {
        return try {
            runtime.prepare()
        } catch (_: IosLiteRtRuntime.IosLiteRtRuntimeException) {
            runtime.getReadinessState()
        }
    }
}
