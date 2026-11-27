package dev.picon.mobile.ondevice.kataribenano

import androidx.compose.runtime.remember
import androidx.compose.ui.window.ComposeUIViewController
import dev.picon.mobile.ondevice.kataribenano.inference.IosLiteRtBridgeFactory
import dev.picon.mobile.ondevice.kataribenano.inference.IosLiteRtRuntime
import dev.picon.mobile.ondevice.kataribenano.memory.embedding.IosEmbeddingBridgeFactory
import dev.picon.mobile.ondevice.kataribenano.memory.semantic.createIosMemoryService
import dev.picon.mobile.ondevice.kataribenano.modelsetup.engine.IosLiteRtModelManager
import dev.picon.mobile.ondevice.kataribenano.modelsetup.model.DefaultLocalModels
import dev.picon.mobile.ondevice.kataribenano.narration.engine.IosLiteRtLocalNarrator
import platform.UIKit.UIViewController

// bridgeFactory: Swift-provided implementation of IosLiteRtBridgeFactory that wraps the
// LiteRT-LM Swift API. Pass null to fall back to the bridge-unavailable placeholder.
// debugEnabled: pass true only from a #if DEBUG Swift call site to expose debug UI.
fun MainViewController(
    bridgeFactory: IosLiteRtBridgeFactory? = null,
    debugEnabled: Boolean = false,
    embeddingBridge: IosEmbeddingBridgeFactory? = null,
): UIViewController {
    DebugBuild.init(debugEnabled)
    return ComposeUIViewController {
        val runtime = remember {
            IosLiteRtRuntime.create(
                modelDescriptor = DefaultLocalModels.gemma4E2B,
                bridgeFactory = bridgeFactory,
            )
        }
        val memory = remember(runtime) { createIosMemoryService(runtime.modelsDirectoryPath, embeddingBridge) }
        val modelManager = remember(runtime) { IosLiteRtModelManager(runtime) }
        val narrator = remember(runtime) { IosLiteRtLocalNarrator(runtime) }

        App(
            localNarrator = narrator,
            memoryService = memory,
            modelManager = modelManager,
        )
    }
}
