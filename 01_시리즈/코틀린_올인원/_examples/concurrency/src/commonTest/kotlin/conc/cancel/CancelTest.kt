package conc.cancel

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

@OptIn(ExperimentalCoroutinesApi::class)
class CancelTest {
    private suspend fun logOf(work: suspend (MutableList<String>) -> Unit) = mutableListOf<String>().also { work(it) }

    @Test
    fun cooperation() = runTest {
        val stopped = listOf("사진 1", "사진 2", "취소됨")
        assertEquals(stopped + listOf("사진 3", "사진 4", "다 정리함"), logOf { ignoring(it) })
        assertEquals(stopped, logOf { checking(it) })
        assertEquals(stopped, logOf { yielding(it) })
        assertEquals("가가가나나나", takeTurns(polite = false))
        assertEquals("가나가나가나", takeTurns(polite = true))
        val progress = mutableListOf<Int>()
        launch { countUntilStopped(progress) }.join()
        assertEquals(listOf(1_000), progress)
        assertEquals(emptyList(), cancelBeforeStart())
        assertEquals(listOf(0, 1, 2), mutableListOf<Int>().also { showClock(it) })
        val held = mutableListOf<String>()
        val holding = launch { holdOpen(held) }
        runCurrent()
        assertEquals(listOf("등록"), held)
        holding.cancelAndJoin()
        assertEquals(listOf("등록", "해제"), held)
    }

    @Test
    fun cancellationException() = runTest {
        assertEquals(
            listOf("1번째 실패: 화면을 떠났어요", "2번째 실패: 화면을 떠났어요", "3번째 실패: 화면을 떠났어요", "화면 고치기: null"),
            leaveDuring(::retrySwallowing),
        )
        assertEquals(emptyList(), leaveDuring(::retry))
        val log = mutableListOf<String>()
        var tries = 0
        assertEquals("내용", retry(log) { if (++tries < 3) throw ServerBusy() else "내용" })
        assertEquals(listOf("1번째 실패: 서버가 바빠요", "2번째 실패: 서버가 바빠요"), log)
        assertEquals("친구가 그만뒀어요", friendStops())
        assertEquals(listOf("일하는 중", "형제는 계속"), quietExit())
    }

    @Test
    fun timeouts() = runTest {
        assertEquals("비", weather { delay(100); "비" })
        assertEquals("어제 날씨: 맑음", weather { delay(5_000); "비" })
        assertEquals(2_100L, currentTime)
        assertFailsWith<TooSlow> { weatherOrFail { delay(5_000); "비" } }
        assertEquals("시간이 다 됐어요", strictWeather { delay(5_000); "비" })
        assertFailsWith<TimeoutCancellationException> { withTimeout(10) { delay(20) } }
        assertEquals("아무 일도 없던 것처럼 끝나요", timeoutNobodyNotices())
        assertEquals(null, withTimeoutOrNull(10) { withTimeoutOrNull(100) { delay(200); 1 } ?: 2 })
        assertEquals(2, withTimeoutOrNull(100) { withTimeoutOrNull(10) { delay(200); 1 } ?: 2 })
    }

    @Test
    fun cleanUp() = runTest {
        assertEquals(listOf("문 닫기 시작"), cancelAfter(10, ::forgetToClose))
        assertEquals(listOf("문 닫기 시작", "문 닫음"), cancelAfter(10, ::closeProperly))
        assertEquals(listOf("컵 꺼냄"), cancelAfter(10) { loseCup(it) { cancelMyself() } })
        assertEquals(listOf("컵 꺼냄", "컵 넣음"), cancelAfter(10) { keepCup(it) { cancelMyself() } })
        assertEquals(listOf("컵 꺼냄", "마심", "컵 넣음"), cancelAfter(10) { loseCup(it) { } })
        assertEquals(listOf("컵 꺼냄", "마심", "컵 넣음"), cancelAfter(10) { keepCup(it) { } })
    }

    @Test
    fun propagation() = runTest {
        assertEquals(listOf("화면 포기: 날씨 연결 안 됨"), logOf { openMorning(it, ::morningTogether) })
        assertEquals(100L, currentTime)
        assertEquals(listOf("처리기: 날씨 연결 안 됨", "뉴스: 보여 줌", "화면 완성"), logOf { openMorning(it, ::morningApart) })
        assertEquals(listOf("launch는 바로 돌아옴", "바깥 catch"), tryAroundLaunch())
        assertEquals("await 없이도 실패: 지도 연결 안 됨", asyncWithoutAwait())
        val log = mutableListOf<String>()
        assertFailsWith<Offline> { coroutineScope { awaitInsideTry(log) } }
        assertEquals(listOf("잡았다"), log)
    }

    @Test
    fun supervision() = runTest {
        assertEquals(
            listOf("날씨 카드", "(뉴스 연결 안 됨)", "일정 카드"),
            loadCards(listOf("날씨", "뉴스", "일정")) { if (it == "뉴스") throw Offline(it) else "$it 카드" },
        )
        assertEquals(listOf("처리기: 손자 연결 안 됨", "자식의 형제"), onlyDirectChildren())
        assertEquals(listOf("처리기: 첫째 연결 안 됨"), supervisorInWrongPlace())
        assertEquals(listOf("알림: 경제 연결 안 됨", "문화 새로고침"), useNewsScreen())
    }

    @Test
    fun handlers() = runTest {
        assertEquals(
            mapOf(
                "스코프에서 바로 launch" to listOf("고장"),
                "launch 안의 launch" to listOf("고장"),
                "async" to emptyList(),
                "취소 예외" to emptyList(),
            ),
            handlerCases(),
        )
        assertEquals(listOf("자식의 처리기 []", "뿌리의 처리기 [고장]"), handlerOnChild())
        assertEquals(listOf("고장", "형제 정리 끝", "처리기: 고장"), handlerRunsLast())
        assertEquals(listOf(true, true), plainJobDies())
    }

    @Test
    fun runCatchingSwallows() = runTest {
        assertEquals(listOf("화면 고치기: 기본값"), swallowedByRunCatching())
        assertEquals(emptyList(), passedOn())
        assertEquals("서버가 바빠요", catchingFailures { throw ServerBusy() }.exceptionOrNull()?.message)
        assertFailsWith<CancellationException> { catchingFailures { throw CancellationException("그만") } }
    }

    @Test
    fun reviewQuizzes() = runTest {
        assertEquals(listOf("가", "다", "라"), quizCancel())
        assertEquals(listOf("가격 없음", "사진", "끝"), quizSupervisor())
        assertEquals("나", quizTimeout())
    }

    private class FakeStorage(private val log: MutableList<String>) : Storage {
        private var losses = 0

        override suspend fun fetch(name: String): Int {
            delay(300)
            when (name) {
                "느림" -> delay(5_000)
                "끊김" -> if (losses++ == 0) throw ConnectionLost()
                "고장" -> error("디스크 오류")
            }
            return name.length
        }

        override suspend fun removeTemporary(name: String) {
            delay(10)
            log += "$name 임시 파일 지움"
        }
    }

    @Test
    fun downloads() = runTest {
        val reports = mutableListOf<String>()
        val removed = mutableListOf<String>()
        DownloadCenter(FakeStorage(removed), coroutineContext, reports::add).use { center ->
            center.start(listOf("산", "느림", "끊김")).join()
            assertEquals(listOf("산 1MB", "느림 실패: 너무 오래 걸려요", "끊김 2MB"), reports)
            assertEquals(1_010L, currentTime)
            assertEquals(4, removed.size)

            reports.clear()
            center.start(listOf("고장", "산")).join()
            assertEquals(listOf("놓친 예외: 디스크 오류"), reports)

            reports.clear()
            removed.clear()
            val job = center.start(listOf("산", "강"))
            delay(100)
            center.close()
            job.join()
            assertEquals(emptyList(), reports)
            assertEquals(listOf("산 임시 파일 지움", "강 임시 파일 지움"), removed)
        }
    }
}
