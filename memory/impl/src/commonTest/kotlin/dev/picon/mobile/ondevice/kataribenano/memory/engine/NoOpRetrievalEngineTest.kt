package dev.picon.mobile.ondevice.kataribenano.memory.engine

import dev.picon.mobile.ondevice.kataribenano.memory.model.MemoryQuery
import kotlin.coroutines.Continuation
import kotlin.coroutines.CoroutineContext
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.coroutines.startCoroutine
import kotlin.test.Test
import kotlin.test.assertTrue

class NoOpRetrievalEngineTest {

    @Test
    fun returnsEmptyListForTypicalQuery() {
        val result = runSuspend {
            NoOpRetrievalEngine().retrieve(MemoryQuery(text = "Who is the innkeeper?"))
        }
        assertTrue(result.isEmpty())
    }

    @Test
    fun returnsEmptyListForBlankQuery() {
        val result = runSuspend {
            NoOpRetrievalEngine().retrieve(MemoryQuery(text = ""))
        }
        assertTrue(result.isEmpty())
    }

    @Test
    fun returnsEmptyListForQueryWithTagsAndCategories() {
        val result = runSuspend {
            NoOpRetrievalEngine().retrieve(
                MemoryQuery(
                    text = "ancient ruins",
                    tags = listOf("ruins", "history"),
                    maxResults = 3,
                ),
            )
        }
        assertTrue(result.isEmpty())
    }

    private fun <T> runSuspend(block: suspend () -> T): T {
        var outcome: Result<T>? = null
        block.startCoroutine(
            object : Continuation<T> {
                override val context: CoroutineContext = EmptyCoroutineContext
                override fun resumeWith(result: Result<T>) { outcome = result }
            },
        )
        return checkNotNull(outcome).getOrThrow()
    }
}
