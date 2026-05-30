package dev.picon.mobile.ondevice.kataribenano.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import dev.picon.mobile.ondevice.kataribenano.modelsetup.model.LocalModelDescriptor
import dev.picon.mobile.ondevice.kataribenano.modelsetup.model.ModelReadinessState
import dev.picon.mobile.ondevice.kataribenano.ui.theme.ArcaneConsoleTheme

@Composable
fun ModelStatusCard(
    readinessState: ModelReadinessState,
    modifier: Modifier = Modifier,
    modelDescriptor: LocalModelDescriptor? = null,
    description: String = modelStatusDescription(readinessState),
    onClick: (() -> Unit)? = null,
) {
    TerminalCard(
        modifier = modifier.then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        headlineContent = {
            Text(
                text = "[MODEL STATUS]",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
            )
        },
        supportingContent = {
            Text(
                text = modelDescriptor?.let { "${it.displayName} ${it.version}" } ?: "No local model selected.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        },
        trailingContent = {
            StatusBadge(
                label = readinessState.name,
                tone = readinessState.badgeTone,
            )
        },
    ) {
        Text(
            text = description,
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}

private val ModelReadinessState.badgeTone: BadgeTone
    get() = when (this) {
        ModelReadinessState.UNKNOWN -> BadgeTone.NEUTRAL
        ModelReadinessState.MISSING -> BadgeTone.WARNING
        ModelReadinessState.DOWNLOADING -> BadgeTone.PENDING
        ModelReadinessState.DOWNLOADED -> BadgeTone.PENDING
        ModelReadinessState.VERIFYING -> BadgeTone.PENDING
        ModelReadinessState.VERIFIED -> BadgeTone.PENDING
        ModelReadinessState.LOADING -> BadgeTone.PENDING
        ModelReadinessState.READY -> BadgeTone.READY
        ModelReadinessState.ERROR -> BadgeTone.ERROR
    }

private fun modelStatusDescription(readinessState: ModelReadinessState): String = when (readinessState) {
    ModelReadinessState.UNKNOWN -> "The shell has not inspected the local inference runtime yet."
    ModelReadinessState.MISSING -> "No compatible local model is mounted. Gameplay stays sealed."
    ModelReadinessState.DOWNLOADING -> "The model payload is being staged onto the device."
    ModelReadinessState.DOWNLOADED -> "The model file is present and waiting for integrity checks."
    ModelReadinessState.VERIFYING -> "Model integrity checks are running before the runtime can load."
    ModelReadinessState.VERIFIED -> "The model file passed verification and is ready for runtime load."
    ModelReadinessState.LOADING -> "Runtime checks are in progress. Terminal commands remain gated."
    ModelReadinessState.READY -> "Inference path is available. The Start Game route is unlocked."
    ModelReadinessState.ERROR -> "A local runtime fault was detected. Re-seal the model before continuing."
}

@Preview
@Composable
private fun ModelStatusCardReadyPreview() {
    ArcaneConsoleTheme {
        ModelStatusCard(readinessState = ModelReadinessState.READY)
    }
}

@Preview
@Composable
private fun ModelStatusCardMissingPreview() {
    ArcaneConsoleTheme {
        ModelStatusCard(readinessState = ModelReadinessState.MISSING)
    }
}

@Preview
@Composable
private fun ModelStatusCardLoadingPreview() {
    ArcaneConsoleTheme {
        ModelStatusCard(readinessState = ModelReadinessState.LOADING)
    }
}

@Preview
@Composable
private fun ModelStatusCardErrorPreview() {
    ArcaneConsoleTheme {
        ModelStatusCard(readinessState = ModelReadinessState.ERROR)
    }
}
