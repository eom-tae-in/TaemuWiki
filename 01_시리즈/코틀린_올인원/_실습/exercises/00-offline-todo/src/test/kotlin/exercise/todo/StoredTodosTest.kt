package exercise.todo

import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest

class StoredTodosTest {
    private val database = memoryDatabase()
    private val server = FakeServer()
    private var made = 0
    private val todos = StoredTodos(database.todos(), server, newId = { "id${++made}" })

    @AfterTest
    fun close() = database.close()

    @Test
    fun `2 - 서버를 부르지 않고 바로 보인다`() = runTest {
        server.online = false
        todos.add("우유 사기")
        todos.add("책 반납")

        assertEquals(
            listOf(
                Todo("id1", "우유 사기", done = false, waiting = true),
                Todo("id2", "책 반납", done = false, waiting = true),
            ),
            todos.all.first(),
        )
        assertEquals(0, server.puts)
    }

    @Test
    fun `2 - 끝낸 것은 끝낸 것으로 보인다`() = runTest {
        todos.add("우유 사기")
        todos.toggle("id1")

        assertTrue(todos.all.first().single().done)
    }

    @Test
    fun `3 - 맞추면 서버에 가고 기다림이 사라진다`() = runTest {
        todos.add("우유 사기")

        assertTrue(todos.sync())
        assertEquals(listOf(ServerTodo("id1", "우유 사기", done = false)), server.stored.values.toList())
        assertFalse(todos.all.first().single().waiting)

        todos.sync()
        assertEquals(1, server.puts, "이미 보낸 것은 또 보내지 않아요")
    }

    @Test
    fun `3 - 끊겼으면 false이고 다음에 보낸다`() = runTest {
        server.online = false
        todos.add("우유 사기")
        assertFalse(todos.sync())
        assertTrue(todos.all.first().single().waiting)

        server.online = true
        assertTrue(todos.sync())
        assertEquals(setOf("id1"), server.stored.keys)
    }

    @Test
    fun `3 - 다른 기기에서 넣은 것을 받는다`() = runTest {
        server.stored["x"] = ServerTodo("x", "빨래", done = true)
        todos.sync()

        assertEquals(listOf(Todo("x", "빨래", done = true, waiting = false)), todos.all.first())

        server.stored["x"] = ServerTodo("x", "이불 빨래", done = false)
        todos.sync()
        assertEquals(listOf(Todo("x", "이불 빨래", done = false, waiting = false)), todos.all.first())
    }

    @Test
    fun `3 - 보내는 동안 고친 것을 잃지 않는다`() = runTest {
        todos.add("우유 사기")
        server.beforeAnswer = {
            server.beforeAnswer = {}
            todos.toggle("id1")
        }
        todos.sync()

        assertEquals(Todo("id1", "우유 사기", done = true, waiting = true), todos.all.first().single())

        todos.sync()
        assertEquals(ServerTodo("id1", "우유 사기", done = true), server.stored["id1"])
        assertFalse(todos.all.first().single().waiting)
    }

    @Test
    fun `3 - 겹쳐 불러도 한 번에 하나씩 맞춘다`() = runTest {
        val sending = AtomicInteger()
        var most = 0
        repeat(3) { todos.add("할 일 $it") }
        server.beforeAnswer = {
            most = maxOf(most, sending.incrementAndGet())
            delay(100)
            sending.decrementAndGet()
        }

        List(3) { async { todos.sync() } }.awaitAll()

        assertEquals(1, most)
        assertEquals(3, server.puts)
    }
}
