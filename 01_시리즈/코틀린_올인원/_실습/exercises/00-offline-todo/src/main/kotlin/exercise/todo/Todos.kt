// 체크포인트: 오프라인 할 일 앱 (노트 00-09_안드로이드·Compose_경로, 안내 실습_00_오프라인_할_일_앱)
package exercise.todo

import kotlinx.coroutines.flow.Flow

/** 화면에 보여 줄 할 일. [waiting]은 서버에 아직 안 보낸 변경이 있다는 뜻이에요. */
data class Todo(val id: String, val title: String, val done: Boolean, val waiting: Boolean)

/** 서버와 주고받는 할 일 */
data class ServerTodo(val id: String, val title: String, val done: Boolean)

/** 서버. 연결이 끊기면 IOException을 던져요. */
interface TodoServer {
    /** 없으면 넣고 있으면 고쳐요. 같은 것을 두 번 보내도 결과가 같아요. */
    suspend fun put(todo: ServerTodo)

    suspend fun all(): List<ServerTodo>
}

/** ViewModel이 아는 것은 여기까지예요. */
interface Todos {
    /** 넣은 순서대로. 바뀔 때마다 새 목록이 나와요. */
    val all: Flow<List<Todo>>

    suspend fun add(title: String)
    suspend fun toggle(id: String)

    /** 안 보낸 것을 보내고, 서버의 것을 받아요. 연결이 끊겼으면 false */
    suspend fun sync(): Boolean
}
