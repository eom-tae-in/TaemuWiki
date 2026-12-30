package exercise.hot

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class HotStreamsTest {
    private fun <T> TestScope.watch(flow: Flow<T>): List<T> =
        mutableListOf<T>().also { seen -> backgroundScope.launch { flow.toList(seen) } }.also { runCurrent() }

    private suspend fun onManyThreads(times: Int, block: (Int) -> Unit) =
        withContext(Dispatchers.Default) { coroutineScope { repeat(times) { launch { block(it) } } } }

    @Test
    fun `1 - 바꿀 때마다 새 목록을 알린다`() = runTest {
        val list = TodoList()
        val seen = watch(list.todos)
        list.add("우유")
        runCurrent()
        list.toggle("우유")
        runCurrent()
        assertEquals(listOf(emptyList(), listOf(Todo("우유")), listOf(Todo("우유", done = true))), seen)
    }

    @Test
    fun `1 - 없는 제목은 알리지 않는다`() = runTest {
        val list = TodoList()
        list.add("우유")
        val seen = watch(list.todos)
        list.toggle("빵")
        runCurrent()
        assertEquals(1, seen.size)
    }

    @Test
    fun `1 - 여러 스레드가 더해도 잃지 않는다`() = runTest {
        val list = TodoList()
        onManyThreads(2000) { list.add("일 $it") }
        assertEquals(2000, list.todos.value.toSet().size)
    }

    @Test
    fun `2 - 글자가 달라질 때만 내보낸다`() = runTest {
        val list = TodoList()
        val seen = watch(progress(list.todos))
        list.add("우유")
        runCurrent()
        list.add("빵")
        runCurrent()
        list.toggle("빵")
        runCurrent()
        list.toggle("빵")
        list.toggle("우유")
        runCurrent()
        assertEquals(listOf("0/0", "0/1", "0/2", "1/2"), seen)
    }

    @Test
    fun `3 - 같은 소식도 모두에게 알린다`() = runTest {
        val board = NewsBoard()
        val first = watch(board.news)
        val second = watch(board.news)
        repeat(2) { board.post("눈이 와요"); runCurrent() }
        assertEquals(listOf("눈이 와요", "눈이 와요"), first)
        assertEquals(first, second)
    }

    @Test
    fun `3 - 늦게 오면 마지막 소식 하나를 받는다`() = runTest {
        val board = NewsBoard()
        board.post("하나")
        board.post("둘")
        assertEquals(listOf("둘"), watch(board.news))
    }

    @Test
    fun `3 - 느린 구독자는 가장 새것만 받는다`() = runTest {
        val board = NewsBoard()
        val seen = mutableListOf<String>()
        backgroundScope.launch { board.news.collect { seen += it; delay(100) } }
        runCurrent()
        board.post("하나")
        runCurrent()
        board.post("둘")
        board.post("셋")
        delay(300)
        assertEquals(listOf("하나", "셋"), seen)
    }

    private class PriceServer(private val prices: List<Int>, private val breaks: Boolean = false) {
        var connected = 0
        var total = 0

        fun prices(): Flow<Int> = flow {
            connected++
            total++
            try {
                for (price in prices) { emit(price); delay(100) }
                if (breaks) throw PriceServerDown()
                delay(1_000_000)
            } finally {
                connected--
            }
        }
    }

    @Test
    fun `4 - 볼 때 연결하고 나눠 쓴다`() = runTest {
        val server = PriceServer(listOf(1000, 1200))
        val model = PriceModel(server.prices(), backgroundScope)
        runCurrent()
        assertEquals(0, server.total)
        assertEquals(Price.Loading, model.price.value)
        val first = watch(model.price)
        val second = watch(model.price)
        delay(150)
        assertEquals(1, server.total)
        assertEquals(Price.Known(1200), first.last())
        assertEquals(Price.Known(1200), second.last())
    }

    @Test
    fun `4 - 3초가 지나면 끊는다`() = runTest {
        val server = PriceServer(listOf(1000))
        val model = PriceModel(server.prices(), backgroundScope)
        val screen = launch { model.price.collect { } }
        delay(50)
        screen.cancelAndJoin()
        delay(2900)
        assertEquals(1, server.connected)
        delay(200)
        assertEquals(0, server.connected)
        assertEquals(Price.Known(1000), model.price.value)
    }

    @Test
    fun `4 - 서버가 멈춰도 scope는 산다`() = runTest {
        val model = PriceModel(PriceServer(listOf(1000), breaks = true).prices(), backgroundScope)
        assertEquals(1, watch(model.price).count { it is Price.Known })
        delay(200)
        assertEquals(Price.Unavailable, model.price.value)
        assertTrue(backgroundScope.isActive)
    }

    @Test
    fun `5 - 화면이 없을 때 생긴 알림도 남는다`() = runTest {
        val queue = ToastQueue(limit = 3)
        queue.push("저장했어요")
        queue.push("저장했어요")
        assertEquals(listOf(Toast(1, "저장했어요"), Toast(2, "저장했어요")), queue.toasts.value)
        queue.shown(1)
        assertEquals(listOf(Toast(2, "저장했어요")), queue.toasts.value)
    }

    @Test
    fun `5 - 넘치면 오래된 것부터 버리고 번호는 이어진다`() {
        val queue = ToastQueue(limit = 2)
        for (text in listOf("가", "나", "다")) queue.push(text)
        assertEquals(listOf(2, 3), queue.toasts.value.map { it.id })
        queue.shown(3)
        queue.push("라")
        assertEquals(listOf(2, 4), queue.toasts.value.map { it.id })
    }

    @Test
    fun `5 - 여러 스레드가 넣어도 번호가 겹치지 않는다`() = runTest {
        val queue = ToastQueue(limit = 5000)
        onManyThreads(2000) { queue.push("알림") }
        assertEquals((1..2000).toSet(), queue.toasts.value.map { it.id }.toSet())
    }
}
