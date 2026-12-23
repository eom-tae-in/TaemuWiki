package conc.why

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalCoroutinesApi::class)
class HopsTest {
    @Test
    fun localVariablesTravel() = runBlocking {
        assertEquals(listOf("주방에서 1", "홀에서 2"), carryAcrossThreads().map { it.replace(Regex(" @coroutine#\\d+"), "") })
    }

    @Test
    fun tenThousandWaitsOverlap() = runTest {
        assertEquals(10_000, waitTogether(10_000))
        assertEquals(100, currentTime)
    }
}
