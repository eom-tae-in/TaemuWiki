// 노트: [[28-02_중단_함수의_상태_머신]] (01_시리즈/코틀린_올인원/28_코루틴_내부_동작/)
// 표준 라이브러리(kotlin.coroutines)만 사용한다. kotlinx.coroutines 없이 "중단과 재개"만 손으로 다뤄 본다.
// 시각화(V17)의 실행 기록은 conc.trace(jvmMain)가 이 파일을 그대로 실행해 만든다.
package conc.internals

import kotlin.coroutines.Continuation
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.coroutines.resume
import kotlin.coroutines.startCoroutine
import kotlin.coroutines.suspendCoroutine

// region pauser
/** 코루틴을 멈추고, 나중에 이어서 실행할 수 있도록 continuation을 보관한다. */
class Pauser {
    private var saved: Continuation<Unit>? = null

    suspend fun pause(): Unit = suspendCoroutine { continuation ->
        saved = continuation          // "멈춘 지점부터 이어서 실행하는 방법"을 보관
    }

    fun resumeOnce(): Boolean {
        val continuation = saved ?: return false
        saved = null
        continuation.resume(Unit)     // 멈췄던 지점부터 다시 실행
        return true
    }
}
// endregion

// region make-tea
suspend fun makeTea(cups: Int, pauser: Pauser, log: MutableList<String>) {
    val water = cups * 200                        // 중단 뒤에도 필요한 지역 변수
    log += "코루틴: 물 ${water}ml를 끓이기 시작"
    pauser.pause()                                // 중단 지점 ①
    log += "코루틴: 찻잎 ${cups}스푼을 넣음"
    pauser.pause()                                // 중단 지점 ②
    log += "코루틴: 차 ${cups}잔 완성 (물 ${water}ml)"
}
// endregion

// region inline-lambda
suspend fun pauseForEach(items: List<String>, pauser: Pauser, log: MutableList<String>) {
    items.forEach { item ->                       // forEach는 인라인 함수: 람다 본문이 이 자리에 펼쳐진다
        log += "코루틴: $item 처리"
        pauser.pause()                            // 그래서 람다 안에서도 중단할 수 있다
    }
}
// endregion

// region driver
fun runTeaDemo(log: MutableList<String> = mutableListOf(), pauser: Pauser = Pauser()): List<String> {
    val tea: suspend () -> Unit = { makeTea(cups = 2, pauser = pauser, log = log) }
    log += "바깥: 코루틴 시작"
    tea.startCoroutine(Continuation(EmptyCoroutineContext) { result ->
        log += "바깥: 코루틴 종료 (성공=${result.isSuccess})"
    })
    log += "바깥: 코루틴이 멈춤 → 다른 일을 함"
    pauser.resumeOnce()
    log += "바깥: 다시 멈춤 → 또 다른 일을 함"
    pauser.resumeOnce()
    log += "바깥: 데모 끝"
    return log
}
// endregion
