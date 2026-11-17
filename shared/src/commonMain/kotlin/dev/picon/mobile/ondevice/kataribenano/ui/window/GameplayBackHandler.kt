package dev.picon.mobile.ondevice.kataribenano.ui.window

import androidx.compose.runtime.Composable

/** Intercepts a platform Back action for an inline gameplay tool/menu, where such an action exists. */
@Composable
internal expect fun GameplayBackHandler(
    enabled: Boolean,
    onBack: () -> Unit,
)
