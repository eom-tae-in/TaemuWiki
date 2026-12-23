// 노트: 15-01_제네릭이_필요한_이유
package core.generics.errors

// region why-generics-rules
class Box<T>(val value: T)

fun nameLength(box: Box<String>): Int = box.value.length

val length = nameLength(Box(2026)) // ❌ 컴파일 오류(ARGUMENT_TYPE_MISMATCH)

val year: Box<Int> = Box("다온") // ❌ 컴파일 오류(INITIALIZER_TYPE_MISMATCH)
// endregion
