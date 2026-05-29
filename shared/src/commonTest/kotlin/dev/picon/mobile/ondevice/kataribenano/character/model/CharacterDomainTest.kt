package dev.picon.mobile.ondevice.kataribenano.character.model

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class CharacterDomainTest {

    @Test
    fun allRequiredClassesExist() {
        val expectedClasses = setOf(
            CharacterClass.BARBARIAN,
            CharacterClass.BARD,
            CharacterClass.CLERIC,
            CharacterClass.DRUID,
            CharacterClass.FIGHTER,
            CharacterClass.MONK,
            CharacterClass.PALADIN,
            CharacterClass.RANGER,
            CharacterClass.ROGUE,
            CharacterClass.SORCERER,
            CharacterClass.WARLOCK,
            CharacterClass.WIZARD,
            CharacterClass.PSION,
        )

        assertEquals(expectedClasses, CharacterClass.entries.toSet())
    }

    @Test
    fun allRequiredStatsExist() {
        val expectedStats = setOf(
            CharacterStat.STRENGTH,
            CharacterStat.DEXTERITY,
            CharacterStat.CONSTITUTION,
            CharacterStat.INTELLIGENCE,
            CharacterStat.WISDOM,
            CharacterStat.CHARISMA,
        )

        assertEquals(expectedStats, CharacterStat.entries.toSet())
    }

    @Test
    fun eachClassHasAPresetLoadout() {
        val presets = CharacterLoadout.allPresets()

        assertEquals(CharacterClass.entries.toSet(), presets.keys)
        CharacterClass.entries.forEach { characterClass ->
            val loadout = CharacterLoadout.presetFor(characterClass)

            assertEquals(characterClass, loadout.characterClass)
            assertTrue(loadout.fantasyDescription.isNotBlank())
            assertTrue(loadout.startingWeapon.isNotBlank())
            assertTrue(loadout.startingAbilities.isNotEmpty())
        }
    }

    @Test
    fun validCharacterCanBeCreated() {
        val character = PlayerCharacter.create(
            name = "Mira",
            characterClass = CharacterClass.WIZARD,
            stats = completeStats(),
        )

        assertEquals("Mira", character.name)
        assertEquals(CharacterClass.WIZARD, character.characterClass)
        assertTrue(character.stats.isComplete())
        assertEquals(CharacterLoadout.presetFor(CharacterClass.WIZARD), character.loadout)
    }

    @Test
    fun blankNameIsRejected() {
        val error = assertFailsWith<IllegalArgumentException> {
            PlayerCharacter.create(
                name = "   ",
                characterClass = CharacterClass.FIGHTER,
                stats = completeStats(),
            )
        }

        assertEquals("Character name must not be blank.", error.message)
    }

    @Test
    fun incompleteStatsAreRejected() {
        val error = assertFailsWith<IllegalArgumentException> {
            PlayerCharacter.create(
                name = "Kest",
                characterClass = CharacterClass.ROGUE,
                stats = CharacterStats(
                    strength = 10,
                    dexterity = 16,
                    constitution = 12,
                    intelligence = 13,
                    wisdom = 11,
                ),
            )
        }

        assertEquals("Character stats must include all six core attributes.", error.message)
    }

    @Test
    fun characterReceivesMatchingClassLoadout() {
        val character = PlayerCharacter.create(
            name = "Thorn",
            characterClass = CharacterClass.RANGER,
            stats = completeStats(),
        )

        assertEquals(CharacterClass.RANGER, character.loadout.characterClass)
        assertEquals("Longbow", character.loadout.startingWeapon)
    }

    private fun completeStats(): CharacterStats = CharacterStats(
        strength = 15,
        dexterity = 14,
        constitution = 13,
        intelligence = 12,
        wisdom = 10,
        charisma = 8,
    )
}
