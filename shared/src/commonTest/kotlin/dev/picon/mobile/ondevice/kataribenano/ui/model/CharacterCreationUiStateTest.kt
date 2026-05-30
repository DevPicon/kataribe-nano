package dev.picon.mobile.ondevice.kataribenano.ui.model

import dev.picon.mobile.ondevice.kataribenano.character.model.CharacterClass
import dev.picon.mobile.ondevice.kataribenano.character.model.CharacterStat
import dev.picon.mobile.ondevice.kataribenano.dice.engine.DiceEngine
import dev.picon.mobile.ondevice.kataribenano.dice.model.AttributeRollResult
import dev.picon.mobile.ondevice.kataribenano.dice.model.D20CheckResult
import dev.picon.mobile.ondevice.kataribenano.dice.model.DiceCheck
import dev.picon.mobile.ondevice.kataribenano.dice.model.DiceRoll
import dev.picon.mobile.ondevice.kataribenano.dice.model.DiceRollResult
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class CharacterCreationUiStateTest {

    @Test
    fun selectingClassExposesMatchingPresetLoadout() {
        val state = CharacterCreationUiState()
            .withSelectedClass(CharacterClass.PALADIN)

        assertEquals(CharacterClass.PALADIN, state.selectedClass)
        assertEquals("Warhammer", state.selectedLoadout?.startingWeapon)
        assertTrue(state.validationMessage == null)
    }

    @Test
    fun rollingStatsFillsAllSixClassicAttributesFromDiceEngine() {
        val state = CharacterCreationUiState()
            .rollStats(
                FakeDiceEngine(
                    AttributeRollResult(rawRolls = listOf(6, 5, 4, 1), droppedValue = 1, keptValues = listOf(6, 5, 4), score = 15),
                    AttributeRollResult(rawRolls = listOf(6, 6, 2, 2), droppedValue = 2, keptValues = listOf(6, 6, 2), score = 14),
                    AttributeRollResult(rawRolls = listOf(5, 5, 4, 1), droppedValue = 1, keptValues = listOf(5, 5, 4), score = 14),
                    AttributeRollResult(rawRolls = listOf(4, 4, 4, 2), droppedValue = 2, keptValues = listOf(4, 4, 4), score = 12),
                    AttributeRollResult(rawRolls = listOf(6, 3, 3, 1), droppedValue = 1, keptValues = listOf(6, 3, 3), score = 12),
                    AttributeRollResult(rawRolls = listOf(5, 4, 3, 2), droppedValue = 2, keptValues = listOf(5, 4, 3), score = 12),
                ),
            )

        assertTrue(state.rolledStats.isComplete())
        assertEquals(15, state.rolledStats[CharacterStat.STRENGTH])
        assertEquals(14, state.rolledStats[CharacterStat.DEXTERITY])
        assertEquals(14, state.rolledStats[CharacterStat.CONSTITUTION])
        assertEquals(12, state.rolledStats[CharacterStat.INTELLIGENCE])
        assertEquals(12, state.rolledStats[CharacterStat.WISDOM])
        assertEquals(12, state.rolledStats[CharacterStat.CHARISMA])
        assertEquals(6, state.statRolls.size)
        assertEquals(listOf(6, 5, 4, 1), state.statRolls.getValue(CharacterStat.STRENGTH).rawRolls)
    }

    @Test
    fun createCharacterBuildsValidPlayerCharacterWhenInputsAreComplete() {
        val state = CharacterCreationUiState()
            .withName("Mira")
            .withSelectedClass(CharacterClass.WIZARD)
            .rollStats(
                FakeDiceEngine(
                    AttributeRollResult(rawRolls = listOf(6, 5, 4, 1), droppedValue = 1, keptValues = listOf(6, 5, 4), score = 15),
                    AttributeRollResult(rawRolls = listOf(6, 6, 2, 2), droppedValue = 2, keptValues = listOf(6, 6, 2), score = 14),
                    AttributeRollResult(rawRolls = listOf(5, 5, 4, 1), droppedValue = 1, keptValues = listOf(5, 5, 4), score = 14),
                    AttributeRollResult(rawRolls = listOf(4, 4, 4, 2), droppedValue = 2, keptValues = listOf(4, 4, 4), score = 12),
                    AttributeRollResult(rawRolls = listOf(6, 3, 3, 1), droppedValue = 1, keptValues = listOf(6, 3, 3), score = 12),
                    AttributeRollResult(rawRolls = listOf(5, 4, 3, 2), droppedValue = 2, keptValues = listOf(5, 4, 3), score = 12),
                ),
            )
            .createCharacter()

        val character = assertNotNull(state.createdCharacter)
        assertEquals("Mira", character.name)
        assertEquals(CharacterClass.WIZARD, character.characterClass)
        assertTrue(character.stats.isComplete())
        assertEquals("Quarterstaff", character.loadout.startingWeapon)
        assertEquals("Mira, Wizard, is ready for deployment.", state.validationMessage)
    }

    @Test
    fun characterNameIsTrimmedToMaxLength() {
        val longName = "A".repeat(45)
        val state = CharacterCreationUiState().withName(longName)
        assertEquals(40, state.characterName.length)
    }

    @Test
    fun characterNameExactlyAtMaxLengthIsAccepted() {
        val name = "A".repeat(40)
        val state = CharacterCreationUiState().withName(name)
        assertEquals(40, state.characterName.length)
        assertEquals(name, state.characterName)
    }

    @Test
    fun characterNameBelowMaxLengthIsAcceptedUnchanged() {
        val state = CharacterCreationUiState().withName("Mira")
        assertEquals("Mira", state.characterName)
    }

    @Test
    fun createCharacterWithoutRollsReturnsValidationMessage() {
        val state = CharacterCreationUiState()
            .withName("Kest")
            .withSelectedClass(CharacterClass.ROGUE)
            .createCharacter()

        assertNull(state.createdCharacter)
        assertEquals(
            "Roll all six attribute scores before sealing the dossier.",
            state.validationMessage,
        )
    }

    private class FakeDiceEngine(
        private vararg val attributeRolls: AttributeRollResult,
    ) : DiceEngine {
        private var index: Int = 0

        override fun roll(roll: DiceRoll): DiceRollResult {
            error("Not used in character creation state tests.")
        }

        override fun resolve(check: DiceCheck): D20CheckResult {
            error("Not used in character creation state tests.")
        }

        override fun rollD20(modifier: Int, difficultyClass: Int?): D20CheckResult {
            error("Not used in character creation state tests.")
        }

        override fun rollAttributeScore(): AttributeRollResult {
            val nextValue = attributeRolls.getOrNull(index)
                ?: error("No fake attribute roll available at index $index")

            index += 1
            return nextValue
        }
    }
}
