package dev.picon.mobile.ondevice.kataribenano.character.model

data class CharacterLoadout(
    val weaponIds: List<String> = emptyList(),
    val spellIds: List<String> = emptyList(),
    val inventoryItemIds: List<String> = emptyList(),
)
