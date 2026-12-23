// 노트: 22-02_표준_어노테이션
package core.meta.errors

import core.meta.recommend

// region levels
@Deprecated("send를 써요", ReplaceWith("send(text)"), DeprecationLevel.ERROR)
fun post(text: String) = send(text)

@Deprecated("옛 바이너리용", level = DeprecationLevel.HIDDEN)
fun push(text: String) = send(text)

fun send(text: String) = println(text)

fun news() {
    post("공지") // ❌ 컴파일 오류(DEPRECATION_ERROR)
    push("공지") // ❌ 컴파일 오류(UNRESOLVED_REFERENCE)
}
// endregion

// region no-opt-in
fun tomorrow(): String = recommend() // ❌ 컴파일 오류(OPT_IN_USAGE_ERROR)
// endregion
