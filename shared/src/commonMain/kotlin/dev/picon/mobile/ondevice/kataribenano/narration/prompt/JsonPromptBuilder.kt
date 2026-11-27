package dev.picon.mobile.ondevice.kataribenano.narration.prompt

import dev.picon.mobile.ondevice.kataribenano.narration.model.PromptBuildInput

class JsonPromptBuilder : PromptBuilder {
    override val format: PromptFormat = PromptFormat.JSON_BLOCK

    override fun build(input: PromptBuildInput): String {
        val content = input.toPromptSectionContent()
        return buildString {
            appendLine("{")
            appendJsonField("system_rules", content.systemRules, trailingComma = true)
            appendJsonField("character_state", content.characterState, trailingComma = true)
            appendJsonField("current_scene", content.currentScene, trailingComma = true)
            appendJsonField("short_recap", content.shortRecap, trailingComma = true)
            if (content.retrievedLore.isNotBlank()) {
                appendJsonField("retrieved_lore", content.retrievedLore, trailingComma = true)
            }
            appendJsonField("player_action", content.playerAction, trailingComma = true)
            appendJsonField("resolved_dice_result_data", content.resolvedDiceResultData, trailingComma = true)
            appendJsonField("narrative_intent", content.narrativeIntent, trailingComma = true)
            appendJsonField("engine_authority", content.engineAuthority, trailingComma = true)
            if (content.narrativePlan.isNotBlank()) appendJsonField("narrative_plan", content.narrativePlan, true)
            appendJsonField("output_rules", content.outputRules, trailingComma = false)
            append("}")
        }
    }

    private fun StringBuilder.appendJsonField(
        key: String,
        value: String,
        trailingComma: Boolean,
    ) {
        append("  \"")
        append(key)
        append("\": ")
        append("\"")
        append(value.escapeJson())
        append("\"")
        if (trailingComma) {
            append(",")
        }
        appendLine()
    }
}

private fun String.escapeJson(): String =
    buildString(length) {
        for (character in this@escapeJson) {
            append(
                when (character) {
                    '\\' -> "\\\\"
                    '"' -> "\\\""
                    '\n' -> "\\n"
                    '\r' -> "\\r"
                    '\t' -> "\\t"
                    else -> character
                },
            )
        }
    }
