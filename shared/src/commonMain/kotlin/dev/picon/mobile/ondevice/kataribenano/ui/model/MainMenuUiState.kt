package dev.picon.mobile.ondevice.kataribenano.ui.model

import dev.picon.mobile.ondevice.kataribenano.modelsetup.model.ModelReadinessState

data class MainMenuUiState(
    val modelReadinessState: ModelReadinessState = ModelReadinessState.UNKNOWN,
    val isStartGameEnabled: Boolean = false,
)
