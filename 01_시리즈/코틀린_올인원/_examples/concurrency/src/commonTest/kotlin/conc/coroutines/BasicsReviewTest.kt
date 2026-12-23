package conc.coroutines

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

private object Office : LostAndFound {
    override suspend fun notice(): String {
        delay(300)
        return "오늘은 5시까지"
    }

    override suspend fun items(): List<String> {
        delay(100)
        return listOf("우산", "장갑", "공")
    }

    override suspend fun photo(item: String): String {
        delay(100)
        if (item == "장갑") throw PhotoMissing(item)
        return "$item.jpg"
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class BasicsReviewTest {
    private val expected = "오늘은 5시까지 | 우산(우산.jpg), 장갑(사진 없음), 공(공.jpg)"

    @Test
    fun quizAnswers() = runTest {
        assertEquals(listOf("다", "가", "라", "나", "마"), quizOrder())
        val before = currentTime
        assertEquals(3, quizTime())
        assertEquals(200L, currentTime - before)
        val log = mutableListOf<String>()
        assertEquals("실패: 끊김", quizFail(log))
        assertEquals(listOf("저장"), log)
    }

    @Test
    fun boardWaitsForTheLongestPath() = runTest {
        assertEquals(expected, loadBoard(Office))
        assertEquals(300L, currentTime)
    }

    @Test
    fun closedScreenStopsLoading() = runTest {
        val screen = BoardScreen(Office, StandardTestDispatcher(testScheduler))
        screen.open()
        advanceTimeBy(200)
        screen.close()
        advanceUntilIdle()
        assertEquals("불러오는 중", screen.text)

        val patient = BoardScreen(Office, StandardTestDispatcher(testScheduler))
        patient.open()
        advanceUntilIdle()
        assertEquals(expected, patient.text)
        patient.close()
    }
}
