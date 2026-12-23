package conc.sharing

import conc.timed
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

class SharingReviewTest {
    @Test
    fun quizAnswers() = runTest {
        assertEquals(3, loadsInCache(StandardTestDispatcher(testScheduler)))
        assertEquals("끝나지 않아요", moveBothWays())
    }

    @Test
    fun eveningAtTheDesk() = runTest {
        var owners = emptyMap<String, String>()
        val log = timed { owners = evening(it) }
        assertEquals(
            listOf(
                "0 민지 결제 시작", "0 준호 A1: 실패", "0 서연 결제 시작", "50 지우 결제 시작", "100 서연 A2: 예매",
                "100 준호 결제 시작", "150 지우 A3: 실패", "200 준호 A1: 예매", "200 하준 결제 시작", "300 하준 A3: 예매",
            ),
            log,
        )
        assertEquals(mapOf("A1" to "준호", "A2" to "서연", "A3" to "하준"), owners)
    }
}
