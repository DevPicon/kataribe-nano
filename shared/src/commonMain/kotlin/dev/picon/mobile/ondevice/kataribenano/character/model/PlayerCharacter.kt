package dev.picon.mobile.ondevice.kataribenano.character.model

data class PlayerCharacter(
    val id: String = "",
    val name: String = "",
    val characterClass: CharacterClass? = null,
    val stats: CharacterStats = CharacterStats(),
    val loadout: CharacterLoadout = CharacterLoadout(),
    val inventory: List<InventoryItem> = emptyList(),
)
