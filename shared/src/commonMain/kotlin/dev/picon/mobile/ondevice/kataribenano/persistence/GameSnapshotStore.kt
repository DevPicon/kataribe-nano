package dev.picon.mobile.ondevice.kataribenano.persistence

import dev.picon.mobile.ondevice.kataribenano.game.model.GameSnapshot

interface GameSnapshotStore {
    suspend fun load(): GameSnapshot?

    suspend fun save(snapshot: GameSnapshot)

    suspend fun clear()

    suspend fun hasSnapshot(): Boolean
}
