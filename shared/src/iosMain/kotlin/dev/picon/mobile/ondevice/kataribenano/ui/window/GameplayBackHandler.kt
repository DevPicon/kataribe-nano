package dev.picon.mobile.ondevice.kataribenano.ui.window

import androidx.compose.runtime.Composable

// iOS has no Android system Back action, and currently supplies no native fold feature.
@Composable
internal actual fun GameplayBackHandler(
    enabled: Boolean,
    onBack: () -> Unit,
) = Unit
