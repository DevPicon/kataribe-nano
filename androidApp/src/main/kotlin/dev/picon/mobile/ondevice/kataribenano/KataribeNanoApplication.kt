package dev.picon.mobile.ondevice.kataribenano

import android.app.Application
import dev.picon.mobile.ondevice.kataribenano.inference.AndroidLiteRtRuntime
import dev.picon.mobile.ondevice.kataribenano.memory.semantic.createAndroidMemoryService
import dev.picon.mobile.ondevice.kataribenano.modelsetup.engine.AndroidLiteRtModelManager
import dev.picon.mobile.ondevice.kataribenano.modelsetup.model.DefaultLocalModels
import dev.picon.mobile.ondevice.kataribenano.narration.engine.AndroidLiteRtLocalNarrator

class KataribeNanoApplication : Application() {
    val runtime by lazy {
        AndroidLiteRtRuntime.create(
            context = this,
            modelDescriptor = DefaultLocalModels.gemma4E2B,
        )
    }
    val modelManager by lazy { AndroidLiteRtModelManager(runtime) }
    val memoryService by lazy { createAndroidMemoryService(this) }
    val narrator by lazy { AndroidLiteRtLocalNarrator(runtime) }
}
