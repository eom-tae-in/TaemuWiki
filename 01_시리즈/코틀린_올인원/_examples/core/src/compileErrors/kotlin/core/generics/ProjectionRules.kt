// 노트: 15-04_사용_지점_변성과_스타_프로젝션
package core.generics.errors

// region projection-rules
fun copyExact(from: MutableList<Number>, to: MutableList<Number>) = to.addAll(from)

val prices = mutableListOf(1, 2)
val copied = copyExact(prices, mutableListOf()) // ❌ 컴파일 오류(ARGUMENT_TYPE_MISMATCH)

fun writeToOut(numbers: MutableList<out Number>) {
    numbers.add(1) // ❌ 컴파일 오류(MEMBER_PROJECTED_OUT)
}

fun readFromIn(numbers: MutableList<in Int>): Int = numbers[0] // ❌ 컴파일 오류(RETURN_TYPE_MISMATCH)

fun writeToStar(items: MutableList<*>) {
    items.add("가") // ❌ 컴파일 오류(MEMBER_PROJECTED_OUT)
}
// endregion
