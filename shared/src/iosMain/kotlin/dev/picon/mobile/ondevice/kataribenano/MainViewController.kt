package dev.picon.mobile.ondevice.kataribenano

import androidx.compose.runtime.remember
import androidx.compose.ui.window.ComposeUIViewController
import dev.picon.mobile.ondevice.kataribenano.inference.IosLiteRtRuntime
import dev.picon.mobile.ondevice.kataribenano.modelsetup.engine.IosLiteRtModelManager
import dev.picon.mobile.ondevice.kataribenano.modelsetup.model.DefaultLocalModels
import dev.picon.mobile.ondevice.kataribenano.narration.engine.IosLiteRtLocalNarrator

fun MainViewController() = ComposeUIViewController {
    val runtime = remember {
        IosLiteRtRuntime.create(
            modelDescriptor = DefaultLocalModels.gemma4E2B,
        )
    }
    val modelManager = remember(runtime) { IosLiteRtModelManager(runtime) }
    val narrator = remember(runtime) { IosLiteRtLocalNarrator(runtime) }

    App(
        localNarrator = narrator,
        modelManager = modelManager,
    )
}
