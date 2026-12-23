// 컴파일되지 않아야 하는 예제. "// ❌ 컴파일 오류(진단)" 표시가 붙은 줄에서만, 그 진단으로 실패해야 한다.
// 노트: 05-04_오류_메시지와_API_문서_읽기 §4
package core.foundations.errors

// region reading-messages
fun greet(name: String): String = "안녕, $name!"

fun readingMessages(nickname: String?) {
    println(greet(nickname)) // ❌ 컴파일 오류(ARGUMENT_TYPE_MISMATCH)
    println(gret("코틀린")) // ❌ 컴파일 오류(UNRESOLVED_REFERENCE)
    val count: Int = "3" // ❌ 컴파일 오류(INITIALIZER_TYPE_MISMATCH)
}
// endregion
