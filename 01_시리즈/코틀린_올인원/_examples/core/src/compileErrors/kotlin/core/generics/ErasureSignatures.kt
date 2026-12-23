// 노트: 15-05_타입_소거
package core.generics.errors

// region erasure-signatures
fun print(words: List<String>) = println(words) // ❌ 컴파일 오류(CONFLICTING_JVM_DECLARATIONS)

fun print(numbers: List<Int>) = println(numbers) // ❌ 컴파일 오류(CONFLICTING_JVM_DECLARATIONS)
// endregion
