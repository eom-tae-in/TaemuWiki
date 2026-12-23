package conc.context

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalCoroutinesApi::class)
class ContextTest {
    @Test
    fun contextIsAMapOfElements() {
        assertEquals(listOf("이름: 주문", "Job: 있음", "디스패처: 없음"), contextParts())
        assertEquals(listOf("기본", "바꿈", null), lastOneWins())
    }

    @Test
    fun childrenInheritTheContext() = runTest {
        assertEquals(listOf("본문: 부모", "물려받은 자식: 부모", "바꿔 적은 자식: 따로 지은 이름", "바깥: null"), inheritance())
        assertEquals(listOf(false, true, true), jobIsNotInherited())
        assertEquals(listOf("[a1] 요청 받음", "[a1] 재고 확인", "[a1] 주문 저장"), handleRequest("a1"))
        assertEquals("[-] 밖", logLine("밖"))
    }

    @Test
    fun jobGoesThroughStates() = runTest {
        assertEquals(
            listOf("만든 직후: - - -", "시작한 뒤: 활성 - -", "본문은 끝, 자식은 남음: 활성 - -", "다 끝남: - 완료 -"),
            happyPath(),
        )
        assertEquals(listOf("취소를 부탁한 뒤: - - 취소", "정리까지 끝남: - 완료 취소"), cancelPath())
    }

    @Test
    fun completionTellsTheCause() = runTest {
        assertEquals(
            listOf("실패: IllegalStateException", "성공: 문제없음", "취소: JobCancellationException"),
            completionCauses(),
        )
        assertEquals(listOf("join: 끝났다는 것만 알아요 (- 완료 취소)", "await: 고장"), joinOrAwait())
        assertEquals(
            listOf("초인종", "처음 누름: true", "또 누름: false", "0 번 방: 하늘 손님이 왔어요", "1 번 방: 하늘 손님이 왔어요"),
            doorbell(),
        )
    }

    @Test
    fun cancellationGoesDown() = runTest {
        assertEquals(listOf("국: 간 맞춤", "저녁: - 완료 취소"), cancelDinner(mutableListOf()))
        assertEquals(250L, currentTime)
        assertEquals(listOf("밥: 다 됨", "국: - 완료 취소 / 저녁: - 완료 -"), cancelSoupOnly(mutableListOf()))
    }

    @Test
    fun handmadeJobs() = runTest {
        assertEquals(listOf("둘째 곡 끝"), nextSong())
        assertEquals(listOf(null, "끝남"), waitForHandmadeJob())
        assertEquals(listOf("나무 안의 코루틴", "coroutineScope 다음 줄", "나무 밖의 코루틴"), cutOffFromTree())
    }

    @Test
    fun dispatchers() = runTest {
        val counter = WordCounter(StandardTestDispatcher(testScheduler))
        assertEquals(mapOf("가" to 2, "나" to 1), counter.count("가 나  가"))
        assertEquals(listOf("0 들어옴", "1 들어옴", "0 나감", "1 나감"), notAMutex())
    }

    @Test
    fun reviewQuizzes() = runTest {
        assertEquals(listOf<String?>("가", "나", "가"), quizName())
        assertEquals(listOf("활성 - -", "- 완료 취소", "- 완료 -"), quizState())
    }

    @Test
    fun albumExporter() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        AlbumExporter(dispatcher, dispatcher, coroutineContext).use { exporter ->
            exporter.export(listOf("산", "강"))
            advanceTimeBy(151)
            assertEquals("작은 산.jpg, 작은 강.jpg", exporter.status)

            exporter.export(listOf("별"))
            advanceTimeBy(100)
            exporter.export(listOf("달"))
            advanceTimeBy(100)
            assertEquals("내보내는 중", exporter.status)
            advanceTimeBy(51)
            assertEquals("작은 달.jpg", exporter.status)

            exporter.export(listOf("눈"))
            runCurrent()
            exporter.stop()
            advanceTimeBy(1_000)
            assertEquals("멈춤", exporter.status)
        }
    }
}
