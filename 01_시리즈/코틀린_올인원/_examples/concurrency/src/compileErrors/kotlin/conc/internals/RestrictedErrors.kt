// 컴파일되지 않아야 하는 예제. 노트: 28-07_코루틴으로_본_sequence_빌더
package conc.internals.errors

import kotlin.coroutines.suspendCoroutine

// region restricted
suspend fun waitForever(): Unit = suspendCoroutine { }

val impatient = sequence {
    yield(1)
    waitForever() // ❌ 컴파일 오류(ILLEGAL_RESTRICTED_SUSPENDING_FUNCTION_CALL)
}
// endregion
