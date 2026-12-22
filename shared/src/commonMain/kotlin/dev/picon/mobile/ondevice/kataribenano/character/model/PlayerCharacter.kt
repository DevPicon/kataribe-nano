package dev.picon.mobile.ondevice.kataribenano.character.model

data class PlayerCharacter(
    val id: String = "",
    val name: String = "",
    val characterClass: CharacterClass? = null,
    val stats: CharacterStats = CharacterStats(),
    val loadout: CharacterLoadout = CharacterLoadout(),
    val inventory: List<InventoryItem> = emptyList(),
) {
    /**
     * Everything the character holds now: starting weapon and kit, then items acquired in play.
     * Derived, so existing saves need no migration. [inventory] stays the persisted list of acquired items.
     */
    val carriedItems: List<InventoryItem>
        get() = (StartingItems.of(loadout) + inventory).distinctBy { it.id }

    init {
        if (!isPlaceholder()) {
            require(name.isNotBlank()) {
                "Character name must not be blank."
            }
            require(characterClass != null) {
                "Character class is required."
            }
            require(stats.isComplete()) {
                "Character stats must include all six core attributes."
            }
            require(loadout.characterClass == characterClass) {
                "Character loadout must match class ${characterClass.name}."
            }
        }
    }

    private fun isPlaceholder(): Boolean =
        id.isBlank() &&
            name.isBlank() &&
            characterClass == null &&
            stats.values.isEmpty() &&
            loadout == CharacterLoadout() &&
            inventory.isEmpty()

    companion object {
        fun create(
            id: String = "",
            name: String,
            characterClass: CharacterClass,
            stats: CharacterStats,
            inventory: List<InventoryItem> = emptyList(),
        ): PlayerCharacter =
            PlayerCharacter(
                id = id,
                name = name.trim(),
                characterClass = characterClass,
                stats = stats,
                loadout = CharacterLoadout.presetFor(characterClass),
                inventory = inventory,
            )
    }
}
