// 언어 보장 검증: 중단·재개의 순서는 모든 타깃에서 같아야 한다.
// (인터셉터가 없는 EmptyCoroutineContext에서는 resume을 부른 쪽의 호출 안에서 곧바로 이어 실행된다)
package conc.internals

import kotlin.coroutines.Continuation
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.coroutines.resume
import kotlin.coroutines.startCoroutine
import kotlin.coroutines.suspendCoroutine
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class StateMachineDemoTest {
    @Test
    fun suspensionReturnsControlToCallerAndResumeContinues() {
        assertEquals(
            listOf(
                "바깥: 코루틴 시작",
                "코루틴: 물 400ml를 끓이기 시작",
                "바깥: 코루틴이 멈춤 → 다른 일을 함",
                "코루틴: 찻잎 2스푼을 넣음",
                "바깥: 다시 멈춤 → 또 다른 일을 함",
                "코루틴: 차 2잔 완성 (물 400ml)",
                "바깥: 코루틴 종료 (성공=true)",
                "바깥: 데모 끝",
            ),
            runTeaDemo(),
        )
    }

    @Test
    fun resumeWithoutSuspensionDoesNothing() {
        assertFalse(Pauser().resumeOnce())
    }

    @Test
    fun suspendFunctionCanBeCalledInsideInlineLambda() {
        val log = mutableListOf<String>()
        val pauser = Pauser()
        val block: suspend () -> Unit = { pauseForEach(listOf("가", "나"), pauser, log) }
        block.startCoroutine(Continuation(EmptyCoroutineContext) {})
        assertEquals(listOf("코루틴: 가 처리"), log)
        pauser.resumeOnce()
        assertEquals(listOf("코루틴: 가 처리", "코루틴: 나 처리"), log)
    }

    @Test
    fun aContinuationCanBeResumedOnlyOnce() {
        var saved: Continuation<Unit>? = null
        val block: suspend () -> Unit = { suspendCoroutine<Unit> { saved = it } }
        block.startCoroutine(Continuation(EmptyCoroutineContext) {})
        val continuation = assertNotNull(saved)
        continuation.resume(Unit)
        assertFailsWith<IllegalStateException> { continuation.resume(Unit) }   // "Already resumed"
    }

    @Test
    fun localVariablesSurviveSuspension() {
        val log = mutableListOf<String>()
        val pauser = Pauser()
        val tea: suspend () -> Unit = { makeTea(cups = 3, pauser = pauser, log = log) }
        tea.startCoroutine(Continuation(EmptyCoroutineContext) {})
        assertTrue(pauser.resumeOnce())
        assertTrue(pauser.resumeOnce())
        assertFalse(pauser.resumeOnce())   // 더 이상 멈춘 코루틴이 없다
        assertEquals("코루틴: 차 3잔 완성 (물 600ml)", log.last())
    }
}
