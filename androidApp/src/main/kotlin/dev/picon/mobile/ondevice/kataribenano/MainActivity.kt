package dev.picon.mobile.ondevice.kataribenano

import android.content.pm.ApplicationInfo
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import dev.picon.mobile.ondevice.kataribenano.memory.store.PlatformVectorStorePersistence
import dev.picon.mobile.ondevice.kataribenano.persistence.PlatformGameSnapshotPersistence
import dev.picon.mobile.ondevice.kataribenano.settings.PlatformAppLanguageStore

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        PlatformVectorStorePersistence.init(this)
        PlatformGameSnapshotPersistence.init(this)
        PlatformAppLanguageStore.init(this)
        val isDebug = (applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0
        DebugBuild.init(debugEnabled = isDebug)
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
