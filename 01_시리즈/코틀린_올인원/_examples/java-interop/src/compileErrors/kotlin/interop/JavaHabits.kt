// 노트: 99-03_자바-코틀린_대응표
package interop.errors

// region widening
fun distance(steps: Int): Long {
    return steps // ❌ 컴파일 오류(RETURN_TYPE_MISMATCH)
}
// endregion

// region final-class
class Drink(val name: String)

class Latte : Drink("라떼") // ❌ 컴파일 오류(FINAL_SUPERTYPE)
// endregion

// region nested
class Cafe(val name: String) {
    class Table {
        fun label(): String = "$name 1번" // ❌ 컴파일 오류(INACCESSIBLE_OUTER_CLASS_RECEIVER)
    }
}
// endregion

// region protected-package
open class Safe {
    protected val code: String = "1234"
}

fun peek(safe: Safe): String = safe.code // ❌ 컴파일 오류(INVISIBLE_REFERENCE)
// endregion

// region arrays
fun numbersAsObjects(numbers: Array<Int>): Array<Any> {
    return numbers // ❌ 컴파일 오류(RETURN_TYPE_MISMATCH)
}
// endregion

// region assignment-value
fun readAll(next: () -> Int) {
    var byte = 0
    while ((byte = next()) != -1) println(byte) // ❌ 컴파일 오류(ASSIGNMENT_IN_EXPRESSION_CONTEXT)
}
// endregion
