package dev.picon.mobile.ondevice.kataribenano.narration.prompt

enum class PromptFormat {
    MARKDOWN_SECTIONS,
    XML_TAGS,
    JSON_BLOCK,
    ;

    companion object {
        val DEFAULT: PromptFormat = MARKDOWN_SECTIONS
    }
}
