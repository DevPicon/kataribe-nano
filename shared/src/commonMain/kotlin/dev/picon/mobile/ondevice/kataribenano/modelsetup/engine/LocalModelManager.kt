package dev.picon.mobile.ondevice.kataribenano.modelsetup.engine

import dev.picon.mobile.ondevice.kataribenano.modelsetup.model.LocalModelDescriptor
import dev.picon.mobile.ondevice.kataribenano.modelsetup.model.ModelReadinessState

interface LocalModelManager {
    suspend fun getReadinessState(): ModelReadinessState

    suspend fun checkReadinessState(): ModelReadinessState = getReadinessState()

    suspend fun getSelectedModel(): LocalModelDescriptor?

    suspend fun prepareSelectedModel(): ModelReadinessState = getReadinessState()

    suspend fun downloadModel(onProgress: (Float) -> Unit = {}): ModelReadinessState = getReadinessState()

    fun lastDownloadError(): String? = null

    suspend fun deleteModel(): ModelReadinessState = getReadinessState()
}
