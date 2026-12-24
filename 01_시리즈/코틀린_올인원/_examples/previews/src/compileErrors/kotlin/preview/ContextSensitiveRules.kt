// 노트: 23-06_문맥_기반_이름_해석
// 컴파일 옵션: -Xcontext-sensitive-resolution
package preview.context.errors

enum class Size { SMALL, LARGE }

class Color(val code: String) {
    companion object {
        val Red = Color("#f00")
        fun random() = Color("#0f0")
    }
}

fun price(size: Size) = size.ordinal
fun paint(color: Color) = color.code

// region no-type
val guess = SMALL // ❌ 컴파일 오류(UNRESOLVED_REFERENCE)
val chained: Size = SMALL.also { println(it) } // ❌ 컴파일 오류(UNRESOLVED_REFERENCE, CANNOT_INFER_PARAMETER_TYPE)
fun flipped(size: Size) = SMALL == size // ❌ 컴파일 오류(UNRESOLVED_REFERENCE)
val mixed = paint(random()) // ❌ 컴파일 오류(UNRESOLVED_REFERENCE)
// endregion

// region outer-wins
val LARGE = "바깥의 LARGE"
val wrong = price(LARGE) // ❌ 컴파일 오류(ARGUMENT_TYPE_MISMATCH)
// endregion
