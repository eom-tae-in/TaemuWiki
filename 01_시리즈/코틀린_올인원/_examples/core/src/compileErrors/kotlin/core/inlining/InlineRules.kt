// 노트: 17-02_inline_함수, 17-03_비지역_반환, 17-04_noinline과_crossinline
package core.inlining.errors

// region return-rules
fun ordinary(block: () -> Unit) = block()

fun leave() {
    ordinary { return } // ❌ 컴파일 오류(RETURN_NOT_ALLOWED)
}
// endregion

// region parameter-rules
inline fun keep(block: () -> Unit): () -> Unit = block // ❌ 컴파일 오류(USAGE_IS_NOT_INLINABLE)

inline fun later(block: () -> Unit): () -> Unit = { block() } // ❌ 컴파일 오류(NON_LOCAL_RETURN_NOT_ALLOWED)
// endregion

// region crossinline-return
inline fun safeLater(crossinline block: () -> Unit): () -> Unit = { block() }

fun tryToLeave() {
    safeLater { return } // ❌ 컴파일 오류(RETURN_NOT_ALLOWED)
}
// endregion

// region inline-limits
inline fun countDown(number: Int): Int =
    if (number == 0) 0 else countDown(number - 1) // ❌ 컴파일 오류(RECURSION_IN_INLINE)

open class Screen {
    open inline fun draw(block: () -> Unit) = block() // ❌ 컴파일 오류(DECLARATION_CANT_BE_INLINED)
}
// endregion
