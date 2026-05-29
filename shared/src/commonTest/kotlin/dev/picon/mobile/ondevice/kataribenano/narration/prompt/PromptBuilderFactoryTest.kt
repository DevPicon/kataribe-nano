package dev.picon.mobile.ondevice.kataribenano.narration.prompt

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

class PromptBuilderFactoryTest {

    @Test
    fun factoryUsesMarkdownSectionsByDefault() {
        val builder = PromptBuilderFactory().create()

        assertEquals(PromptFormat.MARKDOWN_SECTIONS, builder.format)
        assertIs<MarkdownPromptBuilder>(builder)
    }
}
