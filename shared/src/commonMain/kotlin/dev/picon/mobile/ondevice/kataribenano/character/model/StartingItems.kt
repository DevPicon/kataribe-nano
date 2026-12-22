package dev.picon.mobile.ondevice.kataribenano.character.model

/** Display names for the ids and weapons that class loadouts reference. */
internal object StartingItems {
    private val kitNames =
        mapOf(
            "traveler-rations" to "Traveler rations",
            "fur-cloak" to "Fur cloak",
            "lute" to "Lute",
            "travel-journal" to "Travel journal",
            "holy-symbol" to "Holy symbol",
            "bandages" to "Bandages",
            "herb-pouch" to "Herb pouch",
            "bone-charm" to "Bone charm",
            "whetstone" to "Whetstone",
            "camp-kit" to "Camp kit",
            "prayer-beads" to "Prayer beads",
            "tea-set" to "Tea set",
            "oath-scroll" to "Oath scroll",
            "sun-medallion" to "Sun medallion",
            "snare-kit" to "Snare kit",
            "field-map" to "Field map",
            "thieves-tools" to "Thieves' tools",
            "hooded-cloak" to "Hooded cloak",
            "focus-crystal" to "Focus crystal",
            "ember-vial" to "Ember vial",
            "pact-token" to "Pact token",
            "black-candle" to "Black candle",
            "spellbook" to "Spellbook",
            "ink-kit" to "Ink kit",
            "focus-diadem" to "Focus diadem",
            "memory-stone" to "Memory stone",
        )

    /** An id saved by another version keeps a readable name instead of disappearing. */
    fun kitItem(id: String): InventoryItem =
        InventoryItem(id, kitNames[id] ?: id.replace('-', ' ').replaceFirstChar { it.uppercase() })

    fun of(loadout: CharacterLoadout): List<InventoryItem> {
        val weapon = loadout.startingWeapon.trim()
        val weapons =
            if (weapon.isEmpty()) {
                emptyList()
            } else {
                listOf(InventoryItem("weapon-" + weapon.lowercase().replace(' ', '-'), weapon))
            }
        return weapons + loadout.inventoryItemIds.map(::kitItem)
    }

    val all: List<InventoryItem> by lazy {
        CharacterLoadout
            .allPresets()
            .values
            .flatMap(::of)
            .distinctBy { it.id }
    }
}
