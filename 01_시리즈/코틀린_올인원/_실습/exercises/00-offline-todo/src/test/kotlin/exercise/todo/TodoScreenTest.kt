package exercise.todo

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import exercise.todo.paper.PaperScreen
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest

@OptIn(ExperimentalCoroutinesApi::class)
class TodoScreenTest {
    private val milk = Todo("a", "우유 사기", done = false, waiting = false)
    private val book = Todo("b", "책 반납", done = true, waiting = true)
    private val calls = mutableListOf<String>()
    private var ui by mutableStateOf(TodoUiState())

    private fun screenTest(block: PaperScreen.() -> Unit) = runTest {
        val paper = paper()
        paper.show {
            TodoScreen(ui, onAdd = { calls += "넣기 $it" }, onToggle = { calls += "뒤집기 $it" }, onSync = { calls += "맞추기" })
        }
        paper.block()
        paper.close()
    }

    private fun TestScope.paper() = PaperScreen(this) { runCurrent() }

    @Test
    fun `5 - 불러오는 중, 비었을 때, 있을 때`() = screenTest {
        assertEquals("(  )\n[추가]\n불러오는 중", text())

        ui = TodoUiState(loading = false)
        frame()
        assertEquals("(  )\n[추가]\n할 일이 없어요", text())

        ui = TodoUiState(loading = false, todos = listOf(milk, book))
        frame()
        assertEquals("(  )\n[추가]\n[○ 우유 사기]\n[✓ 책 반납 …]", text())
    }

    @Test
    fun `5 - 적은 글을 넘기고 칸을 비운다`() = screenTest {
        type("우유 사기")
        assertEquals("( 우유 사기 )", text().lines().first())

        click("추가")
        assertEquals(listOf("넣기 우유 사기"), calls)
        assertEquals("(  )", text().lines().first())
    }

    @Test
    fun `5 - 누르면 번호를 넘긴다`() = screenTest {
        ui = TodoUiState(loading = false, todos = listOf(milk, book))
        frame()
        click("✓ 책 반납 …")
        assertEquals(listOf("뒤집기 b"), calls)
    }

    @Test
    fun `5 - 끊겼을 때만 까닭과 버튼이 보인다`() = screenTest {
        ui = TodoUiState(loading = false, todos = listOf(milk, book), offline = true)
        frame()
        assertEquals(listOf("연결이 끊겼어요. 안 보낸 것 1개", "[다시 맞추기]"), text().lines().takeLast(2))

        click("다시 맞추기")
        assertEquals(listOf("맞추기"), calls)
    }
}
