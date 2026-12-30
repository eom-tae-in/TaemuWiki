package conc.flow

import kotlinx.coroutines.CoroutineName
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalCoroutinesApi::class)
class FlowReviewTest {
    @Test
    fun quizzes() = runTest {
        assertEquals(listOf("만듦", "거름 1", "거름 2", "바꿈 2", "받음 20"), quizOrder())
        assertEquals(listOf(listOf(1, 2, 3), listOf(1, 3), listOf(3)), quizSlow())
        assertEquals(listOf("시작", "받음 1", "시작", "받음 1", "완료 끊김", "받음 -1"), quizFailure())
    }

    private fun TestScope.screenOf(api: BookApi, typing: suspend (SearchField) -> Unit): List<String> {
        val field = SearchField()
        val screen = mutableListOf<String>()
        val job = launch { searchStates(field.texts(), api, CoroutineName("검색")).collect { screen += "$currentTime $it" } }
        runCurrent()
        launch {
            typing(field)
            delay(1000)
            job.cancelAndJoin()
        }
        advanceUntilIdle()
        assertEquals(0, field.listenerCount)
        return screen
    }

    @Test
    fun typingIsSettledBeforeAsking() = runTest {
        val asked = mutableListOf<String>()
        val screen = screenOf({ query -> asked += query; delay(200); listOf("$query 책") }) { field ->
            field.type("코")
            delay(100)
            field.type("코틀린")
            delay(350)
            field.type("코틀린 ")
            delay(600)
            field.type("")
        }
        assertEquals(listOf("코틀린"), asked)
        assertEquals(
            listOf("400 Loading(query=코틀린)", "600 Found(query=코틀린, books=[코틀린 책])", "1350 Idle"),
            screen,
        )
    }

    @Test
    fun failureIsAValueAndSearchGoesOn() = runTest {
        val asked = mutableListOf<String>()
        val screen = screenOf({ query ->
            asked += query
            delay(200)
            if (query == "자바") throw NetworkException("끊김")
            listOf("$query 책")
        }) { field ->
            field.type("코")
            delay(400)
            field.type("자바")
            delay(1000)
            field.type("코틀린")
        }
        assertEquals(listOf("코", "자바", "자바", "코틀린"), asked)
        assertEquals(
            listOf(
                "300 Loading(query=코)", "500 Found(query=코, books=[코 책])", "700 Loading(query=자바)", "1100 Failed(query=자바)",
                "1700 Loading(query=코틀린)", "1900 Found(query=코틀린, books=[코틀린 책])",
            ),
            screen,
        )
    }

    @Test
    fun oldSearchIsCancelled() = runTest {
        val screen = screenOf({ query -> delay(500); listOf("$query 책") }) { field ->
            field.type("코")
            delay(400)
            field.type("코틀린")
        }
        assertEquals(
            listOf("300 Loading(query=코)", "700 Loading(query=코틀린)", "1200 Found(query=코틀린, books=[코틀린 책])"),
            screen,
        )
    }
}
