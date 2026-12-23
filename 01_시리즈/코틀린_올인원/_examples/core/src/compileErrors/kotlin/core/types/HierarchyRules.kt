// 노트: 10-02_타입_계층(Any,_Unit,_Nothing)
package core.types.errors

// region hierarchy-rules
fun hierarchyRules(names: MutableList<String>, maybe: Any?) {
    val something: Any = maybe // ❌ 컴파일 오류(INITIALIZER_TYPE_MISMATCH)
    val anything: MutableList<Any> = names // ❌ 컴파일 오류(INITIALIZER_TYPE_MISMATCH)
    val big: Long = names.size // ❌ 컴파일 오류(INITIALIZER_TYPE_MISMATCH)
}
// endregion
