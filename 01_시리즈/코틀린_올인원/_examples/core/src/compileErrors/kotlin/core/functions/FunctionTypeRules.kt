// 노트: 12-04_함수_타입
package core.functions.errors

// region function-type-rules
fun functionTypeRules(done: ((String) -> Unit)?) {
    done("파일") // ❌ 컴파일 오류(UNSAFE_IMPLICIT_INVOKE_CALL)
    val length: (String) -> Int = { it.length }
    length(3) // ❌ 컴파일 오류(ARGUMENT_TYPE_MISMATCH)
    val anything: (Any) -> Int = length // ❌ 컴파일 오류(INITIALIZER_TYPE_MISMATCH)
}
// endregion
