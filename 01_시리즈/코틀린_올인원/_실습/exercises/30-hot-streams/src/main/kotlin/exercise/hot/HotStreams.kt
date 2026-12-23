// 실습: 핫 스트림 (노트 30-99_핫_스트림_복습, 안내 실습_30_핫_스트림)
package exercise.hot

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow

data class Todo(val title: String, val done: Boolean = false)

/**
 * 1. 할 일 목록을 상태로 들고 있는다. 밖에서는 읽기만 할 수 있다.
 *
 * 여러 스레드가 함께 불러도 할 일을 잃지 않는다. 없는 제목을 toggle하면 아무 일도 없고, 구독자에게도 알리지 않는다.
 */
class TodoList {
    val todos: StateFlow<List<Todo>> get() = TODO("1번 문제")

    fun add(title: String): Unit = TODO("1번 문제")

    fun toggle(title: String): Unit = TODO("1번 문제")
}

/** 2. 끝낸 일의 수를 "끝낸 수/전체 수"로 내보낸다. 글자가 달라지지 않으면 다시 내보내지 않는다 */
fun progress(todos: StateFlow<List<Todo>>): Flow<String> = TODO("2번 문제")

/**
 * 3. 소식을 구독자 모두에게 알린다. 같은 소식도 다시 알린다.
 *
 * 늦게 온 구독자는 마지막 소식 하나를 먼저 받는다. post는 기다리지 않는다. 느린 구독자는 밀린 것 중 가장 새것만 받는다.
 */
class NewsBoard {
    val news: SharedFlow<String> get() = TODO("3번 문제")

    fun post(text: String): Unit = TODO("3번 문제")
}

class PriceServerDown : Exception("가격 서버가 멈췄어요")

sealed interface Price {
    data object Loading : Price

    data class Known(val won: Int) : Price

    data object Unavailable : Price
}

/**
 * 4. 가격 연결 하나를 화면 여럿이 나눠 본다. 아직 모르면 Loading, PriceServerDown으로 끊기면 Unavailable이다.
 *
 * 첫 화면이 볼 때 연결하고, 마지막 화면이 떠나고 3초가 지나면 끊는다. 서버가 멈춰도 scope는 살아 있어야 한다.
 */
class PriceModel(prices: Flow<Int>, scope: CoroutineScope) {
    val price: StateFlow<Price> get() = TODO("4번 문제")
}

data class Toast(val id: Int, val text: String)

/**
 * 5. 화면에 띄울 알림을 상태로 들고 있는다. 번호는 1부터 하나씩 커진다. 화면이 없을 때 생긴 알림도 남아 있다.
 *
 * limit개가 넘게 쌓이면 오래된 것부터 버린다. shown(id)를 부르면 그 알림만 지운다.
 */
class ToastQueue(private val limit: Int) {
    val toasts: StateFlow<List<Toast>> get() = TODO("5번 문제")

    fun push(text: String): Unit = TODO("5번 문제")

    fun shown(id: Int): Unit = TODO("5번 문제")
}
