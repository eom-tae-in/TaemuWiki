// 정답: 중단과 재개로 생성기 만들기 (해설: 해설_28_생성기_만들기)
package exercise.generator

import kotlin.coroutines.Continuation
import kotlin.coroutines.CoroutineContext
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.coroutines.RestrictsSuspension
import kotlin.coroutines.createCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.suspendCoroutine

@RestrictsSuspension
interface Yielder<T> {
    suspend fun yieldValue(value: T)
}

fun <T> generate(block: suspend Yielder<T>.() -> Unit): Iterator<T> = Generator(block)

private class Generator<T>(block: suspend Yielder<T>.() -> Unit) : Iterator<T>, Yielder<T>, Continuation<Unit> {
    private var nextStep: Continuation<Unit>? = block.createCoroutine(receiver = this, completion = this)  // 만들기만 하고 시작은 안 함
    private var value: T? = null
    private var hasValue = false

    override fun hasNext(): Boolean {
        if (hasValue) return true
        val step = nextStep ?: return false   // 본문이 끝났으면 보관함이 비어 있다
        nextStep = null             // 먼저 비운다: resume 안에서 yieldValue가 새 continuation을 넣는다
        step.resume(Unit)           // 다음 yieldValue 또는 끝까지 실행한다 (이 호출 안에서)
        return hasValue
    }

    override fun next(): T {
        if (!hasNext()) throw NoSuchElementException()
        hasValue = false
        @Suppress("UNCHECKED_CAST")
        val result = value as T
        value = null                // 내보낸 값을 더 붙잡고 있지 않는다
        return result
    }

    override suspend fun yieldValue(value: T) = suspendCoroutine { continuation ->
        this.value = value
        hasValue = true
        nextStep = continuation     // 다음 hasNext()가 여기서부터 이어 실행한다
    }

    // block이 끝나면 불리는 완료 continuation
    override val context: CoroutineContext get() = EmptyCoroutineContext
    override fun resumeWith(result: Result<Unit>) {
        result.getOrThrow()         // block에서 난 예외를 hasNext() 호출자에게 전달
    }
}
