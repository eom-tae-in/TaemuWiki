package exercise.todo

import java.io.IOException
import java.util.UUID
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class StoredTodos(
    private val dao: TodoDao,
    private val server: TodoServer,
    private val newId: () -> String = { UUID.randomUUID().toString() },
) : Todos {
    private val syncing = Mutex()

    override val all: Flow<List<Todo>> = dao.all().map { rows -> rows.map { it.toTodo() } }

    override suspend fun add(title: String) = dao.add(TodoRow(newId(), title))

    override suspend fun toggle(id: String) = dao.toggle(id)

    override suspend fun sync(): Boolean = syncing.withLock {
        try {
            push()
            pull()
            true
        } catch (offline: IOException) {
            false
        }
    }

    private suspend fun push() = dao.unsent().forEach { row ->
        server.put(ServerTodo(row.id, row.title, row.done))
        dao.markSent(row.id, row.version)
    }

    private suspend fun pull() = server.all().forEach { dao.take(it.id, it.title, it.done) }
}

private fun TodoRow.toTodo() = Todo(id, title, done, waiting = version > sent)
