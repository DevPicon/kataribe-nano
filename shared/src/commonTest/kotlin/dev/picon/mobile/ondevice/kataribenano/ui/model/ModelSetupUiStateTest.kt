package dev.picon.mobile.ondevice.kataribenano.ui.model

import dev.picon.mobile.ondevice.kataribenano.modelsetup.model.DefaultLocalModels
import dev.picon.mobile.ondevice.kataribenano.modelsetup.model.ModelReadinessState
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ModelSetupUiStateTest {
    @Test
    fun mockInstallFlowReachesReadyAndUnlocksStartGame() {
        val initialState = ModelSetupUiState.createMock(
            selectedModel = DefaultLocalModels.gemma4E2B,
        )

        val readyState = initialState
            .transition(MockModelSetupAction.SCAN_DEVICE)
            .transition(MockModelSetupAction.BEGIN_MOCK_INSTALL)
            .transition(MockModelSetupAction.SEAL_READY)

        assertEquals(ModelReadinessState.READY, readyState.readinessState)
        assertTrue(readyState.isStartGameEnabled)
    }

    @Test
    fun mockInstallFlowCanRepresentErrorAndReturnToMissing() {
        val initialState = ModelSetupUiState.createMock(
            selectedModel = DefaultLocalModels.gemma4E2B,
        )

        val errorState = initialState
            .transition(MockModelSetupAction.SCAN_DEVICE)
            .transition(MockModelSetupAction.BEGIN_MOCK_INSTALL)
            .transition(MockModelSetupAction.TRIGGER_FAULT)

        val clearedState = errorState.transition(MockModelSetupAction.CLEAR_MODEL)

        assertEquals(ModelReadinessState.ERROR, errorState.readinessState)
        assertFalse(errorState.isStartGameEnabled)
        assertEquals(ModelReadinessState.MISSING, clearedState.readinessState)
        assertFalse(clearedState.isStartGameEnabled)
    }

    @Test
    fun isModelBusyTrueWhenLoading() {
        val state = ModelSetupUiState.createMock(
            selectedModel = DefaultLocalModels.gemma4E2B,
            readinessState = ModelReadinessState.LOADING,
        )
        assertTrue(state.isModelBusy)
    }

    @Test
    fun isModelBusyTrueWhenVerifying() {
        val state = ModelSetupUiState.createMock(
            selectedModel = DefaultLocalModels.gemma4E2B,
            readinessState = ModelReadinessState.VERIFYING,
        )
        assertTrue(state.isModelBusy)
    }

    @Test
    fun canLoadModelFalseWhenLoading() {
        val state = ModelSetupUiState.createMock(
            selectedModel = DefaultLocalModels.gemma4E2B,
            readinessState = ModelReadinessState.LOADING,
        )
        assertFalse(state.canLoadModel)
    }
}
