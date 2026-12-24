// 노트: 23-01_컬렉션_리터럴
// 컴파일 옵션: -Xcollection-literals
package preview.literals.errors

// region no-of
val stock: Map<String, Int> = ["귤" to 3] // ❌ 컴파일 오류(UNRESOLVED_COLLECTION_LITERAL)
val empty = [] // ❌ 컴파일 오류(CANNOT_INFER_PARAMETER_TYPE)
// endregion

// region ambiguous
fun show(items: List<Int>) = "목록"
fun show(items: Set<Int>) = "집합"

val shown = show([1, 2]) // ❌ 컴파일 오류(OVERLOAD_RESOLUTION_AMBIGUITY)
val added = listOf(1) + [2] // ❌ 컴파일 오류(OVERLOAD_RESOLUTION_AMBIGUITY)
// endregion
