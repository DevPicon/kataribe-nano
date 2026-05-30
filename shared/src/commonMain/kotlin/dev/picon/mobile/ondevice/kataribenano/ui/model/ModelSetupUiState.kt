package dev.picon.mobile.ondevice.kataribenano.ui.model

import dev.picon.mobile.ondevice.kataribenano.modelsetup.model.LocalModelDescriptor
import dev.picon.mobile.ondevice.kataribenano.modelsetup.model.ModelReadinessState

data class ModelSetupUiState(
    val selectedModel: LocalModelDescriptor? = null,
    val readinessState: ModelReadinessState = ModelReadinessState.UNKNOWN,
    val statusMessage: String = defaultStatusMessage(ModelReadinessState.UNKNOWN, null),
    val downloadProgress: Float? = null,
) {
    val isStartGameEnabled: Boolean
        get() = readinessState == ModelReadinessState.READY

    val canScanDevice: Boolean
        get() = readinessState != ModelReadinessState.LOADING &&
            readinessState != ModelReadinessState.VERIFYING &&
            readinessState != ModelReadinessState.DOWNLOADING

    val canBeginMockInstall: Boolean
        get() = readinessState == ModelReadinessState.UNKNOWN ||
            readinessState == ModelReadinessState.MISSING ||
            readinessState == ModelReadinessState.ERROR

    val canSealReady: Boolean
        get() = readinessState == ModelReadinessState.LOADING

    val canTriggerFault: Boolean
        get() = readinessState == ModelReadinessState.LOADING ||
            readinessState == ModelReadinessState.READY

    val canClearModel: Boolean
        get() = readinessState != ModelReadinessState.UNKNOWN &&
            readinessState != ModelReadinessState.MISSING

    val canDownloadModel: Boolean
        get() = readinessState == ModelReadinessState.MISSING ||
            readinessState == ModelReadinessState.ERROR

    val canLoadModel: Boolean
        get() = readinessState == ModelReadinessState.DOWNLOADED ||
            readinessState == ModelReadinessState.VERIFIED

    val canDeleteModel: Boolean
        get() = readinessState != ModelReadinessState.UNKNOWN &&
            readinessState != ModelReadinessState.MISSING &&
            readinessState != ModelReadinessState.DOWNLOADING

    val isModelBusy: Boolean
        get() = readinessState == ModelReadinessState.LOADING ||
            readinessState == ModelReadinessState.VERIFYING

    fun transition(action: MockModelSetupAction): ModelSetupUiState {
        val nextReadinessState = when (action) {
            MockModelSetupAction.SCAN_DEVICE -> {
                if (readinessState == ModelReadinessState.READY) {
                    ModelReadinessState.READY
                } else {
                    ModelReadinessState.MISSING
                }
            }
            MockModelSetupAction.BEGIN_MOCK_INSTALL -> {
                if (canBeginMockInstall) ModelReadinessState.LOADING else readinessState
            }
            MockModelSetupAction.SEAL_READY -> {
                if (canSealReady) ModelReadinessState.READY else readinessState
            }
            MockModelSetupAction.TRIGGER_FAULT -> {
                if (canTriggerFault) ModelReadinessState.ERROR else readinessState
            }
            MockModelSetupAction.CLEAR_MODEL -> ModelReadinessState.MISSING
        }

        return copy(
            readinessState = nextReadinessState,
            statusMessage = action.statusMessage(
                previousReadinessState = readinessState,
                nextReadinessState = nextReadinessState,
                selectedModel = selectedModel,
            ),
        )
    }

    companion object {
        fun createMock(
            selectedModel: LocalModelDescriptor?,
            readinessState: ModelReadinessState = ModelReadinessState.UNKNOWN,
            statusMessage: String = defaultStatusMessage(readinessState, selectedModel),
            downloadProgress: Float? = null,
        ): ModelSetupUiState {
            return ModelSetupUiState(
                selectedModel = selectedModel,
                readinessState = readinessState,
                statusMessage = statusMessage,
                downloadProgress = downloadProgress,
            )
        }
    }
}

enum class MockModelSetupAction {
    SCAN_DEVICE,
    BEGIN_MOCK_INSTALL,
    SEAL_READY,
    TRIGGER_FAULT,
    CLEAR_MODEL,
}

private fun MockModelSetupAction.statusMessage(
    previousReadinessState: ModelReadinessState,
    nextReadinessState: ModelReadinessState,
    selectedModel: LocalModelDescriptor?,
): String {
    return when (this) {
        MockModelSetupAction.SCAN_DEVICE -> {
            if (nextReadinessState == ModelReadinessState.READY) {
                "${selectedModel?.displayName ?: "Selected model"} is already mounted. Story gameplay remains unlocked."
            } else {
                "No compatible local model was found. Begin the mock install to continue."
            }
        }
        MockModelSetupAction.BEGIN_MOCK_INSTALL ->
            "Mock install started for ${selectedModel?.displayName ?: "the selected model"}. The shell now simulates loading."
        MockModelSetupAction.SEAL_READY ->
            "${selectedModel?.displayName ?: "The selected model"} is marked ready. Start Game is now unlocked."
        MockModelSetupAction.TRIGGER_FAULT ->
            if (previousReadinessState == ModelReadinessState.READY) {
                "The ready model was forced into a mock runtime fault. Re-run setup before starting a session."
            } else {
                "The mock install failed before the runtime sealed. Fix the fault or clear the model state."
            }
        MockModelSetupAction.CLEAR_MODEL ->
            "The shell cleared the mock model state. Story gameplay is sealed again."
    }
}

internal fun defaultStatusMessage(
    readinessState: ModelReadinessState,
    selectedModel: LocalModelDescriptor?,
): String {
    return when (readinessState) {
        ModelReadinessState.UNKNOWN ->
            "Inspect the device to check whether ${selectedModel?.displayName ?: "a local model"} is available."
        ModelReadinessState.MISSING ->
            "No compatible local model found. Use DOWNLOAD MODEL to fetch ${selectedModel?.displayName ?: "the model"} (~2.4 GB)."
        ModelReadinessState.DOWNLOADING ->
            "Downloading ${selectedModel?.displayName ?: "the model"}. This may take several minutes on mobile data."
        ModelReadinessState.DOWNLOADED ->
            "${selectedModel?.displayName ?: "The model"} is on device. Tap LOAD MODEL to verify and load it for gameplay."
        ModelReadinessState.VERIFYING ->
            "Verifying ${selectedModel?.displayName ?: "model"} checksum. This may take 5–15 seconds."
        ModelReadinessState.VERIFIED ->
            "${selectedModel?.displayName ?: "The model"} passed verification and is ready to load."
        ModelReadinessState.LOADING ->
            "Verifying and loading ${selectedModel?.displayName ?: "the model"} into the LiteRT-LM runtime. This may take up to 45 seconds."
        ModelReadinessState.READY ->
            "${selectedModel?.displayName ?: "The selected model"} is ready. Start Game is now unlocked."
        ModelReadinessState.ERROR ->
            "A model setup error occurred. Tap SCAN DEVICE to retry verification, or DELETE MODEL to remove and re-download."
    }
}
