package conc.channels

import conc.logOf
import conc.timed
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SelectTest {
    @Test
    fun firstClauseWins() = runTest {
        assertEquals(
            listOf(
                "100 옴: 전화 민지", "100 응대: 전화 민지", "200 옴: 방문 준호", "250 옴: 전화 서연", "300 응대: 전화 서연",
                "350 옴: 방문 지우", "450 옴: 전화 하준", "500 응대: 전화 하준", "700 응대: 방문 준호", "900 응대: 방문 지우",
            ),
            timed { busyDay(it) },
        )
    }

    @Test
    fun firstAnswerOrTimeout() = runTest {
        assertEquals(
            listOf("0 물어봄: 서울", "0 물어봄: 부산", "120 답함: 부산", "120 고름: 부산 서버의 답"),
            timed { firstAnswer(200, 120, it) },
        )
        assertEquals(listOf("0 물어봄: 서울", "0 물어봄: 부산", "300 고름: 답 없음"), timed { firstAnswer(500, 400, it) })
    }

    @Test
    fun closedClauseIsAlwaysReady() = runTest {
        assertEquals(List(3) { "전화선이 닫힘" }, logOf { closedOne(it) })
        val phone = Channel<String>(3).apply { send("민지"); send("서연"); close() }
        val visit = Channel<String>(3).apply { send("준호"); close() }
        assertEquals(listOf("민지", "서연", "준호"), logOf { untilBothClose(phone, visit, it) })
    }

    @Test
    fun unbiasedIsFairer() = runTest {
        assertEquals(1000, countFirstLine(1000, unbiased = false))
        assertTrue(countFirstLine(1000, unbiased = true) in 350..650)
    }

    @Test
    fun sendWhereFree() = runTest {
        assertEquals(
            listOf("100 우리 주방 1", "200 옆 가게 2", "300 옆 가게 3", "400 우리 주방 4", "500 옆 가게 5"),
            timed { sendToFree(it) },
        )
    }
}
