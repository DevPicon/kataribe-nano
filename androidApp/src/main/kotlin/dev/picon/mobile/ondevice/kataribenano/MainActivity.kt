package dev.picon.mobile.ondevice.kataribenano

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.tooling.preview.Preview
import dev.picon.mobile.ondevice.kataribenano.inference.AndroidLiteRtRuntime
import dev.picon.mobile.ondevice.kataribenano.modelsetup.engine.AndroidLiteRtModelManager
import dev.picon.mobile.ondevice.kataribenano.modelsetup.model.DefaultLocalModels
import dev.picon.mobile.ondevice.kataribenano.narration.engine.AndroidLiteRtLocalNarrator

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        setContent {
            val runtime = remember {
                AndroidLiteRtRuntime.create(
                    context = applicationContext,
                    modelDescriptor = DefaultLocalModels.gemma4E2B,
                )
            }
            val modelManager = remember(runtime) { AndroidLiteRtModelManager(runtime) }
            val narrator = remember(runtime) { AndroidLiteRtLocalNarrator(runtime) }

            App(
                localNarrator = narrator,
                modelManager = modelManager,
            )
        }
    }
}

@Preview
@Composable
fun AppAndroidPreview() {
    App()
}
