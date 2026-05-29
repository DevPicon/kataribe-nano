package dev.picon.mobile.ondevice.kataribenano.persistence

import dev.picon.mobile.ondevice.kataribenano.game.model.GameSnapshot

class InMemoryGameSnapshotStore(
    initialSnapshot: GameSnapshot? = null,
) : GameSnapshotStore {

    private var snapshot: GameSnapshot? = initialSnapshot

    override suspend fun load(): GameSnapshot? = snapshot

    override suspend fun save(snapshot: GameSnapshot) {
        this.snapshot = snapshot
    }

    override suspend fun clear() {
        snapshot = null
    }

    override suspend fun hasSnapshot(): Boolean = snapshot != null
}
