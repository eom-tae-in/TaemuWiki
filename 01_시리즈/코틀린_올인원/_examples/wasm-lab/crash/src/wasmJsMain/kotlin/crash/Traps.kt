@file:OptIn(ExperimentalWasmJsInterop::class)

package crash

// region trap
private fun menuName(): String = js("5") // 글자라고 적었지만 숫자가 온다

/** Throwable까지 잡아도 트랩은 지나간다. 코틀린의 예외가 아니다 */
fun nameLength(): Int =
    try { menuName().length } catch (failure: Throwable) { 0 }
// endregion

// region range
/** 범위 밖은 트랩이 아니라 코틀린의 예외로 온다 */
fun thirdOrZero(numbers: IntArray): Int =
    try { numbers[2] } catch (failure: IndexOutOfBoundsException) { 0 }
// endregion

// region message
/** 바깥에 보고할 때는 배포용에서도 남는 것을 적는다 */
fun report(step: String, order: Order, failure: Throwable): String {
    val kind = failure::class.simpleName
    return "$step ${order.name}×${order.count}: $kind, ${failure.message}"
}
// endregion
