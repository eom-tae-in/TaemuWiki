@file:OptIn(DelicateCoroutinesApi::class)

package kiosk

import kotlin.js.Promise
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.DelicateCoroutinesApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.await
import kotlinx.coroutines.delay
import kotlinx.coroutines.promise
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume

// region source
/** 자바스크립트 쪽 함수라고 하자. 결과 대신 약속을 준다 */
fun askStock(name: String): Promise<Int> = Promise { arrive, fail ->
    setTimeout({
        if (name == "라떼") arrive(3)
        else fail(IllegalStateException("없는 메뉴: $name"))
    }, 20)
}
// endregion

// region await
suspend fun stockText(name: String): String = try {
    "$name ${askStock(name).await()}개 남음"
} catch (e: IllegalStateException) {
    "$name 확인 실패"
}
// endregion

// region promise
/** 코루틴을 모르는 자바스크립트에게 건넬 때 */
fun CoroutineScope.stockPromise(name: String): Promise<String> =
    promise { stockText(name) }
// endregion

// region gap
class Shelf(var cakes: Int) {
    suspend fun sellCarelessly(): Boolean {
        if (cakes == 0) return false
        delay(10)          // 결제를 기다리는 사이 다른 손님이 들어온다
        cakes -= 1
        return true
    }

    suspend fun sell(): Boolean {
        if (cakes == 0) return false
        cakes -= 1         // 확인과 빼기 사이에 멈추는 곳이 없다
        delay(10)
        return true
    }
}
// endregion

// region slices
suspend fun sumInSlices(numbers: IntArray, sliceSize: Int = 10_000): Int {
    var sum = 0
    for ((index, number) in numbers.withIndex()) {
        if (index % sliceSize == 0) delay(1)
        sum += number
    }
    return sum
}
// endregion

// region pause
/** 10ms씩 열 번 일하며 사이마다 쉰다. 10ms 타이머가 불린 때를 답한다 */
suspend fun waitedWith(
    pause: suspend () -> Unit,
): Double = withContext(Dispatchers.Default) {
    val asked = performance.now()
    val rang = CompletableDeferred<Double>()
    setTimeout({ rang.complete(performance.now() - asked) }, 10)
    repeat(10) { busyFor(10); pause() }
    rang.await()
}
// endregion

// region cancel
external fun clearTimeout(timer: dynamic)

/** 취소되면 타이머도 치우는 기다림 */
suspend fun bell(milliseconds: Int, onCleared: () -> Unit): String =
    suspendCancellableCoroutine { waiting ->
        val timer = setTimeout({ waiting.resume("딩동") }, milliseconds)
        waiting.invokeOnCancellation {
            clearTimeout(timer)
            onCleared()
        }
    }
// endregion
