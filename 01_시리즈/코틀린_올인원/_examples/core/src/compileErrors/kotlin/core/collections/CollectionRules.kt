// 컴파일 실패 예제 (노트 18-01_컬렉션_계층과_읽기_전용, 18-02_컬렉션_만들기, 18-03_Iterator와_for_루프의_동작)
package core.collections.errors

// region read-only
fun readOnlyRules() {
    val fruits: List<String> = listOf("사과")
    fruits.add("배") // ❌ 컴파일 오류(UNRESOLVED_REFERENCE)
    fruits[0] = "배" // ❌ 컴파일 오류(NO_SET_METHOD)
    val stock: Map<String, Int> = mapOf("사과" to 1)
    stock.put("배", 2) // ❌ 컴파일 오류(UNRESOLVED_REFERENCE)
}
// endregion

// region empty-type
fun emptyRules() {
    val unknown = listOf() // ❌ 컴파일 오류(CANNOT_INFER_PARAMETER_TYPE)
}
// endregion

// region not-iterable
class Box(val size: Int)

fun loopRules(box: Box) {
    for (item in box) println(item) // ❌ 컴파일 오류(ITERATOR_MISSING)
}
// endregion
