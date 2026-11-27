package dev.picon.mobile.ondevice.kataribenano.memory.model

import kotlinx.serialization.Serializable

@Serializable
enum class MemoryCategory {
    WORLD_LORE,
    NPC,
    QUEST,
    CHARACTER,
    EVENT,
    GENERAL,
}
