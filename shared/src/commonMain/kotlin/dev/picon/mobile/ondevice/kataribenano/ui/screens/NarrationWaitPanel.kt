package dev.picon.mobile.ondevice.kataribenano.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import dev.picon.mobile.ondevice.kataribenano.ui.model.TurnPhase
import dev.picon.mobile.ondevice.kataribenano.ui.model.TurnWork
import kotlinx.coroutines.delay

@Composable
internal fun NarrationWaitPanel(
    work: TurnWork,
    labels: GameplayLabels,
    onRetry: () -> Unit,
) {
    val wait = labels.wait
    val status =
        when (work.phase) {
            TurnPhase.NARRATING -> wait.narrating
            TurnPhase.NARRATION_FAILED -> wait.narrationFailed
            TurnPhase.SAVING -> wait.saving
            TurnPhase.SAVE_FAILED -> wait.saveFailed
        }
    Column(modifier = Modifier.testTag("gameplay-pending-turn")) {
        Text(
            status,
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        )
        Text(
            labels.actionName(work.prepared.action.type) + ": " + work.prepared.action.rawInput,
            style = MaterialTheme.typography.bodySmall,
        )
        NarrationElapsed(work, wait.elapsed)
        if (work.isRetryable) {
            TextButton(onClick = onRetry, modifier = Modifier.testTag("gameplay-retry")) {
                Text(if (work.phase == TurnPhase.SAVE_FAILED) wait.retrySave else wait.retryNarration)
            }
        }
    }
}

/** Only this small subtree ticks. Time belongs to the ViewModel's monotonic session clock. */
@Composable
private fun NarrationElapsed(
    work: TurnWork,
    label: String,
) {
    var seconds by remember(work) { mutableLongStateOf(work.elapsedSeconds()) }
    LaunchedEffect(work) {
        while (work.phase == TurnPhase.NARRATING) {
            delay(1000)
            seconds = work.elapsedSeconds()
        }
    }
    Text(
        "$label: ${seconds / 60}:${(seconds % 60).toString().padStart(2, '0')}",
        style = MaterialTheme.typography.bodySmall,
        modifier = Modifier.testTag("gameplay-elapsed"),
    )
}
