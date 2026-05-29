package dev.picon.mobile.ondevice.kataribenano.ui.model

import dev.picon.mobile.ondevice.kataribenano.character.model.CharacterClass
import dev.picon.mobile.ondevice.kataribenano.character.model.CharacterStats

data class CharacterCreationUiState(
    val characterName: String = "",
    val selectedClass: CharacterClass? = null,
    val rolledStats: CharacterStats = CharacterStats(),
)
