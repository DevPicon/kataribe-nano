package dev.picon.mobile.ondevice.kataribenano.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import dev.picon.mobile.ondevice.kataribenano.memory.semantic.MemoryBackendPhase
import dev.picon.mobile.ondevice.kataribenano.memory.semantic.MemoryBackendState
import dev.picon.mobile.ondevice.kataribenano.settings.AppLanguage

data class MemorySetupUi(
    val state: MemoryBackendState,
    val onPrepare: () -> Unit,
    val language: AppLanguage,
)

@Composable
internal fun MemorySetupCard(
    setup: MemorySetupUi,
    canPrepare: Boolean,
) {
    val labels = memoryLabels(setup.language)
    val phase = setup.state.phase
    val status =
        when (phase) {
            MemoryBackendPhase.UNINITIALIZED -> {
                labels.checking
            }

            MemoryBackendPhase.DOWNLOADING -> {
                labels.downloading +
                    (setup.state.progress?.let { " ${(it * 100).toInt()}%" } ?: "")
            }

            MemoryBackendPhase.INDEXING -> {
                labels.indexing
            }

            MemoryBackendPhase.SEMANTIC -> {
                labels.ready
            }

            MemoryBackendPhase.FALLBACK -> {
                labels.fallback
            }

            MemoryBackendPhase.ERROR -> {
                labels.error
            }
        }
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(status, style = MaterialTheme.typography.bodyMedium)
        Text(labels.offline, style = MaterialTheme.typography.bodySmall)
        TextButton(
            onClick = setup.onPrepare,
            enabled = canPrepare && phase !in setOf(MemoryBackendPhase.DOWNLOADING, MemoryBackendPhase.INDEXING),
        ) { Text(labels.prepare) }
    }
}

private data class MemoryLabels(
    val checking: String,
    val downloading: String,
    val indexing: String,
    val ready: String,
    val fallback: String,
    val error: String,
    val offline: String,
    val prepare: String,
)

private fun memoryLabels(language: AppLanguage): MemoryLabels =
    when (language) {
        AppLanguage.ENGLISH -> {
            MemoryLabels(
                "Checking memory",
                "Downloading memory model",
                "Indexing confirmed memories",
                "Semantic memory ready",
                "Basic memory active; semantic model is not ready",
                "Memory needs attention; your original data has been retained",
                "Prepare before travelling. Turns never download this model automatically.",
                "Prepare semantic memory · 157 MiB",
            )
        }

        AppLanguage.SPANISH -> {
            MemoryLabels(
                "Comprobando memoria",
                "Descargando modelo de memoria",
                "Indexando recuerdos confirmados",
                "Memoria semántica lista",
                "Memoria básica activa; el modelo semántico no está preparado",
                "La memoria necesita atención; se conservaron los datos originales",
                "Prepárala antes del viaje. Los turnos nunca descargan este modelo automáticamente.",
                "Preparar memoria semántica · 157 MiB",
            )
        }

        AppLanguage.PORTUGUESE_BRAZIL -> {
            MemoryLabels(
                "Verificando memória",
                "Baixando modelo de memória",
                "Indexando memórias confirmadas",
                "Memória semântica pronta",
                "Memória básica ativa; o modelo semântico não está pronto",
                "A memória precisa de atenção; os dados originais foram preservados",
                "Prepare antes de viajar. Os turnos nunca baixam este modelo automaticamente.",
                "Preparar memória semântica · 157 MiB",
            )
        }
    }
