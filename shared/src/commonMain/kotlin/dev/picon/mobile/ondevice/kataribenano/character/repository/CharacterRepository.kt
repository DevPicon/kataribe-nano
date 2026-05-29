package dev.picon.mobile.ondevice.kataribenano.character.repository

import dev.picon.mobile.ondevice.kataribenano.character.model.PlayerCharacter

interface CharacterRepository {
    suspend fun getCurrentCharacter(): PlayerCharacter?

    suspend fun saveCharacter(character: PlayerCharacter)
}
