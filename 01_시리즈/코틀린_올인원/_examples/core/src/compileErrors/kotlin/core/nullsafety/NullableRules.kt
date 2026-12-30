// 노트: 11-02_nullable_타입
package core.nullsafety.errors

// region nullable-rules
fun nullableRules(name: String?, count: Int?, agreed: Boolean?, names: List<String>?) {
    val length = name.length // ❌ 컴파일 오류(UNSAFE_CALL)
    val next = count + 1 // ❌ 컴파일 오류(UNSAFE_OPERATOR_CALL)
    val sure: String = name // ❌ 컴파일 오류(INITIALIZER_TYPE_MISMATCH)
    val nothing: String = null // ❌ 컴파일 오류(NULL_FOR_NONNULL_TYPE)
    if (agreed) println("동의함") // ❌ 컴파일 오류(CONDITION_TYPE_MISMATCH)
    for (each in names) println(each) // ❌ 컴파일 오류(ITERATOR_ON_NULLABLE)
}
// endregion
