package dev.picon.mobile.ondevice.kataribenano.persistence

import dev.picon.mobile.ondevice.kataribenano.game.model.GameSnapshot
import kotlinx.serialization.json.Json

enum class GameSnapshotLoadIssue {
    MISSING,
    CORRUPT,
    UNSUPPORTED_VERSION,
    IO_ERROR,
}

/**
 * Durable, versioned GameSnapshot store. The platform persistence boundary is
 * responsible for atomic replacement; decoding failures never replace a valid
 * file and are exposed through [lastLoadIssue].
 */
class FileBackedGameSnapshotStore(
    private val persistence: GameSnapshotPersistence = PlatformGameSnapshotPersistence(),
) : GameSnapshotStore {
    var lastLoadIssue: GameSnapshotLoadIssue? = null
        private set

    override suspend fun load(): GameSnapshot? {
        val raw =
            try {
                persistence.read()
            } catch (_: Exception) {
                lastLoadIssue = GameSnapshotLoadIssue.IO_ERROR
                return null
            }

        if (raw == null) {
            lastLoadIssue = GameSnapshotLoadIssue.MISSING
            return null
        }

        return try {
            val envelope = json.decodeFromString<PersistedGameSnapshot>(raw)
            if (envelope.schemaVersion != CURRENT_SCHEMA_VERSION) {
                lastLoadIssue = GameSnapshotLoadIssue.UNSUPPORTED_VERSION
                null
            } else {
                lastLoadIssue = null
                envelope.snapshot.toDomain()
            }
        } catch (_: Exception) {
            lastLoadIssue = GameSnapshotLoadIssue.CORRUPT
            null
        }
    }

    override suspend fun save(snapshot: GameSnapshot) {
        persistence.writeAtomic(
            json.encodeToString(
                PersistedGameSnapshot(
                    schemaVersion = CURRENT_SCHEMA_VERSION,
                    snapshot = snapshot.toPayload(),
                ),
            ),
        )
        lastLoadIssue = null
    }

    override suspend fun clear() {
        persistence.delete()
        lastLoadIssue = null
    }

    override suspend fun hasSnapshot(): Boolean = persistence.read() != null

    companion object {
        const val CURRENT_SCHEMA_VERSION: Int = 1
        private val json =
            Json {
                encodeDefaults = true
                ignoreUnknownKeys = true
            }
    }
}
