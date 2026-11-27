package dev.picon.mobile.ondevice.kataribenano.narration.prompt

import dev.picon.mobile.ondevice.kataribenano.narration.model.PromptBuildInput

class XmlPromptBuilder : PromptBuilder {
    override val format: PromptFormat = PromptFormat.XML_TAGS

    override fun build(input: PromptBuildInput): String {
        val content = input.toPromptSectionContent()
        return buildString {
            appendLine("<prompt>")
            appendXmlSection("system_rules", content.systemRules)
            appendXmlSection("character_state", content.characterState)
            appendXmlSection("current_scene", content.currentScene)
            appendXmlSection("short_recap", content.shortRecap)
            if (content.retrievedLore.isNotBlank()) {
                appendXmlSection("retrieved_lore", content.retrievedLore)
            }
            appendXmlSection("player_action", content.playerAction)
            appendXmlSection("resolved_dice_result_data", content.resolvedDiceResultData)
            appendXmlSection("narrative_intent", content.narrativeIntent)
            appendXmlSection("engine_authority", content.engineAuthority)
            if (content.narrativePlan.isNotBlank()) appendXmlSection("narrative_plan", content.narrativePlan)
            appendXmlSection("output_rules", content.outputRules)
            append("</prompt>")
        }
    }

    private fun StringBuilder.appendXmlSection(
        tagName: String,
        body: String,
    ) {
        appendLine("  <$tagName>")
        body.lineSequence().forEach { line ->
            appendLine("    ${line.escapeXml()}")
        }
        appendLine("  </$tagName>")
    }
}

private fun String.escapeXml(): String =
    buildString(length) {
        for (character in this@escapeXml) {
            append(
                when (character) {
                    '&' -> "&amp;"
                    '<' -> "&lt;"
                    '>' -> "&gt;"
                    '"' -> "&quot;"
                    '\'' -> "&apos;"
                    else -> character
                },
            )
        }
    }
