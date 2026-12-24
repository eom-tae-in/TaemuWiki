package exercise.todo

import kotlin.test.Test
import kotlin.test.assertEquals

// 내 테스트를 세 개 이상 더해요. 아래는 모양을 보여 주는 예예요.
class MyTodoTest {
    @Test
    fun waitingCountsOnlyUnsent() {
        val milk = Todo("a", "우유 사기", done = false, waiting = true)
        val book = Todo("b", "책 반납", done = false, waiting = false)
        assertEquals(1, TodoUiState(todos = listOf(milk, book)).waiting)
    }
}
