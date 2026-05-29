package dev.picon.mobile.ondevice.kataribenano.narration.model

import dev.picon.mobile.ondevice.kataribenano.character.model.PlayerCharacter
import dev.picon.mobile.ondevice.kataribenano.memory.model.MemoryEntry
import dev.picon.mobile.ondevice.kataribenano.story.model.Scene

data class PromptContext(
    val scene: Scene? = null,
    val recap: String = "",
    val character: PlayerCharacter? = null,
    val retrievedLore: List<MemoryEntry> = emptyList(),
)
