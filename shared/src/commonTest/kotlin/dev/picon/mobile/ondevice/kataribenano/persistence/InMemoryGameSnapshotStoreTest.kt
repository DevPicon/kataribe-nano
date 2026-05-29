package dev.picon.mobile.ondevice.kataribenano.persistence

import dev.picon.mobile.ondevice.kataribenano.character.model.CharacterClass
import dev.picon.mobile.ondevice.kataribenano.character.model.CharacterStats
import dev.picon.mobile.ondevice.kataribenano.character.model.PlayerCharacter
import dev.picon.mobile.ondevice.kataribenano.game.model.GameProgress
import dev.picon.mobile.ondevice.kataribenano.game.model.GameSnapshot
import kotlin.coroutines.Continuation
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.coroutines.startCoroutine
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class InMemoryGameSnapshotStoreTest {

    @Test
    fun savingThenLoadingReturnsTheSameSnapshot() {
        val store = InMemoryGameSnapshotStore()
        val snapshot = snapshot(
            sceneId = "vault-gate",
            recap = "Mira holds position at the sealed gate.",
        )

        runSuspend { store.save(snapshot) }

        assertEquals(snapshot, runSuspend { store.load() })
    }

    @Test
    fun loadReturnsNullWhenNoSnapshotExists() {
        val store = InMemoryGameSnapshotStore()

        assertNull(runSuspend { store.load() })
    }

    @Test
    fun hasSnapshotReflectsSavedAndClearedState() {
        val store = InMemoryGameSnapshotStore()

        assertFalse(runSuspend { store.hasSnapshot() })

        runSuspend { store.save(snapshot(sceneId = "bridge", recap = "Mira crossed the bridge.")) }

        assertTrue(runSuspend { store.hasSnapshot() })

        runSuspend { store.clear() }

        assertFalse(runSuspend { store.hasSnapshot() })
    }

    @Test
    fun clearRemovesTheSnapshot() {
        val store = InMemoryGameSnapshotStore(
            initialSnapshot = snapshot(
                sceneId = "camp",
                recap = "The party settled into camp for the night.",
            ),
        )

        runSuspend { store.clear() }

        assertNull(runSuspend { store.load() })
    }

    @Test
    fun savingANewSnapshotOverwritesThePreviousOne() {
        val store = InMemoryGameSnapshotStore(
            initialSnapshot = snapshot(
                sceneId = "gate",
                recap = "The gate is sealed.",
            ),
        )
        val replacement = snapshot(
            sceneId = "sanctum",
            recap = "The sanctum doors are open.",
        )

        runSuspend { store.save(replacement) }

        assertEquals(replacement, runSuspend { store.load() })
    }

    private fun snapshot(sceneId: String, recap: String): GameSnapshot = GameSnapshot(
        character = PlayerCharacter.create(
            id = "pc-001",
            name = "Mira",
            characterClass = CharacterClass.WIZARD,
            stats = CharacterStats(
                strength = 8,
                dexterity = 12,
                constitution = 13,
                intelligence = 16,
                wisdom = 14,
                charisma = 10,
            ),
        ),
        progress = GameProgress(
            currentSceneId = sceneId,
            recap = recap,
        ),
    )
}

private fun <T> runSuspend(block: suspend () -> T): T {
    var completed = false
    var outcome: Result<T>? = null

    block.startCoroutine(
        object : Continuation<T> {
            override val context = EmptyCoroutineContext

            override fun resumeWith(result: Result<T>) {
                completed = true
                outcome = result
            }
        }
    )

    check(completed) { "Suspend block completed without a result." }

    return requireNotNull(outcome).getOrThrow()
}
