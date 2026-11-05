// 실습: 중단과 재개로 생성기 만들기 (노트 28-02_중단_함수의_상태_머신, 안내 실습_28_생성기_만들기)
// 표준 라이브러리 kotlin.coroutines만 사용합니다. kotlinx.coroutines와 sequence { }는 쓰지 않습니다.
package exercise.generator

import kotlin.coroutines.RestrictsSuspension

/**
 * 생성기 본문에서 값을 하나 내보내고 멈추는 기능.
 * @RestrictsSuspension: 본문 안에서는 이 인터페이스의 중단 함수만 부를 수 있다(다른 중단 함수로 멈추는 것을 막는다).
 */
@RestrictsSuspension
interface Yielder<T> {
    suspend fun yieldValue(value: T)
}

/**
 * block을 코루틴으로 실행하는 반복자를 만든다.
 * - hasNext()가 불릴 때까지 block을 실행하지 않는다(게으른 실행).
 * - block이 yieldValue(v)를 부르면 멈추고, next()가 v를 돌려준다.
 * - block이 끝나면 hasNext()는 false.
 *
 * 쓸 수 있는 도구: kotlin.coroutines의 createCoroutine, suspendCoroutine, Continuation, resume
 */
fun <T> generate(block: suspend Yielder<T>.() -> Unit): Iterator<T> = TODO("생성기를 완성하세요")
