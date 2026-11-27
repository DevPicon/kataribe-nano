package dev.picon.mobile.ondevice.kataribenano

import android.content.pm.ApplicationInfo
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.window.layout.WindowInfoTracker
import androidx.window.layout.WindowLayoutInfo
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
            val windowInfo = remember(this) { WindowInfoTracker.getOrCreate(this).windowLayoutInfo(this) }
            val windowLayout by windowInfo.collectAsStateWithLifecycle(initialValue = WindowLayoutInfo(emptyList()))
            LaunchedEffect(windowLayout) {
                if (isDebug) Log.d("KataribeWindow", "features=$windowLayout")
            }
            App(
                localNarrator = app.narrator,
                memoryService = app.memoryService,
                modelManager = app.modelManager,
                windowFold = windowLayout.toWindowFold(),
            )
        }
    }
}

@Preview
@Composable
fun AppAndroidPreview() {
    App()
}
