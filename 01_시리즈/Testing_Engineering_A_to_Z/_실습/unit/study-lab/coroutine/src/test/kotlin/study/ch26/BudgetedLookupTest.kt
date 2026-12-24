package study.ch26

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import kotlin.time.Duration.Companion.seconds

@OptIn(ExperimentalCoroutinesApi::class)
class BudgetedLookupTest {
    // #region test
    @Test fun `1초가 지나면 묻기를 그만둔다`() = runTest {
        val askedAt = mutableListOf<Long>()

        val told = askWithin(1.seconds) {
            askedAt += currentTime          // 가상 시계의 지금
            delay(300)                      // 300ms 동안 답이 없어요
            null
        }

        assertNull(told)
        assertEquals(listOf(0L, 400L, 900L), askedAt)
        assertEquals(1_000, currentTime)
    }
    // #endregion
}
