// 노트: 10-03_타입_추론
package core.types.errors

// region inference-rules
fun inferenceRules() {
    val empty = emptyList() // ❌ 컴파일 오류(CANNOT_INFER_PARAMETER_TYPE)
    val later // ❌ 컴파일 오류(VARIABLE_WITH_NO_TYPE_NO_INITIALIZER)
    val parse = { it.length } // ❌ 컴파일 오류(UNRESOLVED_REFERENCE)
    var stock = 3
    stock = 2.5 // ❌ 컴파일 오류(ASSIGNMENT_TYPE_MISMATCH)
}
// endregion
