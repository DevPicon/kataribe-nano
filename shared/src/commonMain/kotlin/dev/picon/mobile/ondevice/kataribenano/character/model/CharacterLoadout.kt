package dev.picon.mobile.ondevice.kataribenano.character.model

data class CharacterLoadout(
    val characterClass: CharacterClass? = null,
    val fantasyDescription: String = "",
    val startingWeapon: String = "",
    val startingAbilities: List<String> = emptyList(),
    val inventoryItemIds: List<String> = emptyList(),
) {
    companion object {
        private val presetLoadouts: Map<CharacterClass, CharacterLoadout> = mapOf(
            CharacterClass.BARBARIAN to CharacterLoadout(
                characterClass = CharacterClass.BARBARIAN,
                fantasyDescription = "A relentless frontline warrior who solves danger with force and grit.",
                startingWeapon = "Greataxe",
                startingAbilities = listOf("Rage", "Intimidating Presence"),
                inventoryItemIds = listOf("traveler-rations", "fur-cloak"),
            ),
            CharacterClass.BARD to CharacterLoadout(
                characterClass = CharacterClass.BARD,
                fantasyDescription = "A charming performer whose words and songs reshape the mood of the scene.",
                startingWeapon = "Rapier",
                startingAbilities = listOf("Inspiring Song", "Minor Illusion"),
                inventoryItemIds = listOf("lute", "travel-journal"),
            ),
            CharacterClass.CLERIC to CharacterLoadout(
                characterClass = CharacterClass.CLERIC,
                fantasyDescription = "A devoted miracle-worker who protects allies and banishes darkness.",
                startingWeapon = "Mace",
                startingAbilities = listOf("Sacred Flame", "Healing Prayer"),
                inventoryItemIds = listOf("holy-symbol", "bandages"),
            ),
            CharacterClass.DRUID to CharacterLoadout(
                characterClass = CharacterClass.DRUID,
                fantasyDescription = "A warden of the wilds who calls on nature for guidance and power.",
                startingWeapon = "Oak Staff",
                startingAbilities = listOf("Entangling Vines", "Wildshape Glimpse"),
                inventoryItemIds = listOf("herb-pouch", "bone-charm"),
            ),
            CharacterClass.FIGHTER to CharacterLoadout(
                characterClass = CharacterClass.FIGHTER,
                fantasyDescription = "A disciplined combatant built to hold the line and exploit openings.",
                startingWeapon = "Longsword",
                startingAbilities = listOf("Second Wind", "Shield Drill"),
                inventoryItemIds = listOf("whetstone", "camp-kit"),
            ),
            CharacterClass.MONK to CharacterLoadout(
                characterClass = CharacterClass.MONK,
                fantasyDescription = "A focused martial artist who fights with speed, balance, and inner force.",
                startingWeapon = "Bo Staff",
                startingAbilities = listOf("Flurry Strike", "Centered Breath"),
                inventoryItemIds = listOf("prayer-beads", "tea-set"),
            ),
            CharacterClass.PALADIN to CharacterLoadout(
                characterClass = CharacterClass.PALADIN,
                fantasyDescription = "A sworn champion whose conviction turns defense into holy offense.",
                startingWeapon = "Warhammer",
                startingAbilities = listOf("Lay on Hands", "Radiant Smite"),
                inventoryItemIds = listOf("oath-scroll", "sun-medallion"),
            ),
            CharacterClass.RANGER to CharacterLoadout(
                characterClass = CharacterClass.RANGER,
                fantasyDescription = "A patient hunter who tracks threats and strikes from the right angle.",
                startingWeapon = "Longbow",
                startingAbilities = listOf("Hunter's Mark", "Trail Sense"),
                inventoryItemIds = listOf("snare-kit", "field-map"),
            ),
            CharacterClass.ROGUE to CharacterLoadout(
                characterClass = CharacterClass.ROGUE,
                fantasyDescription = "A cunning infiltrator who survives through precision, stealth, and nerve.",
                startingWeapon = "Daggers",
                startingAbilities = listOf("Sneak Attack", "Lockpicking"),
                inventoryItemIds = listOf("thieves-tools", "hooded-cloak"),
            ),
            CharacterClass.SORCERER to CharacterLoadout(
                characterClass = CharacterClass.SORCERER,
                fantasyDescription = "A natural conduit of unstable power who bends magic by instinct.",
                startingWeapon = "Arcane Focus Wand",
                startingAbilities = listOf("Arcane Bolt", "Chaos Spark"),
                inventoryItemIds = listOf("focus-crystal", "ember-vial"),
            ),
            CharacterClass.WARLOCK to CharacterLoadout(
                characterClass = CharacterClass.WARLOCK,
                fantasyDescription = "A pact-bound caster who trades certainty for strange and potent gifts.",
                startingWeapon = "Hex Knife",
                startingAbilities = listOf("Eldritch Blast", "Patron Whisper"),
                inventoryItemIds = listOf("pact-token", "black-candle"),
            ),
            CharacterClass.WIZARD to CharacterLoadout(
                characterClass = CharacterClass.WIZARD,
                fantasyDescription = "A learned spellcaster who approaches danger through study and preparation.",
                startingWeapon = "Quarterstaff",
                startingAbilities = listOf("Magic Missile", "Shield"),
                inventoryItemIds = listOf("spellbook", "ink-kit"),
            ),
            CharacterClass.PSION to CharacterLoadout(
                characterClass = CharacterClass.PSION,
                fantasyDescription = "A disciplined mind adept who reshapes reality through focused thought.",
                startingWeapon = "Mindblade",
                startingAbilities = listOf("Telekinetic Push", "Thought Shield"),
                inventoryItemIds = listOf("focus-diadem", "memory-stone"),
            ),
        )

        fun presetFor(characterClass: CharacterClass): CharacterLoadout =
            requireNotNull(presetLoadouts[characterClass]) {
                "No preset loadout exists for class ${characterClass.name}."
            }

        fun allPresets(): Map<CharacterClass, CharacterLoadout> = presetLoadouts.toMap()
    }
}
