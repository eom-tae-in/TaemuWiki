package exercise.todo

import java.util.UUID
import kotlinx.coroutines.flow.Flow

/** 2, 3단계. 화면에 보여 줄 것은 언제나 데이터베이스에서 나와요. */
class StoredTodos(
    private val dao: TodoDao,
    private val server: TodoServer,
    private val newId: () -> String = { UUID.randomUUID().toString() },
) : Todos {
    override val all: Flow<List<Todo>> get() = TODO("2단계: 줄을 Todo로 바꿔요")

    override suspend fun add(title: String): Unit = TODO("2단계: 서버는 부르지 않아요")

    override suspend fun toggle(id: String): Unit = TODO("2단계")

    override suspend fun sync(): Boolean = TODO("3단계: 보내기, 받기, 끊겼을 때")
}
