package exercise.todo

import androidx.room3.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain

/** 기억 속의 서버. online을 끄면 모든 요청이 끊겨요. */
class FakeServer(var online: Boolean = true) : TodoServer {
    val stored = linkedMapOf<String, ServerTodo>()
    var puts = 0
    var beforeAnswer: suspend () -> Unit = {}

    override suspend fun put(todo: ServerTodo) {
        if (!online) throw IOException("연결이 끊겼어요")
        puts++
        stored[todo.id] = todo
        beforeAnswer()
    }

    override suspend fun all(): List<ServerTodo> {
        if (!online) throw IOException("연결이 끊겼어요")
        return stored.values.toList()
    }
}

/** 데이터베이스도 서버도 없는 저장소. ViewModel만 시험할 때 써요. */
class FakeTodos(var online: Boolean = true) : Todos {
    override val all = MutableStateFlow(emptyList<Todo>())
    var syncs = 0

    override suspend fun add(title: String) = all.update { it + Todo(title, title, done = false, waiting = true) }

    override suspend fun toggle(id: String) = all.update { todos ->
        todos.map { if (it.id == id) it.copy(done = !it.done, waiting = true) else it }
    }

    override suspend fun sync(): Boolean {
        syncs++
        if (online) all.update { todos -> todos.map { it.copy(waiting = false) } }
        return online
    }
}

fun memoryDatabase(): TodoDatabase =
    Room.inMemoryDatabaseBuilder<TodoDatabase>().setDriver(BundledSQLiteDriver()).build()

/** Main 자리에 가상 시간으로 도는 디스패처를 앉혀요. */
@OptIn(ExperimentalCoroutinesApi::class)
fun mainTest(block: suspend TestScope.() -> Unit) {
    val main = StandardTestDispatcher()
    Dispatchers.setMain(main)
    try {
        runTest(main) { block() }
    } finally {
        Dispatchers.resetMain()
    }
}
