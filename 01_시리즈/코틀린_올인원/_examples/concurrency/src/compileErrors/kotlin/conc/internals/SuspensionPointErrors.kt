// 컴파일되지 않아야 하는 예제. 노트: 28-02_중단_함수의_상태_머신 §8·§11
// (synchronized는 JVM 전용 표준 함수이므로 이 파일은 JVM 기준으로 검사한다)
package conc.internals.errors

import kotlin.coroutines.Continuation
import kotlin.coroutines.suspendCoroutine

class Pauser {
    private var saved: Continuation<Unit>? = null
    suspend fun pause(): Unit = suspendCoroutine { saved = it }
}

// region non-inline-lambda
suspend fun pauseInRunnable(pauser: Pauser) {
    val task = Runnable {
        pauser.pause() // ❌ 컴파일 오류(NON_LOCAL_SUSPENSION_POINT)
    }
    task.run()
}
// endregion

// region critical-section
private val lock = Any()

suspend fun pauseWhileLocked(pauser: Pauser) {
    synchronized(lock) {
        pauser.pause() // ❌ 컴파일 오류(SUSPENSION_POINT_INSIDE_CRITICAL_SECTION)
    }
}
// endregion
