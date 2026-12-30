package exercise.todo

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent

@OptIn(ExperimentalCoroutinesApi::class)
class TodoViewModelTest {
    private val todos = FakeTodos()

    private fun TestScope.watch(viewModel: TodoViewModel) =
        backgroundScope.launch { viewModel.uiState.collect {} }.also { runCurrent() }

    @Test
    fun `4 - 처음에는 불러오는 중이다`() = mainTest {
        val viewModel = TodoViewModel(todos)
        assertEquals(TodoUiState(loading = true), viewModel.uiState.value)

        watch(viewModel)
        assertEquals(TodoUiState(loading = false), viewModel.uiState.value)
    }

    @Test
    fun `4 - 만들어지자마자 한 번 맞춘다`() = mainTest {
        TodoViewModel(todos)
        runCurrent()
        assertEquals(1, todos.syncs)
    }

    @Test
    fun `4 - 빈 글은 넣지 않고 앞뒤 빈칸은 뗀다`() = mainTest {
        val viewModel = TodoViewModel(todos).also { watch(it) }
        viewModel.add("   ")
        viewModel.add(" 우유 사기 ")
        runCurrent()

        assertEquals(listOf("우유 사기"), viewModel.uiState.value.todos.map { it.title })
        assertEquals(2, todos.syncs)
    }

    @Test
    fun `4 - 끊기면 알리고 이어지면 지운다`() = mainTest {
        todos.online = false
        val viewModel = TodoViewModel(todos).also { watch(it) }
        viewModel.add("우유 사기")
        runCurrent()
        assertTrue(viewModel.uiState.value.offline)
        assertEquals(1, viewModel.uiState.value.waiting)

        todos.online = true
        viewModel.sync()
        runCurrent()
        assertFalse(viewModel.uiState.value.offline)
        assertEquals(0, viewModel.uiState.value.waiting)
    }

    @Test
    fun `4 - 화면이 떠나고 5초가 지나면 목록을 그만 본다`() = mainTest {
        val list = todos.all as MutableStateFlow
        val watching = watch(TodoViewModel(todos))
        assertEquals(1, list.subscriptionCount.value)

        watching.cancel()
        advanceTimeBy(4_900)
        assertEquals(1, list.subscriptionCount.value, "돌리는 동안에는 그대로예요")

        advanceTimeBy(200)
        runCurrent()
        assertEquals(0, list.subscriptionCount.value)
    }
}
