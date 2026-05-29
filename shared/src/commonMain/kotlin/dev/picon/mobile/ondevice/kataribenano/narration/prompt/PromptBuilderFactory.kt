package dev.picon.mobile.ondevice.kataribenano.narration.prompt

class PromptBuilderFactory(
    private val markdownPromptBuilder: PromptBuilder = MarkdownPromptBuilder(),
    private val xmlPromptBuilder: PromptBuilder = XmlPromptBuilder(),
    private val jsonPromptBuilder: PromptBuilder = JsonPromptBuilder(),
) {
    fun create(format: PromptFormat = PromptFormat.DEFAULT): PromptBuilder = when (format) {
        PromptFormat.MARKDOWN_SECTIONS -> markdownPromptBuilder
        PromptFormat.XML_TAGS -> xmlPromptBuilder
        PromptFormat.JSON_BLOCK -> jsonPromptBuilder
    }
}
