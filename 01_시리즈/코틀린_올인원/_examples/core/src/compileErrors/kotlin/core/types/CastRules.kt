// 노트: 10-04_타입_검사와_캐스트
package core.types.errors

// region cast-rules
fun castRules(value: Any) {
    value.length // ❌ 컴파일 오류(UNRESOLVED_REFERENCE)
    if (value is List<String>) println("글자 목록") // ❌ 컴파일 오류(CANNOT_CHECK_FOR_ERASED)
    val text: String = value as? String // ❌ 컴파일 오류(INITIALIZER_TYPE_MISMATCH)
}
// endregion
