package dev.picon.mobile.ondevice.kataribenano.narration.prompt

import dev.picon.mobile.ondevice.kataribenano.narration.model.PromptBuildInput

class MarkdownPromptBuilder : PromptBuilder {
    override val format: PromptFormat = PromptFormat.MARKDOWN_SECTIONS

    override fun build(input: PromptBuildInput): String {
        val content = input.toPromptSectionContent()
        return buildString {
            appendSection("System Rules", content.systemRules)
            appendSection("Character State", content.characterState)
            appendSection("Current Scene", content.currentScene)
            appendSection("Short Recap", content.shortRecap)
            if (content.retrievedLore.isNotBlank()) {
                appendSection("Retrieved Lore", content.retrievedLore)
            }
            appendSection("Player Action", content.playerAction)
            appendSection("Resolved Dice/Result Data", content.resolvedDiceResultData)
            appendSection("Narrative Intent", content.narrativeIntent)
            appendSection("Engine Authority", content.engineAuthority)
            if (content.narrativePlan.isNotBlank()) appendSection("Narrative Plan", content.narrativePlan)
            appendSection("Output Rules", content.outputRules)
        }.trim()
    }

    private fun StringBuilder.appendSection(
        title: String,
        body: String,
    ) {
        if (isNotEmpty()) {
            appendLine()
            appendLine()
        }

        appendLine("## $title")
        append(body)
    }
}
