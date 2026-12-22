package dev.picon.mobile.ondevice.kataribenano.narration.grounding

import dev.picon.mobile.ondevice.kataribenano.settings.AppLanguage
import dev.picon.mobile.ondevice.kataribenano.story.model.ActionType
import dev.picon.mobile.ondevice.kataribenano.story.model.SceneResolutionResult

internal object CheckNarration {
    fun text(
        result: SceneResolutionResult,
        language: AppLanguage,
    ): String {
        val action =
            when (result.action.type) {
                ActionType.ATTACK -> {
                    NarrativeWords("attack attempt", "intento de ataque", "atacar")
                }

                ActionType.INSPECT -> {
                    NarrativeWords("examination", "examen", "examinar")
                }

                ActionType.TALK -> {
                    NarrativeWords("conversation", "intento de conversación", "conversar")
                }

                ActionType.USE_ITEM -> {
                    NarrativeWords("item interaction", "intento de usar el objeto", "usar o objeto")
                }

                ActionType.CAST_SPELL -> {
                    NarrativeWords(
                        "casting attempt",
                        "intento de lanzar el hechizo",
                        "lançar o feitiço",
                    )
                }

                ActionType.SNEAK -> {
                    NarrativeWords("stealth attempt", "intento de sigilo", "agir furtivamente")
                }

                ActionType.CUSTOM -> {
                    NarrativeWords("attempt", "intento", "agir")
                }
            }.inLanguage(language)
        return if (result.success) {
            NarrativeWords("Your $action succeeds.", "Tu $action tiene éxito.", "Você consegue $action.")
                .inLanguage(language)
        } else {
            NarrativeWords("Your $action does not succeed.", "Tu $action no tiene éxito.", "Você não consegue $action.")
                .inLanguage(language)
        }
    }
}
