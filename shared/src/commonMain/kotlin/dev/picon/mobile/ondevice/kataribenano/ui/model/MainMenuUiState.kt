package dev.picon.mobile.ondevice.kataribenano.ui.model

import dev.picon.mobile.ondevice.kataribenano.modelsetup.model.LocalModelDescriptor
import dev.picon.mobile.ondevice.kataribenano.modelsetup.model.ModelReadinessState

data class MainMenuUiState(
    val modelReadinessState: ModelReadinessState = ModelReadinessState.UNKNOWN,
    val hasCreatedCharacter: Boolean = false,
    val isStartGameEnabled: Boolean = false,
    val selectedModel: LocalModelDescriptor? = null,
)
