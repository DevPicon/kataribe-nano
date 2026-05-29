package dev.picon.mobile.ondevice.kataribenano.ui.model

import dev.picon.mobile.ondevice.kataribenano.modelsetup.model.LocalModelDescriptor
import dev.picon.mobile.ondevice.kataribenano.modelsetup.model.ModelReadinessState

data class ModelSetupUiState(
    val selectedModel: LocalModelDescriptor? = null,
    val readinessState: ModelReadinessState = ModelReadinessState.UNKNOWN,
)
