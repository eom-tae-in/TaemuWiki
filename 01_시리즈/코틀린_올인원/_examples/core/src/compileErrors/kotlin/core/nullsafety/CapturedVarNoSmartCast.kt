// 컴파일되지 않아야 하는 예제. 노트: 11-04_스마트_캐스트 §9
package core.nullsafety.errors

// region captured-var
fun shoutLater(): String {
    var message: String? = "안녕"
    val clear = { message = null }     // 이 람다가 message를 바꿀 수 있다
    if (message != null) {
        clear()
        return message.uppercase() // ❌ 컴파일 오류(SMARTCAST_IMPOSSIBLE)
    }
    return ""
}
// endregion
