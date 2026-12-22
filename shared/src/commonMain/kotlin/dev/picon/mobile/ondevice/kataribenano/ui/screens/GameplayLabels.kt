package dev.picon.mobile.ondevice.kataribenano.ui.screens

import dev.picon.mobile.ondevice.kataribenano.settings.AppLanguage
import dev.picon.mobile.ondevice.kataribenano.story.model.ActionType

internal data class GameplayLabels(
    val send: String,
    val details: String,
    val tools: String,
    val scene: String,
    val noDice: String,
    val success: String,
    val failure: String,
    val actionNames: List<String>,
    val wait: NarrationWaitLabels,
) {
    fun actionName(type: ActionType): String = actionNames[type.ordinal]

    companion object {
        fun forLanguage(language: AppLanguage): GameplayLabels =
            when (language) {
                AppLanguage.ENGLISH -> {
                    GameplayLabels(
                        "Send",
                        "Details",
                        "Tools",
                        "Scene",
                        "No dice roll yet.",
                        "Success",
                        "Failure",
                        listOf("Attack", "Inspect", "Talk", "Use item", "Cast spell", "Sneak", "Custom"),
                        narrationWaitLabels(language),
                    )
                }

                AppLanguage.SPANISH -> {
                    GameplayLabels(
                        "Enviar",
                        "Detalles",
                        "Herramientas",
                        "Escena",
                        "Todavía no hay tiradas.",
                        "Éxito",
                        "Fallo",
                        listOf("Atacar", "Inspeccionar", "Hablar", "Usar objeto", "Lanzar hechizo", "Sigilo", "Libre"),
                        narrationWaitLabels(language),
                    )
                }

                AppLanguage.PORTUGUESE_BRAZIL -> {
                    GameplayLabels(
                        "Enviar",
                        "Detalhes",
                        "Ferramentas",
                        "Cena",
                        "Nenhuma rolagem ainda.",
                        "Sucesso",
                        "Falha",
                        listOf(
                            "Atacar",
                            "Inspecionar",
                            "Conversar",
                            "Usar item",
                            "Lançar feitiço",
                            "Furtividade",
                            "Livre",
                        ),
                        narrationWaitLabels(language),
                    )
                }
            }
    }
}

internal data class NarrationWaitLabels(
    val narrating: String,
    val narrationFailed: String,
    val saving: String,
    val saveFailed: String,
    val retryNarration: String,
    val retrySave: String,
    val draft: String,
    val pendingSession: String,
    val elapsed: String,
)

private fun narrationWaitLabels(language: AppLanguage): NarrationWaitLabels =
    when (language) {
        AppLanguage.ENGLISH -> {
            NarrationWaitLabels(
                "Narrating on this device",
                "Narration paused. Retry the same roll.",
                "Saving this turn",
                "Could not save. Retry saving this turn.",
                "Retry narration",
                "Retry save",
                "Next action · draft",
                "This turn is pending in this session. Character changes are locked; model repair is " +
                    "available after a narration error.",
                "Elapsed",
            )
        }

        AppLanguage.SPANISH -> {
            NarrationWaitLabels(
                "Narrando en este dispositivo",
                "Narración pausada. Reintenta con la misma tirada.",
                "Guardando este turno",
                "No se pudo guardar. Reintenta el guardado.",
                "Reintentar narración",
                "Reintentar guardado",
                "Próxima acción · borrador",
                "Hay un turno pendiente en esta sesión. No puedes cambiar el personaje; podrás " +
                    "reparar el modelo si falla la narración.",
                "Tiempo transcurrido",
            )
        }

        AppLanguage.PORTUGUESE_BRAZIL -> {
            NarrationWaitLabels(
                "Narrando neste dispositivo",
                "Narração pausada. Tente com a mesma rolagem.",
                "Salvando este turno",
                "Não foi possível salvar. Tente salvar novamente.",
                "Tentar narração",
                "Tentar salvar",
                "Próxima ação · rascunho",
                "Há um turno pendente nesta sessão. Alterações no personagem estão bloqueadas; repare " +
                    "o modelo se a narração falhar.",
                "Tempo decorrido",
            )
        }
    }
