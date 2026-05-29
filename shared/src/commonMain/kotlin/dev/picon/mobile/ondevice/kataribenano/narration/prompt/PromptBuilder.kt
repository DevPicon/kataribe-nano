package dev.picon.mobile.ondevice.kataribenano.narration.prompt

import dev.picon.mobile.ondevice.kataribenano.narration.model.PromptBuildInput

interface PromptBuilder {
    val format: PromptFormat

    fun build(input: PromptBuildInput): String
}
