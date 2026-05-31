package dev.picon.mobile.ondevice.kataribenano.ui.model

import dev.picon.mobile.ondevice.kataribenano.character.model.CharacterClass
import dev.picon.mobile.ondevice.kataribenano.character.model.CharacterLoadout
import dev.picon.mobile.ondevice.kataribenano.character.model.CharacterStat
import dev.picon.mobile.ondevice.kataribenano.character.model.CharacterStats
import dev.picon.mobile.ondevice.kataribenano.character.model.PlayerCharacter
import dev.picon.mobile.ondevice.kataribenano.dice.engine.DiceEngine
import dev.picon.mobile.ondevice.kataribenano.dice.model.AttributeRollResult

private const val MAX_NAME_LENGTH = 40

data class CharacterCreationUiState(
    val characterName: String = "",
    val selectedClass: CharacterClass? = null,
    val statRolls: Map<CharacterStat, AttributeRollResult> = emptyMap(),
    val createdCharacter: PlayerCharacter? = null,
    val validationMessage: String? = null,
) {
    val rolledStats: CharacterStats
        get() = CharacterStats.fromValues(
            values = statRolls.mapValues { (_, result) -> result.score },
        )

    val selectedLoadout: CharacterLoadout?
        get() = selectedClass?.let(CharacterLoadout::presetFor)

    val canCreateCharacter: Boolean
        get() = characterName.isNotBlank() &&
            selectedClass != null &&
            rolledStats.isComplete()

    fun withName(name: String): CharacterCreationUiState = copy(
        characterName = name.take(MAX_NAME_LENGTH),
        createdCharacter = null,
        validationMessage = null,
    )

    fun withSelectedClass(characterClass: CharacterClass): CharacterCreationUiState = copy(
        selectedClass = characterClass,
        createdCharacter = null,
        validationMessage = null,
    )

    fun rollStats(diceEngine: DiceEngine): CharacterCreationUiState {
        val rolls = CharacterStat.entries.associateWith { diceEngine.rollAttributeScore() }

        return copy(
            statRolls = rolls,
            createdCharacter = null,
            validationMessage = null,
        )
    }

    fun createCharacter(): CharacterCreationUiState {
        val characterClass = selectedClass
            ?: return copy(
                createdCharacter = null,
                validationMessage = "Select a class before sealing the dossier.",
            )

        if (characterName.isBlank()) {
            return copy(
                createdCharacter = null,
                validationMessage = "Enter a character name before sealing the dossier.",
            )
        }

        if (!rolledStats.isComplete()) {
            return copy(
                createdCharacter = null,
                validationMessage = "Roll all six attribute scores before sealing the dossier.",
            )
        }

        val character = PlayerCharacter.create(
            name = characterName,
            characterClass = characterClass,
            stats = rolledStats,
        )

        return copy(
            createdCharacter = character,
            validationMessage = "${character.name}, ${characterClass.displayName}, is ready for deployment.",
        )
    }

    companion object {
        /**
         * Restores character creation state from a persisted [PlayerCharacter].
         * The restored state has [createdCharacter] set so gameplay can continue immediately.
         * Dice roll breakdowns are not restored (they are display artifacts, not gameplay state).
         */
        fun fromSnapshot(character: PlayerCharacter): CharacterCreationUiState =
            CharacterCreationUiState(
                characterName = character.name,
                selectedClass = character.characterClass,
                createdCharacter = character,
            )
    }
}
