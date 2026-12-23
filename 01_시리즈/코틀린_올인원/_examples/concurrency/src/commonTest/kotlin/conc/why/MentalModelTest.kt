package conc.why

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalCoroutinesApi::class)
class MentalModelTest {
    @Test
    fun aThousandWaitsOverlap() = runTest {
        assertEquals(1_000, waitTogether(1_000))
        assertEquals(100, currentTime)
    }

    @Test
    fun theLanguageStartsButDoesNotWait() {
        assertEquals(listOf("안녕, 다온", "아직 멈춰 있어요. 기다려 줄 사람이 없어요"), languageOnly())
    }

    @Test
    fun standardLibraryUsesSuspendToo() {
        assertEquals(listOf(0, 2, 4), evens().take(3).toList())
        assertEquals(100_000, depth(100_000))
    }
}
