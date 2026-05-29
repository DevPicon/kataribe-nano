package dev.picon.mobile.ondevice.kataribenano

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val app = application as KataribeNanoApplication
        setContent {
            App(
                localNarrator = app.narrator,
                modelManager = app.modelManager,
            )
        }
    }
}

@Preview
@Composable
fun AppAndroidPreview() {
    App()
}
