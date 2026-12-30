// 실습: 채널과 select (노트 31-99_채널과_select_복습, 안내 실습_31_채널과_select)
package exercise.channels

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.ReceiveChannel
import kotlin.time.Duration

/** 1. from부터 1까지 거꾸로 센 다음 닫히는 채널. 받는 쪽이 채널을 취소하면 세는 코루틴도 끝난다 */
fun CoroutineScope.countdown(from: Int): ReceiveChannel<Int> = TODO("1번 문제")

/**
 * 2. workers명이 items를 나눠 맡아 바꾼다. 손이 빈 사람이 다음 것을 가져가고, 결과의 차례는 items와 같다.
 *
 * 하나라도 실패하면 나머지를 멈추고 그 예외를 던진다.
 */
suspend fun <T, R> shareWork(items: List<T>, workers: Int, transform: suspend (T) -> R): List<R> = TODO("2번 문제")

/** 3. 여러 채널에서 오는 것을 온 차례대로 한 채널에 모은다. 모든 채널이 닫혀야 닫힌다 */
fun <T> CoroutineScope.gather(sources: List<ReceiveChannel<T>>): ReceiveChannel<T> = TODO("3번 문제")

/**
 * 4. first로 물어보고, patience 안에 답이 없으면 second에게도 물어본다. 둘 중 먼저 온 답을 돌려준다.
 *
 * first가 제때 답하면 second는 부르지 않는다. 답을 고른 다음 남은 일은 취소한다.
 */
suspend fun <T> askWithBackup(patience: Duration, first: suspend () -> T, second: suspend () -> T): T = TODO("4번 문제")

/**
 * 5. 가게의 주문대. 요리사 한 명이 온 차례대로 만들고, 단골의 주문이 있으면 먼저 만든다.
 *
 * order는 그 주문의 음식이 나오면 돌아온다. 줄마다 limit개까지 쌓이고, 가득 차면 order가 기다린다.
 * stop을 부르면 새 주문은 받지 않고(IllegalStateException), 받아 둔 주문은 모두 만든다.
 */
class OrderDesk(scope: CoroutineScope, limit: Int, private val cook: suspend (String) -> String) {
    suspend fun order(menu: String, isRegular: Boolean = false): String = TODO("5번 문제")

    fun stop(): Unit = TODO("5번 문제")
}
