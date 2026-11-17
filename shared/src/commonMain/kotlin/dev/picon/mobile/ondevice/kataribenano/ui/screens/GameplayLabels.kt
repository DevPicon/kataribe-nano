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
                    )
                }
            }
    }
}
